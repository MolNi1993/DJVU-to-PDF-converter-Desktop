# djvu2pdf: DjVuLibre 3.5.30.1, the IJG JPEG library 9f, zlib 1.3.1 and the conversion core in one program without
# further dependencies. build-native.sh calls this for Windows and Linux.
cmake_minimum_required(VERSION 3.16)
project(djvu2pdf LANGUAGES C CXX)
if(NOT CMAKE_BUILD_TYPE)
  set(CMAKE_BUILD_TYPE Release)
endif()
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)
# No local paths in the finished program
add_compile_options("-ffile-prefix-map=${CMAKE_CURRENT_SOURCE_DIR}=." -O2 -w)

file(GLOB JPEG_SRC ${CMAKE_CURRENT_SOURCE_DIR}/jpeg/*.c)
add_library(ijg STATIC ${JPEG_SRC})
target_include_directories(ijg PUBLIC jpeg)
file(GLOB ZLIB_SRC ${CMAKE_CURRENT_SOURCE_DIR}/zlib/*.c)
add_library(z STATIC ${ZLIB_SRC})
target_include_directories(z PUBLIC zlib)

file(GLOB DJVU_SRC ${CMAKE_CURRENT_SOURCE_DIR}/libdjvu/*.cpp)
add_executable(djvu2pdf main.cpp converter.cpp g4.cpp jpegenc.cpp pdfwriter.cpp ${DJVU_SRC} ${EXTRA_SRC})
target_compile_definitions(djvu2pdf PRIVATE HAVE_CONFIG_H=1 NDEBUG=1 DJVUAPI= DDJVUAPI= MINILISPAPI=) # linked in, not a DLL
target_include_directories(djvu2pdf PRIVATE . libdjvu)
target_link_libraries(djvu2pdf ijg z)
if(WIN32)
  target_link_options(djvu2pdf PRIVATE -static -s -Wl,--no-insert-timestamp)
  target_link_libraries(djvu2pdf shell32)
else()
  find_package(Threads REQUIRED)
  target_link_libraries(djvu2pdf Threads::Threads)
  target_link_options(djvu2pdf PRIVATE -s)
endif()
