// DjVu -> PDF conversion core.
//
// Each DjVu page is rebuilt from its layers instead of being flattened into
// one huge bitmap:
//   * background (BG44 / BGjp)  -> JPEG at its native resolution (<= 300 dpi),
//                                  or a flat fill when it is a single colour
//   * JB2 mask (Sjbz)           -> CCITT G4 stencil mask at full resolution
//   * foreground colours        -> fill colour of the stencil (FGbz palette,
//                                  one stencil per colour) or a low resolution
//                                  JPEG masked by the stencil (FG44)
//   * hidden text (TXTz/TXTa)   -> invisible, searchable PDF text
//   * outline (NAVM)            -> PDF bookmarks
// Blank pages become empty white pages. Pages that cannot be decoded become a
// notice page so that the rest of the document is still converted.

#include "config.h"
// Same declarations as in ddjvuapi.cpp so that the ddjvu_get_DjVuImage()
// backdoor resolves to the libdjvu namespace.
#ifdef HAVE_NAMESPACES
namespace DJVU {
struct ddjvu_context_s;
struct ddjvu_job_s;
struct ddjvu_document_s;
struct ddjvu_page_s;
struct ddjvu_format_s;
struct ddjvu_message_p;
struct ddjvu_thumbnail_p;
struct ddjvu_runnablejob_s;
struct ddjvu_printjob_s;
struct ddjvu_savejob_s;
}  // namespace DJVU
using namespace DJVU;
#endif

#include "DjVuImage.h"
#include "DjVuDocument.h"
#include "DjVuInfo.h"
#include "DjVuPalette.h"
#include "GBitmap.h"
#include "GPixmap.h"
#include "GException.h"
#include "IW44Image.h"
#include "JB2Image.h"
#include "ddjvuapi.h"
#include "miniexp.h"

#include "converter.h"
#include "g4.h"
#include "glyphless_font.h"
#include "jpegenc.h"
#include "pdfwriter.h"

#include <algorithm>
#include <chrono>
#include <cmath>
#include <cstdio>
#include <cstring>
#include <ctime>
#include <map>
#include <memory>
#include <stdexcept>

namespace folio {
namespace {

using pdf::num;

std::string oneLine(std::string s) {
  for (char &c : s)
    if (c == '\n' || c == '\r' || c == '\t') c = ' ';
  size_t p;
  while ((p = s.find("  ")) != std::string::npos) s.erase(p, 1);
  while (!s.empty() && s.back() == ' ') s.pop_back();
  return s;
}

int computeRed(int w, int h, int rw, int rh) {
  for (int red = 1; red < 16; red++)
    if (((w + red - 1) / red == rw) && ((h + red - 1) / red == rh)) return red;
  return 16;
}

struct Session {
  ddjvu_context_t *ctx = nullptr;
  ddjvu_document_t *doc = nullptr;
  Callbacks *cb = nullptr;
  std::string lastError;
  int errorCount = 0;

