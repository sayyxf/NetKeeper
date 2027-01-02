#!/usr/bin/env python3
"""Generates illustrative store/social assets for NetKeeper using Pillow.

These are design mockups, not device screenshots. Run from the repository root:

    python3 scripts/generate_assets.py

Outputs:
  docs/assets/play-icon-512.png (same supplied icon as scripts/generate_icon.py)
  docs/assets/social-preview.png
  docs/assets/feature-graphic-1024x500.png
  docs/assets/screenshots/{home,logs,history,settings,shield}.png
  docs/assets/screenshots/home.gif
  fastlane/metadata/android/en-US/images/... (copies for F-Droid/IzzyOnDroid)
"""

from __future__ import annotations

import math
import os
import shutil

from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "docs", "assets")
SHOTS = os.path.join(ASSETS, "screenshots")
FASTLANE_IMAGES = os.path.join(ROOT, "fastlane", "metadata", "android", "en-US", "images")

BG = (8, 11, 18)
BG2 = (13, 22, 36)
CARD = (18, 28, 42)
CARD_BORDER = (46, 77, 99)
CYAN = (125, 231, 255)
BLUE = (154, 183, 255)
GREEN = (159, 230, 176)
ORANGE = (255, 184, 107)
TEXT = (233, 241, 250)
MUTED = (180, 194, 210)
DIM = (133, 150, 170)


def font(size: int) -> ImageFont.FreeTypeFont | ImageFont.ImageFont:
    return ImageFont.load_default(size=size)


def vertical_gradient(width: int, height: int, top: tuple[int, int, int], bottom: tuple[int, int, int]) -> Image.Image:
    image = Image.new("RGB", (width, height), top)
    draw = ImageDraw.Draw(image)
    for y in range(height):
        t = y / max(1, height - 1)
        color = tuple(int(top[i] + (bottom[i] - top[i]) * t) for i in range(3))
        draw.line([(0, y), (width, y)], fill=color)
    return image


def glow(size: tuple[int, int], center: tuple[int, int], radius: int, color: tuple[int, int, int], alpha: int) -> Image.Image:
    layer = Image.new("RGBA", size, (0, 0, 0, 0))
    draw = ImageDraw.Draw(layer)
    steps = 24
    for step in range(steps, 0, -1):
        r = int(radius * step / steps)
        a = int(alpha * (1 - step / steps) ** 2)
        draw.ellipse([center[0] - r, center[1] - r, center[0] + r, center[1] + r], fill=color + (a,))
    return layer


def rounded(draw: ImageDraw.ImageDraw, box: tuple[int, int, int, int], radius: int, fill, outline=None, width: int = 2):
    draw.rounded_rectangle(box, radius=radius, fill=fill, outline=outline, width=width)


def mix(c1: tuple[int, int, int], c2: tuple[int, int, int], t: float) -> tuple[int, int, int]:
    return tuple(int(round(c1[i] + (c2[i] - c1[i]) * t)) for i in range(3))


MASCOT_COLORS = {
    "ready": (125, 231, 255),
    "happy": (101, 230, 176),
    "calm": (111, 216, 240),
    "tired": (255, 209, 102),
    "worried": (255, 180, 92),
    "determined": (255, 159, 90),
    "protected": (255, 168, 92),
}


def star_points(cx: float, cy: float, radius: float) -> list[tuple[float, float]]:
    inner = radius * 0.28
    return [
        (cx, cy - radius),
        (cx + inner, cy - inner),
        (cx + radius, cy),
        (cx + inner, cy + inner),
        (cx, cy + radius),
        (cx - inner, cy + inner),
        (cx - radius, cy),
        (cx - inner, cy - inner),
    ]


