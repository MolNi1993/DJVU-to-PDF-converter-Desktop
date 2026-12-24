// CCITT Group 4 (T.6) two-dimensional encoder, following the mode decisions
// of the reference algorithm (pass / vertical / horizontal).
#include "g4.h"
#include "g4tables.h"
#include <cstring>

namespace g4 {

Encoder::Encoder(int width) : width_(width) {
  // Imaginary all-white reference line above the first row.
  ref_.assign(4, width_);
  out_.reserve(1 << 16);
}

void Encoder::changes(const unsigned char *p, std::vector<int> &out) const {
  out.clear();
  bool black = false;  // pixel at -1 is white
  const int w = width_;
  int x = 0;
  while (x < w) {
    if (!black) {
      // skip white bytes quickly
      while (x + 8 <= w) {
        uint64_t v;
        std::memcpy(&v, p + x, 8);
        if (v) break;
        x += 8;
      }
      while (x < w && !p[x]) ++x;
    } else {
      while (x < w && p[x]) ++x;
    }
    if (x >= w) break;
    out.push_back(x);
    black = !black;
  }
  // sentinels
  out.push_back(w);
  out.push_back(w);
  out.push_back(w);
}

void Encoder::put(uint32_t bits, int len) {
  acc_ = (acc_ << len) | (bits & ((1u << len) - 1));
  nbits_ += len;
  while (nbits_ >= 8) {
    nbits_ -= 8;
    out_.push_back(static_cast<uint8_t>(acc_ >> nbits_));
  }
  acc_ &= (1u << nbits_) - 1;
}

void Encoder::span(int run, bool black) {
  const Code *term = black ? black_term : white_term;
  const Code *makeup = black ? black_makeup : white_makeup;
  while (run >= 2624) {
    put(makeup[39].bits, makeup[39].len);  // 2560
    run -= 2560;
  }
  if (run >= 64) {
    int m = run >> 6;  // 1..40
    put(makeup[m - 1].bits, makeup[m - 1].len);
    run -= m << 6;
  }
  put(term[run].bits, term[run].len);
}

void Encoder::row(const unsigned char *pixels) {
  changes(pixels, cur_);
  const int w = width_;
  const std::vector<int> &C = cur_;
  const std::vector<int> &R = ref_;
  int a0 = 0;
  int color = 0;     // colour of the run that starts at a0 (0 white, 1 black)
  bool start = true; // a0 is the imaginary pixel before column 0
  size_t ia = 0;     // index of a1 in C
  size_t kb = 0;     // search start in R
  for (;;) {
    // a1: first change on the coding line right of a0
    if (start) {
      ia = 0;
    } else {
      while (C[ia] <= a0) ++ia;
    }
    int a1 = C[ia];
    // b1: first change on the reference line right of a0 with colour != color.
    // A change at even index turns the line black (colour 1).
    if (start) {
      kb = 0;
    } else {
      while (kb > 0 && R[kb - 1] > a0) --kb;  // defensive, normally monotonic
      while (R[kb] <= a0) ++kb;
    }
    if (static_cast<int>(kb & 1) != color) ++kb;
    int b1 = R[kb];
    int b2 = (b1 >= w) ? w : R[kb + 1];
    if (b2 < a1) {
      put(0x1, 4);  // pass mode 0001
      a0 = b2;
    } else {
      int d = a1 - b1;
      if (d >= -3 && d <= 3) {
        switch (d) {
          case 0: put(0x1, 1); break;   // V0   1
          case 1: put(0x3, 3); break;   // VR1  011
          case 2: put(0x3, 6); break;   // VR2  000011
          case 3: put(0x3, 7); break;   // VR3  0000011
          case -1: put(0x2, 3); break;  // VL1  010
          case -2: put(0x2, 6); break;  // VL2  000010
          case -3: put(0x2, 7); break;  // VL3  0000010
        }
        a0 = a1;
        color ^= 1;
      } else {
        int a2 = (a1 >= w) ? w : C[ia + 1];
        put(0x1, 3);  // horizontal 001
        span(a1 - a0, color != 0);
        span(a2 - a1, color == 0);
        a0 = a2;
      }
    }
    start = false;
    if (a0 >= w) break;
  }
  ref_.swap(cur_);
  ++count_;
}

std::vector<uint8_t> Encoder::finish() {
  put(0x1, 12);
  put(0x1, 12);
  if (nbits_ > 0) put(0, 8 - nbits_);
  std::vector<uint8_t> r;
  r.swap(out_);
  return r;
}

}  // namespace g4
