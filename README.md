<p align="center">
  <img src="docs/icon.png" width="112" alt="DJVU → PDF Desktop icon">
</p>

<h1 align="center">DJVU → PDF Desktop</h1>

<p align="center">
  <b>Converts DjVu documents into searchable PDF files – on Windows and Linux, completely offline</b><br>
  lossless text layer · searchable text &amp; bookmarks · batch processing · 11 languages · offline
</p>

<p align="center">
  <a href="LICENSE"><img alt="License: GPL-3.0-or-later" src="https://img.shields.io/badge/License-GPL--3.0--or--later-blue"></a>
  <img alt="Windows 10/11 x64" src="https://img.shields.io/badge/Windows-10%20%7C%2011%20x64-0078D4">
  <img alt="Linux x86-64" src="https://img.shields.io/badge/Linux-x86--64-FCC624">
  <a href="../../releases/latest"><img alt="Version 3.0" src="https://img.shields.io/badge/Version-3.0-success"></a>
  <img alt="No internet connection required" src="https://img.shields.io/badge/Internet-not%20required-lightgrey">
</p>

<p align="center">
  <b>English</b> ·
  <a href="README.fr.md">Français</a> ·
  <a href="README.de.md">Deutsch</a> ·
  <a href="README.ru.md">Русский</a> ·
  <a href="README.zh.md">中文</a> ·
  <a href="README.hi.md">हिन्दी</a>
</p>

---

**DJVU → PDF** turns DjVu books and scans into standard PDF files. The sharp black-and-white text layer is kept at full resolution, an existing OCR text layer is carried over as searchable text, and the DjVu table of contents becomes PDF bookmarks. Your documents never leave the computer.

This is the desktop edition of the Android app [DJVU → PDF](../../../DJVU-to-PDF-converter).

**Download:** installer, portable edition, AppImage and `.deb` package are on the [Releases page](../../releases/latest). Requires Windows 10 or 11 (64-bit) or a 64-bit Linux distribution (x86-64). Java does not need to be installed.

<table align="center">
<tr>
<td align="center"><img src="docs/images/en/3_running.png" width="410" alt="Conversion in progress"><br><sub>Conversion in progress</sub></td>
<td align="center"><img src="docs/images/en/4_finished.png" width="410" alt="Result (dark theme)"><br><sub>Result (dark theme)</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/images/en/2_start.png" width="410" alt="File list before the start"><br><sub>File list before the start</sub></td>
<td align="center"><img src="docs/images/en/5_settings.png" width="410" alt="Settings"><br><sub>Settings</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/images/en/6_help.png" width="410" alt="Built-in help"><br><sub>Built-in help</sub></td>
<td align="center"><img src="docs/images/en/1_language.png" width="410" alt="First start: choose the language"><br><sub>First start: choose the language</sub></td>
</tr>
</table>

## Features

* **Faithful pages** – page size (from pixel size and dpi), order and rotation are kept. The black-and-white text mask is stored losslessly at full resolution (CCITT G4); backgrounds and colours are stored as JPEG at the DjVu resolution (up to 300 dpi).
* **Searchable text and bookmarks** – an existing OCR text layer becomes invisible, selectable PDF text; the DjVu table of contents becomes PDF bookmarks.
* **Many files in one go** – select several files, whole folders (optionally with subfolders) or a Markdown list with entries such as `- [Atlas](Scans/Atlas%202024.djvu)`, drag them into the window or use “Open with” in the file manager. Each selection is added to the list, which survives a restart.
* **Several files at the same time** – by default the program uses half of the processor cores (at most 8 files at once); you can set the number yourself.
* **Documents made of several files** – for indirect DjVu documents, choose the index file. If you add the whole folder, the page files are not listed separately. Missing parts are named.
* **Damaged files** – unreadable pages are replaced by notice pages, so the page numbers stay correct. The list shows which pages were affected.
* **Output** – next to each source file or in a folder of your choice. Existing files are never overwritten (`Name (2).pdf`), and a PDF only appears once it is complete.
* **Progress** – percentage, elapsed time and a smoothed estimate of the time left, also in the title bar and the Windows taskbar. A notification appears at the end, and the computer does not go to sleep while a job is running.
* **Interrupted jobs** – if the computer is switched off in the middle of a job, the next start offers to resume it. Finished files are skipped.
* **11 languages** – English, German, Chinese (simplified), Hindi, Spanish, French, Arabic, Bengali, Portuguese, Russian and Urdu. You choose the language on first start and can change it in the settings. Light and dark theme.

