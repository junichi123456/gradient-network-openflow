#!/usr/bin/env python3
"""町の概略図 (town_sketch.png) から、ハコニワの歩行マスクと地面テクスチャ、確認用の重ね画像を作る。

決定的（乱数なし）。入力 docs/design/scenario/town_sketch.png (740x610)、設定 Data/story/hub_map.json。
出力:
  Data/story/hub_walkmask.png        土地=128 / 道=255 / 不可=0 の8bitグレー（画像座標、740x610）
  Assets/Hub/hub_ground.png          仮の地面（土地=薄緑 / 道=薄茶 / 外=透明、同じ740x610。表示は最近傍で4倍）
  docs/design/scenario/town_overlay.png  スケッチに土地の輪郭・区画・施設/スロット/障害物の枠を重ねた確認画像
使い方: /usr/bin/python3 Tools/extract_hub_mask.py [--check]   (--check は書き出さず、現在のファイルと一致するか見る)
numpy と PIL だけを使う（scipy 不要）。
"""
import json
import sys
from collections import deque
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = Path(__file__).resolve().parent.parent
SKETCH = ROOT / "docs/design/scenario/town_sketch.png"
MAP = ROOT / "Data/story/hub_map.json"
OUT_MASK = ROOT / "Data/story/hub_walkmask.png"
OUT_GROUND = ROOT / "Assets/Hub/hub_ground.png"
OUT_OVERLAY = ROOT / "docs/design/scenario/town_overlay.png"

V_BLOCK, V_LAND, V_PATH = 0, 128, 255
ERODE_PX = 2          # 青灰色の輪郭の内側に寄せる（画像px）。歩ける土地は輪郭より内側だけ
GROUND_LAND = (184, 214, 150, 255)
GROUND_PATH = (222, 196, 150, 255)


def flood(passable: np.ndarray, seeds) -> np.ndarray:
    """4近傍の幅優先塗りつぶし。passable の真の画素のうち seeds から連結なものを返す。"""
    h, w = passable.shape
    seen = np.zeros_like(passable, dtype=bool)
    q = deque()
    for (y, x) in seeds:
        if passable[y, x] and not seen[y, x]:
            seen[y, x] = True
            q.append((y, x))
    while q:
        y, x = q.popleft()
        for ny, nx in ((y - 1, x), (y + 1, x), (y, x - 1), (y, x + 1)):
            if 0 <= ny < h and 0 <= nx < w and passable[ny, nx] and not seen[ny, nx]:
                seen[ny, nx] = True
                q.append((ny, nx))
    return seen


def largest_component(mask: np.ndarray) -> np.ndarray:
    h, w = mask.shape
    left = mask.copy()
    best = None
    best_n = 0
    for y in range(h):
        for x in range(w):
            if left[y, x]:
                comp = flood(left, [(y, x)])
                n = int(comp.sum())
                left &= ~comp
                if n > best_n:
                    best, best_n = comp, n
    return best


def morph(mask: np.ndarray, size: int, grow: bool) -> np.ndarray:
    im = Image.fromarray((mask * 255).astype(np.uint8))
    f = ImageFilter.MaxFilter(size) if grow else ImageFilter.MinFilter(size)
    return np.array(im.filter(f)) > 127


def extract():
    rgb = np.array(Image.open(SKETCH).convert("RGB")).astype(int)
    h, w, _ = rgb.shape
    mx, mn = rgb.max(axis=2), rgb.min(axis=2)

    # 外側 = 市松模様・余白（紙）。ほぼ無彩色で明るい画素のうち、画像の縁から連結なもの。
    bg = ((mx - mn) <= 7) & (mn >= 222)
    border = [(y, x) for y in range(h) for x in (0, w - 1)] + [(y, x) for x in range(w) for y in (0, h - 1)]
    outside = flood(bg, border)

    # 土地 = 外側でない画素の最大連結成分（枠の蔓草は紙で隔てられた別成分なので落ちる）＋ 内部の穴（白い壁など）
    land = largest_component(~outside)
    holes = ~flood(~land, border)          # 縁から届かない非土地 = 内部の穴
    land = land | (holes & ~land)
    # 細い飛び出し（輪郭の線・鳥など）を落とすため、開演算で整える
    land = morph(morph(land, 5, False), 5, True) & land
    walk = land.copy()
    for _ in range(ERODE_PX):
        walk = morph(walk, 3, False)

    # 道 = 薄茶・石畳（赤 > 緑 > 青 で、紙より暗くない暖色）。土地の内側だけ。
    r, g, b = rgb[..., 0], rgb[..., 1], rgb[..., 2]
    warm = (r - g >= 7) & (r - g <= 30) & (g > b + 12) & (r - b >= 22) & (r - b <= 60) & (r >= 235) & (g >= 215)
    path = warm & walk
    path = morph(morph(path, 7, True), 7, False)     # 石の隙間を閉じる
    path = morph(morph(path, 7, False), 7, True)     # 点状のノイズを落とす
    path &= walk

    mask = np.zeros((h, w), dtype=np.uint8)
    mask[walk] = V_LAND
    mask[path] = V_PATH
    return mask, land


