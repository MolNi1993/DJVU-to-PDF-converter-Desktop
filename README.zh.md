<p align="center">
  <img src="docs/icon.png" width="112" alt="DJVU → PDF Desktop 图标">
</p>

<h1 align="center">DJVU → PDF Desktop</h1>

<p align="center">
  <b>将 DjVu 文档转换为可搜索的 PDF 文件——适用于 Windows 和 Linux，完全离线</b><br>
  无损文字层 · 可搜索文本和书签 · 批量处理 · 11 种语言 · 离线
</p>

<p align="center">
  <a href="LICENSE"><img alt="许可证：GPL-3.0-or-later" src="https://img.shields.io/badge/License-GPL--3.0--or--later-blue"></a>
  <img alt="Windows 10/11 x64" src="https://img.shields.io/badge/Windows-10%20%7C%2011%20x64-0078D4">
  <img alt="Linux x86-64" src="https://img.shields.io/badge/Linux-x86--64-FCC624">
  <a href="../../releases/latest"><img alt="版本 3.0" src="https://img.shields.io/badge/Version-3.0-success"></a>
  <img alt="无需互联网连接" src="https://img.shields.io/badge/Internet-not%20required-lightgrey">
</p>

<p align="center">
  <a href="README.md">English</a> ·
  <a href="README.fr.md">Français</a> ·
  <a href="README.de.md">Deutsch</a> ·
  <a href="README.ru.md">Русский</a> ·
  <b>中文</b> ·
  <a href="README.hi.md">हिन्दी</a>
</p>

---

**DJVU → PDF** 把 DjVu 图书和扫描件转换为标准 PDF 文件。清晰的黑白文字层以完整分辨率保留，已有的 OCR 文字层会作为可搜索文本保留，DjVu 目录会转换为 PDF 书签。您的文档不会离开计算机。

这是 Android 应用 [DJVU → PDF](../../../DJVU-to-PDF-converter) 的桌面版。

**下载：** 安装程序、便携版、AppImage 和 `.deb` 软件包都在[发布页面](../../releases/latest)。需要 Windows 10 或 11（64 位）或 64 位 Linux 发行版（x86-64）。无需安装 Java。

<table align="center">
<tr>
<td align="center"><img src="docs/images/zh/3_running.png" width="410" alt="正在转换"><br><sub>正在转换</sub></td>
<td align="center"><img src="docs/images/zh/4_finished.png" width="410" alt="结果（深色主题）"><br><sub>结果（深色主题）</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/images/zh/2_start.png" width="410" alt="开始前的文件列表"><br><sub>开始前的文件列表</sub></td>
<td align="center"><img src="docs/images/zh/5_settings.png" width="410" alt="设置"><br><sub>设置</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/images/zh/6_help.png" width="410" alt="内置帮助"><br><sub>内置帮助</sub></td>
<td align="center"><img src="docs/images/zh/1_language.png" width="410" alt="首次启动：选择语言"><br><sub>首次启动：选择语言</sub></td>
</tr>
</table>

## 功能

* **忠实还原页面**：保留页面尺寸（根据像素和 dpi 计算）、页面顺序和旋转。黑白文字蒙版以完整分辨率无损保存（CCITT G4）；背景和颜色以 DjVu 分辨率保存为 JPEG（最高 300 dpi）。
* **可搜索文本和书签**：已有的 OCR 文字层成为不可见、可选择的 PDF 文本；DjVu 目录成为 PDF 书签。
* **一次处理多个文件**：选择多个文件、整个文件夹（可包含子文件夹）或 Markdown 列表（条目如 `- [Atlas](Scans/Atlas%202024.djvu)`），也可以拖入窗口，或在文件管理器中使用“打开方式”。每次选择都会添加到列表中，重启后列表仍会保留。
* **同时转换多个文件**：程序默认使用一半的处理器核心（最多同时 8 个文件）；也可以自行设定数量。
* **由多个文件组成的文档**：对于间接 DjVu 文档，请选择索引文件。添加整个文件夹时，各页面文件不会单独列出。缺少的部分会显示名称。
* **损坏的文件**：无法读取的页面会被提示页替换，因此页码保持正确。列表中会显示受影响的页面。
* **输出**：保存在各源文件旁或您选择的文件夹中。已有文件绝不会被覆盖（`名称 (2).pdf`），PDF 只有在完整写入后才会出现。
* **进度**：显示百分比、已用时间和平滑估算的剩余时间，标题栏和 Windows 任务栏中也会显示。完成后会弹出通知；任务运行期间计算机不会进入睡眠。
* **中断的任务**：如果计算机在任务中途关闭，下次启动时可以继续。已完成的文件会被跳过。
* **11 种语言**：英语、德语、中文（简体）、印地语、西班牙语、法语、阿拉伯语、孟加拉语、葡萄牙语、俄语和乌尔都语。首次启动时选择语言，之后可在设置中更改。支持浅色和深色主题。

