"""
NB B2 室內導航：由 nb2f-floorplan.json 產生格網，並用 A* 找路徑。

座標系（與平面圖相同）：
    單位公尺，原點 (0,0) = 北牆與西牆交角，x 向東、y 向南。

用法：
    python nb2f_astar.py                      # 跑內建範例（NB201 後門 → 國際會議廳樓梯入口）
    python nb2f_astar.py 4.55 0.5 40.5 10.8    # 自訂起點 (x, y) 與終點 (x, y)
    python nb2f_astar.py --k 3                 # 同起終點找 3 條不同路線
    python nb2f_astar.py --near 電梯 15.1 0.5   # 從 (15.1, 0.5) 去最近的電梯（也可 出口、國際會議廳）
    python nb2f_astar.py --place 排球場 65.95 0.5  # 其他大樓：M 棟走西側電梯、N 棟（圖書館）走東側電梯
    python nb2f_astar.py --png                 # 改用畫的黑白地圖（優先讀 nb2f-grid-draw.png）

只需要 numpy；畫圖需要 Pillow（沒有也能跑）。
"""
import heapq
import json
import math
import sys
from pathlib import Path

import numpy as np

RES = 0.1        # 格子大小（公尺）。0.1 m = 10 cm
CLEARANCE = 0.3  # 障礙物外擴距離（公尺），讓路徑跟牆、柱保持距離。設 0 表示貼牆走

# 不可通行的區域種類。
# 樓梯（stair，黃色）預設也當障礙，避免路線穿過樓梯；國際會議廳樓梯是目的地，
# 終點會自動停在它的入口邊上。若黃色段其實可以走，把 "stair" 拿掉即可。
BLOCKED_ZONE_KINDS = {"blocked", "fixture", "stair"}

# 「盡量避開」區（JSON 裡 kind = "avoid"，畫的地圖裡用灰色）：可以走，
# 但每走一格成本乘上 (1 + AVOID_COST)，A* 會優先繞開；拉直路線時也不會切進去。
AVOID_COST = 5.0


# ---------- 1. 讀 JSON、建格網 ----------

def load_map(path="nb2f-floorplan.json"):
    return json.loads(Path(path).read_text(encoding="utf-8"))


def point_in_polygon(xs, ys, poly):
    """向量化 ray casting：回傳每個 (x, y) 是否在多邊形內。"""
    inside = np.zeros(xs.shape, dtype=bool)
    n = len(poly)
    for i in range(n):
        x1, y1 = poly[i]
        x2, y2 = poly[(i + 1) % n]
        cond = (y1 > ys) != (y2 > ys)
        with np.errstate(divide="ignore", invalid="ignore"):
            x_cross = (x2 - x1) * (ys - y1) / (y2 - y1) + x1
        inside ^= cond & (xs < x_cross)
    return inside


def build_grid(m, res=RES, clearance=CLEARANCE):
    """回傳 (walkable 布林陣列[row, col], 原點 x0, y0)。row 對應 y、col 對應 x。"""
    fx = [p[0] for p in m["floor"]]
    fy = [p[1] for p in m["floor"]]
    x0, y0 = min(fx), min(fy)
    W = int(math.ceil((max(fx) - x0) / res)) + 1
    H = int(math.ceil((max(fy) - y0) / res)) + 1

    # 每格中心的實際座標
    cx = x0 + (np.arange(W) + 0.5) * res
    cy = y0 + (np.arange(H) + 0.5) * res
    XS, YS = np.meshgrid(cx, cy)

    walk = point_in_polygon(XS, YS, m["floor"])

    def block_rect(x, y, w, h):
        walk[(XS >= x) & (XS <= x + w) & (YS >= y) & (YS <= y + h)] = False

    for p in m["pillars"]:
        block_rect(p["x"], p["y"], p["w"], p["h"])
    for z in m["zones"]:
        if z["kind"] in BLOCKED_ZONE_KINDS and not z.get("walkable"):   # walkable=true：例如西側樓梯下方，淨高夠可通行
            block_rect(z["x"], z["y"], z["w"], z["h"])
    for b in m.get("barriers", []):            # 玻璃扶手：線段，給 15 cm 厚度
        (ax, ay), (bx, by) = b["a"], b["b"]
        block_rect(min(ax, bx) - 0.075, min(ay, by) - 0.075,
                   abs(bx - ax) + 0.15, abs(by - ay) + 0.15)

    avoid = np.zeros(walk.shape, dtype=bool)
    for z in m["zones"]:
        if z["kind"] == "avoid":
            avoid |= point_in_polygon(XS, YS, z["polygon"])
    return inflate(walk, clearance, res), x0, y0, avoid


