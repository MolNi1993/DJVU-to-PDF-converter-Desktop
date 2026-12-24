<p align="center">
  <img src="docs/icon.png" width="112" alt="Symbol von DJVU → PDF Desktop">
</p>

<h1 align="center">DJVU → PDF Desktop</h1>

<p align="center">
  <b>Wandelt DjVu-Dokumente in durchsuchbare PDF-Dateien um – unter Windows und Linux, komplett offline</b><br>
  verlustfreie Textebene · durchsuchbarer Text und Lesezeichen · Stapelverarbeitung · 11 Sprachen · offline
</p>

<p align="center">
  <a href="LICENSE"><img alt="Lizenz: GPL-3.0-or-later" src="https://img.shields.io/badge/License-GPL--3.0--or--later-blue"></a>
  <img alt="Windows 10/11 x64" src="https://img.shields.io/badge/Windows-10%20%7C%2011%20x64-0078D4">
  <img alt="Linux x86-64" src="https://img.shields.io/badge/Linux-x86--64-FCC624">
  <a href="../../releases/latest"><img alt="Version 3.0" src="https://img.shields.io/badge/Version-3.0-success"></a>
  <img alt="Keine Internetverbindung nötig" src="https://img.shields.io/badge/Internet-not%20required-lightgrey">
</p>

<p align="center">
  <a href="README.md">English</a> ·
  <a href="README.fr.md">Français</a> ·
  <b>Deutsch</b> ·
  <a href="README.ru.md">Русский</a> ·
  <a href="README.zh.md">中文</a> ·
  <a href="README.hi.md">हिन्दी</a>
</p>

---

**DJVU → PDF** macht aus DjVu-Büchern und -Scans normale PDF-Dateien. Die scharfe Schwarzweiß-Textebene bleibt in voller Auflösung erhalten, eine vorhandene OCR-Textebene wird als durchsuchbarer Text übernommen, und das DjVu-Inhaltsverzeichnis wird zu PDF-Lesezeichen. Ihre Dokumente verlassen den Computer nicht.

Dies ist die Desktop-Ausgabe der Android-App [DJVU → PDF](../../../DJVU-to-PDF-converter).

**Download:** Installationsprogramm, portable Ausgabe, AppImage und `.deb`-Paket liegen auf der [Releases-Seite](../../releases/latest). Voraussetzung: Windows 10 oder 11 (64 Bit) oder eine 64-Bit-Linux-Distribution (x86-64). Java muss nicht installiert sein.

<table align="center">
<tr>
<td align="center"><img src="docs/images/de/3_running.png" width="410" alt="Umwandlung läuft"><br><sub>Umwandlung läuft</sub></td>
<td align="center"><img src="docs/images/de/4_finished.png" width="410" alt="Ergebnis (dunkles Farbschema)"><br><sub>Ergebnis (dunkles Farbschema)</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/images/de/2_start.png" width="410" alt="Dateiliste vor dem Start"><br><sub>Dateiliste vor dem Start</sub></td>
<td align="center"><img src="docs/images/de/5_settings.png" width="410" alt="Einstellungen"><br><sub>Einstellungen</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/images/de/6_help.png" width="410" alt="Eingebaute Hilfe"><br><sub>Eingebaute Hilfe</sub></td>
<td align="center"><img src="docs/images/de/1_language.png" width="410" alt="Erster Start: Sprache wählen"><br><sub>Erster Start: Sprache wählen</sub></td>
</tr>
</table>

## Funktionen