  ~Session() {
    if (doc) ddjvu_document_release(doc);
    if (ctx) ddjvu_context_release(ctx);
  }
  void pump(bool wait) {
    if (wait) ddjvu_message_wait(ctx);
    const ddjvu_message_t *m;
    while ((m = ddjvu_message_peek(ctx))) {
      if (m->m_any.tag == DDJVU_ERROR) {
        std::string s = oneLine(m->m_error.message ? m->m_error.message : "DjVu error");
        // libdjvu without its message catalogue reports
        // "** Unrecognized DjVu Message: ** Message name: <id> ..."
        size_t k = s.find("Message name:");
        if (k != std::string::npos) {
          s = s.substr(k + 13);
          while (!s.empty() && s[0] == ' ') s.erase(0, 1);
        }
        lastError = s;
        if (++errorCount <= 200 && cb) cb->log("DJVU " + lastError);
      }
      ddjvu_message_pop(ctx);
    }
  }
  void open(const std::string &path) {
    ctx = ddjvu_context_create("Folio");
    if (!ctx) throw std::runtime_error("DjVu context");
    ddjvu_cache_set_size(ctx, 8 << 20);
    doc = ddjvu_document_create_by_filename_utf8(ctx, path.c_str(), TRUE);
    if (!doc) throw std::runtime_error("DjVu file cannot be opened");
    while (!ddjvu_document_decoding_done(doc)) pump(true);
    pump(false);
    if (ddjvu_document_decoding_error(doc))
      throw std::runtime_error("not a readable DjVu document" + (lastError.empty() ? std::string() : ": " + lastError));
  }
};

// ---------------------------------------------------------------- masks

struct Mask {
  int x = 0, y = 0, w = 0, h = 0;  // DjVu coordinates, origin bottom-left
  std::vector<uint8_t> data;       // CCITT G4, top row first, black = foreground
};

// Encodes the union of the given blits (all blits when list == nullptr).
Mask encodeMask(const JB2Image &jb, const std::vector<int> *list, int W, int H, bool fullPage) {
  Mask m;
  std::vector<int> all;
  if (!list) {
    all.resize(jb.get_blit_count());
    for (size_t i = 0; i < all.size(); ++i) all[i] = (int)i;
    list = &all;
  }
  int x0 = W, y0 = H, x1 = 0, y1 = 0;
  for (int b : *list) {
    const JB2Blit *blit = jb.get_blit(b);
    const JB2Shape &shape = jb.get_shape(blit->shapeno);
    if (!shape.bits) continue;
    int sx0 = blit->left, sy0 = blit->bottom;
    int sx1 = sx0 + (int)shape.bits->columns(), sy1 = sy0 + (int)shape.bits->rows();
    x0 = std::min(x0, sx0); y0 = std::min(y0, sy0);
    x1 = std::max(x1, sx1); y1 = std::max(y1, sy1);
  }
  if (fullPage) { x0 = 0; y0 = 0; x1 = W; y1 = H; }
  x0 = std::max(0, x0); y0 = std::max(0, y0);
  x1 = std::min(W, x1); y1 = std::min(H, y1);
  if (x1 <= x0 || y1 <= y0) return m;
  m.x = x0; m.y = y0; m.w = x1 - x0; m.h = y1 - y0;
  g4::Encoder enc(m.w);
  const int band = std::max(1, std::min(m.h, (16 << 20) / std::max(1, m.w)));
  for (int top = y1; top > y0; top -= band) {
    int bottom = std::max(y0, top - band);
    int rows = top - bottom;
    GP<GBitmap> bm = GBitmap::create(rows, m.w);
    for (int b : *list) {
      const JB2Blit *blit = jb.get_blit(b);
      const JB2Shape &shape = jb.get_shape(blit->shapeno);
      if (!shape.bits) continue;
      int sy = (int)blit->bottom - bottom;
      int sx = (int)blit->left - x0;
      if (sy >= rows || sy + (int)shape.bits->rows() <= 0) continue;
      if (sx >= m.w || sx + (int)shape.bits->columns() <= 0) continue;
      bm->blit(shape.bits, sx, sy);
    }
    for (int r = rows - 1; r >= 0; --r) enc.row((*bm)[r]);
  }
  m.data = enc.finish();
  return m;
}

// ---------------------------------------------------------------- pixmaps

struct ColorStats {
  int min[3] = {255, 255, 255}, max[3] = {0, 0, 0};
  double sum[3] = {0, 0, 0};
  long long n = 0;
  bool gray = true;
  bool solid(int tolerance) const {
    for (int c = 0; c < 3; ++c)
      if (max[c] - min[c] > tolerance) return false;
    return n > 0;
  }
  int avg(int c) const { return n ? (int)std::lround(sum[c] / (double)n) : 255; }
};

ColorStats analyze(const GPixmap &pm) {
  ColorStats s;
  for (int r = 0; r < (int)pm.rows(); ++r) {
    const GPixel *p = pm[r];
    for (int c = 0; c < (int)pm.columns(); ++c) {
      int v[3] = {p[c].r, p[c].g, p[c].b};
      for (int k = 0; k < 3; ++k) {
        s.min[k] = std::min(s.min[k], v[k]);
        s.max[k] = std::max(s.max[k], v[k]);
        s.sum[k] += v[k];
      }
      if (s.gray && (std::abs(v[0] - v[1]) > 2 || std::abs(v[1] - v[2]) > 2)) s.gray = false;
    }
    s.n += pm.columns();
  }
  return s;
}

std::vector<uint8_t> jpegOf(const GPixmap &pm, bool gray, int quality) {
  const int w = pm.columns(), h = pm.rows();
  return jpegenc::encode(w, h, gray ? 1 : 3, quality, [&](int y, uint8_t *out) {
    const GPixel *p = pm[h - 1 - y];
    if (gray) {
      for (int x = 0; x < w; ++x) out[x] = (uint8_t)((p[x].r * 77 + p[x].g * 150 + p[x].b * 29 + 128) >> 8);
    } else {
      for (int x = 0; x < w; ++x) { out[3 * x] = p[x].r; out[3 * x + 1] = p[x].g; out[3 * x + 2] = p[x].b; }
    }
  });
}

std::string rgb(int r, int g, int b) {
  return num(r / 255.0) + " " + num(g / 255.0) + " " + num(b / 255.0) + " rg";
}

// ---------------------------------------------------------------- text

struct Word {
  int x0, y0, x1, y1;
  std::string text;
  int line;
};

void collectText(miniexp_t e, int line, int &lineCounter, std::vector<Word> &out) {
  if (!miniexp_consp(e)) return;
  miniexp_t head = miniexp_car(e);
  if (!miniexp_symbolp(head)) return;
  std::string type = miniexp_to_name(head);
  miniexp_t p = miniexp_cdr(e);
  int c[4];
  for (int k = 0; k < 4; ++k) {
    if (!miniexp_consp(p) || !miniexp_numberp(miniexp_car(p))) return;
    c[k] = miniexp_to_int(miniexp_car(p));
    p = miniexp_cdr(p);
  }
  if (type == "line" || type == "para" || type == "region" || type == "column" || type == "page") {
    if (type == "line") line = ++lineCounter;
  }
  if (miniexp_consp(p) && miniexp_stringp(miniexp_car(p))) {
    const char *s = miniexp_to_str(miniexp_car(p));
    if (line == 0) line = ++lineCounter;
    if (s && *s) out.push_back({std::min(c[0], c[2]), std::min(c[1], c[3]), std::max(c[0], c[2]), std::max(c[1], c[3]), s, line});
    return;
  }
  for (; miniexp_consp(p); p = miniexp_cdr(p)) collectText(miniexp_car(p), line, lineCounter, out);
}

std::string hex16(const std::vector<uint16_t> &u) {
  static const char *hx = "0123456789ABCDEF";
  std::string r = "<";
  for (uint16_t v : u) { r += hx[(v >> 12) & 15]; r += hx[(v >> 8) & 15]; r += hx[(v >> 4) & 15]; r += hx[v & 15]; }
  return r + ">";
}

// Text operators for the invisible text layer, in DjVu pixel coordinates.
std::string textLayer(const std::vector<Word> &words) {
  std::string t = "BT 3 Tr\n";
  for (size_t i = 0; i < words.size(); ++i) {
    const Word &w = words[i];
    std::vector<uint16_t> u = pdf::utf16(w.text);
    // drop control characters
    u.erase(std::remove_if(u.begin(), u.end(), [](uint16_t v) { return v < 0x20; }), u.end());
    if (u.empty()) continue;
    double width = std::max(1, w.x1 - w.x0);
    if (i + 1 < words.size() && words[i + 1].line == w.line && words[i + 1].x0 > w.x1) {
      width = words[i + 1].x0 - w.x0;
      u.push_back(0x20);
    }
    double size = std::max(1, w.y1 - w.y0);
    double tz = 100.0 * width / (u.size() * 0.5 * size);
    tz = std::max(1.0, std::min(tz, 100000.0));
    t += "/T1 " + num(size) + " Tf " + num(tz) + " Tz 1 0 0 1 " + num(w.x0) + " " + num(w.y0) + " Tm " + hex16(u) + " Tj\n";
  }
  t += "ET\n";
  return t;
}

// WinAnsi encoding for the notice text (Helvetica).
std::string winAnsi(const std::string &utf8) {
  std::string r;
  for (uint16_t u : pdf::utf16(utf8)) {
    int b;
    if (u >= 0x20 && u < 0x7F) b = u;
    else if (u >= 0xA0 && u <= 0xFF) b = u;
    else if (u == 0x2013) b = 0x96;
    else if (u == 0x2014) b = 0x97;
    else if (u == 0x2026) b = 0x85;
    else if (u == 0x2018) b = 0x91;
    else if (u == 0x2019) b = 0x92;
    else if (u == 0x201C) b = 0x93;
    else if (u == 0x201D) b = 0x94;
    else if (u == 0x20AC) b = 0x80;
    else b = '?';
    if (b == '(' || b == ')' || b == '\\') r += '\\';
    r += (char)b;
  }
  return r;
}

// ---------------------------------------------------------------- outline

struct Bookmark {
  std::string title;
  int page = -1;
  std::vector<Bookmark> kids;
  int id = 0;
};

void parseOutline(miniexp_t list, ddjvu_document_t *doc, int pages, std::vector<Bookmark> &out) {
  for (; miniexp_consp(list); list = miniexp_cdr(list)) {
    miniexp_t item = miniexp_car(list);
    if (!miniexp_consp(item) || !miniexp_stringp(miniexp_car(item))) continue;
    Bookmark b;
    b.title = miniexp_to_str(miniexp_car(item));
    miniexp_t rest = miniexp_cdr(item);
    if (miniexp_consp(rest) && miniexp_stringp(miniexp_car(rest))) {
      std::string url = miniexp_to_str(miniexp_car(rest));
      if (!url.empty() && url[0] == '#') {
        std::string key = url.substr(1);
        bool digits = !key.empty() && std::all_of(key.begin(), key.end(), [](char c) { return c >= '0' && c <= '9'; });
        int p = -1;
        if (digits) p = atoi(key.c_str()) - 1;
        if (p < 0 || p >= pages) p = ddjvu_document_search_pageno(doc, key.c_str());
        if (p >= 0 && p < pages) b.page = p;
      }
      rest = miniexp_cdr(rest);
    }
    parseOutline(rest, doc, pages, b.kids);
    out.push_back(std::move(b));
  }
}

int countAll(const std::vector<Bookmark> &v) {
  int n = 0;
  for (auto &b : v) n += 1 + countAll(b.kids);
  return n;
}

void assignIds(std::vector<Bookmark> &v, pdf::Writer &w) {
  for (auto &b : v) { b.id = w.reserve(); assignIds(b.kids, w); }
}

void writeOutline(std::vector<Bookmark> &v, int parent, pdf::Writer &w, const std::vector<int> &pageIds) {
  for (size_t i = 0; i < v.size(); ++i) {
    Bookmark &b = v[i];
    std::string d = "<< /Title " + pdf::hexUtf16(b.title) + " /Parent " + std::to_string(parent) + " 0 R";
    if (i > 0) d += " /Prev " + std::to_string(v[i - 1].id) + " 0 R";
    if (i + 1 < v.size()) d += " /Next " + std::to_string(v[i + 1].id) + " 0 R";
    if (!b.kids.empty())
      d += " /First " + std::to_string(b.kids.front().id) + " 0 R /Last " + std::to_string(b.kids.back().id) +
           " 0 R /Count " + std::to_string(countAll(b.kids));
    if (b.page >= 0 && b.page < (int)pageIds.size())
      d += " /Dest [" + std::to_string(pageIds[b.page]) + " 0 R /XYZ null null null]";
    d += " >>";
    w.object(b.id, d);
    writeOutline(b.kids, b.id, w, pageIds);
  }
}

// ---------------------------------------------------------------- pages

struct Fonts {
  int text = 0, notice = 0;
  bool usedText = false, usedNotice = false;
};

struct PageInfo {
  int width = 0, height = 0, dpi = 300;
};

std::string describeColorCount(int n) { return std::to_string(n); }

class Converter {
 public:
  Converter(const Options &o, Callbacks &cb) : o_(o), cb_(cb) {}

