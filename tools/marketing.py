"""Compose store-style marketing images from raw emulator screenshots.

Usage: python -I tools/marketing.py <raw_screens_dir> <out_dir>

Expects these files in <raw_screens_dir> (1080x2400 PNGs):
  welcome.png, home.png, history.png, setup.png, dark.png
Writes 1080x1920 phone screenshots plus a 1024x500 feature graphic.
"""
import os
import sys

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FONT = os.path.join(ROOT, "app", "src", "main", "res", "font", "bricolage.ttf")
ICON = os.path.join(ROOT, "docs", "icon.png")

PAPER = (0xF2, 0xF4, 0xF6)
NAVY = (0x14, 0x21, 0x3D)
INK = (0x14, 0x21, 0x3D)
MUTED = (0x5E, 0x6B, 0x7A)
TEAL = (0x0E, 0x7C, 0x66)
TEAL_LIGHT = (0x3C, 0xC3, 0xA1)
AMBER = (0xE8, 0x96, 0x2E)
AMBER_LIGHT = (0xF2, 0xB2, 0x52)
CLOUD = (0xE8, 0xED, 0xF5)
CLOUD_MUTED = (0xA9, 0xB4, 0xC6)

W, H = 1080, 1920


def font(size, weight, opsz=None):
    f = ImageFont.truetype(FONT, size)
    axes = {a["name"].decode() if isinstance(a["name"], bytes) else a["name"]: a
            for a in f.get_variation_axes()}
    values = []
    for a in f.get_variation_axes():
        name = a["name"].decode() if isinstance(a["name"], bytes) else a["name"]
        if name.lower().startswith("weight"):
            values.append(weight)
        elif name.lower().startswith("optical"):
            values.append(opsz if opsz is not None else min(max(size * 0.75, a["minimum"]), a["maximum"]))
        else:
            values.append(a["default"])
    f.set_variation_by_axes(values)
    return f


def wrap(draw, text, fnt, max_w):
    lines, line = [], ""
    for word in text.split():
        trial = (line + " " + word).strip()
        if draw.textlength(trial, font=fnt) <= max_w:
            line = trial
        else:
            lines.append(line)
            line = word
    lines.append(line)
    return lines


def hop_motif(img, color, alpha, cx, cy, span, thickness):
    """The brand's hop arc, drawn large and faint as a background element."""
    layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    x0, x1 = cx - span / 2, cx + span / 2
    peak = cy - span * 0.42
    pts = []
    for i in range(401):
        t = i / 400
        x = (1 - t) ** 2 * x0 + 2 * (1 - t) * t * cx + t * t * x1
        y = (1 - t) ** 2 * cy + 2 * (1 - t) * t * peak + t * t * cy
        pts.append((x, y))
    r = thickness / 2
    for x, y in pts:
        d.ellipse([x - r, y - r, x + r, y + r], fill=color + (alpha,))
    img.alpha_composite(layer)


def phone(screen, width):
    """Screenshot inside a simple modern phone body with a soft shadow."""
    scale = width / screen.width
    sw, sh = width, round(screen.height * scale)
    bezel = round(width * 0.028)
    radius = round(width * 0.10)
    body = Image.new("RGBA", (sw + 2 * bezel, sh + 2 * bezel), (0, 0, 0, 0))
    d = ImageDraw.Draw(body)
    d.rounded_rectangle([0, 0, body.width - 1, body.height - 1], radius=radius + bezel, fill=(16, 18, 22, 255))
    shot = screen.convert("RGBA").resize((sw, sh), Image.LANCZOS)
    mask = Image.new("L", (sw, sh), 0)
    ImageDraw.Draw(mask).rounded_rectangle([0, 0, sw - 1, sh - 1], radius=radius, fill=255)
    body.paste(shot, (bezel, bezel), mask)
    # Hairline highlight on the frame edge.
    ImageDraw.Draw(body).rounded_rectangle(
        [1, 1, body.width - 2, body.height - 2], radius=radius + bezel - 1, outline=(70, 74, 82, 255), width=2)
    pad = 80
    shadow = Image.new("RGBA", (body.width + 2 * pad, body.height + 2 * pad), (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle(
        [pad, pad + 24, pad + body.width, pad + body.height + 24], radius=radius + bezel, fill=(10, 20, 40, 70))
    shadow = shadow.filter(ImageFilter.GaussianBlur(36))
    shadow.alpha_composite(body, (pad, pad))
    return shadow, pad


def slide(screen, title, sub, dark=False, accent=TEAL):
    bg = NAVY if dark else PAPER
    img = Image.new("RGBA", (W, H), bg + (255,))
    hop_motif(img, TEAL_LIGHT if dark else accent, 26 if dark else 20, W * 0.5, 1380, 1500, 120)
    d = ImageDraw.Draw(img)

    title_f = font(84, 700, 48)
    sub_f = font(40, 450, 14)
    margin = 90
    y = 130
    for line in wrap(d, title, title_f, W - 2 * margin):
        d.text((W / 2, y), line, font=title_f, fill=CLOUD if dark else INK, anchor="ma")
        y += 96
    y += 18
    for line in wrap(d, sub, sub_f, W - 2 * margin - 40):
        d.text((W / 2, y), line, font=sub_f, fill=CLOUD_MUTED if dark else MUTED, anchor="ma")
        y += 56

    ph, pad = phone(screen, 760)
    top = max(y + 70, 520)
    img.alpha_composite(ph, (round((W - ph.width) / 2), top - pad))
    return img.convert("RGB")


def feature_graphic(screen, out):
    fw, fh = 1024, 500
    img = Image.new("RGBA", (fw, fh), NAVY + (255,))
    hop_motif(img, TEAL_LIGHT, 22, 760, 470, 760, 70)
    d = ImageDraw.Draw(img)
    icon = Image.open(ICON).convert("RGBA").resize((120, 120), Image.LANCZOS)
    img.alpha_composite(icon, (70, 120))
    d.text((70, 270), "Hop", font=font(96, 700, 72), fill=CLOUD)
    d.text((72, 382), "Your texts, delivered to WhatsApp.", font=font(32, 450, 14), fill=CLOUD_MUTED)
    ph, pad = phone(screen, 300)
    img.alpha_composite(ph, (640 - pad, 70 - pad))
    img.convert("RGB").save(out, optimize=True)


SLIDES = [
    ("welcome", "01-welcome", "Your texts, delivered to WhatsApp",
     "Every SMS your phone receives, sent to one WhatsApp chat.", False),
    ("home", "02-hands-free", "Forwarding on autopilot",
     "Hop opens the chat, fills in the text and taps Send for you.", False),
    ("history", "03-history", "Know what happened to every text",
     "Sent, waiting for unlock, or one tap away. Nothing gets lost.", False),
    ("setup", "04-setup", "Set up in two minutes",
     "A checklist that ticks itself off as you go.", False),
    ("dark", "05-dark", "Easy on the eyes, day and night",
     "A dark theme that follows your phone.", True),
]


def main():
    raw, out = sys.argv[1], sys.argv[2]
    os.makedirs(out, exist_ok=True)
    for src, name, title, sub, dark in SLIDES:
        screen = Image.open(os.path.join(raw, src + ".png"))
        slide(screen, title, sub, dark=dark).save(os.path.join(out, name + ".png"), optimize=True)
    feature_graphic(Image.open(os.path.join(raw, "home.png")), os.path.join(out, "feature-graphic.png"))
    print(sorted(os.listdir(out)))


if __name__ == "__main__":
    main()