## 安装

**Windows**

| | |
|---|---|
| `DJVU-to-PDF-converter-Desktop-v3.0-Windows-x64-Setup.exe` | 仅为当前用户安装，无需管理员权限。会创建开始菜单项，并可选择创建桌面快捷方式以及 DjVu 文件右键菜单中的“用 DJVU to PDF 打开”。已有的 DjVu 默认程序保持不变。 |
| `DJVU-to-PDF-converter-Desktop-v3.0-Windows-x64-Portable.zip` | 解压后启动 `DJVUtoPDF.exe`。设置和日志保存在程序文件夹中。 |

这些文件没有使用付费证书签名，因此首次启动时 Windows SmartScreen 可能会显示警告：“更多信息”→“仍要运行”。您可以用 `SHA256SUMS.txt` 中的校验和核对下载的文件。

**Linux**

| | |
|---|---|
| `DJVU-to-PDF-converter-Desktop-v3.0-Linux-amd64.deb` | 适用于 Debian、Ubuntu、Linux Mint 等： `sudo apt install ./DJVU-to-PDF-converter-Desktop-v3.0-Linux-amd64.deb` |
| `DJVU-to-PDF-converter-Desktop-v3.0-Linux-x86_64.AppImage` | 适用于所有发行版（glibc 2.17 或更高版本）：设为可执行（`chmod +x`）后启动。 |

## 键盘快捷键

| | |
|---|---|
| Ctrl+O | 选择 DjVu 文件 |
| Ctrl+Shift+O | 选择文件夹 |
| Ctrl+M | Markdown 列表 |
| Ctrl+Enter | 开始转换 |
| Ctrl+L | 调试日志 |
| Ctrl+, | 设置 |
| F1 | 帮助 |

## 须知

* 不会转移链接、表单和批注。
* PDF 通常是 DjVu 文件的 2 到 4 倍大。
* 如果文档中没有任何页面可以读取，该文件会被标记为失败，不会生成 PDF。
* 原始文件绝不会被修改。

## 数据与隐私

本程序没有任何网络功能、遥测或更新检查，只保存自己的设置、文件列表和调试日志：

| | 设置 | 日志 |
|---|---|---|
| Windows | `%LOCALAPPDATA%\DJVU to PDF` | `…\logs` |
| Windows 便携版 | 程序文件夹中的 `data` | `data\logs` |
| Linux | `~/.config/djvu-to-pdf` | `~/.local/state/djvu-to-pdf/logs` |

调试日志在首次启动后的 24 小时内开启，之后仅在每次启动后的第一分钟内开启（可调整，也可始终开启）。日志包含文件名、页码、时间、操作系统和错误信息，但不包含 文档的内容；用户文件夹的路径会替换为 `~`。程序崩溃后，始终会在同一文件夹中保存崩溃报告。

## 自行构建

全部在 Linux 上构建，包括 Windows 版本。需要 JDK 17 或更高版本、CMake 和 C++17 编译器；构建软件包还需要 `ziglang`（pip）、`curl`、`python3`、`unzip`、`nsis`、`g++-mingw-w64-x86-64`、`squashfs-tools` 和 `dpkg-deb`。

```bash
./gradlew run                              # 从源代码启动程序
./gradlew test                             # 自动测试
bash packaging/build_packages.sh           # build/packages/ 中的所有软件包
bash packaging/build_packages.sh windows   # 仅一个操作系统
./gradlew screenshots                      # docs/images/ 中的图片
python3 tools/gen_strings.py               # 重新生成全部 11 种语言的文本
```

转换核心（C++，使用 DjVuLibre）位于 `native/`，界面（Kotlin）位于 `src/main/kotlin/io/github/djvutopdf`，各语言的文本位于 `tools/strings/*.py`。转换核心也可以在命令行中使用：`djvu2pdf input.djvu output.pdf`。

## 第三方软件

[DjVuLibre](https://djvu.sourceforge.net/)、[IJG JPEG](https://www.ijg.org/)、[zlib](https://zlib.net/)、[Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform)、[FileKit](https://github.com/vinceglb/FileKit)、[JNA](https://github.com/java-native-access/jna) 以及精简的 Java 运行环境 [Eclipse Temurin](https://adoptium.net/)。 包含许可证的完整列表见 [packaging/licenses](packaging/licenses/THIRD-PARTY.txt)。

This software is based in part on the work of the Independent JPEG Group.

## 许可证

本程序是自由软件，采用 [GNU 通用公共许可证](LICENSE)第 3 版或（由您选择）任何更高版本。其中包含未经修改的 DjVuLibre，采用 GNU GPL 第 2 版或更高版本。