  Result run() {
    s_.cb = &cb_;
    s_.open(o_.input);
    const int n = ddjvu_document_get_pagenum(s_.doc);
    if (n <= 0) throw std::runtime_error("DjVu document has no pages");
    res_.pages = n;
    {
      const char *types[] = {"unknown", "single page", "bundled", "indirect", "old bundled", "old indexed"};
      int t = ddjvu_document_get_type(s_.doc);
      cb_.log(std::string("DOC type=") + (t >= 0 && t <= 5 ? types[t] : "?") + " pages=" + std::to_string(n));
    }
    w_.reset(new pdf::Writer(o_.output));
    try {
      catalog_ = w_->reserve();
      pagesRoot_ = w_->reserve();
      info_ = w_->reserve();
      fonts_.text = w_->reserve();
      fonts_.notice = w_->reserve();
      for (int i = 0; i < n; ++i) {
        if (!cb_.progress(i, n, 0)) throw Cancelled();
        page(i, n);
      }
      if (!cb_.progress(n - 1, n, 1)) throw Cancelled();
      finish(n);
    } catch (...) {
      w_->abandon();
      throw;
    }
    return res_;
  }

 private:
  const Options &o_;
  Callbacks &cb_;
  Session s_;
  std::unique_ptr<pdf::Writer> w_;
  Result res_;
  Fonts fonts_;
  int catalog_ = 0, pagesRoot_ = 0, info_ = 0;
  std::vector<int> pageIds_;
  PageInfo last_{2480, 3508, 300};

