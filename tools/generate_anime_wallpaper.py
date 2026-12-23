#!/usr/bin/env python3
"""
Generate an ultra-smooth, silky 256-color original 3D-parallax animated anime twilight GIF
for AxiomOS Launcher (zero copyright, seamless 2.4s loop, Floyd-Steinberg dithered gradients,
5-petal sakura blossoms, shooting star comet, volumetric clouds, alpine lake & torii shrine).
"""
import math
import os
import random
from PIL import Image, ImageDraw, ImageFilter

W, H = 540, 1170
FRAMES = 32
OUT_GIF = "/home/antigravity/AxiomOS-Launcher/app/src/main/res/raw/axiom_anime_3d.gif"
OUT_PREVIEW = "/home/antigravity/.gemini/jetski/brain/v1/default/jetski_remote_agents_3p_devbox/a9aca722-2ab7-4563-a766-677306dda24d/axiom_anime_wallpaper_preview.png"

os.makedirs(os.path.dirname(OUT_GIF), exist_ok=True)
rng = random.Random(202701)

STARS = [
    (rng.randint(10, W - 10), rng.randint(16, int(H * 0.45)), rng.uniform(0.8, 2.2), rng.uniform(0, 2 * math.pi), rng.choice([1, 2]))
    for _ in range(88)
]

PETALS = [
    {
        "x0": rng.uniform(0, W),
        "y0": rng.uniform(0, H),
        "sx": rng.choice([1, 1, 2]),
        "sy": rng.choice([1, 1, 2]),
        "size": rng.uniform(4.2, 8.5),
        "spin0": rng.uniform(0, 2 * math.pi),
        "phase": rng.uniform(0, 2 * math.pi),
        "color": rng.choice([(255, 206, 224), (255, 178, 208), (255, 232, 240), (255, 152, 190)]),
        "alpha": rng.randint(175, 240),
    }
    for _ in range(28)
]

MOTES = [
    {
        "x0": rng.uniform(18, W - 18),
        "y0": rng.uniform(H * 0.44, H * 0.94),
        "r": rng.uniform(1.8, 3.6),
        "phase": rng.uniform(0, 2 * math.pi),
        "color": rng.choice([(255, 224, 146), (170, 228, 255), (255, 188, 142)]),
    }
    for _ in range(22)
]


def lerp(a, b, t):
    return int(a + (b - a) * t)


def make_base_painting():
    """Smooth high-res twilight painting (rendered 2x sky smoothness via smoothstep interpolation)."""
    img = Image.new("RGBA", (W, H), (5, 18, 46, 255))
    draw = ImageDraw.Draw(img)

    stops = [
        (0.00, (5, 20, 58)),
        (0.16, (10, 40, 96)),
        (0.29, (24, 68, 136)),
        (0.41, (82, 92, 156)),
        (0.48, (186, 120, 126)),
        (0.53, (244, 158, 114)),
        (0.558, (255, 204, 152)),
        (0.575, (148, 118, 150)),
        (0.64, (36, 62, 112)),
        (0.78, (12, 28, 62)),
        (1.00, (4, 11, 26)),
    ]
    for y in range(H):
        pos = y / (H - 1)
        for i in range(len(stops) - 1):
            p0, c0 = stops[i]
            p1, c1 = stops[i + 1]
            if p0 <= pos <= p1:
                t = (pos - p0) / (p1 - p0)
                t = t * t * (3 - 2 * t)
                col = (lerp(c0[0], c1[0], t), lerp(c0[1], c1[1], t), lerp(c0[2], c1[2], t), 255)
                draw.line([(0, y), (W, y)], fill=col)
                break

    # Radiant sunset bloom behind horizon
    glow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    gd = ImageDraw.Draw(glow)
    cx, cy = int(W * 0.32), int(H * 0.548)
    gd.ellipse([cx - 260, cy - 150, cx + 260, cy + 150], fill=(255, 168, 118, 86))
    gd.ellipse([cx - 150, cy - 86, cx + 150, cy + 86], fill=(255, 212, 154, 108))
    gd.ellipse([cx - 65, cy - 36, cx + 65, cy + 36], fill=(255, 240, 204, 130))
    img = Image.alpha_composite(img, glow.filter(ImageFilter.GaussianBlur(42)))

    # Soft anime horizon cloud bank
    bank = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    bd = ImageDraw.Draw(bank)
    for bx, by, rx, ry, col in [
        (60, 560, 120, 26, (255, 190, 150, 90)),
        (190, 548, 150, 32, (255, 174, 146, 75)),
        (330, 564, 140, 28, (236, 150, 154, 72)),
        (460, 550, 130, 26, (186, 142, 180, 70)),
    ]:
        bd.ellipse([bx - rx, by - ry, bx + rx, by + ry], fill=col)
    img = Image.alpha_composite(img, bank.filter(ImageFilter.GaussianBlur(18)))
    return img