def mascot_layer(size: int, mood: str = "happy", pulse: float = 0.4, blink: float = 0.0, orbit: float = 0.0) -> Image.Image:
    """Anti-aliased RGBA mascot matching the in-app Compose Canvas drawing."""
    ss = 4
    px = int(size * ss)
    body = MASCOT_COLORS.get(mood, MASCOT_COLORS["happy"])
    ink = (11, 21, 32)
    accent = CYAN
    layer = Image.new("RGBA", (px, px), (0, 0, 0, 0))
    draw = ImageDraw.Draw(layer)
    u = px / 100.0
    cx = cy = px / 2.0

    def pt(x: float, y: float) -> tuple[float, float]:
        return (cx + x * u, cy + y * u)

    def box(x0: float, y0: float, x1: float, y1: float) -> list[float]:
        return [cx + x0 * u, cy + y0 * u, cx + x1 * u, cy + y1 * u]

    def rgba(c: tuple[int, int, int], a: int) -> tuple[int, int, int, int]:
        return (c[0], c[1], c[2], a)

    # Aura rings.
    draw.ellipse(box(-47, -47, 47, 47), fill=rgba(body, 24))
    draw.ellipse(box(-(39 + pulse * 2), -(39 + pulse * 2), 39 + pulse * 2, 39 + pulse * 2), fill=rgba(body, 46))
    ring_color = accent if mood == "protected" else body
    draw.ellipse(box(-(38 + pulse * 3), -(38 + pulse * 3), 38 + pulse * 3, 38 + pulse * 3), outline=rgba(ring_color, 95), width=max(2, int(1.8 * u)))

    # Dashed rotating protection bubble.
    if mood == "protected":
        r = 45 * u
        for step in range(24):
            start = (orbit + step * 15) % 360
            draw.arc([cx - r, cy - r, cx + r, cy + r], start=start, end=start + 8, fill=rgba(accent, 220), width=max(2, int(2.2 * u)))

    # Orbiting relay dots for reconnect / protection.
    if mood in ("determined", "protected"):
        dot_color = accent if mood == "protected" else body
        for offset in (0, 180):
            angle = math.radians(orbit + offset)
            dx = cx + math.cos(angle) * 43 * u
            dy = cy + math.sin(angle) * 43 * u
            rr = 3 * u
            draw.ellipse([dx - rr, dy - rr, dx + rr, dy + rr], fill=rgba(dot_color, 235))
            rr2 = 1.2 * u
            draw.ellipse([dx - rr2, dy - rr2, dx + rr2, dy + rr2], fill=(255, 255, 255, 220))

    # Headset pods.
    pod = mix(body, (11, 21, 32), 0.28)
    pod_light = mix(body, (255, 255, 255), 0.45)
    for pod_x in (-34, 34):
        draw.ellipse(box(pod_x - 7.5, 1 - 7.5, pod_x + 7.5, 1 + 7.5), fill=rgba(pod, 255))
        draw.ellipse(box(pod_x - 3, 1 - 3, pod_x + 3, 1 + 3), fill=rgba(pod_light, 255))

    # Antenna and signal arcs.
    draw.line([pt(0, -29), pt(0, -40)], fill=rgba(mix(body, ink, 0.35), 255), width=max(2, int(3.2 * u)))
    antenna_color = accent if mood == "protected" else body
    if mood != "protected":
        for radius in (9.5, 14.5):
            r = radius * u
            draw.arc(
                [cx - r, cy - 43 * u - r, cx + r, cy - 43 * u + r],
                start=-62,
                end=-10,
                fill=rgba(body, 130),
                width=max(2, int(1.6 * u)),
            )
    glow_r = (9 + pulse * 2) * u
    ax, ay = pt(0, -43)
    draw.ellipse([ax - glow_r, ay - glow_r, ax + glow_r, ay + glow_r], fill=rgba(antenna_color, int(95 + pulse * 45)))
    ball_r = 4.6 * u
    draw.ellipse([ax - ball_r, ay - ball_r, ax + ball_r, ay + ball_r], fill=rgba(mix(antenna_color, (255, 255, 255), 0.35), 255))
    hl_r = 1.5 * u
    hx, hy = pt(-1.2, -44.3)
    draw.ellipse([hx - hl_r, hy - hl_r, hx + hl_r, hy + hl_r], fill=(255, 255, 255, 195))

    # Capsule body with vertical gradient and outline.
    bx0, by0 = pt(-31, -32)
    bx1, by1 = pt(31, 32)
    bw = int(round(bx1 - bx0))
    bh = int(round(by1 - by0))
    body_mask = Image.new("L", (px, px), 0)
    ImageDraw.Draw(body_mask).rounded_rectangle([bx0, by0, bx1, by1], radius=25 * u, fill=255)
    grad = Image.new("RGBA", (px, px), (0, 0, 0, 0))
    gd = ImageDraw.Draw(grad)
    top_color = mix(body, (255, 255, 255), 0.25)
    for row in range(bh + 1):
        t = row / max(1, bh)
        color = mix(top_color, body, min(1.0, t * 2.2)) if t < 0.45 else mix(body, mix(body, ink, 0.35), (t - 0.45) / 0.55)
        gd.line([(bx0, by0 + row), (bx1, by0 + row)], fill=rgba(color, 255))
    layer.paste(grad, (0, 0), body_mask)
    draw = ImageDraw.Draw(layer)
    draw.rounded_rectangle([bx0, by0, bx1, by1], radius=25 * u, outline=rgba((7, 16, 24), 155), width=max(2, int(2.2 * u)))
    # Soft lower inner shadow.
    draw.rounded_rectangle(box(-27, 12, 27, 30), radius=15 * u, fill=rgba((11, 21, 32), 26))
    # Rotated gloss highlight.
    gloss = Image.new("RGBA", (px, px), (0, 0, 0, 0))
    gdr = ImageDraw.Draw(gloss)
    gx0, gy0 = pt(-23, -26)
    gx1, gy1 = pt(-7, -19)
    gdr.ellipse([gx0, gy0, gx1, gy1], fill=(255, 255, 255, 76))
    gloss = gloss.rotate(20, resample=Image.BICUBIC, center=pt(-15, -22))
    layer = Image.alpha_composite(layer, gloss)
    draw = ImageDraw.Draw(layer)

    # Cheeks.
    for cheek_x in (-20, 20):
        draw.ellipse(box(cheek_x - 5, 4, cheek_x + 5, 9.5), fill=rgba((255, 122, 154), 72))

    # Eyebrows.
    if mood == "worried":
        draw.line([pt(-21, -15), pt(-8, -19)], fill=ink, width=max(2, int(2.4 * u)))
        draw.line([pt(21, -15), pt(8, -19)], fill=ink, width=max(2, int(2.4 * u)))
    elif mood == "determined":
        draw.line([pt(-21, -20), pt(-8, -15)], fill=ink, width=max(2, int(2.4 * u)))
        draw.line([pt(21, -20), pt(8, -15)], fill=ink, width=max(2, int(2.4 * u)))

    # Eyes.
    eye_height_factor = {"tired": 0.55, "worried": 1.12}.get(mood, 1.0)
    open_eyes = mood != "protected"
    if open_eyes:
        eye_height_factor *= 1.0 - blink * 0.92
    closed = (not open_eyes) or eye_height_factor < 0.22
    if closed:
        for ex in (-13, 13):
            r = 6.5 * u
            ey = -6 * u
            draw.arc([cx + ex * u - r, cy + ey - r * 0.75, cx + ex * u + r, cy + ey + r * 0.85], start=0, end=180, fill=ink, width=max(2, int(2.6 * u)))
    else:
        eye_h = 17 * eye_height_factor
        base_pupil = {"happy": 4.8, "worried": 3.4, "determined": 4.0}.get(mood, 4.2)
        pupil_r = max(1.4, min(base_pupil, (eye_h - 2) * 0.44))
        pupil_dy = {"tired": 1.2, "worried": 0.6}.get(mood, 0.0)
        for ex in (-13, 13):
            draw.ellipse(box(ex - 7, -6 - eye_h / 2, ex + 7, -6 + eye_h / 2), fill=(247, 251, 255, 255))
            draw.ellipse(box(ex - 7, -6 - eye_h / 2, ex + 7, -6 + eye_h / 2), outline=rgba((7, 16, 24), 76), width=max(2, int(1.2 * u)))
            if eye_h > 5.5:
                pcx, pcy = pt(ex, -6 + pupil_dy)
                pr = pupil_r * u
                draw.ellipse([pcx - pr, pcy - pr, pcx + pr, pcy + pr], fill=ink)
                hr = 1.35 * u
                hx2, hy2 = pt(ex - 1.4, -6 + pupil_dy - 1.5)
                draw.ellipse([hx2 - hr, hy2 - hr, hx2 + hr, hy2 + hr], fill=(255, 255, 255, 242))
                if mood == "happy":
                    sr = 0.7 * u
                    sx, sy = pt(ex + 1.2, -6 + pupil_dy + 1.1)
                    draw.ellipse([sx - sr, sy - sr, sx + sr, sy + sr], fill=(255, 255, 255, 204))
            if mood == "tired":
                lid_y = -6 - eye_h / 2 + 1.2
                draw.line([pt(ex - 6.6, lid_y), pt(ex + 6.6, lid_y)], fill=rgba(ink, 165), width=max(2, int(2.2 * u)))

    # Mouth.
    stroke = max(2, int(2.8 * u))
    if mood == "happy":
        mouth_layer = Image.new("RGBA", (px, px), (0, 0, 0, 0))
        md = ImageDraw.Draw(mouth_layer)
        md.pieslice(box(-11, 7, 11, 23), start=0, end=180, fill=ink)
        mask = Image.new("L", (px, px), 0)
        ImageDraw.Draw(mask).pieslice(box(-11, 7, 11, 23), start=0, end=180, fill=255)
        tongue = Image.new("RGBA", (px, px), (0, 0, 0, 0))
        ImageDraw.Draw(tongue).ellipse(box(-6, 15, 6, 24), fill=rgba((255, 143, 163), 255))
        mouth_layer = Image.alpha_composite(mouth_layer, Image.composite(tongue, Image.new("RGBA", (px, px), (0, 0, 0, 0)), mask))
        layer = Image.alpha_composite(layer, mouth_layer)
        draw = ImageDraw.Draw(layer)
    elif mood in ("calm", "ready"):
        draw.arc(box(-9, 8, 9, 21), start=20, end=160, fill=ink, width=stroke)
    elif mood == "tired":
        points = []
        for i in range(25):
            t = i / 24.0
            x = -8 + 16 * t
            y = 14 + 2.5 * math.sin((t - 0.5) * 2 * math.pi)
            points.append(pt(x, y))
        draw.line(points, fill=ink, width=max(2, int(2.6 * u)), joint="curve")
    elif mood == "worried":
        draw.arc(box(-8, 8, 8, 21), start=200, end=340, fill=ink, width=max(2, int(2.6 * u)))
    elif mood == "determined":
        draw.line([pt(-6, 15), pt(6, 15)], fill=ink, width=stroke)
    elif mood == "protected":
        draw.ellipse(box(-3.2, 11.5, 3.2, 18.5), fill=ink)

    # Mood extras.
    if mood == "happy":
        for index, (sx, sy, radius) in enumerate([(-38, -30, 5.5), (39, -24, 4.2), (33, 27, 3.4)]):
            alpha = int((205 + pulse * 45) * (1.0 if index == 0 else 0.85))
            draw.polygon(star_points(*pt(sx, sy), radius * u), fill=(255, 255, 255, min(255, alpha)))
    elif mood == "worried":
        dx, dy = pt(27, -21 - pulse * 1.5)
        drop = [
            (dx, dy - 7 * u),
            (dx + 4.8 * u, dy - 0.6 * u),
            (dx + 3.4 * u, dy + 4.4 * u),
            (dx, dy + 5 * u),
            (dx - 3.4 * u, dy + 4.4 * u),
            (dx - 4.8 * u, dy - 0.6 * u),
        ]
        draw.polygon(drop, fill=(154, 223, 255, 240))
        hr = 1.2 * u
        hx3, hy3 = pt(25.6, -19.5 - pulse * 1.5)
        draw.ellipse([hx3 - hr, hy3 - hr, hx3 + hr, hy3 + hr], fill=(255, 255, 255, 205))
    elif mood == "protected":
        bx, by = 31, 24
        shield = [
            pt(bx, by - 8),
            pt(bx + 7, by - 5),
            pt(bx + 7, by + 1),
            pt(bx + 4.5, by + 5.5),
            pt(bx, by + 8),
            pt(bx - 4.5, by + 5.5),
            pt(bx - 7, by + 1),
            pt(bx - 7, by - 5),
        ]
        draw.polygon(shield, fill=accent + (255,))
        draw.line(shield + [shield[0]], fill=rgba((7, 16, 24), 140), width=max(2, int(1.4 * u)))
        draw.line([pt(bx - 3.2, by), pt(bx - 0.8, by + 2.6), pt(bx + 3.8, by - 2.6)], fill=(7, 16, 24, 255), width=max(2, int(2 * u)), joint="curve")

    layer = layer.resize((int(px / ss), int(px / ss)), Image.LANCZOS)
    return layer


