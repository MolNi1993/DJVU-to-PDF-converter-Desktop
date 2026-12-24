#!/usr/bin/env bash
# Builds the conversion program djvu2pdf.   Usage: build-native.sh linux|windows <output folder>
#
# Windows: MinGW-w64 (package g++-mingw-w64-x86-64). Linux: with Zig (pip install ziglang) the result runs on every
# distribution from glibc 2.17 on, with the compiler of the system only on systems at least as new as this one.
set -euo pipefail
target=$1
mkdir -p "$2"; out=$(cd "$2" && pwd)
here=$(cd "$(dirname "$0")" && pwd)
work=$(mktemp -d)
trap 'rm -rf "${work:?}"' EXIT
opts=(-DCMAKE_BUILD_TYPE=Release)
if command -v ninja >/dev/null; then opts+=(-G Ninja); fi
name=djvu2pdf
if [ "$target" = windows ]; then
  name=djvu2pdf.exe
  version=$(sed -n 's/^appVersion=//p' "$here/../gradle.properties")
  x86_64-w64-mingw32-windres -c 65001 "-DVERSION_COMMA=${version//./,},0,0" "$here/djvu2pdf.rc" -O coff -o "$work/res.o"
  opts+=(-DCMAKE_SYSTEM_NAME=Windows -DCMAKE_SYSTEM_PROCESSOR=x86_64 -DCMAKE_C_COMPILER=x86_64-w64-mingw32-gcc-posix
         -DCMAKE_CXX_COMPILER=x86_64-w64-mingw32-g++-posix -DCMAKE_RC_COMPILER=x86_64-w64-mingw32-windres "-DEXTRA_SRC=$work/res.o")
elif python3 -m ziglang version >/dev/null 2>&1; then
  for x in cc c++ ar ranlib; do
    case $x in cc|c++) o="-target x86_64-linux-gnu.2.17";; *) o=;; esac
    printf '#!/bin/sh\nexec python3 -m ziglang %s %s "$@"\n' "$x" "$o" > "$work/$x"
    chmod +x "$work/$x"
  done
  opts+=("-DCMAKE_C_COMPILER=$work/cc" "-DCMAKE_CXX_COMPILER=$work/c++" "-DCMAKE_AR=$work/ar" "-DCMAKE_RANLIB=$work/ranlib")
fi
cmake -S "$here" -B "$work/build" "${opts[@]}" >/dev/null
cmake --build "$work/build" -j "$(nproc)" >"$work/log" 2>&1 || { cat "$work/log"; exit 1; }
cp "$work/build/$name" "$out/"
ls -l "$out/$name"
