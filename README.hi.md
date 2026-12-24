<p align="center">
  <img src="docs/icon.png" width="112" alt="DJVU → PDF Desktop का आइकन">
</p>

<h1 align="center">DJVU → PDF Desktop</h1>

<p align="center">
  <b>DjVu दस्तावेज़ों को खोजने योग्य PDF फ़ाइलों में बदलता है – Windows और Linux पर, पूरी तरह ऑफ़लाइन</b><br>
  बिना हानि की टेक्स्ट लेयर · खोजने योग्य टेक्स्ट और बुकमार्क · बैच प्रसंस्करण · 11 भाषाएँ · ऑफ़लाइन
</p>

<p align="center">
  <a href="LICENSE"><img alt="लाइसेंस: GPL-3.0-or-later" src="https://img.shields.io/badge/License-GPL--3.0--or--later-blue"></a>
  <img alt="Windows 10/11 x64" src="https://img.shields.io/badge/Windows-10%20%7C%2011%20x64-0078D4">
  <img alt="Linux x86-64" src="https://img.shields.io/badge/Linux-x86--64-FCC624">
  <a href="../../releases/latest"><img alt="संस्करण 3.0" src="https://img.shields.io/badge/Version-3.0-success"></a>
  <img alt="इंटरनेट कनेक्शन आवश्यक नहीं" src="https://img.shields.io/badge/Internet-not%20required-lightgrey">
</p>

<p align="center">
  <a href="README.md">English</a> ·
  <a href="README.fr.md">Français</a> ·
  <a href="README.de.md">Deutsch</a> ·
  <a href="README.ru.md">Русский</a> ·
  <a href="README.zh.md">中文</a> ·
  <b>हिन्दी</b>
</p>

---

**DJVU → PDF** DjVu किताबों और स्कैन को सामान्य PDF फ़ाइलों में बदलता है। साफ़ काली-सफ़ेद टेक्स्ट लेयर पूरे रिज़ॉल्यूशन में बनी रहती है, मौजूदा OCR टेक्स्ट लेयर खोजने योग्य टेक्स्ट के रूप में आ जाती है और DjVu की विषय-सूची PDF बुकमार्क बन जाती है। आपके दस्तावेज़ कंप्यूटर से बाहर नहीं जाते।

यह Android ऐप [DJVU → PDF](../../../DJVU-to-PDF-converter) का डेस्कटॉप संस्करण है।

**डाउनलोड:** इंस्टॉलर, पोर्टेबल संस्करण, AppImage और `.deb` पैकेज [रिलीज़ पेज](../../releases/latest) पर हैं। Windows 10 या 11 (64-बिट) या 64-बिट Linux वितरण (x86-64) आवश्यक है। Java इंस्टॉल करने की ज़रूरत नहीं है।

<table align="center">
<tr>
<td align="center"><img src="docs/images/hi/3_running.png" width="410" alt="रूपांतरण जारी"><br><sub>रूपांतरण जारी</sub></td>
<td align="center"><img src="docs/images/hi/4_finished.png" width="410" alt="परिणाम (गहरी थीम)"><br><sub>परिणाम (गहरी थीम)</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/images/hi/2_start.png" width="410" alt="शुरू करने से पहले फ़ाइल सूची"><br><sub>शुरू करने से पहले फ़ाइल सूची</sub></td>
<td align="center"><img src="docs/images/hi/5_settings.png" width="410" alt="सेटिंग्स"><br><sub>सेटिंग्स</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/images/hi/6_help.png" width="410" alt="अंतर्निहित सहायता"><br><sub>अंतर्निहित सहायता</sub></td>
<td align="center"><img src="docs/images/hi/1_language.png" width="410" alt="पहली शुरुआत: भाषा चुनें"><br><sub>पहली शुरुआत: भाषा चुनें</sub></td>
</tr>
</table>

## विशेषताएँ