  int image(const std::string &dict, const std::vector<uint8_t> &data) {
    int id = w_->reserve();
    w_->stream(id, dict, data);
    return id;
  }

  int maskObject(const Mask &m) {
    return image("/Type /XObject /Subtype /Image /Width " + std::to_string(m.w) + " /Height " + std::to_string(m.h) +
                     " /ImageMask true /BitsPerComponent 1 /Filter /CCITTFaxDecode /DecodeParms << /K -1 /Columns " +
                     std::to_string(m.w) + " /Rows " + std::to_string(m.h) + " /BlackIs1 false >>",
                 m.data);
  }

  void writePage(int widthPx, int heightPx, int dpi, int rotate, const std::string &content,
                 const std::map<std::string, int> &xobjects, bool text, bool notice) {
    auto data = pdf::deflate(content);
    int contentId = w_->reserve();
    w_->stream(contentId, "/Filter /FlateDecode", data);
    std::string res = "<<";
    if (!xobjects.empty()) {
      res += " /XObject <<";
      for (auto &kv : xobjects) res += " /" + kv.first + " " + std::to_string(kv.second) + " 0 R";
      res += " >>";
    }
    if (text || notice) {
      res += " /Font <<";
      if (text) { res += " /T1 " + std::to_string(fonts_.text) + " 0 R"; fonts_.usedText = true; }
      if (notice) { res += " /H1 " + std::to_string(fonts_.notice) + " 0 R"; fonts_.usedNotice = true; }
      res += " >>";
    }
    res += " >>";
    double wpt = widthPx * 72.0 / dpi, hpt = heightPx * 72.0 / dpi;
    int pageId = w_->reserve();
    std::string d = "<< /Type /Page /Parent " + std::to_string(pagesRoot_) + " 0 R /MediaBox [0 0 " + num(wpt) + " " +
                    num(hpt) + "]";
    if (rotate) d += " /Rotate " + std::to_string(rotate);
    d += " /Resources " + res + " /Contents " + std::to_string(contentId) + " 0 R >>";
    w_->object(pageId, d);
    pageIds_.push_back(pageId);
  }

