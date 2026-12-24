#!/usr/bin/env python3
"""
Erzeugt alle Symboldateien aus einer einzigen Geometriequelle (dieselbe wie in der Android-App):
packaging/icon/icon.svg, icon-*.png, icon.ico, src/main/resources/icon/, docs/icon.png, packaging/windows/sidebar.bmp

    python3 tools/make_icons.py          benötigt: pip install pillow cairosvg
"""
import io
import os

import cairosvg
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")

BACKGROUND = "#104B4A"
# Ein Blatt, das sich aus einem alten in ein neues Dokument schiebt; Entwurfsraum 108 × 108 wie bei Android
MOTIF = "".join(f'<path fill="{color}" d="{path}"/>' for color, path in [
    ("#317671", "M16,77L44,25L69,24L95,46L86,92L33,91Z"),
    ("#F4B265", "M33,36L59,31L70,64L43,75Q40,76 39,72Z"),
    ("#092F31", "M43,33L64,34L78,48L76,78L44,76Z"),
    ("#FFF7E3", "M43,29L63,30L76,44L74,74L42,72Z"),
    ("#D9BB8A", "M63,30L62,44L76,44Z"),
    ("#15615B", "M47,54L60,54L60,50L68,57L60,64L60,60L47,60Z"),
])


def icon_svg():
    # Sichtbar sind die mittleren 72 × 72 Einheiten, wie auf dem Startbildschirm des Telefons
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="18 18 72 72" width="512" height="512"><defs>'
            f'<clipPath id="c"><rect x="18" y="18" width="72" height="72" rx="16.2"/></clipPath></defs>'
            f'<g clip-path="url(#c)"><rect width="108" height="108" fill="{BACKGROUND}"/>{MOTIF}</g></svg>\n')


def png(svg, w, h):
    return Image.open(io.BytesIO(cairosvg.svg2png(bytestring=svg.encode(), output_width=w, output_height=h))).convert("RGBA")


def main():
    pack, res = os.path.join(ROOT, "packaging", "icon"), os.path.join(ROOT, "src", "main", "resources", "icon")
    svg = icon_svg()
    with open(os.path.join(pack, "icon.svg"), "w", encoding="utf-8", newline="\n") as f:
        f.write(svg)
    images = {n: png(svg, n, n) for n in (16, 24, 32, 48, 64, 128, 256, 512)}
    for n, img in images.items():
        img.save(os.path.join(pack, f"icon-{n}.png"))
        if n in (16, 32, 48, 64, 128, 256):
            img.save(os.path.join(res, f"icon-{n}.png"))
    png(svg, 384, 384).save(os.path.join(ROOT, "docs", "icon.png"))
    sizes = [16, 24, 32, 48, 64, 128, 256]
    images[256].save(os.path.join(pack, "icon.ico"), sizes=[(n, n) for n in sizes], append_images=[images[n] for n in sizes[:-1]])
    # Seitenbild des Windows-Setups (doppelte Auflösung)
    side = (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 164 314"><rect width="164" height="314" fill="{BACKGROUND}"/>'
            f'<g transform="translate(82 130) scale(1.9) translate(-55.5 -58)">{MOTIF}</g></svg>')
    png(side, 328, 628).convert("RGB").save(os.path.join(ROOT, "packaging", "windows", "sidebar.bmp"))


if __name__ == "__main__":
    main()