def inflate(walk, clearance=CLEARANCE, res=RES):
    """障礙物外擴（膨脹不可走區域）。"""
    r = int(round(clearance / res))
    if r > 0:
        blocked = ~walk
        grown = blocked.copy()
        for dy in range(-r, r + 1):
            for dx in range(-r, r + 1):
                if dx * dx + dy * dy > r * r:
                    continue
                grown |= np.roll(np.roll(blocked, dy, axis=0), dx, axis=1)
        walk = ~grown
    return walk


# ---------- 1b. 用「畫的」地圖：黑白 PNG ----------
# nb2f-grid.png：1 像素 = 10 cm，白色 = 可走，黑色 = 障礙。
# 左上角像素對應座標 (GRID_X0, GRID_Y0)。可以用任何繪圖軟體修改：
# 用純黑塗掉不能走的地方、用純白擦出能走的地方，存檔後程式就會照新圖找路。
GRID_X0, GRID_Y0 = 0.0, -3.35


def export_grid_png(m, out="nb2f-grid.png"):
    from PIL import Image
    walk, x0, y0, avoid = build_grid(m, clearance=0)     # 輸出原始障礙，不外擴
    Image.fromarray(np.where(walk, np.where(avoid, 128, 255), 0).astype("uint8")).save(out)
    return out, x0, y0


GRID_W, GRID_H = 924, 175     # 10 cm 格網的大小


def load_grid_png(path="nb2f-grid.png", clearance=CLEARANCE):
    """讀黑白地圖。接受原尺寸 924x175（1 px = 10 cm），
    或整數倍放大的畫圖版，例如 3696x700（4 倍，1 px = 2.5 cm）。
    放大版每 4x4 像素合成一格，依平均亮度判斷：
      < 25%  黑 → 障礙
      25–75% 灰 → 盡量避開（可走）
      ≥ 75%  白 → 可走"""
    from PIL import Image
    img = np.array(Image.open(path).convert("L")).astype(float) / 255
    h, w = img.shape
    k = w // GRID_W
    if k < 1 or w != GRID_W * k or h != GRID_H * k:
        raise ValueError(f"{path} 大小是 {w}x{h}，必須是 {GRID_W}x{GRID_H} 的整數倍。"
                         "請不要裁切或縮放圖片。")
    if k > 1:
        img = img.reshape(GRID_H, k, GRID_W, k).mean(axis=(1, 3))
    walk = img >= 0.25
    avoid = walk & (img < 0.75)
    return inflate(walk, clearance), GRID_X0, GRID_Y0, avoid


def to_cell(x, y, x0, y0, res=RES):
    return int((y - y0) / res), int((x - x0) / res)        # (row, col)


def to_xy(rc, x0, y0, res=RES):
    r, c = rc
    return round(x0 + (c + 0.5) * res, 3), round(y0 + (r + 0.5) * res, 3)


def nearest_walkable(walk, rc):
    """起終點若落在障礙裡（例如門口點太靠牆），往外找最近的可走格。"""
    if walk[rc]:
        return rc
    rows, cols = np.nonzero(walk)
    i = np.argmin((rows - rc[0]) ** 2 + (cols - rc[1]) ** 2)
    return int(rows[i]), int(cols[i])


# ---------- 2. A* ----------

