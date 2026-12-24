// djvu2pdf - command line and worker process around the conversion core.
//
//   djvu2pdf input.djvu output.pdf [--no-text] [--quiet]
//   djvu2pdf --components input.djvu     names of the files an indirect document consists of
//   djvu2pdf --worker
//
// The desktop program starts one worker per document. A damaged file that crashes the decoder therefore never takes the
// program down with it, and several documents can be converted at the same time.
//
// Worker protocol (UTF-8). Standard input: input, output, title, producer and notice text, each ended by a NUL byte. The
// stream then stays open; when it ends (program closed or crashed), the worker quits.
// Standard output, one line per event, fields separated by tabs:
//   C name                component file an indirect document needs next to its index file
//   P page pages within   progress: page is 1-based, within in [0,1]
//   L text                log
//   R pages=..;text=..;words=..;outline=..;bytes=..;damaged=1,2      finished
//   E text                failed
#include "converter.h"

#include <atomic>
#include <chrono>
#include <clocale>
#include <cstdio>
#include <cstdlib>
#include <cstring>
#include <new>
#include <string>
#include <thread>
#include <vector>

#ifdef _WIN32
#define WIN32_LEAN_AND_MEAN
#include <windows.h>
#include <shellapi.h>
#include <fcntl.h>
#include <io.h>
#else
#include <unistd.h>
#endif

namespace {

std::string oneLine(std::string s) {
  for (char &c : s)
    if ((unsigned char)c < 0x20) c = ' ';
  return s;
}

std::string summary(const folio::Result &r) {
  std::string s = "pages=" + std::to_string(r.pages) + ";text=" + std::to_string(r.textPages) + ";words=" +
                  std::to_string(r.words) + ";outline=" + std::to_string(r.outlineItems) + ";bytes=" +
                  std::to_string(r.bytes) + ";damaged=";
  for (size_t i = 0; i < r.damaged.size(); ++i) s += (i ? "," : "") + std::to_string(r.damaged[i]);
  return s;
}

void say(const std::string &line) {
  // One write per line: lines never mix, and the program sees them at once
  std::string s = line + "\n";
  if (fwrite(s.data(), 1, s.size(), stdout) != s.size() || fflush(stdout) != 0) _Exit(3);
}

struct Worker : folio::Callbacks {
  std::chrono::steady_clock::time_point last{};
  bool progress(int page, int pages, double within) override {
    auto now = std::chrono::steady_clock::now();
    if (now - last < std::chrono::milliseconds(60)) return true;
    last = now;
    say("P\t" + std::to_string(page + 1) + "\t" + std::to_string(pages) + "\t" + std::to_string((int)(within * 1000)));
    return true;
  }
  void log(const std::string &line) override { say("L\t" + oneLine(line)); }
};

struct Console : folio::Callbacks {
  bool quiet = false;
  bool progress(int, int, double) override { return true; }
  void log(const std::string &line) override {
    if (!quiet) fprintf(stderr, "%s\n", line.c_str());
  }
};

/** Calls the core and turns every failure into a text. Returns an empty string on success. */
template <class F> std::string guarded(F f) {
  try {
    f();
    return std::string();
  } catch (const folio::Cancelled &) {
    return "cancelled";
  } catch (const std::bad_alloc &) {
    return "out of memory";
  } catch (const std::exception &e) {
    return e.what() && *e.what() ? e.what() : "DjVu decoder";
  } catch (...) {
    return "DjVu decoder";
  }
}

int worker() {
#ifdef _WIN32
  _setmode(_fileno(stdin), _O_BINARY);
  _setmode(_fileno(stdout), _O_BINARY);
  SetErrorMode(SEM_FAILCRITICALERRORS | SEM_NOGPFAULTERRORBOX | SEM_NOOPENFILEERRORBOX);  // no system dialogs
  SetPriorityClass(GetCurrentProcess(), BELOW_NORMAL_PRIORITY_CLASS);                     // the computer stays usable
#else
  if (nice(5) == -1) { /* not important */ }
#endif
  std::vector<std::string> in;
  std::string cur;
  while (in.size() < 5) {
    int c = getchar();
    if (c == EOF) return 2;
    if (c) cur += (char)c;
    else { in.push_back(cur); cur.clear(); }
  }
  std::thread([] {
    while (getchar() != EOF) {}
    _Exit(3);
  }).detach();

  Worker cb;
  std::string error = guarded([&] {
    for (auto &n : folio::components(in[0], cb)) say("C\t" + oneLine(n));
    folio::Options o;
    o.input = in[0];
    o.output = in[1];
    o.title = in[2];
    o.producer = in[3];
    o.placeholder = in[4];
    say("R\t" + summary(folio::convert(o, cb)));
  });
  if (!error.empty()) say("E\t" + oneLine(error));
  _Exit(error.empty() ? 0 : 1);  // the thread above still waits for input
}

int listComponents(const std::string &input) {
  Console cb;
  cb.quiet = true;
#ifdef _WIN32
  SetErrorMode(SEM_FAILCRITICALERRORS | SEM_NOGPFAULTERRORBOX | SEM_NOOPENFILEERRORBOX);
#endif
  std::string error = guarded([&] {
    for (auto &n : folio::components(input, cb)) printf("%s\n", oneLine(n).c_str());
  });
  return error.empty() ? 0 : 1;
}

int console(const std::vector<std::string> &args) {
  Console cb;
  folio::Options o;
  std::vector<std::string> files;
  for (size_t i = 1; i < args.size(); ++i) {
    if (args[i] == "--no-text") o.text = false;
    else if (args[i] == "--quiet") cb.quiet = true;
    else files.push_back(args[i]);
  }
  if (files.size() != 2) {
    fprintf(stderr, "usage: djvu2pdf input.djvu output.pdf [--no-text] [--quiet]\n");
    return 2;
  }
  o.input = files[0];
  o.output = files[1];
  size_t slash = o.input.find_last_of("/\\"), dot = o.input.find_last_of('.');
  size_t from = slash == std::string::npos ? 0 : slash + 1;
  o.title = o.input.substr(from, dot == std::string::npos || dot <= from ? std::string::npos : dot - from);
  o.producer = "DJVU to PDF";
  std::string error = guarded([&] { printf("%s\n", summary(folio::convert(o, cb)).c_str()); });
  if (error.empty()) return 0;
  fprintf(stderr, "ERROR %s\n", error.c_str());
  return 1;
}

}  // namespace

int main(int argc, char **argv) {
  std::vector<std::string> args(argv, argv + argc);
#ifdef _WIN32
  int n = 0;
  if (wchar_t **wide = CommandLineToArgvW(GetCommandLineW(), &n)) {
    args.clear();
    for (int i = 0; i < n; ++i) {
      std::string s(WideCharToMultiByte(CP_UTF8, 0, wide[i], -1, nullptr, 0, nullptr, nullptr), 0);
      WideCharToMultiByte(CP_UTF8, 0, wide[i], -1, &s[0], (int)s.size(), nullptr, nullptr);
      s.pop_back();
      args.push_back(s);
    }
    LocalFree(wide);
  }
#else
  // DjVuLibre converts file names with the character set of the system
  if (!setlocale(LC_CTYPE, "C.UTF-8")) setlocale(LC_CTYPE, "");
#endif
  if (args.size() == 2 && args[1] == "--worker") return worker();
  if (args.size() == 3 && args[1] == "--components") return listComponents(args[2]);
  return console(args);
}