def ground_image(mask: np.ndarray) -> Image.Image:
    h, w = mask.shape
    a = np.zeros((h, w, 4), dtype=np.uint8)
    a[mask == V_LAND] = GROUND_LAND
    a[mask == V_PATH] = GROUND_PATH
    return Image.fromarray(a, "RGBA")


def load_map():
    return json.loads(MAP.read_text(encoding="utf-8"))


def overlay(mask: np.ndarray, land: np.ndarray, hm) -> Image.Image:
    im = Image.open(SKETCH).convert("RGB")
    over = Image.new("RGBA", im.size, (0, 0, 0, 0))
    d = ImageDraw.Draw(over)
    # 歩ける土地(青)と道(オレンジ)を半透明で塗る
    tint = np.zeros((*mask.shape, 4), dtype=np.uint8)
    tint[mask == V_LAND] = (40, 120, 255, 45)
    tint[mask == V_PATH] = (255, 150, 0, 70)
    over = Image.alpha_composite(over, Image.fromarray(tint, "RGBA"))
    d = ImageDraw.Draw(over)
    try:
        font = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 10)
    except OSError:
        font = ImageFont.load_default()

    # 土地の輪郭（歩ける範囲の縁）= 赤
    edge = mask > 0
    er = morph(edge, 3, False)
    ring = edge & ~er
    ys, xs = np.nonzero(ring)
    for y, x in zip(ys, xs):
        d.point((x, y), fill=(230, 0, 0, 255))

    colors = {"north": (0, 150, 0), "center": (160, 0, 200), "west": (0, 140, 160), "south": (200, 120, 0)}
    for a in hm.get("areas", []):
        pts = [tuple(p) for p in a["polygon"]]
        c = colors.get(a["id"], (60, 60, 60))
        d.line(pts + [pts[0]], fill=c + (255,), width=1)
        cx = sum(p[0] for p in pts) / len(pts); cy = sum(p[1] for p in pts) / len(pts)
        d.text((cx - 14, cy - 5), a["id"], fill=c + (255,), font=font)

    def box(cx, cy, w_, h_, col, label=None, fill=None):
        rect = (cx - w_ / 2, cy - h_ / 2, cx + w_ / 2, cy + h_ / 2)
        d.rectangle(rect, outline=col + (255,), fill=(fill + (70,)) if fill else None)
        if label:
            d.text((rect[0], rect[1] - 10), label, fill=col + (255,), font=font)

    for o in hm.get("obstacles", []):
        col = (120, 60, 0)
        if o["shape"] == "circle":
            cx, cy = o["center"]; r_ = o["radius"]
            d.ellipse((cx - r_, cy - r_, cx + r_, cy + r_), outline=col + (255,), fill=col + (60,))
        else:
            x, y, w_, h_ = o["rect"]
            d.rectangle((x, y, x + w_, y + h_), outline=col + (255,), fill=col + (60,))
    for s in hm.get("slots", []):
        box(s["position"][0], s["position"][1], *s["size"], (110, 110, 110), s["id"].replace("slot_", "s"))
    for f in hm.get("fixtures", []):
        if "size" in f:
            box(f["position"][0], f["position"][1], *f["size"], (0, 0, 220), f["id"], fill=(0, 0, 220))
        if "stand" in f:
            sx, sy = f["stand"]
            d.ellipse((sx - 3, sy - 3, sx + 3, sy + 3), outline=(0, 0, 220, 255), fill=(0, 0, 220, 255))
    for f in hm.get("facilities", []):
        if f["id"] == "lab":
            continue
        box(f["position"][0], f["position"][1], *f["size"], (220, 0, 0), f["id"], fill=(220, 0, 0))
        sx, sy = f["front"]
        d.ellipse((sx - 3, sy - 3, sx + 3, sy + 3), outline=(220, 0, 0, 255), fill=(220, 0, 0, 255))
    sp = hm.get("spawn")
    if sp:
        d.line((sp[0] - 7, sp[1], sp[0] + 7, sp[1]), fill=(255, 0, 255, 255), width=2)
        d.line((sp[0], sp[1] - 7, sp[0], sp[1] + 7), fill=(255, 0, 255, 255), width=2)
        d.text((sp[0] + 8, sp[1] - 14), "spawn", fill=(255, 0, 255, 255), font=font)
    out = Image.alpha_composite(im.convert("RGBA"), over).convert("RGB")
    return out.resize((im.width * 2, im.height * 2), Image.NEAREST)


def main():
    check = "--check" in sys.argv
    mask, land = extract()
    ground = ground_image(mask)
    hm = load_map()
    ov = overlay(mask, land, hm)
    if check:
        cur = np.array(Image.open(OUT_MASK))
        same = cur.shape == mask.shape and (cur == mask).all()
        print("mask identical" if same else "mask DIFFERS")
        sys.exit(0 if same else 1)
    OUT_MASK.parent.mkdir(parents=True, exist_ok=True)
    OUT_GROUND.parent.mkdir(parents=True, exist_ok=True)
    Image.fromarray(mask, "L").save(OUT_MASK)
    ground.save(OUT_GROUND)
    ov.save(OUT_OVERLAY)
    print("land px", int((mask > 0).sum()), "path px", int((mask == V_PATH).sum()))


if __name__ == "__main__":
    main()
