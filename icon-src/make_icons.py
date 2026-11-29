"""从 Ln 源图生成 Android 自适应图标素材（前景 PNG / 单色层 / 旧版图标 / 预览图）。"""
from PIL import Image, ImageDraw, ImageFilter
import numpy as np
import os

ROOT = r"Q:\Dev\Projects\lienzo-color-app"
SRC = os.path.join(ROOT, "icon-src", "source_v6.png")
RES = os.path.join(ROOT, "app", "src", "main", "res")
PREV = os.path.join(ROOT, "icon-src")

BG = (246, 244, 239)          # 源图米白底
CONTENT_W_RATIO = 0.66        # 内容宽度占 108dp 画布的比例

im = Image.open(SRC).convert("RGB")
a = np.asarray(im).astype(np.float32)
bg = np.array(BG, dtype=np.float32)

dist = np.sqrt(((a - bg) ** 2).sum(axis=2))
# 羽化阈值：网格线（与底色差异约 35）被排除，L 与红方块保留
alpha = np.clip((dist - 55.0) / 40.0, 0.0, 1.0)

# 用“强内容”确定裁切框，避免图像边角的网格线把 bbox 撑到整幅
strong = dist > 120
ys, xs = np.nonzero(strong)
pad = 6
x0, x1 = max(xs.min() - pad, 0), min(xs.max() + 1 + pad, a.shape[1])
y0, y1 = max(ys.min() - pad, 0), min(ys.max() + 1 + pad, a.shape[0])
print("content bbox", x0, y0, x1, y1, "size", x1 - x0, y1 - y0)

# 只保留强内容附近 2px 的范围，彻底排除网格线残留
strong_img = Image.fromarray((strong * 255).astype(np.uint8), "L")
dilated = strong_img.filter(ImageFilter.MaxFilter(5))
limit = np.asarray(dilated).astype(np.float32) / 255.0
alpha = alpha * limit

rgba = np.dstack([a, alpha * 255.0]).astype(np.uint8)
content = Image.fromarray(rgba, "RGBA").crop((x0, y0, x1, y1))
cw, ch = content.size

MASTER = 2048
target_w = int(MASTER * CONTENT_W_RATIO)
target_h = round(ch * target_w / cw)
scaled = content.resize((target_w, target_h), Image.LANCZOS)

master = Image.new("RGBA", (MASTER, MASTER), (0, 0, 0, 0))
master.paste(scaled, ((MASTER - target_w) // 2, (MASTER - target_h) // 2), scaled)

# 单色层：内容统一为白色（系统负责着色），保持相同布局
arr = np.asarray(master).copy()
arr[..., 0:3] = 255
mono_master = Image.fromarray(arr, "RGBA")

DENS = {"mdpi": 1.0, "hdpi": 1.5, "xhdpi": 2.0, "xxhdpi": 3.0, "xxxhdpi": 4.0}
LEGACY = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}

for d, scale in DENS.items():
    outdir = os.path.join(RES, f"mipmap-{d}")
    os.makedirs(outdir, exist_ok=True)

    # 自适应图标前景：108dp
    side = int(round(108 * scale))
    fg = master.resize((side, side), Image.LANCZOS)
    fg.save(os.path.join(outdir, "ic_launcher_foreground.png"))

    mono = mono_master.resize((side, side), Image.LANCZOS)
    mono.save(os.path.join(outdir, "ic_launcher_monochrome.png"))

    # 旧版图标（含米白底）
    lside = LEGACY[d]
    inline = round(lside * 0.86)
    inner = master.resize((inline, inline), Image.LANCZOS)
    legacy = Image.new("RGBA", (lside, lside), BG + (255,))
    legacy.alpha_composite(inner, ((lside - inline) // 2, (lside - inline) // 2))
    legacy.convert("RGB").save(os.path.join(outdir, "ic_launcher.png"))

    # 圆形旧版
    rnd = Image.new("RGBA", (lside, lside), (0, 0, 0, 0))
    circle = Image.new("L", (lside * 4, lside * 4), 0)
    ImageDraw.Draw(circle).ellipse((0, 0, lside * 4 - 1, lside * 4 - 1), fill=255)
    circle = circle.resize((lside, lside), Image.LANCZOS)
    rnd.paste(legacy.convert("RGB"), (0, 0), circle)
    rnd.save(os.path.join(outdir, "ic_launcher_round.png"))

# ---- 预览：圆 / 方圆(squircle) / 圆角方 三种遮罩，外加深色底检查 ----
S = 512
def make_preview(mask_fn, bg_color):
    layer = Image.new("RGBA", (S, S), bg_color + (255,))
    fg = master.resize((S, S), Image.LANCZOS)
    layer.alpha_composite(fg)
    m = Image.new("L", (S * 4, S * 4), 0)
    mask_fn(ImageDraw.Draw(m))
    m = m.resize((S, S), Image.LANCZOS)
    out = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    out.paste(layer, (0, 0), m)
    return out

def circle_mask(d):
    d.ellipse((0, 0, S * 4 - 1, S * 4 - 1), fill=255)

def squircle_mask(d):
    # 近似 superellipse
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

sheet = Image.new("RGBA", (S * 3 + 80, S + 160), (28, 28, 32, 255))
for i, fn in enumerate([circle_mask, squircle_mask, round_rect_mask]):
    icon = make_preview(fn, BG)
    sheet.alpha_composite(icon, (20 + i * (S + 20), 20))
small = Icon = None
# 小尺寸可读性：48dp 与 24dp
sheet2 = Image.new("RGBA", (S * 3 + 80, 300), (28, 28, 32, 255))
for i, fn in enumerate([circle_mask, squircle_mask, round_rect_mask]):
    for j, sz in enumerate([192, 96, 48]):
        ic = make_preview(fn, BG).resize((sz, sz), Image.LANCZOS)
        sheet2.alpha_composite(ic, (20 + i * (S + 20) + j * 100, 40 + (192 - sz) // 2))

sheet.save(os.path.join(PREV, "preview_masks.png"))
sheet2.save(os.path.join(PREV, "preview_sizes.png"))
print("done")
