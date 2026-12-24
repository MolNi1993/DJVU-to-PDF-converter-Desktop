#include "pdfwriter.h"
#include <cmath>
#include <cstring>
#include <ctime>
#include <random>
#include <stdexcept>
#include <zlib.h>

#ifdef _WIN32
#define WIN32_LEAN_AND_MEAN
#include <windows.h>
#endif

namespace {
#ifdef _WIN32
// Paths are UTF-8 everywhere in the core; Windows needs UTF-16.
std::wstring wide(const std::string &s) {
  std::wstring w(MultiByteToWideChar(CP_UTF8, 0, s.c_str(), -1, nullptr, 0), L'\0');
  MultiByteToWideChar(CP_UTF8, 0, s.c_str(), -1, &w[0], (int)w.size());
  if (!w.empty()) w.pop_back();
  return w;
}
FILE *openFile(const std::string &path) { return _wfopen(wide(path).c_str(), L"wb"); }
void removeFile(const std::string &path) { _wremove(wide(path).c_str()); }
#else
FILE *openFile(const std::string &path) { return fopen(path.c_str(), "wb"); }
void removeFile(const std::string &path) { remove(path.c_str()); }
#endif
}  // namespace

namespace pdf {

std::string num(double v) {
  if (!std::isfinite(v)) v = 0;
  char b[64];
  double r = std::round(v);
  if (std::fabs(v - r) < 0.0005) {
    snprintf(b, sizeof b, "%.0f", r);
  } else {
    snprintf(b, sizeof b, "%.3f", v);
    char *e = b + strlen(b) - 1;
    while (e > b && *e == '0') *e-- = 0;
    if (*e == '.') *e = 0;
  }
  if (!strcmp(b, "-0")) return "0";
  return b;
}

std::vector<uint16_t> utf16(const std::string &s) {
  std::vector<uint16_t> out;
  size_t i = 0, n = s.size();
  while (i < n) {
    unsigned c = (unsigned char)s[i];
    uint32_t cp;
    int extra;
    if (c < 0x80) { cp = c; extra = 0; }
    else if ((c & 0xE0) == 0xC0) { cp = c & 0x1F; extra = 1; }
    else if ((c & 0xF0) == 0xE0) { cp = c & 0x0F; extra = 2; }
    else if ((c & 0xF8) == 0xF0) { cp = c & 0x07; extra = 3; }
    else { ++i; continue; }
    bool ok = true;
    for (int k = 1; k <= extra; ++k) {
      if (i + k >= n || (((unsigned char)s[i + k]) & 0xC0) != 0x80) { ok = false; break; }
      cp = (cp << 6) | (((unsigned char)s[i + k]) & 0x3F);
    }
    if (!ok) { ++i; continue; }
    i += extra + 1;
    if (cp >= 0xD800 && cp <= 0xDFFF) continue;
    if (cp < 0x10000) {
      out.push_back((uint16_t)cp);
    } else if (cp <= 0x10FFFF) {
      cp -= 0x10000;
      out.push_back((uint16_t)(0xD800 + (cp >> 10)));
      out.push_back((uint16_t)(0xDC00 + (cp & 0x3FF)));
    }
  }
  return out;
}

std::string hexUtf16(const std::string &utf8) {
  static const char *hx = "0123456789ABCDEF";
  std::string r = "<FEFF";
  for (uint16_t u : utf16(utf8)) {
    r += hx[(u >> 12) & 15]; r += hx[(u >> 8) & 15]; r += hx[(u >> 4) & 15]; r += hx[u & 15];
  }
  r += ">";
  return r;
}

std::vector<uint8_t> deflate(const uint8_t *data, size_t size) {
  uLongf cap = compressBound(size);
  std::vector<uint8_t> out(cap);
  if (compress2(out.data(), &cap, data, size, 6) != Z_OK) throw std::runtime_error("zlib");
  out.resize(cap);
  return out;
}
std::vector<uint8_t> deflate(const std::string &s) {
  return deflate(reinterpret_cast<const uint8_t *>(s.data()), s.size());
}

Writer::Writer(const std::string &path) : path_(path) {
  f_ = openFile(path);
  if (!f_) throw std::runtime_error("PDF output cannot be created");
  setvbuf(f_, nullptr, _IOFBF, 1 << 20);
  offsets_.push_back(-1);  // object 0
  raw("%PDF-1.5\n%\xE2\xE3\xCF\xD3\n");
}

Writer::~Writer() {
  if (f_) fclose(f_);
}

void Writer::abandon() {
  if (f_) { fclose(f_); f_ = nullptr; }
  removeFile(path_);
}

int Writer::reserve() {
  offsets_.push_back(-1);
  return (int)offsets_.size() - 1;
}

void Writer::raw(const uint8_t *data, size_t size) {
  if (size && fwrite(data, 1, size, f_) != size) throw std::runtime_error("PDF write failed (storage full?)");
  pos_ += (int64_t)size;
}
void Writer::raw(const std::string &s) { raw(reinterpret_cast<const uint8_t *>(s.data()), s.size()); }

void Writer::begin(int id) {
  if (id <= 0 || id >= (int)offsets_.size()) throw std::runtime_error("PDF object id");
  offsets_[id] = pos_;
  raw(std::to_string(id) + " 0 obj\n");
}
void Writer::end() { raw("endobj\n"); }

void Writer::object(int id, const std::string &body) {
  begin(id);
  raw(body);
  raw("\n");
  end();
}

void Writer::stream(int id, const std::string &dict, const uint8_t *data, size_t size) {
  begin(id);
  raw("<< " + dict + " /Length " + std::to_string(size) + " >>\nstream\n");
  raw(data, size);
  raw("\nendstream\n");
  end();
}

void Writer::finish(int root, int info) {
  int64_t start = pos_;
  std::string x = "xref\n0 " + std::to_string(offsets_.size()) + "\n";
  x += "0000000000 65535 f \n";
  char line[32];
  for (size_t i = 1; i < offsets_.size(); ++i) {
    if (offsets_[i] < 0) {
      x += "0000000000 00000 f \n";
    } else {
      snprintf(line, sizeof line, "%010lld 00000 n \n", (long long)offsets_[i]);
      x += line;
    }
  }
  raw(x);
  std::random_device rd;
  std::string id;
  static const char *hx = "0123456789ABCDEF";
  for (int i = 0; i < 16; ++i) { unsigned v = rd() & 255; id += hx[v >> 4]; id += hx[v & 15]; }
  raw("trailer\n<< /Size " + std::to_string(offsets_.size()) + " /Root " + std::to_string(root) +
      " 0 R" + (info > 0 ? " /Info " + std::to_string(info) + " 0 R" : std::string()) +
      " /ID [<" + id + "> <" + id + ">] >>\nstartxref\n" + std::to_string(start) + "\n%%EOF\n");
  if (fflush(f_) != 0) throw std::runtime_error("PDF write failed (storage full?)");
  if (fclose(f_) != 0) { f_ = nullptr; throw std::runtime_error("PDF write failed"); }
  f_ = nullptr;
}

}  // namespace pdf