* **मूल जैसे पृष्ठ** – पृष्ठ का आकार (पिक्सेल और dpi से), क्रम और घुमाव बने रहते हैं। काला-सफ़ेद टेक्स्ट मास्क पूरे रिज़ॉल्यूशन में बिना हानि (CCITT G4) सहेजा जाता है; पृष्ठभूमि और रंग DjVu रिज़ॉल्यूशन (अधिकतम 300 dpi) पर JPEG के रूप में सहेजे जाते हैं।
* **खोजने योग्य टेक्स्ट और बुकमार्क** – मौजूदा OCR टेक्स्ट लेयर अदृश्य, चुनने योग्य PDF टेक्स्ट बन जाती है; DjVu की विषय-सूची PDF बुकमार्क बन जाती है।
* **एक साथ कई फ़ाइलें** – कई फ़ाइलें, पूरे फ़ोल्डर (चाहें तो उप-फ़ोल्डर सहित) या `- [Atlas](Scans/Atlas%202024.djvu)` जैसी प्रविष्टियों वाली Markdown सूची चुनें, उन्हें विंडो में खींचें या फ़ाइल मैनेजर में “इसके साथ खोलें” का उपयोग करें। हर चयन सूची में जुड़ता है और सूची पुनः आरंभ के बाद भी बनी रहती है।
* **एक ही समय में कई रूपांतरण** – प्रोग्राम अपने-आप प्रोसेसर के आधे कोर का उपयोग करता है (एक साथ अधिकतम 8 फ़ाइलें); संख्या स्वयं भी तय की जा सकती है।
* **कई फ़ाइलों से बने दस्तावेज़** – अप्रत्यक्ष DjVu दस्तावेज़ों के लिए इंडेक्स फ़ाइल चुनें। पूरा फ़ोल्डर जोड़ने पर अलग-अलग पृष्ठ फ़ाइलें सूची में नहीं आतीं। जो हिस्से नहीं मिलते, उनके नाम दिखाए जाते हैं।
* **क्षतिग्रस्त फ़ाइलें** – न पढ़े जा सकने वाले पृष्ठों की जगह सूचना पृष्ठ लगते हैं, ताकि पृष्ठ संख्या सही रहे। सूची में दिखता है कि कौन-से पृष्ठ प्रभावित हुए।
* **आउटपुट** – हर स्रोत फ़ाइल के पास या आपके चुने फ़ोल्डर में। मौजूदा फ़ाइलें कभी अधिलेखित नहीं होतीं (`नाम (2).pdf`) और PDF पूरी होने के बाद ही दिखाई देती है।
* **प्रगति** – प्रतिशत, बीता समय और शेष समय का सहज अनुमान, शीर्षक पट्टी और Windows टास्कबार में भी। अंत में सूचना दिखती है और कार्य चलने तक कंप्यूटर स्लीप में नहीं जाता।
* **रुके हुए कार्य** – अगर कार्य के बीच में कंप्यूटर बंद हो जाए, तो अगली शुरुआत पर उसे जारी रखा जा सकता है। पूरी हो चुकी फ़ाइलें छोड़ दी जाती हैं।
* **11 भाषाएँ** – अंग्रेज़ी, जर्मन, चीनी (सरलीकृत), हिन्दी, स्पेनिश, फ़्रेंच, अरबी, बांग्ला, पुर्तगाली, रूसी और उर्दू। भाषा पहली शुरुआत पर चुनी जाती है और सेटिंग्स में बदली जा सकती है। हल्की और गहरी थीम।

## इंस्टॉलेशन

**Windows**

| | |
|---|---|
| `DJVU-to-PDF-converter-Desktop-v3.0-Windows-x64-Setup.exe` | केवल मौजूदा उपयोगकर्ता के लिए इंस्टॉल होता है, प्रशासक अधिकारों के बिना। Start मेनू में प्रविष्टि बनाता है और चाहें तो डेस्कटॉप शॉर्टकट तथा DjVu फ़ाइलों के संदर्भ मेनू में “DJVU to PDF से खोलें”। DjVu फ़ाइलों का पहले से तय डिफ़ॉल्ट प्रोग्राम वही रहता है। |
| `DJVU-to-PDF-converter-Desktop-v3.0-Windows-x64-Portable.zip` | अनज़िप करें और `DJVUtoPDF.exe` चलाएँ। सेटिंग्स और लॉग प्रोग्राम फ़ोल्डर में रहते हैं। |

फ़ाइलें खरीदे गए प्रमाणपत्र से हस्ताक्षरित नहीं हैं। इसलिए Windows SmartScreen पहली शुरुआत पर चेतावनी दिखा सकता है: “More info” → “Run anyway”। अपने डाउनलोड की तुलना `SHA256SUMS.txt` के चेकसम से की जा सकती है।

**Linux**

| | |
|---|---|
| `DJVU-to-PDF-converter-Desktop-v3.0-Linux-amd64.deb` | Debian, Ubuntu, Linux Mint और अन्य के लिए: `sudo apt install ./DJVU-to-PDF-converter-Desktop-v3.0-Linux-amd64.deb` |
| `DJVU-to-PDF-converter-Desktop-v3.0-Linux-x86_64.AppImage` | सभी वितरणों के लिए (glibc 2.17 या नया): निष्पादन योग्य बनाएँ (`chmod +x`) और चलाएँ। |

