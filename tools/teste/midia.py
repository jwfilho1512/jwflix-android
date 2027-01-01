#!/usr/bin/env python3
"""Desenha capas inventadas para o servidor de teste. Uso: python3 midia.py PASTA (precisa do Pillow)."""
import importlib.util
import math
import random
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[2]
FONT = ROOT / "app/src/main/res/font/bricolage_800.ttf"
OUT = Path(sys.argv[1]) / "capas"
OUT.mkdir(parents=True, exist_ok=True)

sys.argv = ["servidor.py", str(OUT)]
spec = importlib.util.spec_from_file_location("servidor", Path(__file__).with_name("servidor.py"))
server = importlib.util.module_from_spec(spec)
spec.loader.exec_module(server)

PALETTES = [
    ("#0b2a4a", "#1f7a8c", "#f4d58d"), ("#3b0d11", "#c1292e", "#f6ae2d"), ("#1b1b3a", "#693668", "#f2a07b"),
    ("#12372a", "#436850", "#fbd46d"), ("#2b193d", "#484d8c", "#8fd6e1"), ("#40241a", "#d2691e", "#ffe0a3"),
    ("#102a43", "#d64550", "#ffd9c0"), ("#0f3d3e", "#e2703a", "#f1e9c9"),
]


def rgb(text):
    return tuple(int(text[i:i + 2], 16) for i in (1, 3, 5))


def scene(width, height, seed):
    """Um céu em degradê, um sol e camadas de morros: simples, mas com cor de verdade."""
    rng = random.Random(seed)
    dark, mid, light = (rgb(c) for c in PALETTES[seed % len(PALETTES)])
    image = Image.new("RGB", (width, height))
    draw = ImageDraw.Draw(image)
    for y in range(height):
        t = y / height
        draw.line([(0, y), (width, y)], fill=tuple(int(a + (b - a) * t) for a, b in zip(dark, mid)))
    radius = int(min(width, height) * rng.uniform(0.18, 0.32))
    x, y = int(width * rng.uniform(0.3, 0.7)), int(height * rng.uniform(0.25, 0.45))
    draw.ellipse([x - radius, y - radius, x + radius, y + radius], fill=light)
    for layer in range(4):
        base = height * (0.55 + layer * 0.11)
        wave, phase = rng.uniform(0.6, 2.2), rng.uniform(0, 6)
        tone = tuple(int(m * (0.8 - layer * 0.19) + d * 0.2) for m, d in zip(mid, dark))
        points = [(px, base + math.sin(px / width * math.pi * 2 * wave + phase) * height * 0.05) for px in range(0, width + 8, 8)]
        draw.polygon([*points, (width, height), (0, height)], fill=tone)
    return image, draw, light


def poster(name, path, seed):
    image, draw, light = scene(400, 600, seed)
    font = ImageFont.truetype(str(FONT), 52)
    lines, line = [], ""
    for word in name.split():
        if draw.textlength(f"{line} {word}".strip(), font=font) > 340:
            lines.append(line)
            line = word
        else:
            line = f"{line} {word}".strip()
    lines.append(line)
    top = 560 - len(lines) * 52
    for i, text in enumerate(lines):
        draw.text((30, top + i * 52), text, font=font, fill=light)
    image.save(path, quality=88)


for i, name in enumerate(server.MOVIES):
    poster(name, OUT / f"filme{i}.jpg", i)
for i, name in enumerate(server.SERIES):
    poster(name, OUT / f"serie{i}.jpg", i + 3)
for i in range(4):
    scene(1280, 720, i + 2)[0].save(OUT / f"fundo{i}.jpg", quality=86)
for i, name in enumerate(server.CHANNELS):
    _, mid, light = PALETTES[i % len(PALETTES)]
    logo = Image.new("RGBA", (360, 200), (0, 0, 0, 0))
    pen = ImageDraw.Draw(logo)
    pen.rounded_rectangle([105, 10, 255, 130], 34, fill=rgb(mid))
    pen.polygon([(160, 42), (160, 98), (208, 70)], fill=rgb(light))
    font = ImageFont.truetype(str(FONT), 42)
    pen.text((180, 165), name, font=font, fill=rgb(light), anchor="mm")
    logo.save(OUT / f"canal{i}.png")
print("capas prontas")
