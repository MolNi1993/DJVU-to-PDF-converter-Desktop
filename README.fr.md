<p align="center">
  <img src="docs/icon.png" width="112" alt="Icône de DJVU → PDF Desktop">
</p>

<h1 align="center">DJVU → PDF Desktop</h1>

<p align="center">
  <b>Convertit des documents DjVu en PDF consultables – sous Windows et Linux, entièrement hors ligne</b><br>
  couche texte sans perte · texte consultable et signets · traitement par lots · 11 langues · hors ligne
</p>

<p align="center">
  <a href="LICENSE"><img alt="Licence : GPL-3.0-or-later" src="https://img.shields.io/badge/License-GPL--3.0--or--later-blue"></a>
  <img alt="Windows 10/11 x64" src="https://img.shields.io/badge/Windows-10%20%7C%2011%20x64-0078D4">
  <img alt="Linux x86-64" src="https://img.shields.io/badge/Linux-x86--64-FCC624">
  <a href="../../releases/latest"><img alt="Version 3.0" src="https://img.shields.io/badge/Version-3.0-success"></a>
  <img alt="Aucune connexion Internet requise" src="https://img.shields.io/badge/Internet-not%20required-lightgrey">
</p>

<p align="center">
  <a href="README.md">English</a> ·
  <b>Français</b> ·
  <a href="README.de.md">Deutsch</a> ·
  <a href="README.ru.md">Русский</a> ·
  <a href="README.zh.md">中文</a> ·
  <a href="README.hi.md">हिन्दी</a>
</p>

---

**DJVU → PDF** transforme les livres et numérisations DjVu en fichiers PDF standard. La couche de texte noir et blanc, bien nette, est conservée en pleine résolution, une couche OCR existante est reprise sous forme de texte consultable et la table des matières DjVu devient des signets PDF. Vos documents ne quittent jamais l’ordinateur.

Voici l’édition de bureau de l’application Android [DJVU → PDF](../../../DJVU-to-PDF-converter).

**Téléchargement :** le programme d’installation, l’édition portable, l’AppImage et le paquet `.deb` se trouvent sur la [page des versions](../../releases/latest). Nécessite Windows 10 ou 11 (64 bits) ou une distribution Linux 64 bits (x86-64). Il n’est pas nécessaire d’installer Java.

<table align="center">
<tr>
<td align="center"><img src="docs/images/fr/3_running.png" width="410" alt="Conversion en cours"><br><sub>Conversion en cours</sub></td>
<td align="center"><img src="docs/images/fr/4_finished.png" width="410" alt="Résultat (thème sombre)"><br><sub>Résultat (thème sombre)</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/images/fr/2_start.png" width="410" alt="Liste des fichiers avant le démarrage"><br><sub>Liste des fichiers avant le démarrage</sub></td>
<td align="center"><img src="docs/images/fr/5_settings.png" width="410" alt="Paramètres"><br><sub>Paramètres</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/images/fr/6_help.png" width="410" alt="Aide intégrée"><br><sub>Aide intégrée</sub></td>
<td align="center"><img src="docs/images/fr/1_language.png" width="410" alt="Premier démarrage : choix de la langue"><br><sub>Premier démarrage : choix de la langue</sub></td>
</tr>
</table>

## Fonctions

* **Pages fidèles** – le format (calculé à partir des pixels et des dpi), l’ordre et la rotation des pages sont conservés. Le masque de texte noir et blanc est enregistré sans perte en pleine résolution (CCITT G4), les arrière-plans et les couleurs en JPEG à la résolution du DjVu (300 dpi au maximum).
* **Texte consultable et signets** – une couche OCR existante devient du texte PDF invisible et sélectionnable ; la table des matières DjVu devient des signets PDF.
* **Beaucoup de fichiers à la fois** – choisissez plusieurs fichiers, des dossiers entiers (avec sous-dossiers si vous le souhaitez) ou une liste Markdown avec des entrées comme `- [Atlas](Scans/Atlas%202024.djvu)`, faites-les glisser dans la fenêtre ou utilisez « Ouvrir avec » dans le gestionnaire de fichiers. Chaque sélection s’ajoute à la liste, qui est conservée après un redémarrage.
* **Plusieurs fichiers en même temps** – par défaut, le programme utilise la moitié des cœurs du processeur (8 fichiers simultanés au maximum) ; vous pouvez aussi fixer le nombre.
* **Documents en plusieurs fichiers** – pour les documents DjVu indirects, choisissez le fichier d’index. Si vous ajoutez le dossier entier, les fichiers de pages ne sont pas listés séparément. Les parties manquantes sont indiquées.
* **Fichiers endommagés** – les pages illisibles sont remplacées par des pages d’avertissement, si bien que la numérotation reste correcte. La liste indique les pages concernées.
* **Sortie** – à côté de chaque fichier source ou dans un dossier de votre choix. Les fichiers existants ne sont jamais écrasés (`Nom (2).pdf`), et un PDF n’apparaît qu’une fois complet.
* **Progression** – pourcentage, temps écoulé et estimation lissée du temps restant, également dans la barre de titre et la barre des tâches Windows. Une notification s’affiche à la fin, et l’ordinateur ne se met pas en veille pendant une tâche.
* **Tâches interrompues** – si l’ordinateur est éteint au milieu d’une tâche, le prochain démarrage propose de la reprendre. Les fichiers terminés sont ignorés.
* **11 langues** – anglais, allemand, chinois (simplifié), hindi, espagnol, français, arabe, bengali, portugais, russe et ourdou. La langue se choisit au premier démarrage et se change dans les paramètres. Thème clair et sombre.