  void notice(int index, const PageInfo &pi, const std::string &why) {
    res_.damaged.push_back(index + 1);
    double wpt = pi.width * 72.0 / pi.dpi, hpt = pi.height * 72.0 / pi.dpi;
    std::string text = o_.placeholder.empty() ? "Page %d could not be read (damaged DjVu data)." : o_.placeholder;
    size_t p = text.find("%d");
    if (p != std::string::npos) text.replace(p, 2, std::to_string(index + 1));
    std::string enc = winAnsi(text);
    double fs = std::max(6.0, std::min(16.0, wpt / 32.0));
    double approx = 0.47 * fs * enc.size();
    double scale = approx > wpt * 0.86 ? (wpt * 0.86) / approx : 1.0;
    double x = (wpt - approx * scale) / 2, y = hpt / 2;
    double m = std::min(wpt, hpt) * 0.06;
    std::string c = "q 0.95 g 0 0 " + num(wpt) + " " + num(hpt) + " re f 0.55 G 1.5 w " + num(m) + " " + num(m) + " " +
                    num(wpt - 2 * m) + " " + num(hpt - 2 * m) + " re S " + num(m) + " " + num(m) + " m " + num(wpt - m) +
                    " " + num(hpt - m) + " l " + num(m) + " " + num(hpt - m) + " m " + num(wpt - m) + " " + num(m) +
                    " l S Q\nq 1 g " + num(x - fs) + " " + num(y - fs) + " " + num(approx * scale + 2 * fs) + " " +
                    num(2.6 * fs) + " re f Q\nBT 0.6 0 0 rg /H1 " + num(fs) + " Tf " + num(scale * 100) + " Tz " +
                    num(x) + " " + num(y) + " Td (" + enc + ") Tj ET\n";
    // notice page content is in points: emit with dpi 72 geometry
    writePage((int)std::lround(wpt), (int)std::lround(hpt), 72, 0, c, {}, false, true);
    cb_.log("PAGE " + std::to_string(index + 1) + " DAMAGED " + why);
  }

  void page(int index, int count) {
    auto t0 = std::chrono::steady_clock::now();
    ddjvu_page_t *pg = ddjvu_page_create_by_pageno(s_.doc, index);
    if (!pg) { notice(index, last_, "page object"); return; }
    struct Release { ddjvu_page_t *p; ~Release() { ddjvu_page_release(p); } } release{pg};
    s_.lastError.clear();
    while (!ddjvu_page_decoding_done(pg)) s_.pump(true);
    s_.pump(false);
    GP<DjVuImage> img = ddjvu_get_DjVuImage(pg);
    GP<DjVuInfo> info = img ? img->get_info() : GP<DjVuInfo>();
    PageInfo pi = last_;
    if (info && img->get_real_width() > 0 && img->get_real_height() > 0) {
      pi.width = img->get_real_width();
      pi.height = img->get_real_height();
      pi.dpi = (info->dpi >= 25 && info->dpi <= 6000) ? info->dpi : 300;
    }
    if (ddjvu_page_decoding_error(pg) || !info || pi.width <= 0 || pi.height <= 0 || pi.width > 65000 ||
        pi.height > 65000) {
      notice(index, pi, s_.lastError.empty() ? "decode failed" : s_.lastError);
      return;
    }
    last_ = pi;
    if (!cb_.progress(index, count, 0.3)) throw Cancelled();
    std::string log;
    try {
      log = layers(index, img, *info, pi);
    } catch (const GException &e) {
      std::string what = oneLine(e.get_cause() ? e.get_cause() : "DjVu exception");
      notice(index, pi, what);
      return;
    } catch (const std::bad_alloc &) {
      notice(index, pi, "out of memory");
      return;
    } catch (const std::runtime_error &e) {
      notice(index, pi, e.what());
      return;
    }
    long ms = (long)std::chrono::duration_cast<std::chrono::milliseconds>(std::chrono::steady_clock::now() - t0).count();
    cb_.log("PAGE " + std::to_string(index + 1) + "/" + std::to_string(count) + " " + std::to_string(pi.width) + "x" +
            std::to_string(pi.height) + " dpi=" + std::to_string(pi.dpi) + " " + log + " pdf=" +
            std::to_string(w_->written()) + " ms=" + std::to_string(ms));
    if (!cb_.progress(index, count, 1.0)) throw Cancelled();
  }