NEIGH = [(-1, 0, 1), (1, 0, 1), (0, -1, 1), (0, 1, 1),
         (-1, -1, math.sqrt(2)), (-1, 1, math.sqrt(2)),
         (1, -1, math.sqrt(2)), (1, 1, math.sqrt(2))]


def astar(walk, start, goal, penalty=None):
    """penalty：與 walk 同大小的陣列，走進該格要多付的成本（找替代路線用）。"""
    H, W = walk.shape
    h = lambda a: math.hypot(a[0] - goal[0], a[1] - goal[1])   # 歐幾里得啟發函數
    g = {start: 0.0}
    came = {}
    openq = [(h(start), start)]
    closed = set()
    while openq:
        _, cur = heapq.heappop(openq)
        if cur == goal:
            path = [cur]
            while cur in came:
                cur = came[cur]
                path.append(cur)
            return path[::-1]
        if cur in closed:
            continue
        closed.add(cur)
        for dr, dc, cost in NEIGH:
            nr, nc = cur[0] + dr, cur[1] + dc
            if not (0 <= nr < H and 0 <= nc < W) or not walk[nr, nc]:
                continue
            if dr and dc and not (walk[cur[0] + dr, cur[1]] and walk[cur[0], cur[1] + dc]):
                continue                                   # 斜走不能切過柱角
            ng = g[cur] + cost * (1.0 if penalty is None else 1.0 + penalty[nr, nc])
            if ng < g.get((nr, nc), float("inf")):
                g[(nr, nc)] = ng
                came[(nr, nc)] = cur
                heapq.heappush(openq, (ng + h((nr, nc)), (nr, nc)))
    return None


def line_clear(walk, a, b):
    """格子 a 到 b 的直線是否全程可走（逐格取樣）。"""
    n = int(max(abs(b[0] - a[0]), abs(b[1] - a[1])) * 2) + 1
    for i in range(n + 1):
        t = i / n
        r = a[0] + (b[0] - a[0]) * t
        c = a[1] + (b[1] - a[1]) * t
        for rr in (math.floor(r), math.ceil(r)):
            for cc in (math.floor(c), math.ceil(c)):
                if not walk[rr, cc]:
                    return False
    return True


def smooth(walk, cells):
    """拉直路徑：只要兩點之間看得到就直接連過去，只留下真正的轉折點。
    結果適合語音導航，例如「直走 12 m 後右轉」。"""
    if len(cells) < 3:
        return cells
    out = [cells[0]]
    i = 0
    while i < len(cells) - 1:
        j = len(cells) - 1
        while j > i + 1 and not line_clear(walk, cells[i], cells[j]):
            j -= 1
        out.append(cells[j])
        i = j
    return out



# ---------- 2b. 替代路線 ----------

def _near_mask(shape, cells, radius):
    """路徑周圍 radius 格內的範圍。"""
    m = np.zeros(shape, dtype=bool)
    rr, cc = np.array(cells).T
    m[rr, cc] = True
    out = m.copy()
    for dy in range(-radius, radius + 1):
        for dx in range(-radius, radius + 1):
            if dx * dx + dy * dy <= radius * radius:
                out |= np.roll(np.roll(m, dy, 0), dx, 1)
    return out


def _length(pts):
    return sum(math.hypot(b[0] - a[0], b[1] - a[1]) for a, b in zip(pts, pts[1:]))


def _raster(pts, x0, y0, shape):
    """把拉直後的折線轉成它經過的格子。"""
    cells = set()
    for (ax, ay), (bx, by) in zip(pts, pts[1:]):
        n = max(1, int(math.hypot(bx - ax, by - ay) / (RES / 2)))
        for i in range(n + 1):
            r, c = to_cell(ax + (bx - ax) * i / n, ay + (by - ay) * i / n, x0, y0)
            if 0 <= r < shape[0] and 0 <= c < shape[1]:
                cells.add((r, c))
    return list(cells)


