"""루미나(C안: 연구원풍 — 은색 단발·보라 눈·웃는 얼굴·보라 로브·노란 스카프·떠다니는 마도서·나무 지팡이).
사용: python3 tools/gen_lumina.py assets/sprites
칸 48x48, 발 기준점 (24, 44), 오른쪽을 보는 방향. 지팡이는 각도로 회전해서 그린다.
"""
import json
import math
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gear  # noqa: E402

LAYER = "body"
GEAR = {}
WEAPONS = ["eq_staff_%02d" % k for k in range(1, 16)] + ["eq_staff_tales"] + ["eq_book_%02d" % k for k in range(1, 14)] + ["eq_book_tales"]
JOB2 = "eq_book"
GRIMOIRE = [".cc.cc.", "cppcppc", "cppcppc", "cpqcqpc", ".ccccc."]


OUT = sys.argv[1] if len(sys.argv) > 1 else "assets/sprites"
os.makedirs(OUT, exist_ok=True)


def C(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


OL = C("1b1530")
P = {"h": C("e6ecf2"), "H": C("aab6c6"), "s": C("f3d2b4"), "S": C("d9ab8c"), "e": C("8a4fd0"), "m": C("c96a7a"),
     "r": C("6b3fa0"), "R": C("4a2a78"), "y": C("ffd23f"), "Y": C("e8b64c"), "w": C("a8743c"), "W": C("7a4f2a"),
     "b": C("3a2a52"), "c": C("8a5a3c"), "q": C("efe3c2")}
HEAD = [
    "...hhhhhhh...",
    "..hhHhhhhhh..",
    ".hhhhhhhhhhh.",
    ".hhhsssshhhh.",
    ".hhseesseehh.",
    ".hhssssssshh.",
    ".hhsmssssmhh.",
    "..hhSsmmsSh..",
    "...hSSSSSh...",
]
TORSO = [
    "..yyyyyyyy...",
    ".ryyyyyyyyr..",
    ".rrrrryyrrr..",
    ".rrrrrryrrr..",
    "..rrrrryrr...",
    "..rrrrrrrrr..",
    "..rrrrrrrrr..",
    "..rrrYYYrrr..",
    "..rrrrrrrrr..",
]
LEGS = {
    "stand": ["..RrrrrrrrR..", "..RRrrrrrRR..", "..RRRRRRRRR..", "...bb...bb...", "..bbb..bbb..."],
    "run1": ["..RrrrrrrR...", ".RRrrrrrRR...", ".RRRR.RRRRR..", ".bb......bb..", "bbb......bbb."],
    "run2": ["...RrrrrR....", "...RRrrRR....", "...RRRRRR....", "....bbbb.....", "...bbbbb....."],
    "run3": ["..RrrrrrrR...", "..RRrrrrRR...", "..RRR..RRRR..", "..bb.....bb..", ".bbb.....bbb."],
    "air": ["..RrrrrrrR...", ".RRrrrrrrRR..", "RRRR...RRRR..", ".bb.....bb...", "............."],
}
BOOK = ["cccc", "cqqc", "cqqc", "cccc"]


BOOK_COL = {
    "eq_book_01": (C("3f7a4a"), C("efe3c2"), C("9bd36b")),
    "eq_book_02": (C("aab6c6"), C("f6f9fc"), C("bfe3ff")),
    "eq_book_03": (C("33406e"), C("efe3c2"), C("ffd23f")),
    "eq_book_tales": (C("e8b64c"), C("fff6c8"), C("9fd8ff")),
}

def stamp(cells, grid, ox, oy):
    for j, row in enumerate(grid):
        for i, ch in enumerate(row):
            if ch != "." and ch in P:
                cells[(ox + i, oy + j)] = P[ch]


def staff(cells, hx, hy, ang, glow=None, ln=16):
    style = GEAR.get("weapon", "eq_staff_01")
    if style in BOOK_COL:           # 마도사: 손 앞에 펼쳐 띄운 마도서 + 룬 빛
        cover, page, rune = BOOK_COL[style]
        a = math.radians(ang)
        bx, by_ = round(hx + math.cos(a) * 3) - 3, round(hy + math.sin(a) * 3) - 4
        for j, row in enumerate(GRIMOIRE):
            for i, ch in enumerate(row):
                if ch != ".":
                    cells[(bx + i, by_ + j)] = {"c": cover, "p": page, "q": rune}[ch]
        for k, (ox, oy) in enumerate(((1, -2), (3, -4), (5, -2))):
            cells.setdefault((bx + ox, by_ + oy), rune if k != 1 else C("ffffff"))
        if glow:
            for r in range(4, 7):
                for d in range(0, 360, 30):
                    cells.setdefault((round(bx + 3 + math.cos(math.radians(d)) * r), round(by_ + 2 + math.sin(math.radians(d)) * r)), glow)
        return
    a = math.radians(ang)
    dx, dy = math.cos(a), math.sin(a)
    nx, ny = -dy, dx
    shaft, shaft2 = P["w"], P["W"]
    if style == "eq_staff_02":
        shaft, shaft2 = C("6b4a3a"), C("4a3226")
    elif style == "eq_staff_03":
        shaft, shaft2, ln = C("33406e"), C("232c50"), ln + 2
    elif style == "eq_staff_04":
        shaft, shaft2, ln = C("4a3a5a"), C("2a2238"), ln + 2
    elif style == "eq_staff_05":
        shaft, shaft2, ln = C("f6f9fc"), C("e8b64c"), ln + 3
    elif style == "eq_staff_tales":
        shaft, shaft2, ln = C("e8b64c"), C("fff6c8"), ln + 3
    for k in range(-4, ln):
        cells[(round(hx + dx * k), round(hy + dy * k))] = shaft if k < ln - 4 else shaft2
    tx, ty = hx + dx * ln, hy + dy * ln
    if style == "eq_staff_02":      # 자수정: 두 갈래 발톱이 감싼 보라 보석
        for k in (-2, 2):
            cells[(round(tx - dx + nx * k), round(ty - dy + ny * k))] = C("b4842f")
            cells[(round(tx + nx * k), round(ty + ny * k))] = C("b4842f")
        for ox in (-1, 0, 1):
            for oy in (-1, 0, 1):
                if abs(ox) + abs(oy) < 2:
                    cells[(round(tx + dx + ox), round(ty + dy + oy))] = C("a06ae0")
        cells[(round(tx + dx), round(ty + dy) - 1)] = C("e0c8ff")
    elif style == "eq_staff_03":    # 별빛: 다섯 갈래 별 + 반짝임
        cx, cy = tx + dx, ty + dy
        for d in range(5):
            r = math.radians(-90 + d * 72)
            for rr in (1, 2, 3):
                cells[(round(cx + math.cos(r) * rr), round(cy + math.sin(r) * rr))] = C("fff1b8") if rr < 3 else C("ffd23f")
        cells[(round(cx), round(cy))] = C("ffffff")
        cells.setdefault((round(cx + 4), round(cy - 4)), C("bfe3ff", 200))
        cells.setdefault((round(cx - 4), round(cy + 3)), C("bfe3ff", 200))
    elif style == "eq_staff_04":    # 수정 구슬: 발톱 위의 하늘색 구슬
        cx, cy = tx + dx * 2, ty + dy * 2
        for k in (-2, 2):
            cells[(round(tx + nx * k), round(ty + ny * k))] = C("c9d2dc")
        for ox in range(-2, 3):
            for oy in range(-2, 3):
                if ox * ox + oy * oy <= 4:
                    cells[(round(cx + ox), round(cy + oy))] = C("bfe3ff")
        cells[(round(cx - 1), round(cy - 1))] = C("ffffff")
    elif style == "eq_staff_tales":  # 테일즈: 지팡이 끝에 떠 있는 작은 펼친 책 + 빛
        bx, by_ = round(tx + dx * 3) - 3, round(ty + dy * 3) - 2
        for j, row in enumerate(GRIMOIRE):
            for i, ch in enumerate(row):
                if ch != ".":
                    cells[(bx + i, by_ + j)] = {"c": C("e8b64c"), "p": C("fff6c8"), "q": C("9fd8ff")}[ch]
        for d in range(0, 360, 45):
            cells.setdefault((round(bx + 3 + math.cos(math.radians(d)) * 5), round(by_ + 2 + math.sin(math.radians(d)) * 5)), C("bfe3ff", 120))
    elif style == "eq_staff_05":    # 초승달: 금빛 초승달 + 별
        cx, cy = tx + dx * 3, ty + dy * 3
        for d in range(0, 360, 20):
            r = math.radians(d)
            px, py = cx + math.cos(r) * 3, cy + math.sin(r) * 3
            if (px - (cx + 1.5)) ** 2 + (py - (cy - 1)) ** 2 > 5:
                cells[(round(px), round(py))] = C("ffd23f")
        cells[(round(cx + 1), round(cy))] = C("ffffff")
        cells.setdefault((round(cx + 4), round(cy - 4)), C("fff1b8", 200))
    else:
        for ox, oy in ((0, 0), (1, 0), (-1, 0), (0, 1), (0, -1)):
            cells[(round(tx + ox), round(ty + oy))] = P["y"]
    if glow:
        for r in range(2, 5):
            for d in range(0, 360, 30):
                p = (round(tx + math.cos(math.radians(d)) * r), round(ty + math.sin(math.radians(d)) * r))
                cells.setdefault(p, glow)


def frame(legs="stand", ang=-70, hand=(11, 11), bob=0, lean=0, glow=None, book=(-6, 7), arms_up=False):
    parts = gear.new_parts()
    cells = parts["body"]
    by = 44 - 23 + bob
    x = 17 + lean
    if book:
        stamp(cells, BOOK, x + book[0], by + book[1] + (1 if bob else 0))
    stamp(cells, HEAD, x, by)
    stamp(cells, TORSO, x, by + 9)
    stamp(cells, LEGS[legs], x, by + 18)
    hx, hy = x + hand[0], by + hand[1]
    arm = []
    for k in range(3):
        p = (round(x + 9 + (hand[0] - 9) * k / 2), round(by + 11 + (hand[1] - 11) * k / 2))
        cells[p] = P["r"]
        arm.append(p)
    cells[(hx, hy)] = P["s"]
    if arms_up:
        cells[(x + 1, by + 8)] = P["s"]
        cells[(x + 1, by + 10)] = P["r"]
    gear.draw_gear(parts, GEAR, {"x": x, "by": by, "legs": LEGS[legs], "arm": arm, "hand": (hx, hy)})
    staff(parts["weapon"], hx, hy, ang, glow)
    return gear.compose(parts, LAYER)


def down_frame():
    im = Image.new("RGBA", (48, 48), (0, 0, 0, 0))
    if LAYER != "body" and LAYER != "full":
        return im
    cells = {}
    body = [
        "....hhhhhh............",
        "..hhhhhhhhh.yyrrrrrrr.",
        ".hhhsseeshhyrrrrrrrRR.",
        ".hhhssssshhrrrYrrrRRbb",
        "..hhSSSSShhrrrrrrRRRbb",
    ]
    stamp(cells, body, 10, 39)
    for k in range(14):
        cells[(31 + k, 44)] = P["w"]
    for (cx, cy), c in list(cells.items()):
        for ddx, ddy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            n = (cx + ddx, cy + ddy)
            if n not in cells and 0 <= n[0] < 48 and 0 <= n[1] < 48:
                im.putpixel(n, OL)
    for p, c in cells.items():
        im.putpixel(p, c)
    return im


GL = C("ffe680", 150)
PURP = C("c77dff", 150)
def build_rows():
    return [
        ("idle", [frame(), frame(), frame(bob=1), frame(bob=1)]),
        ("run", [frame("run1", -40, (10, 12)), frame("run2", -40, (10, 12), bob=-1), frame("run3", -40, (10, 12)),
                 frame("run1", -40, (10, 12)), frame("run2", -40, (10, 12), bob=-1), frame("run3", -40, (10, 12))]),
        ("air", [frame("air", -100, (9, 9), bob=-1), frame("air", -60, (10, 11))]),
        ("dash", [frame("air", 0, (12, 11), glow=PURP, book=None)]),
        ("atk_l1", [frame("stand", -130, (6, 8), lean=-1), frame("run3", 10, (12, 12), lean=1, glow=GL), frame("stand", 50, (10, 13))]),
        ("atk_l2", [frame("stand", 60, (10, 14)), frame("run1", -30, (12, 10), lean=1, glow=GL), frame("stand", -80, (9, 9))]),
        ("atk_l3", [frame("stand", -100, (8, 7), lean=-1), frame("run3", 30, (12, 13), lean=2, glow=GL), frame("stand", 70, (10, 14))]),
        ("atk_l4", [frame("stand", -150, (5, 9), lean=-1, glow=GL), frame("run3", 0, (13, 11), lean=2, glow=GL), frame("stand", 0, (12, 11))]),
        ("charge", [frame("stand", -90, (10, 6), glow=PURP, arms_up=True), frame("stand", -90, (10, 5), bob=-1, glow=GL, arms_up=True), frame("run3", 0, (13, 11), lean=1, glow=GL)]),
        ("cast_up", [frame("stand", -90, (10, 4), glow=GL, arms_up=True), frame("stand", -90, (10, 3), bob=-1, glow=PURP, arms_up=True), frame("stand", -60, (11, 7))]),
        ("cast_wide", [frame("stand", -45, (12, 8), glow=GL, book=(-7, 3)), frame("air", -45, (12, 8), bob=-1, glow=PURP, book=(-7, 2)), frame("stand", -45, (11, 9))]),
        ("hurt", [frame("stand", -120, (8, 12), bob=2, lean=-2), down_frame(), frame("stand", -80, (9, 12), bob=2)]),
        # ── v0.18 기술·꾹 누르기 모션 ──
        ("hold_charge", [frame("stand", -90, (10, 6), glow=PURP, arms_up=True), frame("stand", -90, (10, 5), bob=-1, glow=GL, arms_up=True)]),
        ("stream", [frame("run3", 0, (13, 11), lean=1, glow=GL), frame("run3", 6, (13, 12), lean=1), frame("run3", -6, (13, 10), lean=1, glow=PURP)]),
        ("triple", [frame("stand", -40, (12, 7), glow=C("ff7a3c", 150)), frame("stand", -90, (10, 4), glow=C("9fd8ff", 150), arms_up=True), frame("stand", -10, (13, 10), glow=C("ffe76a", 150))]),
        ("fusion", [frame("stand", -130, (6, 8), glow=PURP, book=(-7, 3)), frame("air", 0, (13, 10), bob=-1, glow=GL, book=(-7, 2)), frame("stand", 15, (12, 11))]),
        ("book_raise", [frame("stand", -90, (10, 4), glow=GL, arms_up=True, book=(-6, 1)), frame("stand", -90, (10, 3), bob=-1, glow=PURP, arms_up=True, book=(-6, 0)), frame("stand", -45, (12, 8), book=(-7, 4))]),
    ]


def weapon_look(iid):
    """무기 아이템 → 모양 이름. 1차 15단계 = 5모양, 2차 13단계 = 3모양, 테일즈 = 전용."""
    if iid.endswith("_tales"):
        return iid
    k = int(iid[-2:])
    base = iid[:-3]
    if base == JOB2:
        return "%s_%02d" % (base, min(2, (k - 1) // 4) + 1)
    return "%s_%02d" % (base, min(4, (k - 1) // 3) + 1)


def _set_mode(layer, g):
    global LAYER, GEAR
    LAYER, GEAR = layer, g


ROWS = build_rows()
_info, GEAR_PATHS = gear.write_sheets(OUT, "lumina", build_rows, _set_mode, WEAPONS, "eq_staff_01", weapon_look)
with open(os.path.join(OUT, "_lumina_rows.json"), "w") as _f:
    json.dump(_info, _f)
rows = {k: v["row"] for k, v in _info.items()}



def ph(key):
    return {"row": rows[key], "frames": 3, "phased": True}


link = {
    "sheet": "res://assets/sprites/hero_lumina.png", "frame": [48, 48], "origin": [24, 44],
    "portrait": "res://assets/sprites/portrait_lumina.png",
    "gear": GEAR_PATHS, "default_weapon": "eq_staff_01", "default_weapons": {"1": "eq_staff_01", "2": "eq_book_01"},
    "anims": {
        "idle": {"row": rows["idle"], "frames": 4, "fps": 4},
        "run": {"row": rows["run"], "frames": 6, "fps": 11},
        "air": {"row": rows["air"], "frames": 1, "col": 0},
        "dash": {"row": rows["dash"], "frames": 1},
        "atk": ph("atk_l1"),
        "atk_l1": ph("atk_l1"), "atk_l2": ph("atk_l2"), "atk_l3": ph("atk_l3"), "atk_l4": ph("atk_l4"),
        "atk_l_air": ph("atk_l4"), "atk_lc1": ph("charge"), "atk_lc2": ph("charge"), "atk_lc3": ph("charge"), "atk_counter": ph("cast_wide"),
        "atk_l_split": ph("atk_l4"), "atk_l_frost": ph("atk_l4"), "atk_l_chain": ph("atk_l4"),
        "atk_l_bang": ph("cast_wide"), "atk_l_ring": ph("cast_wide"), "atk_l_storm": ph("cast_up"),
        "atk_l_meteor": ph("cast_up"), "atk_l_glacier": ph("cast_wide"), "atk_l_judgment": ph("cast_up"),
        "hurt": {"row": rows["hurt"], "frames": 1, "col": 0},
        "down": {"row": rows["hurt"], "frames": 1, "col": 1},
    },
}
with open(os.path.join(OUT, "_lumina_link.json"), "w") as f:
    json.dump(link, f, ensure_ascii=False, indent=1)

PORTRAIT = [
    "........hhhhhhhhhh..............",
    "......hhhHHHhhhhhhhh............",
    ".....hhHHhhhhhhhhhhhh...........",
    "....hhHhhhhhhhhhhhhhhh..........",
    "...hhhhhhhhhhhhhhhhhhhh.........",
    "...hhhhhhhhhhhhhhhhhhhh.........",
    "..hhhhhhsshhhhhhhsshhhhh........",
    "..hhhhssssssssssssssshhh........",
    "..hhhsssssssssssssssssshh.......",
    "..hhhssHHHsssssssHHHssshh.......",
    "..hhhsseqessssssseqessshh.......",
    "..hhhsseeeSssssssseeeSshh.......",
    "..hhhssSSSsssssssSSSssshh.......",
    "..hhhhsssssssssssssssshhh.......",
    "...hhhsssssssSSssssssshh........",
    "...hhhhssssssssssssssshh........",
    "....hhhssssmssssssmsshh.........",
    "....hhhhSsssmmmmmmsSShh.........",
    ".....hhh.SSssssssSS.hh..........",
    "........SSSSSSSSSS..............",
    "......ryyyyyyyyyyyyr............",
    "....rryyyyyyyyyyyyyyrr..........",
    "...rrrryyyyyyyyyyyrrrrr.........",
    "..rrrrrrryyyYyyyrrrrrrrr........",
    ".rrrrrrrrrryyyrrrrrrrrrrr.......",
    ".rrrrrrrrrryyyrrrrrrrrrrr.......",
    "rrrrrrrrrrrryrrrrrrrrrrrrr......",
    "rrrrrrrrrrrryrrrrrrrrrrrrr......",
    "RrrrrrrrrrrrrrrrrrrrrrrrrR......",
    "RRrrrrrrrrrYYYrrrrrrrrrrRR......",
    "RRRrrrrrrrrrrrrrrrrrrrrRRR......",
    "RRRRrrrrrrrrrrrrrrrrrrRRRR......",
]
pp = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
cells = {}
for y, row in enumerate(PORTRAIT):
    for x, ch in enumerate(row):
        if ch in P:
            cells[(x, y)] = P[ch]
for (cx, cy) in list(cells):
    for ddx, ddy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        n = (cx + ddx, cy + ddy)
        if n not in cells and 0 <= n[0] < 32 and 0 <= n[1] < 32:
            pp.putpixel(n, OL)
for p, c in cells.items():
    pp.putpixel(p, c)
pp.save(os.path.join(OUT, "portrait_lumina.png"))
print("lumina sheets: base + %d gear layers, rows %d" % (len(GEAR_PATHS), len(ROWS)))