  // Builds the page from its layers. Throws on decoder problems.
  std::string layers(int index, const GP<DjVuImage> &img, const DjVuInfo &info, const PageInfo &pi) {
    const int W = pi.width, H = pi.height, dpi = pi.dpi;
    std::string c = "q " + num(72.0 / dpi) + " 0 0 " + num(72.0 / dpi) + " 0 0 cm\n";
    std::map<std::string, int> xo;
    std::string log;
    double gammaCorrection = 2.2 / (info.gamma > 0 ? info.gamma : 2.2);
    gammaCorrection = std::max(0.1, std::min(10.0, gammaCorrection));

    // Background
    GP<IW44Image> bg44 = img->get_bg44();
    GP<GPixmap> bgpm = img->get_bgpm();
    std::string bgLog = "none";
    if (bg44 || bgpm) {
      int bw0 = bg44 ? bg44->get_width() : (int)bgpm->columns();
      int bh0 = bg44 ? bg44->get_height() : (int)bgpm->rows();
      int red = computeRed(W, H, bw0, bh0);
      if (red >= 1 && red <= 12) {
        int k = 1;
        while (k < 4 && dpi / (red * k) > 300) k *= 2;
        int sub = red * k;
        int bw = (W + sub - 1) / sub, bh = (H + sub - 1) / sub;
        GP<GPixmap> pm = img->get_bg_pixmap(GRect(0, 0, bw, bh), sub, 2.2, GPixel::WHITE);
        if (pm && pm->rows() > 0 && pm->columns() > 0) {
          ColorStats st = analyze(*pm);
          if (st.solid(6)) {
            int r = st.avg(0), g = st.avg(1), b = st.avg(2);
            if (r >= 250 && g >= 250 && b >= 250) {
              bgLog = "white";
            } else {
              c += rgb(r, g, b) + " 0 0 " + std::to_string(W) + " " + std::to_string(H) + " re f\n";
              bgLog = "flat";
            }
          } else {
            int quality = red == 1 ? 85 : 80;
            auto jpg = jpegOf(*pm, st.gray, quality);
            int id = image("/Type /XObject /Subtype /Image /Width " + std::to_string(pm->columns()) + " /Height " +
                               std::to_string(pm->rows()) + " /ColorSpace /" + (st.gray ? "DeviceGray" : "DeviceRGB") +
                               " /BitsPerComponent 8 /Interpolate true /Filter /DCTDecode",
                           jpg);
            xo["Bg"] = id;
            c += "q " + std::to_string(W) + " 0 0 " + std::to_string(H) + " 0 0 cm /Bg Do Q\n";
            bgLog = std::string(st.gray ? "gray" : "rgb") + std::to_string(pm->columns()) + "x" +
                    std::to_string(pm->rows()) + ":" + std::to_string(jpg.size());
          }
        }
      } else {
        bgLog = "skipped(red=" + std::to_string(red) + ")";
      }
    }
    log += "bg=" + bgLog;

    // Foreground
    GP<JB2Image> fgjb = img->get_fgjb();
    std::string fgLog = "none";
    if (fgjb && fgjb->get_blit_count() > 0) {
      const JB2Image &jb = *fgjb;
      GP<DjVuPalette> fgbc = img->get_fgbc();
      GP<GPixmap> fgpm = img->get_fgpm();
      if (fgbc && fgbc->size() > 0 && fgbc->colordata.size() == jb.get_blit_count()) {
        fgLog = palette(jb, *fgbc, W, H, gammaCorrection, c, xo);
      } else if (fgpm && fgpm->rows() > 0 && fgpm->columns() > 0) {
        int red = computeRed(W, H, fgpm->columns(), fgpm->rows());
        GP<GPixmap> fg = GPixmap::create(*fgpm);
        if (gammaCorrection != 1.0) fg->color_correct(gammaCorrection);
        ColorStats st = analyze(*fg);
        if (red > 12 || st.solid(24)) {
          int r = st.avg(0), g = st.avg(1), b = st.avg(2);
          if (red > 12) r = g = b = 0;
          Mask m = encodeMask(jb, nullptr, W, H, false);
          if (m.w > 0) {
            int id = maskObject(m);
            xo["M0"] = id;
            c += "q " + rgb(r, g, b) + " " + std::to_string(m.w) + " 0 0 " + std::to_string(m.h) + " " +
                 std::to_string(m.x) + " " + std::to_string(m.y) + " cm /M0 Do Q\n";
          }
          fgLog = "fg44flat:" + std::to_string(m.data.size());
        } else {
          Mask m = encodeMask(jb, nullptr, W, H, true);
          int maskId = maskObject(m);
          auto jpg = jpegOf(*fg, st.gray, 75);
          int id = image("/Type /XObject /Subtype /Image /Width " + std::to_string(fg->columns()) + " /Height " +
                             std::to_string(fg->rows()) + " /ColorSpace /" + (st.gray ? "DeviceGray" : "DeviceRGB") +
                             " /BitsPerComponent 8 /Interpolate true /Filter /DCTDecode /Mask " +
                             std::to_string(maskId) + " 0 R",
                         jpg);
          xo["Fg"] = id;
          c += "q " + std::to_string(W) + " 0 0 " + std::to_string(H) + " 0 0 cm /Fg Do Q\n";
          fgLog = "fg44:" + std::to_string(fg->columns()) + "x" + std::to_string(fg->rows()) + ":" +
                  std::to_string(jpg.size()) + "+mask:" + std::to_string(m.data.size());
        }
      } else {
        Mask m = encodeMask(jb, nullptr, W, H, false);
        if (m.w > 0) {
          int id = maskObject(m);
          xo["M0"] = id;
          c += "q 0 g " + std::to_string(m.w) + " 0 0 " + std::to_string(m.h) + " " + std::to_string(m.x) + " " +
               std::to_string(m.y) + " cm /M0 Do Q\n";
        }
        fgLog = "black:" + std::to_string(m.data.size());
      }
    }
    log += " fg=" + fgLog;

    // Hidden text
    bool hasText = false;
    if (o_.text) {
      miniexp_t r;
      while ((r = ddjvu_document_get_pagetext(s_.doc, index, "word")) == miniexp_dummy) s_.pump(true);
      std::vector<Word> words;
      int lines = 0;
      if (miniexp_consp(r)) collectText(r, 0, lines, words);
      ddjvu_miniexp_release(s_.doc, r);
      if (!words.empty()) {
        c += textLayer(words);
        hasText = true;
        res_.textPages++;
        res_.words += (int)words.size();
      }
      log += " words=" + std::to_string(words.size());
    }
    c += "Q\n";

    int rotate = 0;
    switch (info.orientation & 3) {
      case 1: rotate = 270; break;  // 90 degrees counter-clockwise
      case 2: rotate = 180; break;
      case 3: rotate = 90; break;   // 90 degrees clockwise
    }
    if (rotate) log += " rotate=" + std::to_string(rotate);
    writePage(W, H, dpi, rotate, c, xo, hasText, false);
    return log;
  }

