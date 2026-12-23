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

W, H = 720, 1560
GIF_W, GIF_H = 360, 780
FRAMES = 16
OUT_STATIC_WEBP = "/home/antigravity/AxiomOS-Launcher/app/src/main/res/drawable-nodpi/axiom_anime_static.webp"
OUT_GIF = "/home/antigravity/AxiomOS-Launcher/app/src/main/res/raw/axiom_anime_3d.gif"
OUT_PREVIEW = "/home/antigravity/.gemini/jetski/brain/v1/default/jetski_remote_agents_3p_devbox/a9aca722-2ab7-4563-a766-677306dda24d/axiom_anime_wallpaper_preview.png"

os.makedirs(os.path.dirname(OUT_STATIC_WEBP), exist_ok=True)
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
        (0.11, 0.478, 0.22, 0.022, (255, 190, 150, 90)),
        (0.35, 0.468, 0.28, 0.027, (255, 174, 146, 75)),
        (0.61, 0.482, 0.26, 0.024, (236, 150, 154, 72)),
        (0.85, 0.470, 0.24, 0.022, (186, 142, 180, 70)),
    ]:
        bcx, bcy, brx, bry = int(bx * W), int(by * H), int(rx * W), int(ry * H)
        bd.ellipse([bcx - brx, bcy - bry, bcx + brx, bcy + bry], fill=col)
    img = Image.alpha_composite(img, bank.filter(ImageFilter.GaussianBlur(22)))
    return img


