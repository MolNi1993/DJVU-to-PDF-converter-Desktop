// CCITT Group 4 (ITU-T T.6) encoder for bilevel masks.
// Input rows: one byte per pixel, nonzero = black (foreground), top row first.
#pragma once
#include <cstdint>
#include <vector>

namespace g4 {

class Encoder {
 public:
  explicit Encoder(int width);
  void row(const unsigned char *pixels);
  // Appends EOFB and returns the complete encoded stream.
  std::vector<uint8_t> finish();
  int rows() const { return count_; }

 private:
  void changes(const unsigned char *pixels, std::vector<int> &out) const;
  void put(uint32_t bits, int len);
  void span(int run, bool black);

  int width_;
  int count_ = 0;
  std::vector<int> ref_, cur_;
  std::vector<uint8_t> out_;
  uint32_t acc_ = 0;
  int nbits_ = 0;
};

}  // namespace g4