def paste_mascot(image: Image.Image, center: tuple[int, int], size: int, mood: str = "happy", pulse: float = 0.4, blink: float = 0.0, orbit: float = 0.0) -> Image.Image:
    sprite = mascot_layer(size, mood=mood, pulse=pulse, blink=blink, orbit=orbit)
    dest = (int(center[0] - sprite.width / 2), int(center[1] - sprite.height / 2))
    layer = Image.new("RGBA", image.size, (0, 0, 0, 0))
    layer.paste(sprite, dest, sprite)
    return Image.alpha_composite(image.convert("RGBA"), layer).convert("RGB")


def text_size(draw: ImageDraw.ImageDraw, text: str, fnt) -> tuple[int, int]:
    box = draw.textbbox((0, 0), text, font=fnt)
    return box[2] - box[0], box[3] - box[1]


def draw_sparkline(draw: ImageDraw.ImageDraw, box: tuple[int, int, int, int], values: list[float], color=CYAN, fill_color=(20, 60, 78)):
    x0, y0, x1, y1 = box
    if len(values) < 2:
        return
    lo, hi = min(values), max(values)
    span = max(1.0, hi - lo)
    points = []
    for index, value in enumerate(values):
        x = x0 + (x1 - x0) * index / (len(values) - 1)
        y = y1 - (y1 - y0) * (value - lo) / span
        points.append((x, y))
    polygon = [(x0, y1)] + points + [(x1, y1)]
    draw.polygon(polygon, fill=fill_color)
    draw.line(points, fill=color, width=4, joint="curve")