def alternatives(walk, x0, y0, start_xy, goal_xy, k=3, avoid=None,
                 max_ratio=1.5, min_new=0.35, corridor=1.5, weight=4.0, tries=10):
    """找同起終點的 k 條不同路線，依長度排序（第 1 條最短）。

    做法（penalty 法）：每找到一條，就把它周圍 corridor 公尺的格子加上成本，
    再跑一次 A*，逼下一條往別處走。新路線要同時符合：
      - 長度不超過最短路線的 max_ratio 倍（預設 1.5 倍，太繞的不要）
      - 至少 min_new（預設 35%）的路段離已選路線超過 corridor 公尺
    """
    s = nearest_walkable(walk, to_cell(*start_xy, x0, y0))
    t = nearest_walkable(walk, to_cell(*goal_xy, x0, y0))
    rad = max(1, int(round(corridor / RES)))
    penalty = np.zeros(walk.shape) if avoid is None else avoid * AVOID_COST
    avoid = np.zeros(walk.shape, dtype=bool) if avoid is None else avoid
    prev = np.zeros(walk.shape, dtype=bool)      # 之前路線的範圍
    cands = []
    for _ in range(tries):
        cells = astar(walk, s, t, penalty)
        if cells is None:
            break
        # 拉直時不准切回之前路線的範圍（除非 A* 本來就走那裡），免得又拉回同一條
        own = _near_mask(walk.shape, cells, 2)
        base = walk & (~avoid | _near_mask(walk.shape, cells, 1))      # 拉直不切進避開區
        free = [to_xy(c, x0, y0) for c in smooth(base, cells)]           # 自由拉直（可能更短）
        pts = [to_xy(c, x0, y0) for c in smooth(base & (~prev | own), cells)]
        line = _raster(pts, x0, y0, walk.shape)
        for q in (free, pts):
            qc = _raster(q, x0, y0, walk.shape)
            L = _length(q)
            qr, qcc = np.array(qc).T
            in_avoid = float(avoid[qr, qcc].mean()) * L            # 經過避開區的公尺數
            cands.append({"path": q, "length": round(L, 2), "avoid_m": round(in_avoid, 2),
                          "cost": L + in_avoid * AVOID_COST, "cells": qc})
        near = _near_mask(walk.shape, line, rad)
        penalty[near] += weight
        prev |= near

    # 依長度挑：先放最短，再依序加入「夠不一樣、又不太繞」的
    cands.sort(key=lambda r: r["cost"])          # 依成本排序：避開區每公尺算 1 + AVOID_COST 公尺
    if not cands:
        return []
    best = cands[0]["cost"]
    found, used = [], np.zeros(walk.shape, dtype=bool)
    for r in cands:
        if r["cost"] > best * max_ratio:
            break
        rr, cc = np.array(r["cells"]).T
        new_frac = 1.0 - used[rr, cc].mean() if found else 1.0
        if found and new_frac < min_new:
            continue
        r["new_ratio"] = round(float(new_frac), 2)
        found.append(r)
        used |= _near_mask(walk.shape, r["cells"], rad)
        if len(found) == k:
            break
    for r in found:
        r.pop("cells")
        r.pop("cost")
    return found

def nearest_in_group(m, walk, x0, y0, start_xy, group, avoid=None):
    """同一組（group）的目的地裡，挑實際路線成本最低的一個。
    例：在西區時「最近的電梯」會選西側電梯，而不是直線距離可能差不多的另一台。
    回傳 [(成本, 長度, 目的地 dict), ...]，最近的排第一；到不了的不列入。"""
    out = []
    for d in m.get("destinations", []):
        if d.get("group") != group:
            continue
        r = alternatives(walk, x0, y0, start_xy, (d["x"], d["y"]), k=1, avoid=avoid)
        if r:
            out.append((r[0]["length"] + r[0].get("avoid_m", 0) * AVOID_COST, r[0]["length"], d))
    return sorted(out, key=lambda t: t[0])