* **Originalgetreue Seiten** – Seitengröße (aus Pixelmaß und dpi), Reihenfolge und Drehung bleiben erhalten. Die Schwarzweiß-Textmaske wird verlustfrei in voller Auflösung gespeichert (CCITT G4), Hintergründe und Farben als JPEG in DjVu-Auflösung (höchstens 300 dpi).
* **Durchsuchbarer Text und Lesezeichen** – Eine vorhandene OCR-Textebene wird zu unsichtbarem, markierbarem PDF-Text, das DjVu-Inhaltsverzeichnis zu PDF-Lesezeichen.
* **Viele Dateien auf einmal** – Mehrere Dateien, ganze Ordner (auf Wunsch mit Unterordnern) oder eine Markdown-Liste mit Einträgen wie `- [Atlas](Scans/Atlas%202024.djvu)` wählen, in das Fenster ziehen oder im Dateimanager „Öffnen mit“ benutzen. Jede Auswahl ergänzt die Liste; sie bleibt nach einem Neustart erhalten.
* **Mehrere Dateien gleichzeitig** – Das Programm nutzt von sich aus die Hälfte der Prozessorkerne (höchstens 8 Dateien zugleich); die Anzahl lässt sich auch fest einstellen.
* **Dokumente aus mehreren Dateien** – Bei indirekten DjVu-Dokumenten wählen Sie die Indexdatei. Fügen Sie den ganzen Ordner hinzu, erscheinen die einzelnen Seitendateien nicht extra in der Liste. Fehlende Teile werden genannt.
* **Beschädigte Dateien** – Unlesbare Seiten werden durch Hinweisseiten ersetzt, sodass die Seitennummern stimmen. Die Liste zeigt, welche Seiten betroffen sind.
* **Ausgabe** – neben jeder Quelldatei oder in einem Ordner Ihrer Wahl. Vorhandene Dateien werden nie überschrieben (`Name (2).pdf`), und eine PDF erscheint erst, wenn sie vollständig ist.
* **Fortschritt** – Prozent, vergangene Zeit und geglättete Restzeit, auch in der Titelleiste und in der Windows-Taskleiste. Am Ende erscheint eine Benachrichtigung; während eines Auftrags geht der Computer nicht in den Ruhezustand.
* **Unterbrochene Aufträge** – Wird der Computer mitten im Auftrag ausgeschaltet, bietet der nächste Start das Fortsetzen an. Fertige Dateien werden übersprungen.
* **11 Sprachen** – Englisch, Deutsch, Chinesisch (vereinfacht), Hindi, Spanisch, Französisch, Arabisch, Bengalisch, Portugiesisch, Russisch und Urdu. Die Sprache wählen Sie beim ersten Start; ändern lässt sie sich in den Einstellungen. Helles und dunkles Farbschema.

## Installation

**Windows**

| | |
|---|---|
| `DJVU-to-PDF-converter-Desktop-v3.0-Windows-x64-Setup.exe` | Installiert für den angemeldeten Benutzer, ohne Administratorrechte. Legt einen Eintrag im Startmenü an und auf Wunsch eine Verknüpfung auf dem Desktop sowie „Mit DJVU to PDF öffnen“ im Kontextmenü von DjVu-Dateien. Ein vorhandenes Standardprogramm für DjVu-Dateien bleibt unverändert. |
| `DJVU-to-PDF-converter-Desktop-v3.0-Windows-x64-Portable.zip` | Entpacken und `DJVUtoPDF.exe` starten. Einstellungen und Protokolle bleiben im Programmordner. |

Die Dateien sind nicht mit einem gekauften Zertifikat signiert. Windows SmartScreen zeigt deshalb beim ersten Start eventuell eine Warnung: „Weitere Informationen“ → „Trotzdem ausführen“. Ihren Download können Sie mit der Prüfsumme in `SHA256SUMS.txt` vergleichen.

**Linux**

| | |
|---|---|
| `DJVU-to-PDF-converter-Desktop-v3.0-Linux-amd64.deb` | Für Debian, Ubuntu, Linux Mint und andere: `sudo apt install ./DJVU-to-PDF-converter-Desktop-v3.0-Linux-amd64.deb` |
| `DJVU-to-PDF-converter-Desktop-v3.0-Linux-x86_64.AppImage` | Für alle Distributionen (ab glibc 2.17): ausführbar machen (`chmod +x`) und starten. |

