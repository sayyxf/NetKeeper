#!/usr/bin/env python3
"""Generates NetKeeper launcher and store icons from design/icon-source.png.

The supplied source artwork is a rounded-square app icon with a cyan border.
Android adaptive icons need separate 108dp background and foreground layers, so
this script removes the outer frame, feathers the remaining artwork into a
matching navy background and exports the required densities.

Run from the repository root:
    python3 scripts/generate_icon.py
"""

from __future__ import annotations

import math
import os

from PIL import Image, ImageDraw, ImageFilter

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SOURCE = os.path.join(ROOT, "design", "icon-source.png")
RES = os.path.join(ROOT, "app", "src", "main", "res")
DOCS = os.path.join(ROOT, "docs", "assets")
FASTLANE_IMAGES = os.path.join(ROOT, "fastlane", "metadata", "android", "en-US", "images")

# Adaptive icon layers are 108dp x 108dp. Export at each density bucket.
DENSITIES = {
    "mdpi": 108,
    "hdpi": 162,
    "xhdpi": 216,
    "xxhdpi": 324,
    "xxxhdpi": 432,
}

# Crop inside the source frame (source is 1254 x 1254) and feather the edges.
ART_CROP = (110, 105, 1145, 1125)
ART_TARGET = 300
FEATHER_MARGIN = 85
FEATHER_BLUR = 38


def radial_background(size: int) -> Image.Image:
    """Deep navy radial gradient that blends with the supplied artwork."""
    image = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    pixels = image.load()
    for y in range(size):
        for x in range(size):
            dx = (x - size / 2) / (size / 2)
            dy = (y - size / 2) / (size / 2)
            distance = min(1.0, math.sqrt(dx * dx + dy * dy))
            red = int(4 * (1 - distance) + 1 * distance)
            green = int(24 * (1 - distance) + 5 * distance)
            blue = int(68 * (1 - distance) + 16 * distance)
            pixels[x, y] = (red, green, blue, 255)
    return image


def art_layer(size: int) -> Image.Image:
    """Extracts the central phone/shield/orbit/pulse artwork for the foreground."""
    source = Image.open(SOURCE).convert("RGBA")
    crop = source.crop(ART_CROP)
    width, height = crop.size
    mask = Image.new("L", (width, height), 0)
    draw = ImageDraw.Draw(mask)
    draw.rounded_rectangle(
        (FEATHER_MARGIN, FEATHER_MARGIN, width - FEATHER_MARGIN, height - FEATHER_MARGIN),
        radius=110,
        fill=255,
    )
    mask = mask.filter(ImageFilter.GaussianBlur(FEATHER_BLUR))
    _, _, _, alpha = crop.split()
    crop.putalpha(Image.composite(alpha, Image.new("L", (width, height), 0), mask))

    foreground = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    scale = min(ART_TARGET / width, ART_TARGET / height) * (size / 432.0)
    new_width = max(1, round(width * scale))
    new_height = max(1, round(height * scale))
    artwork = crop.resize((new_width, new_height), Image.LANCZOS)
    foreground.alpha_composite(artwork, ((size - new_width) // 2, (size - new_height) // 2))
    return foreground


def store_icon(size: int) -> Image.Image:
    """Full supplied icon on an opaque navy tile for stores and legacy use."""
    source = Image.open(SOURCE).convert("RGBA")
    canvas = Image.new("RGBA", (size, size), (2, 9, 28, 255))
    canvas.alpha_composite(source.resize((size, size), Image.LANCZOS))
    return canvas.convert("RGB")


def main() -> None:
    background_master = radial_background(432)
    foreground_master = art_layer(432)

    for density, size in DENSITIES.items():
        folder = os.path.join(RES, f"drawable-{density}")
        os.makedirs(folder, exist_ok=True)
        background = background_master.resize((size, size), Image.LANCZOS)
        background.save(os.path.join(folder, "ic_launcher_background.png"), optimize=True)
        foreground_master.resize((size, size), Image.LANCZOS).save(
            os.path.join(folder, "ic_launcher_foreground.png"), optimize=True
        )

    os.makedirs(DOCS, exist_ok=True)
    os.makedirs(FASTLANE_IMAGES, exist_ok=True)
    play_icon = store_icon(512)
    play_icon.save(os.path.join(DOCS, "play-icon-512.png"), optimize=True)
    play_icon.save(os.path.join(FASTLANE_IMAGES, "icon.png"), optimize=True)

    # Standalone preview for documentation and design review.
    preview = Image.new("RGBA", (432 * 3, 432), (34, 35, 40, 255))
    composed = background_master.copy()
    composed.alpha_composite(foreground_master)
    preview.alpha_composite(composed, (0, 0))
    for index, shape in enumerate(("circle", "squircle"), start=1):
        mask = Image.new("L", (432, 432), 0)
        draw = ImageDraw.Draw(mask)
        if shape == "circle":
            draw.ellipse((0, 0, 432, 432), fill=255)
        else:
            draw.rounded_rectangle((0, 0, 432, 432), radius=105, fill=255)
        masked = Image.composite(composed, Image.new("RGBA", (432, 432), (34, 35, 40, 255)), mask)
        preview.alpha_composite(masked, (432 * index, 0))
    preview.save(os.path.join(DOCS, "icon-preview.png"), optimize=True)
    print("Generated adaptive icon layers, play-icon-512.png and icon-preview.png")


if __name__ == "__main__":
    main()