def resolve_place(m, place):
    """其他大樓的地點（例如「排球場」「圖書館」）→ 要先去的 B2 目的地（電梯）。
    回傳 (轉乘目的地 dict, 該棟資料 dict)；找不到回傳 (None, None)。"""
    for e in m.get("external", []):
        if place in e["places"] or place in (e["building"], e["name"]):
            via = next((d for d in m["destinations"] if d["id"] == e["via"]), None)
            return via, e
    return None, None


# ---------- 2c. 分段指示（語音用） ----------

def _turn_deg(h1, h2):
    """從方向 h1 轉到 h2 的角度（度）。座標 y 向南，所以正值＝右轉、負值＝左轉。"""
    d = math.degrees(h2 - h1)
    while d > 180:
        d -= 360
    while d < -180:
        d += 360
    return d


def steps(m, path, goal_name="", hazard_radius=2.0):
    """把路線轉成分段指示，跟網頁上的文字相同。
    - 轉角小於 20° 或短於 0.8 m 的小段會併入前後段
    - 轉角 < 60° 稍微向左/右、< 135° 左/右轉、其餘迴轉
    - 路線經過 hazard 目的地（樓梯入口）hazard_radius 公尺內，加一行提醒
    回傳 [{"text": ..., "warn": bool}, ...]"""
    segs = []
    for (ax, ay), (bx, by) in zip(path, path[1:]):
        d = math.hypot(bx - ax, by - ay)
        if d > 1e-6:
            segs.append({"d": d, "h": math.atan2(by - ay, bx - ax)})
    merged = []
    for sg in segs:
        if merged and (abs(_turn_deg(merged[-1]["h"], sg["h"])) < 20 or sg["d"] < 0.8):
            last = merged[-1]
            last["h"] = math.atan2(last["d"] * math.sin(last["h"]) + sg["d"] * math.sin(sg["h"]),
                                   last["d"] * math.cos(last["h"]) + sg["d"] * math.cos(sg["h"]))
            last["d"] += sg["d"]
        else:
            merged.append(dict(sg))
    out = []
    for i, sg in enumerate(merged):
        if i == 0:
            out.append({"text": f"出發，前進 {sg['d']:.1f} 公尺", "warn": False})
            continue
        a = _turn_deg(merged[i - 1]["h"], sg["h"])
        turn = ("稍微向右" if a > 0 else "稍微向左") if abs(a) < 60 else \
               ("右轉" if a > 0 else "左轉") if abs(a) < 135 else "迴轉"
        out.append({"text": f"{turn}，前進 {sg['d']:.1f} 公尺", "warn": False})
    for h in (d for d in m.get("destinations", []) if d.get("hazard")):
        if h["name"] == goal_name:
            continue
        md = float("inf")
        for (ax, ay), (bx, by) in zip(path, path[1:]):
            L2 = (bx - ax) ** 2 + (by - ay) ** 2 or 1
            u = max(0, min(1, ((h["x"] - ax) * (bx - ax) + (h["y"] - ay) * (by - ay)) / L2))
            md = min(md, math.hypot(ax + u * (bx - ax) - h["x"], ay + u * (by - ay) - h["y"]))
        if md < hazard_radius:
            out.append({"text": f"注意：經過{h['name']}附近（{md:.1f} m）", "warn": True})
    out.append({"text": f"抵達 {goal_name}" if goal_name else "抵達目的地", "warn": False})
    return out


def print_steps(m, path, goal_name):
    for i, st in enumerate(steps(m, path, goal_name), 1):
        print(f"  {i}. {'⚠ ' if st['warn'] else ''}{st['text']}")


# ---------- 3. 查詢目的地 ----------

def destinations(m):
    """把 JSON 裡可當目的地的點整理成 {名稱: (x, y)}。"""
    if m.get("destinations"):
        return {x["name"]: (x["x"], x["y"]) for x in m["destinations"]}
    d = {}
    for r in m["rooms"]:
        for door in r["doors"]:
            d[f'{r["name"]} {door["name"]}'] = tuple(door["nav_point"])
    for o in m["openings"]:
        (ax, ay), (bx, by) = o["a"], o["b"]
        d[o["name"]] = ((ax + bx) / 2, (ay + by) / 2)
    return d


