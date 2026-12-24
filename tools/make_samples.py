#!/usr/bin/env python3
"""
Erzeugt die künstlichen Testdokumente book.djvu (farbige Schrift, Textebene, Drehung, leere Seite, verschachtelte Lesezeichen) und
areas.djvu (feine Schrift auf einer farbigen Fläche) in src/test/resources/samples/.

    python3 tools/make_samples.py        benötigt: pip install pillow, Schrift DejaVu Sans, Paket djvulibre-bin
"""
import os
import shutil
import subprocess
import tempfile

from PIL import Image, ImageDraw, ImageFont

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "test", "resources", "samples")


def run(*cmd):
    subprocess.run(cmd, check=True)


def page(size, words, colors, path):
    img = Image.new("RGB", size, "white")
    draw = ImageDraw.Draw(img)
    font = ImageFont.truetype("DejaVuSans.ttf", 56)
    boxes = []
    for i, line in enumerate(words):
        x, y = 80, 120 + i * 110
        for word in line.split():
            box = draw.textbbox((x, y), word, font=font)
            draw.text((x, y), word, font=font, fill=colors[i % len(colors)])
            boxes.append((i, box, word))
            x = box[2] + 24
    img.save(path)
    return boxes


def text(size, boxes):
    """Textebene in der Schreibweise von djvused; der Ursprung liegt unten links."""
    w, h = size
    lines = []
    for i in sorted({b[0] for b in boxes}):
        ws = [(b[1], b[2]) for b in boxes if b[0] == i]
        q = lambda b: f"{int(b[0])} {h - int(b[3])} {int(b[2])} {h - int(b[1])}"
        whole = (min(b[0][0] for b in ws), min(b[0][1] for b in ws), max(b[0][2] for b in ws), max(b[0][3] for b in ws))
        lines.append(f"(line {q(whole)} " + " ".join(f'(word {q(b)} "{t}")' for b, t in ws) + ")")
    return f"(page 0 0 {w} {h} " + "\n".join(lines) + ")"


with tempfile.TemporaryDirectory() as t:
    p = lambda n: os.path.join(t, n)
    size = (900, 1200)
    a = page(size, ["Erstes Kapitel", "Grüße aus Köln", "roter Text"], [(0, 0, 0), (0, 0, 0), (190, 20, 20)], p("a.ppm"))
    run("cpaldjvu", "-dpi", "150", "-colors", "8", p("a.ppm"), p("a.djvu"))
    b = page(size, ["Zweites Kapitel", "gedreht"], [(0, 0, 0)], p("b.png"))
    Image.open(p("b.png")).convert("1").save(p("b.pbm"))
    run("cjb2", "-dpi", "150", p("b.pbm"), p("b.djvu"))
    with open(p("c.djvu"), "wb") as f:  # nur der Kopf der Seite: eine leere Seite
        info = bytes([size[0] >> 8, size[0] & 255, size[1] >> 8, size[1] & 255, 24, 0, 150, 0, 22, 1])
        f.write(b"AT&TFORM" + (4 + 8 + len(info)).to_bytes(4, "big") + b"DJVUINFO" + len(info).to_bytes(4, "big") + info)
    for name, boxes in (("a", a), ("b", b)):
        with open(p(name + ".txt"), "w", encoding="utf-8") as f:
            f.write(text(size, boxes))
        run("djvused", p(name + ".djvu"), "-e", f"select 1; set-txt {p(name + '.txt')}", "-s")
    run("djvused", p("b.djvu"), "-e", "select 1; set-rotation 1", "-s")
    run("djvm", "-c", p("book.djvu"), p("a.djvu"), p("b.djvu"), p("c.djvu"))
    with open(p("outline"), "w", encoding="utf-8") as f:
        f.write('(bookmarks ("Erstes Kapitel" "#1" ("Köln" "#1")) ("Zweites Kapitel" "#2") ("Leere Seite" "#3"))')
    run("djvused", p("book.djvu"), "-e", f"set-outline {p('outline')}", "-s")
    shutil.copyfile(p("book.djvu"), os.path.join(OUT, "book.djvu"))

    # Farbfläche und Schrift liegen beide in der Vordergrundebene, die Fläche steht in der Palette nach der Schrift
    img = Image.new("RGB", (1500, 900), "white")
    draw = ImageDraw.Draw(img)
    draw.rectangle((100, 100, 1400, 800), fill=(226, 190, 120))
    for i in range(12):
        draw.text((130, 120 + i * 54), "Feine Schrift auf farbigem Grund " * 2, font=ImageFont.truetype("DejaVuSans.ttf", 30), fill=(20, 20, 20))
    # Ohne Zwischentöne, sonst legt cpaldjvu für jede Kante eine eigene Farbe an
    img = img.quantize(palette=(lambda q: (q.putpalette([255, 255, 255, 20, 20, 20, 226, 190, 120] + [255] * 759), q)[1])(Image.new("P", (1, 1))), dither=0).convert("RGB")
    img.save(p("d.ppm"))
    run("cpaldjvu", "-dpi", "300", "-colors", "3", p("d.ppm"), os.path.join(OUT, "areas.djvu"))
