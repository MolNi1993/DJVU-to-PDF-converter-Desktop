#include "jpegenc.h"
#include <csetjmp>
#include <cstdio>
#include <cstdlib>
#include <stdexcept>
#include <string>

extern "C" {
#include "jpeglib.h"
}

namespace jpegenc {
namespace {
struct Failure {
  jpeg_error_mgr base;
  jmp_buf jump;
  char message[JMSG_LENGTH_MAX];
};
void fail(j_common_ptr info) {
  Failure *f = reinterpret_cast<Failure *>(info->err);
  (*info->err->format_message)(info, f->message);
  longjmp(f->jump, 1);
}
void quiet(j_common_ptr, int) {}
}  // namespace

std::vector<uint8_t> encode(int width, int height, int components, int quality,
                            const std::function<void(int, uint8_t *)> &fill) {
  if (width <= 0 || height <= 0 || width > 65500 || height > 65500)
    throw std::runtime_error("JPEG size");
  std::vector<uint8_t> row(static_cast<size_t>(width) * components);
  std::vector<uint8_t> result;
  jpeg_compress_struct info;
  Failure err;
  info.err = jpeg_std_error(&err.base);
  err.base.error_exit = fail;
  err.base.emit_message = quiet;
  unsigned char *buffer = nullptr;
  size_t size = 0;
  if (setjmp(err.jump)) {
    jpeg_destroy_compress(&info);
    if (buffer) free(buffer);
    throw std::runtime_error(std::string("JPEG: ") + err.message);
  }
  jpeg_create_compress(&info);
  jpeg_mem_dest(&info, &buffer, &size);
  info.image_width = width;
  info.image_height = height;
  info.input_components = components;
  info.in_color_space = components == 3 ? JCS_RGB : JCS_GRAYSCALE;
  jpeg_set_defaults(&info);
  jpeg_set_quality(&info, quality, TRUE);
  info.optimize_coding = TRUE;
  jpeg_start_compress(&info, TRUE);
  for (int y = 0; y < height; ++y) {
    fill(y, row.data());
    JSAMPROW p = row.data();
    jpeg_write_scanlines(&info, &p, 1);
  }
  jpeg_finish_compress(&info);
  result.assign(buffer, buffer + size);
  jpeg_destroy_compress(&info);
  free(buffer);
  return result;
}

}  // namespace jpegenc