  std::string palette(const JB2Image &jb, const DjVuPalette &pal, int W, int H, double gammaCorrection,
                      std::string &c, std::map<std::string, int> &xo) {
    const int colors = pal.size();
    struct Group { double r, g, b; double weight; std::vector<int> blits; };
    std::vector<Group> groups(colors);
    for (int i = 0; i < colors; ++i) {
      GPixel px;
      pal.index_to_color(i, px);
      GPixmap::color_correct(gammaCorrection, &px, 1);
      groups[i] = {(double)px.r, (double)px.g, (double)px.b, 0, {}};
    }
    for (int b = 0; b < jb.get_blit_count(); ++b) {
      int ci = pal.colordata[b];
      if (ci < 0 || ci >= colors) G_THROW(ERR_MSG("DjVuImage.corrupted"));
      const JB2Shape &shape = jb.get_shape(jb.get_blit(b)->shapeno);
      if (!shape.bits) continue;
      groups[ci].blits.push_back(b);
      groups[ci].weight += (double)shape.bits->rows() * shape.bits->columns();
    }
    groups.erase(std::remove_if(groups.begin(), groups.end(), [](const Group &g) { return g.blits.empty(); }),
                 groups.end());
    const size_t limit = 12;
    while (groups.size() > limit) {
      size_t bi = 0, bj = 1;
      double best = 1e300;
      for (size_t i = 0; i < groups.size(); ++i)
        for (size_t j = i + 1; j < groups.size(); ++j) {
          double dr = groups[i].r - groups[j].r, dg = groups[i].g - groups[j].g, db = groups[i].b - groups[j].b;
          double wi = std::max(1.0, groups[i].weight), wj = std::max(1.0, groups[j].weight);
          double cost = (dr * dr + dg * dg + db * db) * (wi * wj / (wi + wj));
          if (cost < best) { best = cost; bi = i; bj = j; }
        }
      Group &a = groups[bi];
      Group &b = groups[bj];
      double wa = std::max(1.0, a.weight), wb = std::max(1.0, b.weight);
      a.r = (a.r * wa + b.r * wb) / (wa + wb);
      a.g = (a.g * wa + b.g * wb) / (wa + wb);
      a.b = (a.b * wa + b.b * wb) / (wa + wb);
      a.weight += b.weight;
      a.blits.insert(a.blits.end(), b.blits.begin(), b.blits.end());
      groups.erase(groups.begin() + bj);
    }
    // Large shapes (coloured areas) first, small ones (letters) last: PDF viewers smooth the edges of every mask when
    // they scale the page down, and an area painted after the letters would wash them out.
    std::stable_sort(groups.begin(), groups.end(), [](const Group &a, const Group &b) {
      return a.weight * b.blits.size() > b.weight * a.blits.size();
    });
    size_t bytes = 0;
    int k = 0;
    for (Group &g : groups) {
      std::sort(g.blits.begin(), g.blits.end());
      Mask m = encodeMask(jb, &g.blits, W, H, false);
      if (m.w <= 0) continue;
      std::string name = "M" + std::to_string(k++);
      xo[name] = maskObject(m);
      bytes += m.data.size();
      c += "q " + rgb((int)std::lround(g.r), (int)std::lround(g.g), (int)std::lround(g.b)) + " " + std::to_string(m.w) +
           " 0 0 " + std::to_string(m.h) + " " + std::to_string(m.x) + " " + std::to_string(m.y) + " cm /" + name +
           " Do Q\n";
    }
    return "palette" + std::to_string(colors) + "->" + std::to_string(k) + ":" + std::to_string(bytes);
  }