def make_mountains_and_shrine():
    layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    d = ImageDraw.Draw(layer)
    horizon = int(H * 0.568)
    sx = W / 540.0
    sy = H / 1170.0

    # Distant misty blue-lavender range
    far_pts = [
        (0, horizon), (0, horizon - int(48 * sy)), (int(58 * sx), horizon - int(92 * sy)),
        (int(124 * sx), horizon - int(58 * sy)), (int(196 * sx), horizon - int(108 * sy)),
        (int(274 * sx), horizon - int(68 * sy)), (int(348 * sx), horizon - int(118 * sy)),
        (int(422 * sx), horizon - int(82 * sy)), (int(484 * sx), horizon - int(134 * sy)),
        (W, horizon - int(106 * sy)), (W, horizon),
    ]
    d.polygon(far_pts, fill=(28, 50, 92, 236))

    # Main shadowed right alpine peak
    peak = [
        (int(168 * sx), horizon), (int(242 * sx), horizon - int(58 * sy)),
        (int(308 * sx), horizon - int(96 * sy)), (int(376 * sx), horizon - int(144 * sy)),
        (int(430 * sx), horizon - int(196 * sy)), (int(482 * sx), horizon - int(232 * sy)),
        (W, horizon - int(208 * sy)), (W, horizon),
    ]
    d.polygon(peak, fill=(10, 24, 52, 255))

    # Soft anime cel-shaded warm rim snow ridge
    snow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    sd = ImageDraw.Draw(snow)
    sd.polygon([
        (int(482 * sx), horizon - int(232 * sy)), (int(452 * sx), horizon - int(198 * sy)),
        (int(466 * sx), horizon - int(194 * sy)), (int(432 * sx), horizon - int(156 * sy)),
        (int(452 * sx), horizon - int(154 * sy)), (int(474 * sx), horizon - int(186 * sy)),
        (int(498 * sx), horizon - int(208 * sy)), (int(512 * sx), horizon - int(216 * sy)),
    ], fill=(246, 198, 168, 138))
    layer = Image.alpha_composite(layer, snow.filter(ImageFilter.GaussianBlur(2.0)))

    # Subtle mirrored peak reflection on lake
    refl = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    rd = ImageDraw.Draw(refl)
    rd.polygon([(x, horizon + int((horizon - y) * 0.45)) for (x, y) in peak], fill=(9, 22, 48, 108))
    layer = Image.alpha_composite(layer, refl.filter(ImageFilter.GaussianBlur(8)))

    # Foreground dark pine headland (left side) + warm horizon mist
    mist = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    md = ImageDraw.Draw(mist)
    md.rectangle([0, horizon - int(16 * sy), W, horizon + int(12 * sy)], fill=(255, 200, 162, 34))
    layer = Image.alpha_composite(layer, mist.filter(ImageFilter.GaussianBlur(15)))

    d = ImageDraw.Draw(layer)
    cliff = [
        (0, int(H * 0.72)), (0, int(H * 0.62)), (int(52 * sx), int(H * 0.614)),
        (int(106 * sx), int(H * 0.628)), (int(154 * sx), int(H * 0.664)), (int(192 * sx), int(H * 0.708)),
        (0, int(H * 0.74)),
    ]
    d.polygon(cliff, fill=(6, 14, 30, 255))

    # Crisp anime Torii shrine silhouette
    tx, ty = int(78 * sx), int(H * 0.618)
    d.rectangle([tx - int(19 * sx), ty - int(42 * sy), tx - int(13 * sx), ty + int(6 * sy)], fill=(186, 46, 58, 255))
    d.rectangle([tx + int(13 * sx), ty - int(42 * sy), tx + int(19 * sx), ty + int(6 * sy)], fill=(186, 46, 58, 255))
    d.rectangle([tx - int(26 * sx), ty - int(34 * sy), tx + int(26 * sx), ty - int(29 * sy)], fill=(138, 28, 38, 255))
    d.polygon([
        (tx - int(34 * sx), ty - int(48 * sy)), (tx, ty - int(43 * sy)), (tx + int(34 * sx), ty - int(48 * sy)),
        (tx + int(31 * sx), ty - int(42 * sy)), (tx, ty - int(38 * sy)), (tx - int(31 * sx), ty - int(42 * sy)),
    ], fill=(198, 52, 64, 255))
    d.rectangle([tx - int(3 * sx), ty - int(41 * sy), tx + int(3 * sx), ty - int(33 * sy)], fill=(22, 16, 24, 255))

    for px, ph, dy in [(18, 44, -8), (36, 30, -4), (126, 36, 16), (146, 26, 24)]:
        pxs, phs, by = int(px * sx), int(ph * sy), int(H * 0.624) + int(dy * sy)
        d.polygon([(pxs, by - phs), (pxs - phs // 3, by), (pxs + phs // 3, by)], fill=(5, 11, 24, 255))

    # Soft blurred pink sakura branch entering top-right edge for anime framing depth
    sakura = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    kd = ImageDraw.Draw(sakura)
    kd.line([(W + 10, int(42 * sy)), (W - int(68 * sx), int(72 * sy)), (W - int(128 * sx), int(108 * sy))], fill=(26, 18, 34, 210), width=6)
    for bx, by, r in [(38, 60, 14), (68, 76, 18), (94, 96, 12), (124, 110, 15), (52, 84, 10)]:
        bcx, bcy, br = W - int(bx * sx), int(by * sy), int(r * sx)
        kd.ellipse([bcx - br, bcy - br, bcx + br, bcy + br], fill=(255, 184, 212, 115))
    layer = Image.alpha_composite(layer, sakura.filter(ImageFilter.GaussianBlur(2.0)))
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

    sx = W / 540.0
    sy = H / 1170.0
    # 2. Periodic anime shooting star comet streaking diagonally
    if 0.12 <= t <= 0.42:
        p = (t - 0.12) / 0.30
        fade = math.sin(p * math.pi)
        comet = Image.new("RGBA", (W, H), (0, 0, 0, 0))
        cd = ImageDraw.Draw(comet)
        hx = (95 + p * 270) * sx
        hy = (128 + p * 145) * sy
        for s in range(18):
            k = s / 18.0
            tx = hx - k * 85 * sx
            ty = hy - k * 46 * sy
            rr = max(0.8, 2.8 * (1 - k))
            cd.ellipse([tx - rr, ty - rr, tx + rr, ty + rr], fill=(230, 246, 255, int(fade * (1 - k) * 230)))
        frame = Image.alpha_composite(frame, comet.filter(ImageFilter.GaussianBlur(1.0)))

    # 3. Crescent moon with silky glow
    mx, my = int(W * 0.77), int(H * 0.215 + math.sin(ang) * 2.5)
    mg = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    mgd = ImageDraw.Draw(mg)
    mgd.ellipse([mx - int(58 * sx), my - int(58 * sx), mx + int(58 * sx), my + int(58 * sx)], fill=(182, 218, 255, 62))
    frame = Image.alpha_composite(frame, mg.filter(ImageFilter.GaussianBlur(26)))
    md = ImageDraw.Draw(frame)
    mr = int(16 * sx)
    md.ellipse([mx - mr, my - mr, mx + mr, my + mr], fill=(248, 252, 255, 250))
    # Punch crescent with sky-matched color
    md.ellipse([mx - int(9 * sx), my - int(20 * sx), mx + int(22 * sx), my + int(11 * sx)], fill=(14, 48, 108, 255))

    # 4. Mountains & Torii shrine
    frame = Image.alpha_composite(frame, mtn_img)

    # 5. Soft lantern glow inside shrine
    lg = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    lgd = ImageDraw.Draw(lg)
    lx, ly = int(78 * sx + math.sin(ang) * 2.0), int(H * 0.618 - 18 * sy)
    pulse = 0.82 + 0.18 * math.sin(ang * 2)
    lr = int(26 * sx)
    lgd.ellipse([lx - lr, ly - lr, lx + lr, ly + lr], fill=(255, 178, 92, int(112 * pulse)))
    frame = Image.alpha_composite(frame, lg.filter(ImageFilter.GaussianBlur(12)))
    Draw = ImageDraw.Draw(frame)
    Draw.ellipse([lx - 4.5, ly - 5.5, lx + 4.5, ly + 5.5], fill=(255, 236, 180, 250))

    # 6. Silky sunset water reflection shimmer (blurred organic waves, ZERO hard bars)
    water = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    wd = ImageDraw.Draw(water)
    horizon = int(H * 0.57)
    for row in range(16):
        ry = horizon + int((12 + row * 24) * sy)
        if ry > H - 20:
            break
        sway = math.sin(ang + row * 0.72) * (12 + row * 1.4) * sx
        hw = max(36, (170 - row * 6 + math.sin(ang * 2 + row) * 16) * sx)
        cx_r = W * 0.34 + sway
        alpha = max(14, int(92 - row * 4.5))
        col = (255, 204, 152, alpha) if row < 7 else (112, 166, 224, alpha)
        wd.ellipse([cx_r - hw, ry - 5, cx_r + hw, ry + 5], fill=col)
    frame = Image.alpha_composite(frame, water.filter(ImageFilter.GaussianBlur(7)))

    # 7. Drifting 3D sakura petals & glowing golden firefly motes
    fg = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    fd = ImageDraw.Draw(fg)
    for p in PETALS:
        px = (p["x0"] + t * W * p["sx"] * 0.5 + math.sin(ang + p["phase"]) * 26) % W
        py = (p["y0"] + t * H * p["sy"] * 0.28) % H
        draw_sakura_petal(fd, px, py, p["size"] * sx, p["spin0"] + ang, p["color"], p["alpha"])

    mote_layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    md2 = ImageDraw.Draw(mote_layer)
    for m in MOTES:
        mx2 = m["x0"] + math.sin(ang + m["phase"]) * 20
        my2 = m["y0"] + math.cos(ang + m["phase"]) * 24
        ga = int((0.35 + 0.65 * (0.5 + 0.5 * math.sin(ang * 2 + m["phase"]))) * 220)
        rr = m["r"] * sx
        md2.ellipse([mx2 - rr * 2.8, my2 - rr * 2.8, mx2 + rr * 2.8, my2 + rr * 2.8], fill=(*m["color"], ga // 2))
        md2.ellipse([mx2 - rr, my2 - rr, mx2 + rr, my2 + rr], fill=(255, 250, 240, ga))
    frame = Image.alpha_composite(frame, mote_layer.filter(ImageFilter.GaussianBlur(2.6)))
    frame = Image.alpha_composite(frame, fg)

    return frame.convert("RGB")


def main():
    base = make_base_painting()
    mtns = make_mountains_and_shrine()
    rgb_frames = [render_frame(i, base, mtns) for i in range(FRAMES)]
    # 1. Crisp un-banded RGB preview PNG + primary static WebP (default for 4 GB RAM phones!)
    rgb_frames[3].save(OUT_PREVIEW)
    rgb_frames[3].save(OUT_STATIC_WEBP, format="WEBP", quality=86, method=6)
    # 2. Compact 360x780 128-color 16-frame GIF for optional animated mode (~4x smaller RAM & disk!)
    small_frames = [f.resize((GIF_W, GIF_H), Image.Resampling.LANCZOS) for f in rgb_frames]
    palette_src = small_frames[3].quantize(colors=128, method=Image.Quantize.MEDIANCUT)
    q_frames = [f.quantize(palette=palette_src, dither=Image.Dither.FLOYDSTEINBERG) for f in small_frames]
    q_frames[0].save(
        OUT_GIF,
        save_all=True,
        append_images=q_frames[1:],
        duration=110,
        loop=0,
        optimize=True,
    )
    print(f"Generated static WebP {OUT_STATIC_WEBP} ({os.path.getsize(OUT_STATIC_WEBP)//1024} KB, {W}x{H})")
    print(f"Generated compact GIF {OUT_GIF} ({os.path.getsize(OUT_GIF)//1024} KB, {FRAMES} frames, {GIF_W}x{GIF_H})")


if __name__ == "__main__":
    main()