def brand_header(draw: ImageDraw.ImageDraw, x: int, y: int, scale: float = 1.0):
    r = int(28 * scale)
    draw.ellipse([x, y, x + 2 * r, y + 2 * r], outline=CYAN, width=max(2, int(4 * scale)))
    draw.ellipse([x + r // 2, y + r // 2, x + r + r // 2, y + r + r // 2], fill=CYAN)
    draw.text((x + 2 * r + int(18 * scale), y - int(2 * scale)), "NETKEEPER", font=font(int(34 * scale)), fill=TEXT)
    draw.text((x + 2 * r + int(18 * scale), y + int(34 * scale)), "NETWORK KEEP-ALIVE", font=font(int(17 * scale)), fill=DIM)


def status_bar(draw: ImageDraw.ImageDraw, width: int):
    draw.text((64, 34), "9:41", font=font(30), fill=TEXT)
    # signal bars
    bx = width - 220
    for i in range(4):
        h = 10 + i * 7
        draw.rounded_rectangle([bx + i * 14, 64 - h, bx + i * 14 + 9, 64], radius=2, fill=TEXT)
    # battery
    draw.rounded_rectangle([width - 130, 38, width - 64, 64], radius=6, outline=TEXT, width=2)
    draw.rounded_rectangle([width - 124, 44, width - 82, 58], radius=3, fill=GREEN)


def nav_bar(draw: ImageDraw.ImageDraw, width: int, height: int, selected: str):
    top = height - 170
    draw.rectangle([0, top, width, height], fill=(13, 19, 29))
    tabs = [("Home", "home"), ("Logs", "logs"), ("History", "history"), ("Shield", "shield"), ("Settings", "settings")]
    cell = width / len(tabs)
    for index, (label, key) in enumerate(tabs):
        cx = int(cell * (index + 0.5))
        active = key == selected
        color = CYAN if active else DIM
        cy = top + 55
        if active:
            draw.rounded_rectangle([cx - 58, top + 18, cx + 58, top + 94], radius=38, fill=(24, 50, 64))
        if key == "home":
            draw.polygon([(cx, cy - 22), (cx - 24, cy), (cx - 18, cy), (cx - 18, cy + 20), (cx + 18, cy + 20), (cx + 18, cy), (cx + 24, cy)], fill=color)
        elif key == "logs":
            for i in range(3):
                draw.rounded_rectangle([cx - 22, cy - 18 + i * 14, cx + 22 - i * 7, cy - 11 + i * 14], radius=3, fill=color)
        elif key == "history":
            draw.ellipse([cx - 22, cy - 20, cx + 22, cy + 24], outline=color, width=4)
            draw.line([(cx, cy - 12), (cx, cy + 2), (cx + 12, cy + 9)], fill=color, width=4)
        elif key == "shield":
            shield = [
                (cx, cy - 24),
                (cx + 21, cy - 16),
                (cx + 21, cy + 4),
                (cx + 13, cy + 18),
                (cx, cy + 25),
                (cx - 13, cy + 18),
                (cx - 21, cy + 4),
                (cx - 21, cy - 16),
            ]
            draw.polygon(shield, outline=color, fill=(20, 44, 58) if active else None)
            draw.line(shield + [shield[0]], fill=color, width=4, joint="curve")
            draw.line([(cx - 9, cy + 1), (cx - 2, cy + 9), (cx + 11, cy - 7)], fill=color, width=4, joint="curve")
        else:
            draw.ellipse([cx - 21, cy - 19, cx + 21, cy + 23], outline=color, width=4)
            draw.ellipse([cx - 8, cy - 6, cx + 8, cy + 10], outline=color, width=4)
        w, _ = text_size(draw, label, font(20))
        draw.text((cx - w // 2, top + 108), label, font=font(20), fill=color)


def toggles(draw: ImageDraw.ImageDraw, x: int, y: int, on: bool = True):
    track = CYAN if on else (52, 67, 84)
    draw.rounded_rectangle([x, y, x + 92, y + 48], radius=24, fill=track)
    knob_x = x + 50 if on else x + 6
    draw.ellipse([knob_x, y + 6, knob_x + 36, y + 42], fill=(8, 11, 18) if on else (170, 184, 200))


def chip(draw: ImageDraw.ImageDraw, x: int, y: int, label: str, selected: bool = False, size: int = 22) -> int:
    fnt = font(size)
    w, h = text_size(draw, label, fnt)
    pad_x, pad_y = 22, 12
    box = [x, y, x + w + pad_x * 2, y + h + pad_y * 2]
    if selected:
        draw.rounded_rectangle(box, radius=18, fill=(24, 74, 92), outline=CYAN, width=2)
        draw.text((x + pad_x, y + pad_y - 2), label, font=fnt, fill=TEXT)
    else:
        draw.rounded_rectangle(box, radius=18, fill=(17, 27, 41), outline=(58, 75, 94), width=2)
        draw.text((x + pad_x, y + pad_y - 2), label, font=fnt, fill=MUTED)
    return box[2] + 14


def card(draw: ImageDraw.ImageDraw, box: tuple[int, int, int, int], radius: int = 34):
    rounded(draw, box, radius, fill=CARD, outline=CARD_BORDER, width=2)


def wrap_text(draw: ImageDraw.ImageDraw, text: str, fnt, max_width: int) -> list[str]:
    words = text.split(" ")
    lines, current = [], ""
    for word in words:
        candidate = f"{current} {word}".strip()
        w, _ = text_size(draw, candidate, fnt)
        if w <= max_width or not current:
            current = candidate
        else:
            lines.append(current)
            current = word
    if current:
        lines.append(current)
    return lines


def render_icon() -> Image.Image:
    source = Image.open(os.path.join(ROOT, "design", "icon-source.png")).convert("RGBA")
    canvas = Image.new("RGBA", (512, 512), (2, 9, 28, 255))
    canvas.alpha_composite(source.resize((512, 512), Image.LANCZOS))
    return canvas.convert("RGB")


def render_banner(width: int, height: int, compact: bool = False) -> Image.Image:
    image = vertical_gradient(width, height, (5, 8, 14), (12, 24, 42))
    image = Image.alpha_composite(image.convert("RGBA"), glow((width, height), (int(width * 0.82), int(height * 0.3)), int(width * 0.38), CYAN, 90)).convert("RGBA")
    image = Image.alpha_composite(image, glow((width, height), (int(width * 0.15), int(height * 0.9)), int(width * 0.3), BLUE, 70)).convert("RGB")
    draw = ImageDraw.Draw(image)

    # constellation / network dots on the right
    import random

    rng = random.Random(7)
    nodes = [(rng.randint(int(width * 0.62), width - 40), rng.randint(40, height - 40)) for _ in range(16)]
    for i, a in enumerate(nodes):
        for b in nodes[i + 1:]:
            if math.dist(a, b) < width * 0.16:
                draw.line([a, b], fill=(38, 92, 116), width=1)
    for (x, y) in nodes:
        r = rng.choice([3, 4, 5])
        draw.ellipse([x - r, y - r, x + r, y + r], fill=CYAN)

    left = 70 if not compact else 54
    tag_y = 74 if not compact else 50
    pill_font = font(22 if not compact else 18)
    label = "NETWORK KEEP-ALIVE MONITOR"
    lw, lh = text_size(draw, label, pill_font)
    draw.rounded_rectangle([left, tag_y, left + lw + 44, tag_y + lh + 26], radius=(lh + 26) // 2, fill=(15, 44, 60), outline=CYAN, width=2)
    draw.text((left + 22, tag_y + 10), label, font=pill_font, fill=CYAN)

    title_size = 132 if not compact else 104
    title_y = tag_y + (lh + 26) + 34
    draw.text((left, title_y), "NetKeeper", font=font(title_size), fill=TEXT, stroke_width=2, stroke_fill=TEXT)

    subtitle_size = 36 if not compact else 28
    sub_y = title_y + title_size + 18
    draw.text((left, sub_y), "Stay connected. Stay in control.", font=font(subtitle_size), fill=CYAN)

    desc = "Private HTTPS monitor with keep-alive, a 5-minute Outage guard, built-in DNS ad blocker and session health insights."
    desc_font = font(24 if not compact else 19)
    y = sub_y + subtitle_size + 24
    for line in wrap_text(draw, desc, desc_font, int(width * (0.52 if not compact else 0.56))):
        draw.text((left, y), line, font=desc_font, fill=MUTED)
        y += int((24 if not compact else 19) * 1.45)

    chips = [
        "Built-in DNS ad blocker",
        "5-min outage guard",
        "Health dashboard",
        "Tamil + English UI",
    ]
    if compact:
        chips = ["DNS ad blocker", "Outage guard", "Health dashboard", "Tamil + English"]
    cx, cy = left, height - (200 if not compact else 118)
    for item in chips:
        fnt = font(21 if not compact else 18)
        w, h = text_size(draw, item, fnt)
        if cx + w + 48 > width - (40 if compact else 500):
            cx = left
            cy += h + 30
        draw.rounded_rectangle([cx, cy, cx + w + 40, cy + h + 22], radius=20, fill=(16, 33, 49), outline=(48, 92, 112), width=2)
        draw.text((cx + 20, cy + 9), item, font=fnt, fill=MUTED)
        cx += w + 54

    draw.text((left, height - (56 if not compact else 40)), "v2.5.0  ·  Open source (MIT)  ·  No ads, no trackers", font=font(20 if not compact else 16), fill=DIM)

    if not compact:
        # stylised floating dashboard card on the right
        cw, ch = 360, 440
        px, py = width - cw - 78, height // 2 - ch // 2
        panel = Image.new("RGBA", (width, height), (0, 0, 0, 0))
        pd = ImageDraw.Draw(panel)
        pd.rounded_rectangle([px, py, px + cw, py + ch], radius=42, fill=(13, 24, 38, 235), outline=(70, 150, 180, 220), width=3)
        pd.ellipse([px + 34, py + 34, px + 76, py + 76], outline=CYAN + (255,), width=4)
        pd.text((px + 92, py + 40), "NETKEEPER", font=font(24), fill=TEXT + (255,))
        pd.text((px + 34, py + 104), "CONNECTED", font=font(36), fill=TEXT + (255,))
        pd.text((px + 34, py + 152), "Outage guard armed · score 96", font=font(20), fill=MUTED + (255,))
        pd.text((px + 34, py + 182), "DNS ad block on · 1,248 blocked", font=font(18), fill=CYAN + (255,))
        pd.text((px + 34, py + 216), "42 ms", font=font(62), fill=CYAN + (255,))
        pd.text((px + 34, py + 300), "LATENCY TREND", font=font(18), fill=DIM + (255,))
        points = [(px + 34 + i * 15, py + 404 - int(v)) for i, v in enumerate([8, 18, 12, 26, 20, 34, 28, 40, 30, 46, 38, 52, 44, 58, 50, 62, 54, 66, 58, 64])]
        pd.line(points, fill=CYAN + (255,), width=4, joint="curve")
        for i in range(20):
            x = points[i][0]
            pd.ellipse([x - 3, py + 418, x + 3, py + 424], fill=(40, 80, 100, 255))
        image = Image.alpha_composite(image.convert("RGBA"), panel).convert("RGB")
        image = paste_mascot(image, (px + cw - 68, py + 64), 112, mood="happy", pulse=0.55)

    return image


def base_screen(title: str, subtitle: str | None = None) -> tuple[Image.Image, ImageDraw.ImageDraw]:
    width, height = 1080, 2160
    image = vertical_gradient(width, height, BG, (11, 19, 31))
    draw = ImageDraw.Draw(image)
    status_bar(draw, width)
    brand_header(draw, 64, 116)
    draw.text((64, 212), title, font=font(54), fill=TEXT, stroke_width=1, stroke_fill=TEXT)
    if subtitle:
        y = 286
        for line in wrap_text(draw, subtitle, font(25), width - 128):
            draw.text((64, y), line, font=font(25), fill=MUTED)
            y += 36
    return image, draw


def finish_screen(image: Image.Image, selected: str, caption: str) -> Image.Image:
    draw = ImageDraw.Draw(image)
    nav_bar(draw, 1080, 2160, selected)
    draw.text((64, 2160 - 194), caption, font=font(17), fill=DIM)
    return image


def render_home() -> Image.Image:
    image = vertical_gradient(1080, 2160, BG, (11, 19, 31))
    draw = ImageDraw.Draw(image)
    status_bar(draw, 1080)
    brand_header(draw, 64, 100)
    draw.text((64, 196), "Stay connected.", font=font(56), fill=TEXT, stroke_width=1, stroke_fill=TEXT)
    draw.text((64, 262), "Stay in control.", font=font(56), fill=TEXT, stroke_width=1, stroke_fill=TEXT)

    # mascot
    image = paste_mascot(image, (160, 416), 192, mood="happy", pulse=0.55)
    draw = ImageDraw.Draw(image)
    draw.text((280, 374), "Network is feeling great", font=font(35), fill=TEXT, stroke_width=1, stroke_fill=TEXT)
    draw.text((280, 428), "Low jitter · healthy reachability", font=font(24), fill=MUTED)

    # keep-alive card
    top = 538
    card(draw, (64, top, 1016, top + 190), 40)
    draw.rounded_rectangle([100, top + 44, 204, top + 148], radius=30, fill=(24, 62, 84), outline=CYAN, width=2)
    draw.ellipse([132, top + 76, 172, top + 116], fill=CYAN)
    draw.text((236, top + 42), "KEEP-ALIVE ACTIVE", font=font(34), fill=CYAN)
    draw.text((236, top + 92), "Background service is monitoring", font=font(25), fill=MUTED)
    toggles(draw, 868, top + 72, on=True)

    # current session card
    sy = 752
    card(draw, (64, sy, 1016, sy + 712), 40)
    draw.text((100, sy + 34), "CURRENT SESSION", font=font(23), fill=CYAN)
    right = "HTTP REACHABILITY"
    rw, _ = text_size(draw, right, font(20))
    draw.text((976 - rw, sy + 36), right, font=font(20), fill=DIM)
    draw.text((100, sy + 80), "CONNECTED", font=font(46), fill=GREEN, stroke_width=1, stroke_fill=GREEN)
    draw.text((100, sy + 138), "Last outage recovered in 2m 10s · session kept", font=font(20), fill=ORANGE)
    draw.text((100, sy + 174), "Wi-Fi · Validated · Quality score 96/100", font=font(25), fill=MUTED)
    draw.text((100, sy + 212), "Monitoring for 12m 30s · Next probe in 0m 8s", font=font(21), fill=DIM)

    metrics = [("LATENCY", "42 ms"), ("LOSS", "0%"), ("JITTER", "3 ms")]
    for i, (label, value) in enumerate(metrics):
        mx = 100 + i * 300
        draw.text((mx, sy + 264), label, font=font(19), fill=DIM)
        draw.text((mx, sy + 292), value, font=font(38), fill=TEXT, stroke_width=1, stroke_fill=TEXT)
    draw.text((100, sy + 352), "DNS 12 · TCP 18 · TLS 9 · TTFB 3 ms", font=font(21), fill=MUTED)

    draw.text((100, sy + 406), "LATENCY TREND · LAST 24 SAMPLES", font=font(19), fill=DIM)
    chart = (100, sy + 442, 976, sy + 616)
    for gy in range(chart[1], chart[3] + 1, 44):
        draw.line([(chart[0], gy), (chart[2], gy)], fill=(31, 48, 64), width=1)
    values = [38, 46, 42, 55, 48, 60, 52, 47, 58, 63, 51, 44, 49, 56, 45, 41, 52, 48, 43, 39, 44, 42, 38, 42]
    draw_sparkline(draw, chart, values)

    draw.text((100, sy + 642), "Primary target: REACHABLE · Session loss: 0% · HTTP timing is not ICMP ping.", font=font(19), fill=DIM)

    # info cards row 1
    iy = 1490
    for i, (label, value) in enumerate([("Target", "gstatic.com"), ("Method", "HEAD")]):
        x0 = 64 + i * 486
        card(draw, (x0, iy, x0 + 466, iy + 130), 32)
        draw.text((x0 + 30, iy + 24), label, font=font(23), fill=TEXT)
        draw.text((x0 + 30, iy + 64), value, font=font(30), fill=MUTED)
    # info cards row 2
    iy2 = 1644
    for i, (label, value) in enumerate([("Response bytes", "0 B"), ("Samples", "128")]):
        x0 = 64 + i * 486
        card(draw, (x0, iy2, x0 + 466, iy2 + 130), 32)
        draw.text((x0 + 30, iy2 + 24), label, font=font(23), fill=TEXT)
        draw.text((x0 + 30, iy2 + 64), value, font=font(30), fill=MUTED)

    # target checks
    ty = 1800
    card(draw, (64, ty, 1016, ty + 108), 30)
    draw.text((100, ty + 18), "TARGET CHECKS", font=font(19), fill=CYAN)
    draw.text((100, ty + 48), "connectivitycheck.gstatic.com · OK · 42 ms", font=font(21), fill=GREEN)
    tx = 560
    draw.text((tx, ty + 48), "www.cloudflare.com · OK · 48 ms", font=font(21), fill=GREEN)

    return finish_screen(image, "home", "Illustrative mockup · actual UI may vary")


def render_logs() -> Image.Image:
    image, draw = base_screen("Connection logs")
    y = 292
    actions = ["Share", "Copy", "Export", "Clear"]
    ax = 64
    for action in actions:
        w, _ = text_size(draw, action, font(26))
        draw.text((ax, y), action, font=font(26), fill=CYAN)
        ax += w + 58
    # search
    sy = y + 62
    rounded(draw, (64, sy, 1016, sy + 84), 24, fill=(14, 23, 36), outline=(52, 71, 92), width=2)
    draw.ellipse([96, sy + 26, 122, sy + 52], outline=MUTED, width=3)
    draw.line([(118, sy + 48), (132, sy + 62)], fill=MUTED, width=3)
    draw.text((148, sy + 24), "Search logs", font=font(26), fill=DIM)

    # chips
    cy = sy + 120
    cx = 64
    for label, selected in [("All", True), ("Probes", False), ("Network", False), ("Events", False)]:
        cx = chip(draw, cx, cy, label, selected, size=24)

    entries = [
        ("01-02 14:05:31", "CONNECTED", "HEAD https://connectivitycheck.gstatic.com/generate_204 · 42 ms · rolling loss 0% · jitter 3ms · score 100"),
        ("01-02 14:05:26", "ADBLOCK", "Blocked ads.example.net (DNS sinkhole)"),
        ("01-02 14:05:18", "NETWORK", "Wi-Fi available"),
        ("01-02 14:05:10", "PORTAL", "Redirect to a different host/scheme detected - captive portal sign-in may be required"),
        ("01-02 14:04:59", "RECOVERY", "Manual network revalidation started"),
        ("01-02 14:04:50", "STATS", "Session counters reset"),
        ("01-02 14:04:40", "CONNECTED", "HEAD https://www.cloudflare.com/cdn-cgi/trace · 48 ms · rolling loss 0% · jitter 4ms · score 97"),
        ("01-02 14:04:31", "NETWORK", "Mobile data available"),
    ]
    ey = cy + 92
    for stamp, kind, message in entries:
        lines = wrap_text(draw, message, font(23), 836)
        card_h = 92 + len(lines) * 34
        card(draw, (64, ey, 1016, ey + card_h), 28)
        draw.text((98, ey + 20), stamp, font=font(21), fill=DIM)
        kw, _ = text_size(draw, kind, font(21))
        tag_color = GREEN if kind == "CONNECTED" else (ORANGE if kind == "PORTAL" else CYAN)
        draw.rounded_rectangle([98 + 236, ey + 14, 98 + 236 + kw + 28, ey + 52], radius=14, fill=(20, 38, 52))
        draw.text((98 + 250, ey + 21), kind, font=font(21), fill=tag_color)
        ly = ey + 66
        for line in lines:
            draw.text((98, ly), line, font=font(23), fill=TEXT)
            ly += 34
        ey += card_h + 18
    return finish_screen(image, "logs", "Illustrative mockup · actual UI may vary")


def render_history() -> Image.Image:
    image, draw = base_screen(
        "Session history",
        "Health overview and summaries of recent monitoring sessions, stored only on this device. Up to 50 sessions are kept.",
    )
    y = 400
    for label, x in [("Export CSV", 64), ("Export JSON", 340), ("Clear", 700)]:
        w, h = text_size(draw, label, font(24))
        rounded(draw, (x, y, x + w + 60, y + h + 32), 20, fill=(16, 32, 46), outline=CYAN, width=2)
        draw.text((x + 30, y + 14), label, font=font(24), fill=CYAN)

    # Health overview card
    top = y + 110
    card(draw, (64, top, 1016, top + 408), 38)
    draw.text((100, top + 30), "HEALTH OVERVIEW", font=font(23), fill=CYAN)
    draw.text((100, top + 78), "Last 24 hours", font=font(28), fill=TEXT)
    draw.text((100, top + 118), "99.2% uptime  ·  p50 42 ms  ·  p95 88 ms  ·  1 outage", font=font(23), fill=MUTED)
    draw.text((100, top + 170), "Last 7 days", font=font(28), fill=TEXT)
    draw.text((100, top + 210), "98.6% uptime  ·  p50 46 ms  ·  p95 102 ms  ·  4 outages", font=font(23), fill=MUTED)
    draw.text((100, top + 268), "HOURLY UPTIME · LAST 24 HOURS", font=font(18), fill=DIM)
    chart_left, chart_right = 100, 976
    base_y = top + 368
    heights = [52, 48, 60, 54, 70, 34, 64, 76, 56, 62, 40, 72, 68, 58, 50, 78, 66, 32, 74, 60, 52, 68, 70, 64]
    slot = (chart_right - chart_left) / len(heights)
    for i, value in enumerate(heights):
        x0 = int(chart_left + i * slot + 5)
        x1 = int(chart_left + (i + 1) * slot - 5)
        color = ORANGE if value < 45 else (GREEN if value > 68 else CYAN)
        draw.rounded_rectangle([x0, base_y - value, x1, base_y], radius=7, fill=color)

    # Sessions card
    sy = top + 438
    card(draw, (64, sy, 1016, sy + 900), 38)
    draw.text((100, sy + 30), "RECENT SESSIONS · STARTED / DURATION / PROBES / LATENCY / LOSS / SCORE", font=font(18), fill=CYAN)
    rows = [
        ("2027-01-02 10:42", "12m 30s", "50 probes", "41 ms", "0%", "98", "Wi-Fi · 0 outages"),
        ("2027-01-02 09:10", "45m 12s", "180 probes", "55 ms", "2%", "92", "Mobile data · 1 outage"),
        ("2027-01-01 22:05", "1h 05m", "260 probes", "63 ms", "4%", "88", "Wi-Fi · 2 outages"),
        ("2027-01-01 20:18", "8m 05s", "32 probes", "58 ms", "3%", "90", "Wi-Fi · interrupted"),
    ]
    ry = sy + 86
    for index, row in enumerate(rows):
        if index % 2 == 0:
            rounded(draw, (88, ry - 10, 992, ry + 190), 22, fill=(14, 24, 38))
        draw.text((112, ry + 2), row[0], font=font(27), fill=TEXT)
        draw.text((112, ry + 42), f"{row[1]}  ·  {row[2]}", font=font(24), fill=MUTED)
        draw.text((112, ry + 82), f"avg {row[3]}  ·  loss {row[4]}  ·  {row[6]}", font=font(22), fill=MUTED)
        score = int(row[5])
        color = GREEN if score >= 90 else CYAN
        rounded(draw, (768, ry + 28, 956, ry + 120), 24, fill=(16, 40, 52), outline=color, width=3)
        draw.text((796, ry + 38), str(score), font=font(54), fill=color)
        draw.text((884, ry + 58), "/100", font=font(22), fill=MUTED)
        ry += 202
    return finish_screen(image, "history", "Illustrative mockup · actual UI may vary")


def render_settings() -> Image.Image:
    image, draw = base_screen("Settings")
    y = 292

    # interval
    card(draw, (64, y, 1016, y + 170), 34)
    draw.text((100, y + 26), "Keep-alive interval", font=font(31), fill=TEXT)
    draw.text((100, y + 66), "Shorter intervals can improve continuity but use more battery and data.", font=font(19), fill=MUTED)
    cx = 100
    for label, selected in [("Turbo", False), ("Fast", False), ("Balanced", True), ("Saver", False)]:
        cx = chip(draw, cx, y + 102, label, selected, size=21)
    draw.text((100, y + 144), "Current: 15s", font=font(20), fill=CYAN)
    y += 186

    # probe & guards
    card(draw, (64, y, 1016, y + 236), 34)
    draw.text((100, y + 22), "Probe & reliability guards", font=font(30), fill=TEXT)
    draw.text((100, y + 84), "Probe", font=font(21), fill=MUTED)
    cx = 220
    for label, selected in [("HTTPS", True), ("TCP", False), ("3.5 s timeout", True), ("10 s timeout", False)]:
        cx = chip(draw, cx, y + 70, label, selected, size=20)
    guard_cols = [(100, 205, "Wi-Fi only", False), (335, 490, "Metered guard", True), (625, 780, "Battery saver", True)]
    for lx, tx, label, on in guard_cols:
        draw.text((lx, y + 148), label, font=font(19), fill=TEXT)
        toggles(draw, tx, y + 136, on=on)
    draw.text((100, y + 202), "Wi-Fi only · Metered guard · Battery saver guard · Quiet-hours schedule 08:00-23:00", font=font(18), fill=MUTED)
    y += 252

    # target
    card(draw, (64, y, 1016, y + 392), 34)
    draw.text((100, y + 26), "Target server", font=font(31), fill=TEXT)
    presets = [
        ("Google connectivity · 204", True),
        ("Cloudflare trace", False),
        ("Dialog Sri Lanka", False),
        ("SLT-MOBITEL Sri Lanka", False),
        ("Hutch Sri Lanka", False),
        ("Fast.com", False),
    ]
    py = y + 82
    for label, selected in presets:
        color = CYAN if selected else (90, 110, 130)
        draw.ellipse([100, py, 130, py + 30], outline=color, width=3)
        if selected:
            draw.ellipse([108, py + 8, 122, py + 22], fill=CYAN)
        draw.text((148, py - 3), label, font=font(23), fill=TEXT if selected else MUTED)
        py += 45
    rounded(draw, (620, y + 84, 980, y + 322), 24, fill=(14, 23, 36), outline=(52, 71, 92), width=2)
    draw.text((648, y + 108), "MULTI-TARGET FALLBACK", font=font(18), fill=CYAN)
    for idx, label in enumerate(["Primary: Google 204", "Custom: dialog.lk", "Custom: hutch.lk", "Fallback: Cloudflare", "Fallback: gstatic"]):
        draw.text((648, y + 146 + idx * 32), label, font=font(20), fill=MUTED if idx else TEXT)
    y += 410

    # reliability
    card(draw, (64, y, 1016, y + 304), 34)
    draw.text((100, y + 24), "Reliability", font=font(30), fill=TEXT)
    for idx, (label, on) in enumerate(
        [
            ("Instability alerts", True),
            ("Outage & recovery alerts", True),
            ("Alert sound & vibration", True),
            ("Start monitoring after reboot", False),
        ]
    ):
        ty = y + 66 + idx * 56
        draw.text((100, ty + 10), label, font=font(22), fill=TEXT)
        toggles(draw, 884, ty, on=on)
    y += 320

    # appearance
    card(draw, (64, y, 1016, y + 252), 34)
    draw.text((100, y + 20), "Appearance & language", font=font(30), fill=TEXT)
    draw.text((100, y + 86), "Language", font=font(22), fill=MUTED)
    cx = 260
    for label, selected in [("System", False), ("English", False), ("Tamil", True)]:
        cx = chip(draw, cx, y + 68, label, selected, size=21)
    draw.text((100, y + 138), "Theme", font=font(22), fill=MUTED)
    cx = 260
    for label, selected in [("Dark", True), ("Light", False), ("System", False)]:
        cx = chip(draw, cx, y + 120, label, selected, size=21)
    draw.text((100, y + 198), "Pure black (AMOLED)", font=font(22), fill=TEXT)
    toggles(draw, 350, y + 184, on=True)
    draw.text((560, y + 198), "Dynamic colour", font=font(22), fill=TEXT)
    toggles(draw, 800, y + 184, on=False)
    y += 268

    # backup & maintenance
    card(draw, (64, y, 1016, y + 154), 34)
    draw.text((100, y + 24), "Backup, diagnostics & maintenance", font=font(30), fill=TEXT)
    cx = 100
    for label in ["Export settings", "Import settings", "Export diagnostics", "Check updates"]:
        w, h = text_size(draw, label, font(19))
        rounded(draw, (cx, y + 82, cx + w + 40, y + 82 + h + 28), 18, fill=(16, 32, 46), outline=(70, 120, 140), width=2)
        draw.text((cx + 20, y + 94), label, font=font(19), fill=MUTED)
        cx += w + 52
    return finish_screen(image, "settings", "Illustrative mockup · actual UI may vary")


def render_shield() -> Image.Image:
    image, draw = base_screen(
        "Ad block shield",
        "Local DNS filtering on this device. No browsing traffic is proxied and nothing is uploaded.",
    )
    y = 400
    # status card
    card(draw, (64, y, 1016, y + 236), 38)
    draw.ellipse([100, y + 52, 148, y + 100], fill=(22, 60, 74), outline=CYAN, width=3)
    draw.ellipse([112, y + 64, 136, y + 88], fill=GREEN)
    draw.text((176, y + 48), "AD BLOCK ACTIVE", font=font(34), fill=CYAN)
    draw.text((176, y + 96), "Standard filter · 85,916 domains · Cloudflare upstream", font=font(21), fill=MUTED)
    toggles(draw, 884, y + 62, on=True)
    metrics = [("BLOCKED", "1,248"), ("ALLOWED", "8,412"), ("TOTAL QUERIES", "9,660")]
    for i, (label, value) in enumerate(metrics):
        mx = 100 + i * 300
        draw.text((mx, y + 148), label, font=font(18), fill=DIM)
        draw.text((mx, y + 174), value, font=font(40), fill=TEXT, stroke_width=1, stroke_fill=TEXT)
    y += 258

    # filters
    card(draw, (64, y, 1016, y + 244), 34)
    draw.text((100, y + 20), "Filter list & upstream resolver", font=font(30), fill=TEXT)
    draw.text((100, y + 82), "Filter", font=font(21), fill=MUTED)
    cx = 220
    for label, selected in [("Standard · 85k", True), ("Strict · 235k", False), ("Custom", False)]:
        cx = chip(draw, cx, y + 68, label, selected, size=20)
    draw.text((100, y + 144), "Upstream", font=font(21), fill=MUTED)
    cx = 220
    for label, selected in [("Cloudflare", True), ("Google", False), ("Quad9", False)]:
        cx = chip(draw, cx, y + 130, label, selected, size=20)
    draw.text((100, y + 204), "Allowlist 12 domains  ·  Custom blocklist 36 domains  ·  Apply & reload", font=font(20), fill=MUTED)
    y += 266

    # recent blocked
    card(draw, (64, y, 1016, y + 450), 34)
    draw.text((100, y + 26), "RECENTLY BLOCKED", font=font(22), fill=CYAN)
    items = [
        ("ads.example.net", "14:32", "Trackers"),
        ("doubleclick.net", "14:31", "Ads"),
        ("telemetry.vendor.io", "14:29", "Analytics"),
        ("scam-offer.top", "14:27", "Scam"),
        ("banner.adnetwork.com", "14:25", "Ads"),
        ("pixel.tracker.dev", "14:22", "Trackers"),
    ]
    ry = y + 78
    for index, (domain, time, category) in enumerate(items):
        if index % 2 == 0:
            rounded(draw, (88, ry - 8, 992, ry + 46), 16, fill=(14, 24, 38))
        draw.text((112, ry + 4), domain, font=font(24), fill=TEXT)
        tag_color = ORANGE if category == "Scam" else CYAN
        tw, _ = text_size(draw, category, font(19))
        rounded(draw, (748, ry + 2, 748 + tw + 32, ry + 36), 14, fill=(20, 38, 52))
        draw.text((764, ry + 7), category, font=font(19), fill=tag_color)
        draw.text((900, ry + 4), time, font=font(22), fill=DIM)
        ry += 58
    y += 472

    # privacy note
    card(draw, (64, y, 1016, y + 152), 34)
    draw.text((100, y + 24), "How it works", font=font(28), fill=TEXT)
    draw.text((100, y + 68), "DNS queries are answered locally with NXDOMAIN for blocked domains.", font=font(21), fill=MUTED)
    draw.text((100, y + 102), "Allowed lookups are forwarded privately to your chosen resolver.", font=font(21), fill=MUTED)
    return finish_screen(image, "shield", "Illustrative mockup · actual UI may vary")


def render_gif() -> list[Image.Image]:
    frames = []
    size = 480
    for frame in range(16):
        image = vertical_gradient(size, size, BG, (11, 23, 38))
        image = Image.alpha_composite(image.convert("RGBA"), glow((size, size), (size // 2, size // 2), 220, CYAN, 70)).convert("RGB")
        draw = ImageDraw.Draw(image)
        rounded(draw, (28, 28, size - 28, size - 28), 44, fill=(13, 24, 38), outline=CYAN, width=3)
        draw.text((58, 56), "NETKEEPER", font=font(24), fill=CYAN)
        draw.text((58, 108), "CONNECTED", font=font(38), fill=TEXT)
        draw.text((58, 170), "Wi-Fi · score 96/100", font=font(21), fill=MUTED)
        value = 42 + int(4 * math.sin(frame * 2 * math.pi / 16))
        draw.text((58, 216), f"{value} ms", font=font(68), fill=CYAN)
        pulse = (frame % 8) / 8.0
        radius = int(22 + 20 * pulse)
        draw.ellipse([384 - radius, 104 - radius, 384 + radius, 104 + radius], outline=GREEN, width=3)
        draw.ellipse([373, 93, 395, 115], fill=GREEN)
        blink = 1.0 if frame in (9,) else 0.0
        image = paste_mascot(image, (386, 100), 132, mood="happy", pulse=pulse, blink=blink)
        draw = ImageDraw.Draw(image)
        values = [30 + 14 * math.sin((i + frame * 0.7) / 2.2) for i in range(20)]
        draw_sparkline(draw, (58, 336, size - 58, 420), values)
        draw.text((58, 434), "v2.5.0 · DNS ad block · illustrative animation", font=font(15), fill=DIM)
        frames.append(image)
    return frames


def main():
    os.makedirs(SHOTS, exist_ok=True)
    os.makedirs(os.path.join(FASTLANE_IMAGES, "phoneScreenshots"), exist_ok=True)

    icon = render_icon()
    icon.save(os.path.join(ASSETS, "play-icon-512.png"), optimize=True)
    icon.save(os.path.join(FASTLANE_IMAGES, "icon.png"), optimize=True)

    social = render_banner(1280, 640, compact=False)
    social.save(os.path.join(ASSETS, "social-preview.png"), optimize=True)

    feature = render_banner(1024, 500, compact=True)
    feature.save(os.path.join(ASSETS, "feature-graphic-1024x500.png"), optimize=True)
    feature.save(os.path.join(FASTLANE_IMAGES, "featureGraphic.png"), optimize=True)

    screens = [
        ("home", render_home()),
        ("logs", render_logs()),
        ("history", render_history()),
        ("settings", render_settings()),
        ("shield", render_shield()),
    ]
    for index, (name, image) in enumerate(screens, start=1):
        image.save(os.path.join(SHOTS, f"{name}.png"), optimize=True)
        image.save(os.path.join(FASTLANE_IMAGES, "phoneScreenshots", f"{index}_{name}.png"), optimize=True)

    frames = render_gif()
    frames[0].save(
        os.path.join(SHOTS, "home.gif"),
        save_all=True,
        append_images=frames[1:],
        duration=110,
        loop=0,
        optimize=True,
    )
    print("Generated assets in", ASSETS)


if __name__ == "__main__":
    main()