## Tastenkürzel

| | |
|---|---|
| Strg+O | DjVu-Dateien wählen |
| Strg+Umschalt+O | Ordner wählen |
| Strg+M | Markdown-Liste |
| Strg+Eingabe | Umwandlung starten |
| Strg+L | Debug-Protokolle |
| Strg+, | Einstellungen |
| F1 | Hilfe |

## Gut zu wissen

* Links, Formulare und Anmerkungen werden nicht übertragen.
* Eine PDF ist meistens 2- bis 4-mal so groß wie die DjVu-Datei.
* Lässt sich keine einzige Seite eines Dokuments lesen, gilt die Datei als fehlgeschlagen, und es entsteht keine PDF.
* Die Originaldatei wird nie verändert.

## Daten und Datenschutz

Das Programm enthält keine Netzwerkfunktionen, keine Telemetrie und keine Update-Prüfung. Es speichert nur seine Einstellungen, die Dateiliste und Debug-Protokolle:

| | Einstellungen | Protokolle |
|---|---|---|
| Windows | `%LOCALAPPDATA%\DJVU to PDF` | `…\logs` |
| Windows, portabel | `data` im Programmordner | `data\logs` |
| Linux | `~/.config/djvu-to-pdf` | `~/.local/state/djvu-to-pdf/logs` |

Das Debug-Protokoll läuft in den ersten 24 Stunden nach dem ersten Start, danach nur in der ersten Minute nach jedem Start (einstellbar, auch dauerhaft). Es enthält Dateinamen, Seitenzahlen, Zeiten, das Betriebssystem und Fehler, aber keine Inhalte Ihrer Dokumente; der Pfad Ihres Benutzerordners wird durch `~` ersetzt. Nach einem Absturz wird immer ein Absturzbericht im selben Ordner gespeichert.

## Selbst bauen

Gebaut wird unter Linux, auch die Windows-Ausgabe. Voraussetzungen: JDK 17 oder neuer, CMake und ein C++17-Compiler; für die Pakete zusätzlich `ziglang` (pip), `curl`, `python3`, `unzip`, `nsis`, `g++-mingw-w64-x86-64`, `squashfs-tools` und `dpkg-deb`.

```bash
./gradlew run                              # Programm aus dem Quellcode starten
./gradlew test                             # automatische Tests
bash packaging/build_packages.sh           # alle Pakete in build/packages/
bash packaging/build_packages.sh windows   # nur ein Betriebssystem
./gradlew screenshots                      # Bilder in docs/images/
python3 tools/gen_strings.py               # Texte aller 11 Sprachen neu erzeugen
```

Der Umwandlungskern (C++ mit DjVuLibre) liegt in `native/`, die Oberfläche (Kotlin) in `src/main/kotlin/io/github/djvutopdf`, die Texte jeder Sprache in `tools/strings/*.py`. Der Kern funktioniert auch auf der Kommandozeile: `djvu2pdf eingabe.djvu ausgabe.pdf`.

## Verwendete Software

[DjVuLibre](https://djvu.sourceforge.net/), [IJG JPEG](https://www.ijg.org/), [zlib](https://zlib.net/), [Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform), [FileKit](https://github.com/vinceglb/FileKit), [JNA](https://github.com/java-native-access/jna) und eine verkleinerte Java-Laufzeit von [Eclipse Temurin](https://adoptium.net/). Die vollständige Liste mit Lizenzen steht in [packaging/licenses](packaging/licenses/THIRD-PARTY.txt).

This software is based in part on the work of the Independent JPEG Group.

## Lizenz

Freie Software unter der [GNU General Public License](LICENSE), Version 3 oder (nach Ihrer Wahl) jeder späteren Version. DjVuLibre ist unverändert enthalten und steht unter der GNU GPL ab Version 2.
