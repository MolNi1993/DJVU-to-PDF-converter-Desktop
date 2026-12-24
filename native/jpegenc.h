// Baseline JPEG encoding with the bundled IJG library.
#pragma once
#include <cstdint>
#include <functional>
#include <vector>

namespace jpegenc {

// fill(y, row) must write row y (0 = top) as RGB (components=3) or gray (components=1).
std::vector<uint8_t> encode(int width, int height, int components, int quality,
                            const std::function<void(int, uint8_t *)> &fill);

}  // namespace jpegenc