## कीबोर्ड शॉर्टकट

| | |
|---|---|
| Ctrl+O | DjVu फ़ाइलें चुनें |
| Ctrl+Shift+O | फ़ोल्डर चुनें |
| Ctrl+M | Markdown सूची |
| Ctrl+Enter | रूपांतरण शुरू करें |
| Ctrl+L | डीबग लॉग |
| Ctrl+, | सेटिंग्स |
| F1 | सहायता |

## जानने योग्य

* लिंक, फ़ॉर्म और टिप्पणियाँ स्थानांतरित नहीं होतीं।
* PDF आम तौर पर DjVu फ़ाइल से 2 से 4 गुना बड़ी होती है।
* अगर किसी दस्तावेज़ का एक भी पृष्ठ नहीं पढ़ा जा सके, तो फ़ाइल विफल मानी जाती है और कोई PDF नहीं बनती।
* मूल फ़ाइल कभी नहीं बदली जाती।

## डेटा और गोपनीयता

प्रोग्राम में कोई नेटवर्क सुविधा, टेलीमेट्री या अपडेट जाँच नहीं है। यह केवल अपनी सेटिंग्स, फ़ाइल सूची और डीबग लॉग सहेजता है:

| | सेटिंग्स | लॉग |
|---|---|---|
| Windows | `%LOCALAPPDATA%\DJVU to PDF` | `…\logs` |
| Windows, पोर्टेबल | प्रोग्राम फ़ोल्डर में `data` | `data\logs` |
| Linux | `~/.config/djvu-to-pdf` | `~/.local/state/djvu-to-pdf/logs` |

डीबग लॉग पहली शुरुआत के बाद पहले 24 घंटे चलता है, फिर हर शुरुआत के बाद केवल पहले मिनट में (बदला जा सकता है, स्थायी भी)। इसमें फ़ाइल नाम, पृष्ठ संख्या, समय, ऑपरेटिंग सिस्टम और त्रुटियाँ होती हैं, पर आपके दस्तावेज़ों की सामग्री नहीं; आपके उपयोगकर्ता फ़ोल्डर का पथ `~` से बदल दिया जाता है। क्रैश के बाद उसी फ़ोल्डर में हमेशा एक रिपोर्ट सहेजी जाती है।

## स्वयं बनाएँ

सब कुछ Linux पर बनता है, Windows संस्करण भी। आवश्यक: JDK 17 या नया, CMake और C++17 कंपाइलर; पैकेजों के लिए `ziglang` (pip), `curl`, `python3`, `unzip`, `nsis`, `g++-mingw-w64-x86-64`, `squashfs-tools` और `dpkg-deb` भी चाहिए।

```bash
./gradlew run                              # स्रोत कोड से प्रोग्राम चलाएँ
./gradlew test                             # स्वचालित परीक्षण
bash packaging/build_packages.sh           # build/packages/ में सभी पैकेज
bash packaging/build_packages.sh windows   # केवल एक ऑपरेटिंग सिस्टम
./gradlew screenshots                      # docs/images/ में चित्र
python3 tools/gen_strings.py               # सभी 11 भाषाओं के पाठ फिर से बनाएँ
```

रूपांतरण का मूल भाग (DjVuLibre के साथ C++) `native/` में है, इंटरफ़ेस (Kotlin) `src/main/kotlin/io/github/djvutopdf` में, हर भाषा के पाठ `tools/strings/*.py` में। मूल भाग कमांड लाइन पर भी चलता है: `djvu2pdf input.djvu output.pdf`.

## तृतीय-पक्ष सॉफ़्टवेयर

[DjVuLibre](https://djvu.sourceforge.net/), [IJG JPEG](https://www.ijg.org/), [zlib](https://zlib.net/), [Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform), [FileKit](https://github.com/vinceglb/FileKit), [JNA](https://github.com/java-native-access/jna) और इनका संक्षिप्त Java रनटाइम: [Eclipse Temurin](https://adoptium.net/)। लाइसेंस सहित पूरी सूची यहाँ है: [packaging/licenses](packaging/licenses/THIRD-PARTY.txt)।

This software is based in part on the work of the Independent JPEG Group.

## लाइसेंस

यह [GNU General Public License](LICENSE) संस्करण 3 या (आपकी इच्छानुसार) किसी भी बाद के संस्करण के अंतर्गत मुक्त सॉफ़्टवेयर है। इसमें DjVuLibre बिना किसी बदलाव के शामिल है, जो GNU GPL संस्करण 2 या बाद के अंतर्गत है।