def route(m, walk, x0, y0, start_xy, goal_xy, avoid=None):
    s = nearest_walkable(walk, to_cell(*start_xy, x0, y0))
    t = nearest_walkable(walk, to_cell(*goal_xy, x0, y0))
    base = None if avoid is None else avoid * AVOID_COST
    cells = astar(walk, s, t, base)
    if cells is None:
        return None, None
    mask = walk if avoid is None else walk & (~avoid | _near_mask(walk.shape, cells, 1))
    pts = [to_xy(c, x0, y0) for c in smooth(mask, cells)]
    length = sum(math.hypot(b[0] - a[0], b[1] - a[1]) for a, b in zip(pts, pts[1:]))
    return pts, round(length, 2)


COLORS = [(200, 60, 40), (30, 110, 220), (230, 150, 0), (140, 70, 200), (0, 150, 110)]


def draw_many(walk, x0, y0, paths, out="astar-routes.png", scale=6):
    try:
        from PIL import Image, ImageDraw
    except ImportError:
        return None
    img = Image.fromarray(np.where(walk, 238, 60).astype("uint8")).convert("RGB")
    img = img.resize((walk.shape[1] * scale, walk.shape[0] * scale), Image.NEAREST)
    d = ImageDraw.Draw(img)
    for i, path in reversed(list(enumerate(paths))):        # 第 1 條畫在最上面
        px = [((x - x0) / RES * scale, (y - y0) / RES * scale) for x, y in path]
        d.line(px, fill=COLORS[i % len(COLORS)], width=7 if i == 0 else 5)
        for p in px[1:-1]:
            d.ellipse([p[0] - 5, p[1] - 5, p[0] + 5, p[1] + 5], fill=COLORS[i % len(COLORS)])
    s, t = paths[0][0], paths[0][-1]
    for (x, y), col in ((s, (20, 130, 110)), (t, (40, 40, 40))):
        p = ((x - x0) / RES * scale, (y - y0) / RES * scale)
        d.ellipse([p[0] - 11, p[1] - 11, p[0] + 11, p[1] + 11], fill=col)
    img.save(out)
    return out


def draw(walk, x0, y0, path, out="astar-result.png", scale=6):
    try:
        from PIL import Image, ImageDraw
    except ImportError:
        return None
    img = Image.fromarray(np.where(walk, 238, 60).astype("uint8")).convert("RGB")
    img = img.resize((walk.shape[1] * scale, walk.shape[0] * scale), Image.NEAREST)
    d = ImageDraw.Draw(img)
    px = [((x - x0) / RES * scale, (y - y0) / RES * scale) for x, y in path]
    d.line(px, fill=(200, 60, 40), width=5)
    for p, col in ((px[0], (20, 130, 110)), (px[-1], (200, 60, 40))):
        d.ellipse([p[0] - 9, p[1] - 9, p[0] + 9, p[1] + 9], fill=col)
    img.save(out)
    return out