## Installation

**Windows**

| | |
|---|---|
| `DJVU-to-PDF-converter-Desktop-v3.0-Windows-x64-Setup.exe` | S’installe pour l’utilisateur actuel, sans droits d’administrateur. Crée une entrée dans le menu Démarrer et, si vous le souhaitez, un raccourci sur le bureau et « Ouvrir avec DJVU to PDF » dans le menu contextuel des fichiers DjVu. Un programme par défaut déjà défini pour les fichiers DjVu reste inchangé. |
| `DJVU-to-PDF-converter-Desktop-v3.0-Windows-x64-Portable.zip` | Décompressez et lancez `DJVUtoPDF.exe`. Les paramètres et les journaux restent dans le dossier du programme. |

Les fichiers ne sont pas signés avec un certificat acheté. Windows SmartScreen peut donc afficher un avertissement au premier démarrage : « Informations complémentaires » → « Exécuter quand même ». Vous pouvez comparer votre téléchargement avec la somme de contrôle dans `SHA256SUMS.txt`.

**Linux**

| | |
|---|---|
| `DJVU-to-PDF-converter-Desktop-v3.0-Linux-amd64.deb` | Pour Debian, Ubuntu, Linux Mint et d’autres : `sudo apt install ./DJVU-to-PDF-converter-Desktop-v3.0-Linux-amd64.deb` |
| `DJVU-to-PDF-converter-Desktop-v3.0-Linux-x86_64.AppImage` | Pour toutes les distributions (glibc 2.17 ou plus récent) : rendez-le exécutable (`chmod +x`) et lancez-le. |

## Raccourcis clavier

| | |
|---|---|
| Ctrl+O | Choisir des fichiers DjVu |
| Ctrl+Maj+O | Choisir un dossier |
| Ctrl+M | Liste Markdown |
| Ctrl+Entrée | Lancer la conversion |
| Ctrl+L | Journaux de débogage |
| Ctrl+, | Paramètres |
| F1 | Aide |

## Bon à savoir

* Les liens, les formulaires et les annotations ne sont pas repris.
* Un PDF est généralement 2 à 4 fois plus volumineux que le fichier DjVu.
* Si aucune page d’un document n’est lisible, le fichier est signalé en échec et aucun PDF n’est créé.
* Le fichier d’origine n’est jamais modifié.

## Données et confidentialité

Le programme ne contient aucune fonction réseau, aucune télémétrie et aucune recherche de mises à jour. Il n’enregistre que ses paramètres, la liste des fichiers et des journaux de débogage :

| | Paramètres | Journaux |
|---|---|---|
| Windows | `%LOCALAPPDATA%\DJVU to PDF` | `…\logs` |
| Windows, portable | `data` dans le dossier du programme | `data\logs` |
| Linux | `~/.config/djvu-to-pdf` | `~/.local/state/djvu-to-pdf/logs` |

Le journal de débogage fonctionne pendant les 24 heures qui suivent le premier démarrage, puis seulement pendant la première minute après chaque démarrage (réglable, ou en permanence). Il contient les noms de fichiers, les numéros de page, les heures, le système d’exploitation et les erreurs, mais aucun contenu de vos documents ; le chemin de votre dossier personnel est remplacé par `~`. Après un plantage, un rapport est toujours enregistré dans le même dossier.

## Compiler soi-même

Tout est compilé sous Linux, y compris l’édition Windows. Prérequis : JDK 17 ou plus récent, CMake et un compilateur C++17 ; les paquets nécessitent aussi `ziglang` (pip), `curl`, `python3`, `unzip`, `nsis`, `g++-mingw-w64-x86-64`, `squashfs-tools` et `dpkg-deb`.

```bash
./gradlew run                              # lancer le programme depuis le code source
./gradlew test                             # tests automatiques
bash packaging/build_packages.sh           # tous les paquets dans build/packages/
bash packaging/build_packages.sh windows   # un seul système d’exploitation
./gradlew screenshots                      # images dans docs/images/
python3 tools/gen_strings.py               # régénérer les textes des 11 langues
```

Le moteur de conversion (C++ avec DjVuLibre) se trouve dans `native/`, l’interface (Kotlin) dans `src/main/kotlin/io/github/djvutopdf`, les textes de chaque langue dans `tools/strings/*.py`. Le moteur fonctionne aussi en ligne de commande : `djvu2pdf entree.djvu sortie.pdf`.

## Logiciels tiers

[DjVuLibre](https://djvu.sourceforge.net/), [IJG JPEG](https://www.ijg.org/), [zlib](https://zlib.net/), [Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform), [FileKit](https://github.com/vinceglb/FileKit), [JNA](https://github.com/java-native-access/jna) et un environnement Java réduit de [Eclipse Temurin](https://adoptium.net/). La liste complète avec les licences se trouve dans [packaging/licenses](packaging/licenses/THIRD-PARTY.txt).

This software is based in part on the work of the Independent JPEG Group.

## Licence

Logiciel libre sous [licence publique générale GNU](LICENSE), version 3 ou (à votre choix) toute version ultérieure. DjVuLibre est inclus sans modification, sous GNU GPL version 2 ou ultérieure.
