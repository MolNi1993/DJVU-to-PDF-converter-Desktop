#!/usr/bin/env python3
"""
Erzeugt src/main/resources/i18n/<sprache>.properties aus tools/strings/<sprache>.py und prüft Vollständigkeit und
Platzhalter (%1$s, %2$d …) gegen die deutsche Vorlage.

    python3 tools/gen_strings.py

Welche Sprache beim ersten Start vorausgewählt ist, steht in AppInfo.kt (DEFAULT_LANGUAGE).
"""
import importlib.util
import os
import re
import sys

LANGS = ["de", "en", "zh", "hi", "es", "fr", "ar", "bn", "pt", "ru", "ur"]
HERE = os.path.dirname(os.path.abspath(__file__))
PH = re.compile(r"%\d+\$[sd]")


def load(code):
    spec = importlib.util.spec_from_file_location(code, os.path.join(HERE, "strings", code + ".py"))
    mod = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(mod)
    return mod.S


def escape(s, lang):
    """Wert für eine Java-Properties-Datei (UTF-8)."""
    nb = "\u00a0"
    if lang == "fr":  # geschütztes Leerzeichen vor doppelten Satzzeichen
        s = re.sub(r" ([:;?!])", nb + r"\1", s.replace("« ", "«" + nb).replace(" »", nb + "»"))
    s = s.replace(" %%", nb + "%%").replace("\\", "\\\\").replace("\n", "\\n")
    return "\\" + s if s[:1] == " " else s


def check(texts):
    errors, base = [], texts["de"]
    for lang, s in texts.items():
        errors += [f"[{lang}] fehlt: {k}" for k in base if k not in s] + [f"[{lang}] überzählig: {k}" for k in s if k not in base]
        for k, v in s.items():
            if sorted(PH.findall(v)) != sorted(PH.findall(base.get(k, v))):
                errors.append(f"[{lang}] Platzhalter abweichend in {k}")
            # In Texten mit Platzhaltern muss ein Prozentzeichen verdoppelt sein
            if k == "placeholder_page":  # geht an das Umwandlungsprogramm, das nur „%d“ kennt
                if v.count("%") != 1 or "%d" not in v:
                    errors.append(f"[{lang}] Platzhalter in {k}")
                continue
            if "%" in re.sub(r"%\d+\$[sd]|%%", "", v) or not v.strip():
                errors.append(f"[{lang}] einzelnes % oder leer: {k}")
    # Jeder im Quellcode benutzte Text muss existieren, jeder vorhandene benutzt werden
    src = ""
    for folder, _, files in os.walk(os.path.join(HERE, "..", "src", "main", "kotlin")):
        for name in files:
            with open(os.path.join(folder, name), encoding="utf-8") as f:
                src += f.read()
    called = set(re.findall(r'(?:Txt\.get|Txt\.raw|\btr)\("([a-z0-9_]+)"', src))
    errors += [f"Im Quellcode benutzt, aber nicht vorhanden: {k}" for k in sorted(called - set(base))]
    unused = set(base) - set(re.findall(r'"([a-z]+(?:_[a-z0-9]+)*)"', src))
    if unused:
        print("Unbenutzte Texte: " + ", ".join(sorted(unused)))
    return errors


def main(out_dir):
    texts = {lang: load(lang) for lang in LANGS}
    errors = check(texts)
    if errors:
        sys.exit("\n".join(errors))
    os.makedirs(out_dir, exist_ok=True)
    for lang, s in texts.items():
        with open(os.path.join(out_dir, lang + ".properties"), "w", encoding="utf-8", newline="\n") as f:
            f.write("# Erzeugt von tools/gen_strings.py – nicht von Hand bearbeiten.\n")
            f.writelines(f"{k}={escape(s[k], lang)}\n" for k in texts["de"])
    print(f"{len(texts['de'])} Texte in {len(LANGS)} Sprachen geschrieben.")


if __name__ == "__main__":
    main(os.path.join(HERE, "..", "src", "main", "resources", "i18n"))