  void finish(int n) {
    // Fonts
    if (fonts_.usedText) {
      int descendant = w_->reserve(), descriptor = w_->reserve(), file = w_->reserve(), map = w_->reserve(),
          cmap = w_->reserve();
      w_->object(fonts_.text, "<< /Type /Font /Subtype /Type0 /BaseFont /GlyphLessFont /Encoding /Identity-H "
                              "/DescendantFonts [" + std::to_string(descendant) + " 0 R] /ToUnicode " +
                              std::to_string(cmap) + " 0 R >>");
      w_->object(descendant, "<< /Type /Font /Subtype /CIDFontType2 /BaseFont /GlyphLessFont /CIDSystemInfo << "
                             "/Registry (Adobe) /Ordering (Identity) /Supplement 0 >> /FontDescriptor " +
                             std::to_string(descriptor) + " 0 R /DW 500 /CIDToGIDMap " + std::to_string(map) +
                             " 0 R >>");
      w_->object(descriptor, "<< /Type /FontDescriptor /FontName /GlyphLessFont /Flags 5 /FontBBox [0 0 500 1000] "
                             "/ItalicAngle 0 /Ascent 1000 /Descent 0 /CapHeight 1000 /StemV 80 /FontFile2 " +
                             std::to_string(file) + " 0 R >>");
      auto fontData = pdf::deflate(kGlyphLessFont, sizeof kGlyphLessFont);
      w_->stream(file, "/Filter /FlateDecode /Length1 " + std::to_string(sizeof kGlyphLessFont), fontData);
      std::vector<uint8_t> gid(65536 * 2);
      for (size_t i = 0; i < gid.size(); i += 2) { gid[i] = 0; gid[i + 1] = 1; }
      w_->stream(map, "/Filter /FlateDecode", pdf::deflate(gid.data(), gid.size()));
      std::string cm =
          "/CIDInit /ProcSet findresource begin\n12 dict begin\nbegincmap\n/CIDSystemInfo << /Registry (Adobe) "
          "/Ordering (UCS) /Supplement 0 >> def\n/CMapName /Adobe-Identity-UCS def\n/CMapType 2 def\n"
          "1 begincodespacerange\n<0000> <FFFF>\nendcodespacerange\n1 beginbfrange\n<0000> <FFFF> <0000>\n"
          "endbfrange\nendcmap\nCMapName currentdict /CMap defineresource pop\nend\nend\n";
      w_->stream(cmap, "", reinterpret_cast<const uint8_t *>(cm.data()), cm.size());
    }
    if (fonts_.usedNotice)
      w_->object(fonts_.notice, "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>");

    // Outline
    int outlineRoot = 0;
    if (o_.outline) {
      try {
        miniexp_t ol;
        while ((ol = ddjvu_document_get_outline(s_.doc)) == miniexp_dummy) s_.pump(true);
        std::vector<Bookmark> marks;
        if (miniexp_consp(ol) && miniexp_symbolp(miniexp_car(ol)) &&
            !strcmp(miniexp_to_name(miniexp_car(ol)), "bookmarks"))
          parseOutline(miniexp_cdr(ol), s_.doc, n, marks);
        ddjvu_miniexp_release(s_.doc, ol);
        if (!marks.empty()) {
          outlineRoot = w_->reserve();
          assignIds(marks, *w_);
          writeOutline(marks, outlineRoot, *w_, pageIds_);
          int total = countAll(marks);
          w_->object(outlineRoot, "<< /Type /Outlines /First " + std::to_string(marks.front().id) + " 0 R /Last " +
                                      std::to_string(marks.back().id) + " 0 R /Count " + std::to_string(total) +
                                      " >>");
          res_.outlineItems = total;
        }
      } catch (const GException &e) {
        cb_.log(std::string("OUTLINE skipped: ") + (e.get_cause() ? oneLine(e.get_cause()) : "?"));
      }
    }

    std::string kids;
    for (int id : pageIds_) kids += std::to_string(id) + " 0 R ";
    w_->object(pagesRoot_, "<< /Type /Pages /Kids [" + kids + "] /Count " + std::to_string(pageIds_.size()) + " >>");
    std::string cat = "<< /Type /Catalog /Pages " + std::to_string(pagesRoot_) + " 0 R";
    if (outlineRoot) cat += " /Outlines " + std::to_string(outlineRoot) + " 0 R /PageMode /UseOutlines";
    cat += " >>";
    w_->object(catalog_, cat);
    char date[32];
    time_t now = time(nullptr);
    struct tm tmv;
#ifdef _WIN32
    gmtime_s(&tmv, &now);
#else
    gmtime_r(&now, &tmv);
#endif
    strftime(date, sizeof date, "D:%Y%m%d%H%M%SZ", &tmv);
    std::string info = "<< /Producer " + pdf::hexUtf16(o_.producer) + " /Creator " + pdf::hexUtf16(o_.producer);
    if (!o_.title.empty()) info += " /Title " + pdf::hexUtf16(o_.title);
    info += " /CreationDate (" + std::string(date) + ") >>";
    w_->object(info_, info);
    w_->finish(catalog_, info_);
    res_.bytes = w_->written();
  }
};

}  // namespace

Result convert(const Options &options, Callbacks &callbacks) {
  Converter c(options, callbacks);
  return c.run();
}

std::vector<std::string> components(const std::string &input, Callbacks &callbacks) {
  Session s;
  s.cb = &callbacks;
  s.open(input);
  std::vector<std::string> names;
  int type = ddjvu_document_get_type(s.doc);
  if (type == DDJVU_DOCTYPE_INDIRECT) {
    int n = ddjvu_document_get_filenum(s.doc);
    for (int i = 0; i < n; ++i) {
      ddjvu_fileinfo_t fi;
      if (ddjvu_document_get_fileinfo(s.doc, i, &fi) == DDJVU_JOB_OK && fi.id && *fi.id) names.push_back(fi.id);
    }
  }
  return names;
}

}  // namespace folio