if __name__ == "__main__":
    here = Path(__file__).parent
    m = load_map(here / "nb2f-floorplan.json")
    args = sys.argv[1:]
    use_png = "--png" in args
    args = [a for a in args if a != "--png"]
    near_group = None
    if "--near" in args:                       # --near 電梯 x y：從 (x, y) 找最近的電梯
        i = args.index("--near")
        near_group = args[i + 1]
        del args[i:i + 2]
    k = 1
    if "--k" in args:
        i = args.index("--k")
        k = int(args[i + 1])
        del args[i:i + 2]
    if use_png:
        png = here / "nb2f-grid-draw.png"
        if not png.exists():
            png = here / "nb2f-grid.png"
        if not png.exists():
            export_grid_png(m, png)
            print("已從 JSON 產生", png.name)
        walk, x0, y0, avoid = load_grid_png(png)
        print("地圖來源：", png.name)
    else:
        walk, x0, y0, avoid = build_grid(m)
        print("地圖來源： nb2f-floorplan.json")
    dest = destinations(m)
    print(f"格網 {walk.shape[1]} x {walk.shape[0]}（每格 {RES} m），可走 {walk.mean():.0%}，盡量避開 {(avoid & walk).sum() * RES * RES:.1f} m²")

    goal_name = None
    place = None
    if "--place" in args:                      # --place 排球場 x y：其他大樓的地點，導到對應電梯
        i = args.index("--place")
        place = args[i + 1]
        del args[i:i + 2]
    if place:
        via, e = resolve_place(m, place)
        if not via:
            names = "、".join(p for e in m.get("external", []) for p in e["places"])
            print(f"不認得「{place}」。可用：{names}")
            sys.exit(1)
        print(f"{e['building']}（{e['name']}）在 NB 的{e['direction']}側，先到 {via['name']}，再前往 {place}")
        args = args[:2] + [str(via["x"]), str(via["y"])]
        goal_name = f"{via['name']}，再前往 {e['building']} {place}"

    if near_group:
        if len(args) != 2:
            print("用法：python nb2f_astar.py [--png] --near 電梯 起點x 起點y")
            sys.exit(1)
        a = tuple(map(float, args[0:2]))
        ranked = nearest_in_group(m, walk, x0, y0, a, near_group, avoid)
        if not ranked:
            print(f"找不到可到達的「{near_group}」")
            sys.exit(1)
        print(f"最近的{near_group}：")
        for n, (_, L, d) in enumerate(ranked, 1):
            print(f"  {n}. {d['name']}  {L:.1f} m" + ("  ← 選這個" if n == 1 else ""))
        b = (ranked[0][2]["x"], ranked[0][2]["y"])
        args = list(map(str, a + b))
        goal_name = ranked[0][2]["name"]

    if len(args) == 4:
        a = tuple(map(float, args[0:2]))
        b = tuple(map(float, args[2:4]))
    else:
        a = dest["NB201 後門（西側）"]
        b = dest["國際會議廳入口（樓梯）"]
        print("範例：NB201 後門 → 國際會議廳入口（樓梯）")
    if goal_name is None:                      # 終點剛好是某個目的地就用它的名稱
        goal_name = next((n for n, xy in dest.items()
                          if abs(xy[0] - b[0]) < 1e-6 and abs(xy[1] - b[1]) < 1e-6), "")

    if k > 1:
        routes = alternatives(walk, x0, y0, a, b, k=k, avoid=avoid)
        if not routes:
            print("找不到路徑")
            sys.exit(1)
        print(f"找到 {len(routes)} 條路線（要求 {k} 條）：")
        for n, r in enumerate(routes, 1):
            extra = "" if n == 1 else f"，比第 1 條多 {r['length'] - routes[0]['length']:.1f} m，{r['new_ratio']:.0%} 路段不重疊"
            av = f"，經過避開區 {r['avoid_m']} m" if r.get("avoid_m") else ""
            print(f"\n路線 {n}：{r['length']} m{extra}{av}")
            print("  座標：" + " → ".join(f"({p[0]:.2f}, {p[1]:.2f})" for p in r["path"]))
            print_steps(m, r["path"], goal_name)
        img = draw_many(walk, x0, y0, [r["path"] for r in routes])
        if img:
            print("\n路線圖：", img, "（紅＝1、藍＝2、橘＝3）")
        sys.exit(0)

    path, length = route(m, walk, x0, y0, a, b, avoid=avoid)
    if path is None:
        print("找不到路徑")
        sys.exit(1)
    print(f"路徑長 {length} m，共 {len(path)} 個點（含起終點）：")
    for i, p in enumerate(path):
        seg = ""
        if i:
            q = path[i - 1]
            seg = f"  ← 前一段 {math.hypot(p[0]-q[0], p[1]-q[1]):.1f} m"
        print(f"  ({p[0]:.2f}, {p[1]:.2f}){seg}")
    print("分段指示：")
    print_steps(m, path, goal_name)
    img = draw(walk, x0, y0, path)
    if img:
        print("路徑圖：", img)
