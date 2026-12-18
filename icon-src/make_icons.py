"""从 Lienzo 品牌图生成 Android 自适应图标素材（前景 / 单色 / 旧版图标 / 预览）。

源图：icon-src/logo-app-lienzo.png（黑底 + 蓝色 L + 白色 ienzo）。
"""
from PIL import Image, ImageDraw
import numpy as np
import os

ROOT = r"Q:\Dev\Projects\lienzo-color-app"
SRC = os.path.join(ROOT, "icon-src", "logo-app-lienzo.png")
RES = os.path.join(ROOT, "app", "src", "main", "res")
PREV = os.path.join(ROOT, "icon-src")

BG = (0, 0, 0)                 # 图标底色：纯黑
CONTENT_W_RATIO = 0.66         # 内容宽度占 108dp 画布的比例（落在安全区内）
LEGACY_RATIO = 0.72            # 旧版图标中内容宽度占比

im = Image.open(SRC).convert("RGB")
a = np.asarray(im).astype(np.float32)
mx = a.max(axis=2)
alpha = np.clip(mx / 255.0, 0.0, 1.0)
# 反预乘：还原纯色，叠加到黑底时与原图一致
rgb = np.clip(a / np.maximum(alpha, 1e-4)[..., None], 0.0, 255.0)
alpha = np.where(alpha < 0.02, 0.0, alpha)
rgba = np.dstack([rgb, alpha * 255.0]).astype(np.uint8)
content_img = Image.fromarray(rgba, "RGBA")

ys, xs = np.nonzero(alpha > 0.02)
pad = 4
x0, x1 = max(xs.min() - pad, 0), min(xs.max() + 1 + pad, a.shape[1])
y0, y1 = max(ys.min() - pad, 0), min(ys.max() + 1 + pad, a.shape[0])
content = content_img.crop((x0, y0, x1, y1))
cw, ch = content.size
print("content bbox", x0, y0, x1, y1, "size", cw, ch)

MASTER = 2048
tw = int(MASTER * CONTENT_W_RATIO)
th = round(ch * tw / cw)
scaled = content.resize((tw, th), Image.LANCZOS)
master = Image.new("RGBA", (MASTER, MASTER), (0, 0, 0, 0))
master.paste(scaled, ((MASTER - tw) // 2, (MASTER - th) // 2), scaled)

# 单色层：统一白色，仅保留形状（系统负责着色）
mono_arr = np.asarray(master).copy()
mono_arr[..., 0:3] = 255
mono_master = Image.fromarray(mono_arr, "RGBA")

DENS = {"mdpi": 1.0, "hdpi": 1.5, "xhdpi": 2.0, "xxhdpi": 3.0, "xxxhdpi": 4.0}
LEGACY = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}

for d, scale in DENS.items():
    outdir = os.path.join(RES, f"mipmap-{d}")
    os.makedirs(outdir, exist_ok=True)

    # 自适应图标前景：108dp
    side = int(round(108 * scale))
    master.resize((side, side), Image.LANCZOS).save(os.path.join(outdir, "ic_launcher_foreground.png"))
    mono_master.resize((side, side), Image.LANCZOS).save(os.path.join(outdir, "ic_launcher_monochrome.png"))

    # 旧版图标（黑底 + 品牌图）
    lside = LEGACY[d]
    inline = round(lside * LEGACY_RATIO)
    inner = master.resize((inline, inline), Image.LANCZOS)
    legacy = Image.new("RGBA", (lside, lside), BG + (255,))
    legacy.alpha_composite(inner, ((lside - inline) // 2, (lside - inline) // 2))
    legacy.convert("RGB").save(os.path.join(outdir, "ic_launcher.png"))

    # 圆形旧版：黑圆 + 品牌图
    rnd = Image.new("RGBA", (lside, lside), (0, 0, 0, 0))
    circle = Image.new("L", (lside * 4, lside * 4), 0)
    ImageDraw.Draw(circle).ellipse((0, 0, lside * 4 - 1, lside * 4 - 1), fill=255)
    circle = circle.resize((lside, lside), Image.LANCZOS)
    rnd.paste(legacy.convert("RGB"), (0, 0), circle)
    rnd.save(os.path.join(outdir, "ic_launcher_round.png"))

# ---- 预览：圆 / 方圆(squircle) / 圆角方 三种遮罩 ----
S = 512


def circle_mask(d):
    d.ellipse((0, 0, S * 4 - 1, S * 4 - 1), fill=255)


def squircle_mask(d):
    pts = []
    n = 4
    for i in range(721):
        t = 2 * np.pi * i / 720
        ct, st = np.cos(t), np.sin(t)
        x = np.sign(ct) * abs(ct) ** (2 / n)
        y = np.sign(st) * abs(st) ** (2 / n)
        pts.append(((x + 1) / 2 * (S * 4 - 1), (y + 1) / 2 * (S * 4 - 1)))
    d.polygon(pts, fill=255)


def round_rect_mask(d):
    r = S * 4 * 0.22
    d.rounded_rectangle((0, 0, S * 4 - 1, S * 4 - 1), radius=r, fill=255)


def make_preview(mask_fn, bg_color):
    layer = Image.new("RGBA", (S, S), bg_color + (255,))
    layer.alpha_composite(master.resize((S, S), Image.LANCZOS))
    m = Image.new("L", (S * 4, S * 4), 0)
    mask_fn(ImageDraw.Draw(m))
    m = m.resize((S, S), Image.LANCZOS)
    out = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    out.paste(layer, (0, 0), m)
    return out


sheet = Image.new("RGBA", (S * 3 + 80, S + 160), (28, 28, 32, 255))
for i, fn in enumerate([circle_mask, squircle_mask, round_rect_mask]):
    sheet.alpha_composite(make_preview(fn, BG), (20 + i * (S + 20), 20))
sheet.save(os.path.join(PREV, "preview_masks.png"))

sheet2 = Image.new("RGBA", (S * 3 + 80, 300), (28, 28, 32, 255))
for i, fn in enumerate([circle_mask, squircle_mask, round_rect_mask]):
    for j, sz in enumerate([192, 96, 48]):
        ic = make_preview(fn, BG).resize((sz, sz), Image.LANCZOS)
        sheet2.alpha_composite(ic, (20 + i * (S + 20) + j * 100, 40 + (192 - sz) // 2))
sheet2.save(os.path.join(PREV, "preview_sizes.png"))
print("done")
