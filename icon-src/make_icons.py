"""从 ic_lienzo 设计稿生成 Android 图标素材。

源图：icon-src/logo-app-lienzo.png（512x512 RGBA，圆角方形蓝色底 + 白色调色盘图案）。
产物：
  - mipmap-*/ic_launcher_background.png  自适应图标背景层（108dp，整幅设计满铺）
  - mipmap-*/ic_launcher_monochrome.png  单色层（白色调色盘剪影，供 Android 13+ 主题图标）
  - mipmap-*/ic_launcher.png             旧版方形图标（使用原设计稿对应密度）
  - mipmap-*/ic_launcher_round.png       旧版圆形图标
"""
from PIL import Image, ImageDraw
import numpy as np
import os

ROOT = r"Q:\Dev\Projects\lienzo-color-app"
SRC = os.path.join(ROOT, "icon-src", "logo-app-lienzo.png")
ZIP_RES = r"Z:\tmp\lienzo-ic\res"
RES = os.path.join(ROOT, "app", "src", "main", "res")
PREV = os.path.join(ROOT, "icon-src")

src = Image.open(SRC).convert("RGBA")
a = np.asarray(src).astype(np.float32)
h, w, _ = a.shape
alpha = a[..., 3]
ys, xs = np.nonzero(alpha >= 200)
x0, x1, y0, y1 = xs.min(), xs.max() + 1, ys.min(), ys.max() + 1
# 取正方形裁切框（以设计圆心为中心），仅依据实心像素，避免淡边噪声扩大范围
side = max(x1 - x0, y1 - y0)
cx, cy = (x0 + x1) // 2, (y0 + y1) // 2
sx0 = max(cx - side // 2, 0)
sy0 = max(cy - side // 2, 0)
side = min(side, w - sx0, h - sy0)
print("design square", sx0, sy0, side)


def fill_transparent(rgba: np.ndarray) -> np.ndarray:
    """把透明像素用最近的不透明像素色调填充（行列方向外推），得到不透明底图。"""
    rgb = rgba[..., :3].copy()
    # 仅以实心像素（alpha >= 200）作为颜色源，避免半透明边缘的黑色 RGB 被扩散
    known = rgba[..., 3] >= 200
    # 行方向外推
    for y in range(rgb.shape[0]):
        row = known[y]
        if row.any():
            idx = np.nonzero(row)[0]
            first, last = idx[0], idx[-1]
            rgb[y, :first] = rgb[y, first]
            rgb[y, last + 1:] = rgb[y, last]
    # 行级：完全透明的行取最近有内容的行
    row_has = known.any(axis=1)
    good_rows = np.nonzero(row_has)[0]
    if len(good_rows) > 0:
        for y in range(rgb.shape[0]):
            if not row_has[y]:
                near = good_rows[np.argmin(np.abs(good_rows - y))]
                rgb[y] = rgb[near]
    # 列方向二次外推，平滑角落
    for x in range(rgb.shape[1]):
        col = known[:, x]
        if col.any():
            idx = np.nonzero(col)[0]
            first, last = idx[0], idx[-1]
            rgb[:first, x] = rgb[first, x]
            rgb[last + 1:, x] = rgb[last, x]
    # 若干次邻域平均平滑透明被填充区域
    out_rgb = rgb.copy()
    for _ in range(6):
        nb = (out_rgb + np.roll(out_rgb, 1, 0) + np.roll(out_rgb, -1, 0)
              + np.roll(out_rgb, 1, 1) + np.roll(out_rgb, -1, 1)) / 5.0
        out_rgb[~known] = nb[~known]
    res = rgba.copy()
    res[..., :3] = out_rgb
    res[..., 3] = 255
    return res


opaque = fill_transparent(a)
design = Image.fromarray(opaque.round().astype(np.uint8), "RGBA").crop((sx0, sy0, sx0 + side, sy0 + side))

# ---- 白色调色盘剪影（单色层） ----
minc = a[..., :3].min(axis=2)
glyph_alpha = np.clip((minc - 140.0) / (255.0 - 140.0), 0.0, 1.0) * np.clip(alpha / 255.0, 0.0, 1.0)
gy, gx = np.nonzero(glyph_alpha > 0.05)
gx0, gx1, gy0, gy1 = gx.min(), gx.max() + 1, gy.min(), gy.max() + 1
glyph_crop = glyph_alpha[gy0:gy1, gx0:gx1]
print("glyph bbox", gx0, gy0, gx1, gy1, "size", gx1 - gx0, gy1 - gy0)

MASTER = 2048
# 自适应图标规范：108dp 图层中仅中央 72dp 区域可见。
# 将整幅设计稿映射到中央 72dp 可见区域，外圈以边缘像素延伸填满 108dp，
# 保持原始设计比例（托盘约占可见区宽度的 48%）。
VISIBLE = MASTER * 72 // 108
inner = design.resize((VISIBLE, VISIBLE), Image.LANCZOS)
inner_arr = np.asarray(inner).astype(np.uint8)
off = (MASTER - VISIBLE) // 2
ys_idx = np.clip(np.arange(MASTER) - off, 0, VISIBLE - 1)
xs_idx = np.clip(np.arange(MASTER) - off, 0, VISIBLE - 1)
bg_arr = inner_arr[ys_idx][:, xs_idx]
bg_master = Image.fromarray(bg_arr, "RGBA")

# 单色层：与背景层同一映射
scale = VISIBLE / side
gw = round((gx1 - gx0) * scale)
gh = round((gy1 - gy0) * scale)
gx_in = off + round((gx0 - sx0) * scale)
gy_in = off + round((gy0 - sy0) * scale)
glyph_alpha_img = Image.fromarray((glyph_crop * 255.0).round().astype(np.uint8), "L").resize((gw, gh), Image.LANCZOS)
mono_master = Image.new("RGBA", (MASTER, MASTER), (0, 0, 0, 0))
white_glyph = Image.new("RGBA", (gw, gh), (255, 255, 255, 255))
mono_master.paste(white_glyph, (gx_in, gy_in), glyph_alpha_img)

DENS = {"mdpi": 1.0, "hdpi": 1.5, "xhdpi": 2.0, "xxhdpi": 3.0, "xxxhdpi": 4.0}
LEGACY = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}

# 旧版圆形图标源：在 512 原图上按设计方形内切圆裁剪
round_src = Image.new("RGBA", (w, h), (0, 0, 0, 0))
circle = Image.new("L", (w * 4, h * 4), 0)
ImageDraw.Draw(circle).ellipse((sx0 * 4, sy0 * 4, (sx0 + side) * 4 - 1, (sy0 + side) * 4 - 1), fill=255)
circle = circle.resize((w, h), Image.LANCZOS)
round_src.paste(src, (0, 0), circle)

for d, sc in DENS.items():
    outdir = os.path.join(RES, f"mipmap-{d}")
    os.makedirs(outdir, exist_ok=True)

    # 自适应背景层 108dp
    side_px = int(round(108 * sc))
    bg_master.resize((side_px, side_px), Image.LANCZOS).save(os.path.join(outdir, "ic_launcher_background.png"))
    mono_master.resize((side_px, side_px), Image.LANCZOS).save(os.path.join(outdir, "ic_launcher_monochrome.png"))

    # 旧版方形图标：直接使用 zip 中对应密度设计稿
    zip_png = os.path.join(ZIP_RES, f"mipmap-{d}", "ic_lienzo.png")
    if os.path.exists(zip_png):
        Image.open(zip_png).convert("RGBA").save(os.path.join(outdir, "ic_launcher.png"))
    else:
        lside = LEGACY[d]
        design.resize((lside, lside), Image.LANCZOS).save(os.path.join(outdir, "ic_launcher.png"))

    # 旧版圆形图标
    lside = LEGACY[d]
    round_src.resize((lside, lside), Image.LANCZOS).save(os.path.join(outdir, "ic_launcher_round.png"))

# ---- 预览：圆 / 方圆(squircle) / 圆角方 三种遮罩 ----
S = 512


def circle_mask(dr):
    dr.ellipse((0, 0, S * 4 - 1, S * 4 - 1), fill=255)


def squircle_mask(dr):
    pts = []
    n = 4
    for i in range(721):
        t = 2 * np.pi * i / 720
        ct, st = np.cos(t), np.sin(t)
        x = np.sign(ct) * abs(ct) ** (2 / n)
        y = np.sign(st) * abs(st) ** (2 / n)
        pts.append(((x + 1) / 2 * (S * 4 - 1), (y + 1) / 2 * (S * 4 - 1)))
    dr.polygon(pts, fill=255)


def round_rect_mask(dr):
    r = S * 4 * 0.22
    dr.rounded_rectangle((0, 0, S * 4 - 1, S * 4 - 1), radius=r, fill=255)


def make_preview(mask_fn):
    # 自适应图标规范：108dp 图层中仅中央 72dp 区域可见，遮罩作用于该区域
    crop_side = S * 72 // 108
    off = (S - crop_side) // 2
    layer = bg_master.resize((S, S), Image.LANCZOS).crop((off, off, off + crop_side, off + crop_side))
    layer = layer.resize((S, S), Image.LANCZOS)
    m = Image.new("L", (S * 4, S * 4), 0)
    mask_fn(ImageDraw.Draw(m))
    m = m.resize((S, S), Image.LANCZOS)
    out = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    out.paste(layer, (0, 0), m)
    return out


sheet = Image.new("RGBA", (S * 3 + 80, S + 160), (28, 28, 32, 255))
for i, fn in enumerate([circle_mask, squircle_mask, round_rect_mask]):
    sheet.alpha_composite(make_preview(fn), (20 + i * (S + 20), 20))
sheet.save(os.path.join(PREV, "preview_masks.png"))

sheet2 = Image.new("RGBA", (S * 3 + 80, 300), (28, 28, 32, 255))
for i, fn in enumerate([circle_mask, squircle_mask, round_rect_mask]):
    for j, sz in enumerate([192, 96, 48]):
        ic = make_preview(fn).resize((sz, sz), Image.LANCZOS)
        sheet2.alpha_composite(ic, (20 + i * (S + 20) + j * 100, 40 + (192 - sz) // 2))
sheet2.save(os.path.join(PREV, "preview_sizes.png"))
print("done")
