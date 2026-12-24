// Configuration of DjVuLibre 3.5.30.1 for Windows (MinGW-w64) and Linux, written by hand instead of running "configure".
#pragma once
#define DJVULIBRE_VERSION "3.5.30.1"
#define DIR_DATADIR "/nonexistent"
#ifndef _WIN32
#define UNIX 1
#define HAVE_SYS_MMAN_H 1
#define HAVE_SCHED_YIELD 1
#define HAVE_SCHED_H 1
#endif
#define HAVE_PTHREAD 1
#define HAVE_NAMESPACES 1
#define HAVE_EXCEPTIONS 1
#define HAVE_STDINCLUDES 1
#define HAVE_STDINT_H 1
#define HAVE_INTTYPES_H 1
#define HAVE_STDLIB_H 1
#define HAVE_UNISTD_H 1
#define HAVE_WCHAR_H 1
#define HAVE_WCTYPE_H 1
#define HAVE_MBSTATE_T 1
#define HAVE_WCRTOMB 1
#define HAVE_ISWSPACE 1
#define HAS_WCHAR 1
#define HAS_WCTYPE 1
#define HAS_MBSTATE 1
#define HAVE_VSNPRINTF 1
#define HAVE_SNPRINTF 1
#define HAVE_STRERROR 1
#define HAVE_GETTIMEOFDAY 1
#define HAVE_STRTOLL 1
#define HAVE_INTEL_ATOMIC_BUILTINS 1
#define NEED_JPEG_DECODER 1
