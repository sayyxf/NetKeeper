#!/usr/bin/env python3
"""Generates illustrative store/social assets for NetKeeper using Pillow.

These are design mockups, not device screenshots. Run from the repository root:

    python3 scripts/generate_assets.py

Outputs:
  docs/assets/play-icon-512.png
  docs/assets/social-preview.png
  docs/assets/feature-graphic-1024x500.png
  docs/assets/screenshots/{home,logs,history,settings}.png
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
    tabs = [("Home", "home"), ("Logs", "logs"), ("History", "history"), ("Settings", "settings")]
    cell = width / len(tabs)
    for index, (label, key) in enumerate(tabs):
        cx = int(cell * (index + 0.5))
        active = key == selected
        color = CYAN if active else DIM
        cy = top + 55
        if active:
            draw.rounded_rectangle([cx - 66, top + 18, cx + 66, top + 94], radius=38, fill=(24, 50, 64))
        if key == "home":
            draw.polygon([(cx, cy - 22), (cx - 24, cy), (cx - 18, cy), (cx - 18, cy + 20), (cx + 18, cy + 20), (cx + 18, cy), (cx + 24, cy)], fill=color)
        elif key == "logs":
            for i in range(3):
                draw.rounded_rectangle([cx - 22, cy - 18 + i * 14, cx + 22 - i * 7, cy - 11 + i * 14], radius=3, fill=color)
        elif key == "history":
            draw.ellipse([cx - 22, cy - 20, cx + 22, cy + 24], outline=color, width=4)
            draw.line([(cx, cy - 12), (cx, cy + 2), (cx + 12, cy + 9)], fill=color, width=4)
        else:
            draw.ellipse([cx - 21, cy - 19, cx + 21, cy + 23], outline=color, width=4)
            draw.ellipse([cx - 8, cy - 6, cx + 8, cy + 10], outline=color, width=4)
        w, _ = text_size(draw, label, font(22))
        draw.text((cx - w // 2, top + 108), label, font=font(22), fill=color)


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
    size = 512
    image = Image.new("RGB", (size, size), BG)
    draw = ImageDraw.Draw(image)
    # subtle rings
    for radius, alpha in [(210, 28), (160, 42), (110, 60)]:
        layer = Image.new("RGBA", (size, size), (0, 0, 0, 0))
        ImageDraw.Draw(layer).ellipse([256 - radius, 256 - radius, 256 + radius, 256 + radius], outline=CYAN + (alpha,), width=10)
        image = Image.alpha_composite(image.convert("RGBA"), layer).convert("RGB")
    draw = ImageDraw.Draw(image)
    draw.ellipse([106, 106, 406, 406], fill=(11, 30, 44), outline=CYAN, width=10)
    fnt = font(260)
    w, h = text_size(draw, "S", fnt)
    box = draw.textbbox((0, 0), "S", font=fnt)
    tx = 256 - (box[2] - box[0]) // 2 - box[0]
    ty = 256 - (box[3] - box[1]) // 2 - box[1]
    draw.text((tx + 4, ty + 6), "S", font=fnt, fill=(18, 79, 104))
    draw.text((tx, ty), "S", font=fnt, fill=CYAN, stroke_width=4, stroke_fill=CYAN)
    # radar dot
    draw.ellipse([356, 116, 404, 164], fill=GREEN, outline=BG, width=6)
    return image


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

    desc = "Private HTTPS reachability monitor with keep-alive, captive portal detection and session history."
    desc_font = font(24 if not compact else 19)
    y = sub_y + subtitle_size + 24
    for line in wrap_text(draw, desc, desc_font, int(width * (0.52 if not compact else 0.56))):
        draw.text((left, y), line, font=desc_font, fill=MUTED)
        y += int((24 if not compact else 19) * 1.45)

    chips = [
        "Tamil + English UI",
        "Captive portal detection",
        "Quick Settings tile & widget",
        "Session history + CSV",
    ]
    if compact:
        chips = ["Tamil + English UI", "Instability alerts", "Widget + tile + shortcuts"]
    cx, cy = left, height - (150 if not compact else 118)
    for item in chips:
        fnt = font(21 if not compact else 18)
        w, h = text_size(draw, item, fnt)
        if cx + w + 48 > width - (40 if compact else 500):
            cx = left
            cy += h + 30
        draw.rounded_rectangle([cx, cy, cx + w + 40, cy + h + 22], radius=20, fill=(16, 33, 49), outline=(48, 92, 112), width=2)
        draw.text((cx + 20, cy + 9), item, font=fnt, fill=MUTED)
        cx += w + 54

    draw.text((left, height - (56 if not compact else 40)), "v2.3.0  ·  Open source (MIT)  ·  No ads, no trackers", font=font(20 if not compact else 16), fill=DIM)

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
        pd.text((px + 34, py + 152), "Wi-Fi · Validated · score 96", font=font(20), fill=MUTED + (255,))
        pd.text((px + 34, py + 200), "42 ms", font=font(66), fill=CYAN + (255,))
        pd.text((px + 34, py + 300), "LATENCY TREND", font=font(18), fill=DIM + (255,))
        points = [(px + 34 + i * 15, py + 404 - int(v)) for i, v in enumerate([8, 18, 12, 26, 20, 34, 28, 40, 30, 46, 38, 52, 44, 58, 50, 62, 54, 66, 58, 64])]
        pd.line(points, fill=CYAN + (255,), width=4, joint="curve")
        for i in range(20):
            x = points[i][0]
            pd.ellipse([x - 3, py + 418, x + 3, py + 424], fill=(40, 80, 100, 255))
        image = Image.alpha_composite(image.convert("RGBA"), panel).convert("RGB")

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
    my = 360
    draw.ellipse([64, my, 184, my + 120], fill=(16, 44, 42))
    draw.ellipse([94, my + 20, 154, my + 80], fill=GREEN)
    draw.ellipse([110, my + 40, 122, my + 54], fill=(255, 255, 255))
    draw.ellipse([132, my + 40, 144, my + 54], fill=(255, 255, 255))
    draw.arc([108, my + 48, 140, my + 74], start=15, end=165, fill=(8, 20, 26), width=4)
    draw.text((210, my + 14), "Network is feeling great", font=font(34), fill=TEXT)
    draw.text((210, my + 62), "Low jitter · healthy reachability", font=font(24), fill=MUTED)

    # keep-alive card
    top = 520
    card(draw, (64, top, 1016, top + 190), 40)
    draw.rounded_rectangle([100, top + 44, 204, top + 148], radius=30, fill=(24, 62, 84), outline=CYAN, width=2)
    draw.ellipse([132, top + 76, 172, top + 116], fill=CYAN)
    draw.text((236, top + 42), "KEEP-ALIVE ACTIVE", font=font(34), fill=CYAN)
    draw.text((236, top + 92), "Background service is monitoring", font=font(25), fill=MUTED)
    toggles(draw, 868, top + 72, on=True)

    # current session card
    sy = 744
    card(draw, (64, sy, 1016, sy + 720), 40)
    draw.text((100, sy + 34), "CURRENT SESSION", font=font(23), fill=CYAN)
    right = "HTTP REACHABILITY"
    rw, _ = text_size(draw, right, font(20))
    draw.text((976 - rw, sy + 36), right, font=font(20), fill=DIM)
    draw.text((100, sy + 84), "CONNECTED", font=font(46), fill=TEXT, stroke_width=1, stroke_fill=TEXT)
    draw.text((100, sy + 150), "Wi-Fi · Validated · Quality score 96/100", font=font(25), fill=MUTED)
    draw.text((100, sy + 190), "Monitoring for 12m 30s · Next probe in 0m 8s", font=font(21), fill=DIM)

    metrics = [("LATENCY", "42 ms"), ("LOSS", "0%"), ("JITTER", "3 ms")]
    for i, (label, value) in enumerate(metrics):
        mx = 100 + i * 300
        draw.text((mx, sy + 248), label, font=font(19), fill=DIM)
        draw.text((mx, sy + 276), value, font=font(38), fill=TEXT, stroke_width=1, stroke_fill=TEXT)
    draw.text((100, sy + 340), "DNS 12 · TCP 18 · TLS 9 · TTFB 3 ms", font=font(21), fill=MUTED)

    draw.text((100, sy + 398), "LATENCY TREND · LAST 24 SAMPLES", font=font(19), fill=DIM)
    chart = (100, sy + 434, 976, sy + 610)
    for gy in range(chart[1], chart[3] + 1, 44):
        draw.line([(chart[0], gy), (chart[2], gy)], fill=(31, 48, 64), width=1)
    values = [38, 46, 42, 55, 48, 60, 52, 47, 58, 63, 51, 44, 49, 56, 45, 41, 52, 48, 43, 39, 44, 42, 38, 42]
    draw_sparkline(draw, chart, values)

    draw.text((100, sy + 632), "Primary target: REACHABLE · Session loss: 0% · HTTP timing is not ICMP ping.", font=font(20), fill=DIM)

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
        "Summaries of recent monitoring sessions, stored only on this device. Up to 10 sessions are kept.",
    )
    y = 380
    for label, x in [("Export CSV", 64), ("Clear", 330)]:
        w, h = text_size(draw, label, font(24))
        rounded(draw, (x, y, x + w + 60, y + h + 32), 20, fill=(16, 32, 46), outline=CYAN, width=2)
        draw.text((x + 30, y + 14), label, font=font(24), fill=CYAN)

    top = y + 110
    card(draw, (64, top, 1016, 1860), 38)
    draw.text((100, top + 36), "Started · Duration · Probes · Avg latency · Loss · Score", font=font(21), fill=CYAN)
    rows = [
        (("2027-01-02 10:42", "12m 30s", "50 probes", "41 ms", "0%", "98")),
        (("2027-01-02 09:10", "45m 12s", "180 probes", "55 ms", "2%", "92")),
        (("2027-01-01 22:05", "1h 05m", "260 probes", "63 ms", "4%", "88")),
        (("2027-01-01 20:18", "8m 05s", "32 probes", "58 ms", "3%", "90")),
        (("2027-01-01 18:40", "25m 44s", "102 probes", "71 ms", "6%", "84")),
        (("2027-01-01 15:02", "3m 20s", "13 probes", "49 ms", "8%", "86")),
    ]
    ry = top + 92
    for index, row in enumerate(rows):
        if index % 2 == 0:
            rounded(draw, (88, ry - 12, 992, ry + 178), 22, fill=(14, 24, 38))
        draw.text((112, ry + 2), row[0], font=font(27), fill=TEXT)
        draw.text((112, ry + 42), f"{row[1]}  ·  {row[2]}", font=font(24), fill=MUTED)
        draw.text((112, ry + 82), f"avg {row[3]}  ·  loss {row[4]}", font=font(24), fill=MUTED)
        score = int(row[5])
        color = GREEN if score >= 90 else CYAN
        rounded(draw, (760, ry + 26, 952, ry + 118), 24, fill=(16, 40, 52), outline=color, width=3)
        draw.text((790, ry + 36), str(score), font=font(54), fill=color)
        draw.text((880, ry + 56), "/100", font=font(22), fill=MUTED)
        ry += 206
    return finish_screen(image, "history", "Illustrative mockup · actual UI may vary")


def render_settings() -> Image.Image:
    image, draw = base_screen("Settings")
    y = 300
    # interval
    card(draw, (64, y, 1016, y + 196), 34)
    draw.text((100, y + 28), "Keep-alive interval", font=font(32), fill=TEXT)
    draw.text((100, y + 74), "Shorter intervals can improve continuity but use more battery and data.", font=font(20), fill=MUTED)
    cx = 100
    for label, selected in [("Turbo", False), ("Fast", False), ("Balanced", True), ("Saver", False)]:
        cx = chip(draw, cx, y + 116, label, selected, size=22)
    draw.text((100, y + 166), "Current: 15s", font=font(21), fill=CYAN)
    y += 216

    # target
    card(draw, (64, y, 1016, y + 470), 34)
    draw.text((100, y + 28), "Target server", font=font(32), fill=TEXT)
    presets = [
        ("Google connectivity · 204", True),
        ("Cloudflare trace", False),
        ("Dialog Sri Lanka", False),
        ("SLT-MOBITEL Sri Lanka", False),
        ("Hutch Sri Lanka", False),
    ]
    py = y + 92
    for label, selected in presets:
        color = CYAN if selected else (90, 110, 130)
        draw.ellipse([100, py, 134, py + 34], outline=color, width=3)
        if selected:
            draw.ellipse([109, py + 9, 125, py + 25], fill=CYAN)
        draw.text((152, py - 2), label, font=font(25), fill=TEXT if selected else MUTED)
        py += 54
    rounded(draw, (100, py + 2, 980, py + 78), 20, fill=(14, 23, 36), outline=(52, 71, 92), width=2)
    draw.text((126, py + 22), "Custom HTTPS URL …", font=font(24), fill=DIM)
    y += 490

    # guardian mode
    card(draw, (64, y, 1016, y + 210), 34)
    draw.text((100, y + 28), "Guardian mode", font=font(32), fill=TEXT)
    cx = 100
    for label, selected in [("Adaptive", True), ("Radio warm", False), ("Gaming", False), ("Power saver", False)]:
        cx = chip(draw, cx, y + 86, label, selected, size=22)
    draw.text((100, y + 158), "Use multi-target fallback", font=font(24), fill=TEXT)
    toggles(draw, 884, y + 140, on=True)
    y += 234

    # reliability
    card(draw, (64, y, 1016, y + 300), 34)
    draw.text((100, y + 28), "Reliability", font=font(32), fill=TEXT)
    for idx, (label, on) in enumerate(
        [("Instability alerts", True), ("Alert sound & vibration", True), ("Start monitoring after reboot", False)]
    ):
        ty = y + 88 + idx * 66
        draw.text((100, ty + 6), label, font=font(25), fill=TEXT)
        toggles(draw, 884, ty, on=on)
    y += 324

    # appearance
    card(draw, (64, y, 1016, y + 250), 34)
    draw.text((100, y + 28), "Appearance & language", font=font(32), fill=TEXT)
    draw.text((100, y + 76), "Language", font=font(23), fill=MUTED)
    cx = 100
    for label, selected in [("System", False), ("English", False), ("Tamil", True)]:
        cx = chip(draw, cx, y + 114, label, selected, size=22)
    draw.text((100, y + 190), "Pure black (AMOLED) theme", font=font(24), fill=TEXT)
    toggles(draw, 884, y + 174, on=False)
    y += 272

    # backup & maintenance
    card(draw, (64, y, 1016, y + 180), 34)
    draw.text((100, y + 28), "Backup & maintenance", font=font(32), fill=TEXT)
    cx = 100
    for label in ["Export settings", "Import settings", "Reconnect now", "Check for updates"]:
        w, h = text_size(draw, label, font(22))
        rounded(draw, (cx, y + 92, cx + w + 44, y + 92 + h + 28), 18, fill=(16, 32, 46), outline=(70, 120, 140), width=2)
        draw.text((cx + 22, y + 104), label, font=font(22), fill=MUTED)
        cx += w + 62
        if cx > 820:
            break
    return finish_screen(image, "settings", "Illustrative mockup · actual UI may vary")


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
        radius = int(14 + 26 * pulse)
        draw.ellipse([380 - radius, 90 - radius, 380 + radius, 90 + radius], outline=GREEN, width=3)
        draw.ellipse([369, 79, 391, 101], fill=GREEN)
        values = [30 + 14 * math.sin((i + frame * 0.7) / 2.2) for i in range(20)]
        draw_sparkline(draw, (58, 336, size - 58, 420), values)
        draw.text((58, 434), "v2.3.0 · illustrative animation", font=font(16), fill=DIM)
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
