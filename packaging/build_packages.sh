#!/bin/bash
# Baut unter Linux alle Pakete: Windows-Setup und portable ZIP, AppImage und .deb.
#
#   bash packaging/build_packages.sh                 alles
#   bash packaging/build_packages.sh windows|linux   nur ein Betriebssystem
#
# Benötigt: JDK 17+, cmake, curl, python3, unzip und je nach Ziel
#   Windows:  g++-mingw-w64-x86-64, nsis            Linux:  ziglang (pip), squashfs-tools, dpkg-deb
# Ergebnis: build/packages/       Heruntergeladenes: build/downloads/
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT="$PWD"
VERSION="$(sed -n 's/^appVersion=//p' gradle.properties)"
NAME="DJVU-to-PDF-converter-Desktop-v$VERSION"
OUT="$ROOT/build/packages"; DL="$ROOT/build/downloads"; W="$ROOT/build/stage"
DATE="${RELEASE_DATE:-$(date +%F)}"
export SOURCE_DATE_EPOCH="$(date -d "$DATE" +%s)" LC_ALL=C.UTF-8
mkdir -p "$OUT" "$DL" "$W"

# ---------------------------------------------------------------- Fremdkomponenten (mit Prüfsumme)
JDK=https://github.com/adoptium/temurin21-binaries/releases/download/jdk-21.0.13.1%2B2
get() { # Datei SHA-256 Adresse
  [ -f "$DL/$1" ] || curl -fSL --retry 3 -o "$DL/$1" "$3"
  echo "$2  $DL/$1" | sha256sum -c --quiet
}
fetch_jdk() {
  get jdk-linux.tar.gz bb8a93f9ae6e7a693b2b721e85dbeff26ae1a77447985a8d7afcdd9c7cf6222e "$JDK/OpenJDK21U-jdk_x64_linux_hotspot_21.0.13.1_2.tar.gz"
  [ -d "$DL/jdk-linux" ] || { mkdir "$DL/jdk-linux"; tar xzf "$DL/jdk-linux.tar.gz" -C "$DL/jdk-linux" --strip-components=1; }
  [ "$1" = windows ] || return 0
  get jdk-windows.zip bbebea1469996b276683c9299c227b294f85c847039c82633218186a4ad4fbf2 "$JDK/OpenJDK21U-jdk_x64_windows_hotspot_21.0.13.1_2.zip"
  [ -d "$DL/jdk-windows" ] || { mkdir "$DL/x"; unzip -q "$DL/jdk-windows.zip" -d "$DL/x"; mv "$DL/x"/* "$DL/jdk-windows"; rmdir "$DL/x"; }
}

# Java-Laufzeit nur mit den nötigen Modulen; jlink unter Linux kann auch die Windows-Laufzeit zusammenstellen
MODULES=java.base,java.desktop,java.instrument,java.logging,java.management,jdk.accessibility,jdk.localedata,jdk.security.auth,jdk.unsupported
make_runtime() { # Betriebssystem Zielordner
  rm -rf "$2"
  local extra=""; [ "$1" = linux ] || extra=,jdk.crypto.mscapi # Zufallsgenerator von Windows
  env -u JAVA_TOOL_OPTIONS -u _JAVA_OPTIONS "$DL/jdk-linux/bin/jlink" --module-path "$DL/jdk-$1/jmods" --add-modules "$MODULES$extra" \
    --include-locales=en,de,zh,hi,es,fr,ar,bn,pt,ru,ur --strip-java-debug-attributes --no-header-files --no-man-pages --output "$2"
}

common_files() { # Betriebssystem Zielordner
  cp -r "build/dist/$1/app" "$2/app"
  mkdir -p "$2/licenses"
  cp packaging/licenses/*.txt "$2/licenses/"
  cp LICENSE "$2/licenses/GPL-3.0.txt"
  cp native/libdjvu/COPYING "$2/licenses/GPL-2.0.txt"
  cp native/libdjvu/COPYRIGHT "$2/licenses/DjVuLibre-COPYRIGHT.txt"
  cp native/jpeg/README "$2/licenses/IJG-README.txt"
  cp native/zlib/LICENSE "$2/licenses/zlib.txt"
  if [ "$1" = linux ]; then rm "$2/licenses/winpthreads-MIT.txt"; else rm "$2/licenses/AppImage-runtime-MIT.txt" "$2/licenses/LLVM.txt"; fi
  find "$2" -exec touch -h -d "@$SOURCE_DATE_EPOCH" {} +
}

# ---------------------------------------------------------------- Windows
build_windows() {
  fetch_jdk windows
  local S="$W/windows" B="$W/launcher"
  rm -rf "$S" "$B"; mkdir -p "$S" "$B"
  make_runtime windows "$S/runtime"
  # Kommandozeilen-Programme der Laufzeit werden nicht gebraucht (der Starter lädt jvm.dll selbst)
  rm -f "$S"/runtime/bin/*.exe

  IFS=. read -r major minor <<< "$VERSION"
  cp packaging/windows/launcher.c packaging/windows/launcher.rc packaging/icon/icon.ico "$B/"
  sed "s/@VERSION4@/$major.$minor.0.0/" packaging/windows/launcher.manifest > "$B/launcher.manifest"
  (cd "$B"
   x86_64-w64-mingw32-windres "-DVERSION_COMMA=$major,$minor,0,0" "-DVERSION_TEXT=\\\"$VERSION\\\"" -c 65001 launcher.rc -O coff -o res.o
   x86_64-w64-mingw32-gcc -O2 -s -municode -mwindows -static "-I$DL/jdk-windows/include" "-I$DL/jdk-windows/include/win32" \
     -Wl,--stack,8388608 -Wl,--no-insert-timestamp launcher.c res.o -o DJVUtoPDF.exe -lshell32)
  cp "$B/DJVUtoPDF.exe" "$S/"
  common_files windows "$S"

  makensis -V2 "-DAPPVER=$VERSION" "-DSTAGE=$S" "-DROOT=$ROOT" "-DOUTFILE=$OUT/$NAME-Windows-x64-Setup.exe" packaging/windows/installer.nsi
  python3 packaging/windows/make_portable.py "$S" "$OUT/$NAME-Windows-x64-Portable.zip" "$DATE"
}

# ---------------------------------------------------------------- Linux
stage_linux() {
  fetch_jdk linux
  local S="$W/linux"
  rm -rf "$S"; mkdir -p "$S"
  make_runtime linux "$S/runtime"
  (cd "$S/runtime/bin" && find . -type f ! -name java -delete)
  install -m755 packaging/linux/djvu-to-pdf.sh "$S/djvu-to-pdf"
  common_files linux "$S"
}
desktop_files() { # Ordner, der usr/ entspricht
  local id=io.github.djvutopdf
  install -Dm644 packaging/linux/$id.desktop "$1/share/applications/$id.desktop"
  for s in 16 24 32 48 64 128 256 512; do install -Dm644 packaging/icon/icon-$s.png "$1/share/icons/hicolor/${s}x$s/apps/$id.png"; done
  install -Dm644 packaging/icon/icon.svg "$1/share/icons/hicolor/scalable/apps/$id.svg"
  mkdir -p "$1/share/metainfo"
  sed "s/@VERSION@/$VERSION/; s/@DATE@/$DATE/" packaging/linux/metainfo.xml.in > "$1/share/metainfo/$id.metainfo.xml"
}
build_appimage() {
  local A="$W/AppDir" F="$OUT/$NAME-Linux-x86_64.AppImage"
  # Statische Laufzeit des AppImage-Projekts: braucht kein installiertes libfuse2
  get appimage-runtime 617aa77314d57c8b8e4fae9c3f0b35af7b30d5529cb69e98f64f92510ed98a46 https://github.com/AppImage/type2-runtime/releases/download/continuous/runtime-x86_64
  rm -rf "$A" "$F"; mkdir -p "$A/usr/lib"
  cp -a "$W/linux" "$A/usr/lib/djvu-to-pdf"
  desktop_files "$A/usr"
  ln -s usr/lib/djvu-to-pdf/djvu-to-pdf "$A/AppRun"
  cp packaging/linux/io.github.djvutopdf.desktop "$A/"
  cp packaging/icon/icon-256.png "$A/io.github.djvutopdf.png"
  ln -s io.github.djvutopdf.png "$A/.DirIcon"
  mksquashfs "$A" "$W/app.squashfs" -root-owned -noappend -no-xattrs -comp zstd -Xcompression-level 19 -b 1M -quiet -no-progress
  cat "$DL/appimage-runtime" "$W/app.squashfs" > "$F"
  rm "$W/app.squashfs"
  chmod +x "$F"
}
build_deb() {
  local D="$W/deb"
  rm -rf "$D"; mkdir -p "$D/DEBIAN" "$D/opt" "$D/usr/bin" "$D/usr/share/doc/djvu-to-pdf"
  cp -a "$W/linux" "$D/opt/djvu-to-pdf"
  rm "$D/opt/djvu-to-pdf/licenses/AppImage-runtime-MIT.txt"
  desktop_files "$D/usr"
  ln -s /opt/djvu-to-pdf/djvu-to-pdf "$D/usr/bin/djvu-to-pdf"
  cat NOTICE packaging/licenses/THIRD-PARTY.txt LICENSE > "$D/usr/share/doc/djvu-to-pdf/copyright"
  chmod 644 "$D/usr/share/doc/djvu-to-pdf/copyright"
  cat > "$D/DEBIAN/control" <<C
Package: djvu-to-pdf
Version: $VERSION
Section: text
Priority: optional
Architecture: amd64
Installed-Size: $(du -sk --exclude=DEBIAN "$D" | cut -f1)
Maintainer: DJVU to PDF authors <noreply@djvu-to-pdf.invalid>
Depends: libc6 (>= 2.17), libstdc++6, libfontconfig1, libfreetype6, libgl1, libx11-6, libxext6, libxi6, libxrender1, libxtst6, zlib1g
Recommends: dbus-bin | dbus, fonts-noto-core, fonts-noto-cjk, libnotify-bin, xdg-desktop-portal, xdg-utils
Description: Convert DjVu documents to searchable PDF files
 DJVU to PDF turns DjVu books and scans into standard PDF files. The black
 and white text layer is kept losslessly at full resolution, an existing OCR
 text layer and the bookmarks are carried over. Batch conversion of several
 files at once, 11 languages. Works completely offline.
C
  find "$D" -type d -exec chmod 755 {} +
  dpkg-deb --root-owner-group -Zxz -b "$D" "$OUT/$NAME-Linux-amd64.deb"
}

# ---------------------------------------------------------------- Ablauf
[ $# -eq 0 ] && set -- windows linux
GRADLE="${GRADLE:-./gradlew}"
$GRADLE --quiet $(printf 'dist-%s ' "$@")
for t in "$@"; do
  echo "== $t"
  if [ "$t" = windows ]; then build_windows; else stage_linux; build_appimage; build_deb; fi
done
(cd "$OUT" && sha256sum "$NAME"-* | tee SHA256SUMS.txt)
ls -la "$OUT"