## Installation

**Windows**

| | |
|---|---|
| `DJVU-to-PDF-converter-Desktop-v3.0-Windows-x64-Setup.exe` | Installs for the current user, without administrator rights. Creates a Start menu entry and, if you like, a desktop shortcut and “Open with DJVU to PDF” in the context menu of DjVu files. An existing default program for DjVu files stays the same. |
| `DJVU-to-PDF-converter-Desktop-v3.0-Windows-x64-Portable.zip` | Unzip and start `DJVUtoPDF.exe`. Settings and logs stay in the program folder. |

The files are not signed with a purchased certificate. Windows SmartScreen may therefore show a warning on first start: “More info” → “Run anyway”. You can compare your download with the checksum in `SHA256SUMS.txt`.

**Linux**

| | |
|---|---|
| `DJVU-to-PDF-converter-Desktop-v3.0-Linux-amd64.deb` | For Debian, Ubuntu, Linux Mint and others: `sudo apt install ./DJVU-to-PDF-converter-Desktop-v3.0-Linux-amd64.deb` |
| `DJVU-to-PDF-converter-Desktop-v3.0-Linux-x86_64.AppImage` | For all distributions (glibc 2.17 or later): make it executable (`chmod +x`) and start it. |

## Keyboard shortcuts

| | |
|---|---|
| Ctrl+O | Select DjVu files |
| Ctrl+Shift+O | Select a folder |
| Ctrl+M | Markdown list |
| Ctrl+Enter | Start converting |
| Ctrl+L | Debug logs |
| Ctrl+, | Settings |
| F1 | Help |

## Good to know

* Links, forms and annotations are not transferred.
* A PDF is usually 2 to 4 times as large as the DjVu file.
* If not a single page of a document can be read, the file counts as failed and no PDF is created.
* The original file is never changed.

## Data and privacy

The program contains no network functions, no telemetry and no update check. It only stores its settings, the file list and debug logs:

| | Settings | Logs |
|---|---|---|
| Windows | `%LOCALAPPDATA%\DJVU to PDF` | `…\logs` |
| Windows, portable | `data` in the program folder | `data\logs` |
| Linux | `~/.config/djvu-to-pdf` | `~/.local/state/djvu-to-pdf/logs` |

The debug log runs for the first 24 hours after the first start, then only for the first minute after each start (adjustable, or permanently). It contains file names, page numbers, times, the operating system and errors, but no contents of your documents; the path of your user folder is replaced by `~`. After a crash, a crash report is always saved in the same folder.

## Build it yourself

Everything is built on Linux, including the Windows edition. Requirements: JDK 17 or later, CMake and a C++17 compiler; the packages also need `ziglang` (pip), `curl`, `python3`, `unzip`, `nsis`, `g++-mingw-w64-x86-64`, `squashfs-tools` and `dpkg-deb`.

```bash
./gradlew run                              # start the program from the source code
./gradlew test                             # automated tests
bash packaging/build_packages.sh           # all packages in build/packages/
bash packaging/build_packages.sh windows   # only one operating system
./gradlew screenshots                      # images in docs/images/
python3 tools/gen_strings.py               # regenerate the texts of all 11 languages
```

The conversion core (C++ with DjVuLibre) is in `native/`, the user interface (Kotlin) in `src/main/kotlin/io/github/djvutopdf`, the texts of each language in `tools/strings/*.py`. The core also works on the command line: `djvu2pdf input.djvu output.pdf`.

## Third-party software

[DjVuLibre](https://djvu.sourceforge.net/), [IJG JPEG](https://www.ijg.org/), [zlib](https://zlib.net/), [Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform), [FileKit](https://github.com/vinceglb/FileKit), [JNA](https://github.com/java-native-access/jna) and a reduced Java runtime from [Eclipse Temurin](https://adoptium.net/). The complete list with licenses is in [packaging/licenses](packaging/licenses/THIRD-PARTY.txt).

This software is based in part on the work of the Independent JPEG Group.

## License

Free software under the [GNU General Public License](LICENSE), version 3 or (at your option) any later version. DjVuLibre is included unmodified under the GNU GPL, version 2 or later.
