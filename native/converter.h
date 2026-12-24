// DjVu -> PDF conversion core (platform independent; the same core is used by the
// Android app).
#pragma once
#include <cstdint>
#include <string>
#include <vector>

namespace folio {

struct Options {
  std::string input;
  std::string output;
  std::string title;        // PDF document title (UTF-8)
  std::string producer;     // e.g. the app name
  std::string placeholder;  // text for unreadable pages, "%d" = page number
  bool text = true;         // copy the hidden OCR text as invisible, searchable text
  bool outline = true;      // copy the DjVu outline as PDF bookmarks
};

class Callbacks {
 public:
  virtual ~Callbacks() = default;
  // Returns false to cancel. page is 0-based, within in [0,1].
  virtual bool progress(int page, int pages, double within) = 0;
  virtual void log(const std::string &line) = 0;
};

struct Result {
  int pages = 0;
  std::vector<int> damaged;  // 1-based page numbers replaced by a notice page
  int textPages = 0;
  int words = 0;
  int outlineItems = 0;
  int64_t bytes = 0;
};

struct Cancelled {};

Result convert(const Options &options, Callbacks &callbacks);

// Names of the component files an indirect document needs next to its index
// file (empty for bundled and single-page documents).
std::vector<std::string> components(const std::string &input, Callbacks &callbacks);

}  // namespace folio
