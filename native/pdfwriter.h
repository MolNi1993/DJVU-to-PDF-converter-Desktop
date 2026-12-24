// Minimal streaming PDF writer (classic xref table, 64-bit offsets).
#pragma once
#include <cstdint>
#include <cstdio>
#include <string>
#include <vector>

namespace pdf {

std::string num(double v);                       // compact decimal
std::string hexUtf16(const std::string &utf8);   // <FEFF....> text string
std::vector<uint16_t> utf16(const std::string &utf8);
std::vector<uint8_t> deflate(const std::string &data);
std::vector<uint8_t> deflate(const uint8_t *data, size_t size);

class Writer {
 public:
  explicit Writer(const std::string &path);
  ~Writer();
  int reserve();                       // allocate an object number
  void begin(int id);                  // "id 0 obj"
  void end();                          // "endobj"
  void raw(const std::string &s);
  void raw(const uint8_t *data, size_t size);
  // Complete object: dict (without << >>) + stream data. Adds /Length.
  void stream(int id, const std::string &dict, const uint8_t *data, size_t size);
  void stream(int id, const std::string &dict, const std::vector<uint8_t> &data) {
    stream(id, dict, data.data(), data.size());
  }
  void object(int id, const std::string &body);  // non-stream object
  void finish(int root, int info);
  int64_t written() const { return pos_; }
  void abandon();

 private:
  FILE *f_ = nullptr;
  int64_t pos_ = 0;
  std::vector<int64_t> offsets_;  // index = object number; -1 = unused
  std::string path_;
};

}  // namespace pdf