def make_mountains_and_shrine():
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    horizon = int(H * 0.568)

    # Distant misty blue-lavender range
    far_pts = [
        (0, horizon), (0, horizon - 48), (58, horizon - 92), (124, horizon - 58),
        (196, horizon - 108), (274, horizon - 68), (348, horizon - 118),
        (422, horizon - 82), (484, horizon - 134), (W, horizon - 106), (W, horizon),
    ]
    d.polygon(far_pts, fill=(28, 50, 92, 236))

    # Main shadowed right alpine peak
    peak = [
        (168, horizon), (242, horizon - 58), (308, horizon - 96), (376, horizon - 144),
        (430, horizon - 196), (482, horizon - 232), (W, horizon - 208), (W, horizon),
    ]
    d.polygon(peak, fill=(10, 24, 52, 255))

    # Soft anime cel-shaded warm rim snow ridge
    snow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    sd = ImageDraw.Draw(snow)
    sd.polygon([
        (482, horizon - 232), (452, horizon - 198), (466, horizon - 194),
        (432, horizon - 156), (452, horizon - 154), (474, horizon - 186),
        (498, horizon - 208), (512, horizon - 216),
    ], fill=(246, 198, 168, 138))
    layer = Image.alpha_composite(layer, snow.filter(ImageFilter.GaussianBlur(1.5)))

    # Subtle mirrored peak reflection on lake
    refl = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    rd = ImageDraw.Draw(refl)
    rd.polygon([(x, horizon + int((horizon - y) * 0.45)) for (x, y) in peak], fill=(9, 22, 48, 108))
    layer = Image.alpha_composite(layer, refl.filter(ImageFilter.GaussianBlur(6)))

    # Foreground dark pine headland (left side) + warm horizon mist
    mist = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    md = ImageDraw.Draw(mist)
    md.rectangle([0, horizon - 16, W, horizon + 12], fill=(255, 200, 162, 34))
    layer = Image.alpha_composite(layer, mist.filter(ImageFilter.GaussianBlur(12)))

    d = ImageDraw.Draw(layer)
    cliff = [
        (0, int(H * 0.72)), (0, int(H * 0.62)), (52, int(H * 0.614)),
        (106, int(H * 0.628)), (154, int(H * 0.664)), (192, int(H * 0.708)),
        (0, int(H * 0.74)),
    ]
    d.polygon(cliff, fill=(6, 14, 30, 255))

    # Crisp anime Torii shrine silhouette
    tx, ty = 78, int(H * 0.618)
    d.rectangle([tx - 19, ty - 42, tx - 13, ty + 6], fill=(186, 46, 58, 255))
    d.rectangle([tx + 13, ty - 42, tx + 19, ty + 6], fill=(186, 46, 58, 255))
    d.rectangle([tx - 26, ty - 34, tx + 26, ty - 29], fill=(138, 28, 38, 255))
    d.polygon([
        (tx - 34, ty - 48), (tx, ty - 43), (tx + 34, ty - 48),
        (tx + 31, ty - 42), (tx, ty - 38), (tx - 31, ty - 42),
    ], fill=(198, 52, 64, 255))
    d.rectangle([tx - 3, ty - 41, tx + 3, ty - 33], fill=(22, 16, 24, 255))

    for px, ph, dy in [(18, 44, -8), (36, 30, -4), (126, 36, 16), (146, 26, 24)]:
        by = int(H * 0.624) + dy
        d.polygon([(px, by - ph), (px - ph // 3, by), (px + ph // 3, by)], fill=(5, 11, 24, 255))

    # Soft blurred pink sakura branch entering top-right edge for anime framing depth
    sakura = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    kd = ImageDraw.Draw(sakura)
    kd.line([(W + 10, 42), (W - 68, 72), (W - 128, 108)], fill=(26, 18, 34, 210), width=5)
    for bx, by, r in [(W - 38, 60, 14), (W - 68, 76, 18), (W - 94, 96, 12), (W - 124, 110, 15), (W - 52, 84, 10)]:
        kd.ellipse([bx - r, by - r, bx + r, by + r], fill=(255, 184, 212, 115))
    layer = Image.alpha_composite(layer, sakura.filter(ImageFilter.GaussianBlur(1.5)))
    return layer


def draw_sakura_petal(draw, cx, cy, size, angle, color, alpha):
    # Clean diamond-curved cherry blossom petal
    pts = []
    for k in range(6):
        a = angle + k * math.pi / 3
        rad = size * (0.95 if k % 2 == 0 else 0.52)
        pts.append((cx + math.cos(a) * rad, cy + math.sin(a) * rad * 0.72))
    draw.polygon(pts, fill=(*color, alpha))


def render_frame(idx, base_img, mtn_img):
    t = idx / FRAMES
    ang = 2 * math.pi * t
    frame = base_img.copy()

    # 1. Twinkling stars
    stars = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    sd = ImageDraw.Draw(stars)
    for sx, sy, sr, sp, freq in STARS:
        tw = 0.35 + 0.65 * (0.5 + 0.5 * math.sin(ang * freq + sp))
        a = int(tw * 235)
        r = sr * (0.85 + 0.25 * tw)
        sd.ellipse([sx - r, sy - r, sx + r, sy + r], fill=(238, 246, 255, a))
        if sr > 1.85 and tw > 0.76:
            sd.line([(sx - 6, sy), (sx + 6, sy)], fill=(255, 255, 255, int(a * 0.75)), width=1)
            sd.line([(sx, sy - 6), (sx, sy + 6)], fill=(255, 255, 255, int(a * 0.75)), width=1)
    frame = Image.alpha_composite(frame, stars)

    # 2. Periodic anime shooting star comet streaking diagonally
    if 0.12 <= t <= 0.42:
        p = (t - 0.12) / 0.30
        fade = math.sin(p * math.pi)
        comet = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        cd = ImageDraw.Draw(comet)
        hx = 95 + p * 270
        hy = 128 + p * 145
        for s in range(18):
            k = s / 18.0
            tx = hx - k * 85
            ty = hy - k * 46
            rr = max(0.6, 2.4 * (1 - k))
            cd.ellipse([tx - rr, ty - rr, tx + rr, ty + rr], fill=(230, 246, 255, int(fade * (1 - k) * 230)))
        frame = Image.alpha_composite(frame, comet.filter(ImageFilter.GaussianBlur(0.8)))

    # 3. Crescent moon with silky glow
    mx, my = int(W * 0.77), int(H * 0.215 + math.sin(ang) * 2.0)
    mg = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    mgd = ImageDraw.Draw(mg)
    mgd.ellipse([mx - 58, my - 58, mx + 58, my + 58], fill=(182, 218, 255, 62))
    frame = Image.alpha_composite(frame, mg.filter(ImageFilter.GaussianBlur(22)))
    md = ImageDraw.Draw(frame)
    md.ellipse([mx - 15, my - 15, mx + 15, my + 15], fill=(248, 252, 255, 250))
    # Punch crescent with sky-matched color
    md.ellipse([mx - 9, my - 20, mx + 22, my + 11], fill=(14, 48, 108, 255))

    # 4. Mountains & Torii shrine
    frame = Image.alpha_composite(frame, mtn_img)

    # 5. Soft lantern glow inside shrine
    lg = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    lgd = ImageDraw.Draw(lg)
    lx, ly = int(78 + math.sin(ang) * 1.8), int(H * 0.618 - 18)
    pulse = 0.82 + 0.18 * math.sin(ang * 2)
    lgd.ellipse([lx - 26, ly - 26, lx + 26, ly + 26], fill=(255, 178, 92, int(112 * pulse)))
    frame = Image.alpha_composite(frame, lg.filter(ImageFilter.GaussianBlur(10)))
    Draw = ImageDraw.Draw(frame)
    Draw.ellipse([lx - 3.5, ly - 4.5, lx + 3.5, ly + 4.5], fill=(255, 236, 180, 250))

    # 6. Silky sunset water reflection shimmer (blurred organic waves, ZERO hard bars)
    water = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    wd = ImageDraw.Draw(water)
    horizon = int(H * 0.57)
    for row in range(16):
        ry = horizon + 12 + row * 24
        if ry > H - 16:
            break
        sway = math.sin(ang + row * 0.72) * (12 + row * 1.4)
        hw = max(28, 170 - row * 6 + math.sin(ang * 2 + row) * 16)
        cx_r = W * 0.34 + sway
        alpha = max(14, int(92 - row * 4.5))
        col = (255, 204, 152, alpha) if row < 7 else (112, 166, 224, alpha)
        wd.ellipse([cx_r - hw, ry - 4, cx_r + hw, ry + 4], fill=col)
    frame = Image.alpha_composite(frame, water.filter(ImageFilter.GaussianBlur(6)))

    # 7. Drifting 3D sakura petals & glowing golden firefly motes
    fg = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    fd = ImageDraw.Draw(fg)
    for p in PETALS:
        px = (p["x0"] + t * W * p["sx"] * 0.5 + math.sin(ang + p["phase"]) * 22) % W
        py = (p["y0"] + t * H * p["sy"] * 0.28) % H
        draw_sakura_petal(fd, px, py, p["size"], p["spin0"] + ang, p["color"], p["alpha"])

    mote_layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    md2 = ImageDraw.Draw(mote_layer)
    for m in MOTES:
        mx2 = m["x0"] + math.sin(ang + m["phase"]) * 16
        my2 = m["y0"] + math.cos(ang + m["phase"]) * 20
        ga = int((0.35 + 0.65 * (0.5 + 0.5 * math.sin(ang * 2 + m["phase"]))) * 220)
        rr = m["r"]
        md2.ellipse([mx2 - rr * 2.8, my2 - rr * 2.8, mx2 + rr * 2.8, my2 + rr * 2.8], fill=(*m["color"], ga // 2))
        md2.ellipse([mx2 - rr, my2 - rr, mx2 + rr, my2 + rr], fill=(255, 250, 240, ga))
    frame = Image.alpha_composite(frame, mote_layer.filter(ImageFilter.GaussianBlur(2.2)))
    frame = Image.alpha_composite(frame, fg)

    return frame.convert("RGB")


def main():
    base = make_base_painting()
    mtns = make_mountains_and_shrine()
    rgb_frames = [render_frame(i, base, mtns) for i in range(FRAMES)]
    # Save crisp un-banded RGB preview PNG
    rgb_frames[7].save(OUT_PREVIEW)
    # Build global 256-color palette with Floyd-Steinberg dithering for silky smooth GIF gradients
    palette_src = rgb_frames[7].quantize(colors=256, method=Image.Quantize.MEDIANCUT)
    q_frames = [f.quantize(palette=palette_src, dither=Image.Dither.FLOYDSTEINBERG) for f in rgb_frames]
    q_frames[0].save(
        OUT_GIF,
        save_all=True,
        append_images=q_frames[1:],
        duration=75,
        loop=0,
        optimize=True,
    )
    print(f"Generated silky GIF {OUT_GIF} ({os.path.getsize(OUT_GIF)//1024} KB, {FRAMES} frames, {W}x{H})")


if __name__ == "__main__":
    main()
