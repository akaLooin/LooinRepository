"""실버(B안: 금테 견갑 · 파란 휘장) 스프라이트 시트 + 초상화 생성기.
사용: python3 tools/gen_silver.py assets/sprites
- 칸 48x48, 발 기준점 (24, 44), 오른쪽을 보는 방향
- 검은 각도로 계산해서 그린다 → 공격마다 다른 자세를 싸게 만들 수 있다
- 줄 구성은 아래 ROWS, 게임 연결표는 sprites.json 의 cls_silver 항목과 같다
"""
import json
import math
import os
import sys

from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import gear  # noqa: E402

LAYER = "body"   # 그릴 레이어 (gear.compose 참고)
GEAR = {}        # 이번에 그릴 장비 {부위: 아이템 id}
WEAPONS = ["eq_wpn_%02d" % k for k in range(1, 16)] + ["eq_wpn_tales"] + ["eq_gsw_%02d" % k for k in range(1, 14)] + ["eq_gsw_tales"]
JOB2 = "eq_gsw"
ANCHOR = (0, 0)  # 이번 프레임의 몸 기준점 (방패 위치)
SHIELD_OFF = (2, 11)  # 몸 기준점에서 방패 왼쪽 위 (방패를 들거나 내밀 때 바꾼다)
SHIELD = [
    "MmmmmmM",
    "mffxffm",
    "mfxxxfm",
    "mffxffm",
    "mffxffm",
    ".mffxm.",
    "..mfm..",
    "...m...",
]


OUT = sys.argv[1] if len(sys.argv) > 1 else "assets/sprites"
os.makedirs(OUT, exist_ok=True)


def C(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


OL = C("1b1530")
P = {"h": C("f2e3a0"), "H": C("d9c477"), "i": C("b8a35c"), "s": C("f3cfab"), "S": C("d9a383"), "e": C("4a6a8f"),
     "a": C("e6ecf2"), "A": C("aab6c6"), "D": C("737f92"), "d": C("4a5364"), "t": C("3f6fc0"), "T": C("2a4a8a"),
     "g": C("e8b64c"), "G": C("b4842f"), "B": C("f6f9fc"), "K": C("b4c0cf"), "l": C("5a4636")}

HEAD = [
    "....hhhhh....",
    "..hhHHHhhh...",
    ".hhHHhhhhhh..",
    ".hhhhhhhihhh.",
    ".hhhhsssshih.",
    ".hhhssssesss.",
    "..hsssssesss.",
    "..hSsssssss..",
    "...SSSSSS....",
]
TORSO = [
    "ggaaaaaaaagg.",
    "gGaaAAAaaaGg.",
    "..aaattaaaA..",
    "..aaattaaaA..",
    ".aaaattaaaA..",
    ".aaaattaAA...",
    ".aaaattaAA...",
    ".AAgggggAA...",
    ".aatttttaA...",
]
LEGS = {
    "stand": [".aat..taA....", ".aaA..aAA....", ".DDD..DDD....", ".ddd..ddd....", "dddd..dddd..."],
    "stand2": [".aat..taA....", ".aaA..aAA....", ".DDD..DDD....", ".ddd..ddd....", "dddd..dddd..."],
    "run1": [".aat...taA...", "aaA.....aAA..", "DD.......DD..", "dd.......ddd.", "ddd.......dd."],
    "run2": ["..aat.taA....", "..aaA.aAA....", "...DDDD......", "...dddd......", "..ddddd......"],
    "run3": ["..aattaA.....", "...aaAA......", "...DDDD......", "...dddd......", "..ddddd......"],
    "run4": ["aat....taA...", ".aaA....aAA..", "..DD.....DD..", "..dd.....ddd.", ".ddd......dd."],
    "air": [".aat.taA.....", "..aA..aA.....", "..DD...DD....", "..dd....dd...", "..d......d..."],
    "fall": [".aat..taA....", ".aA....aA....", ".DD.....DD...", "dd.......dd..", "d.........d.."],
    "lunge": ["aaat....taAA.", "aaA.......aA.", "DD.........DD", "ddd.......ddd", "............."],
    "crouch": ["aaat...taAA..", "aaA......aA..", "DD........DD.", "ddd.......ddd", "............."],
}


SHIELD_COL = {
    "eq_gsw_01": {"M": C("5a6474"), "m": C("aab6c6"), "f": C("3f6fc0"), "x": C("f6f9fc")},
    "eq_gsw_02": {"M": C("b4842f"), "m": C("e8b64c"), "f": C("c9d2dc"), "x": C("3f6fc0")},
    "eq_gsw_03": {"M": C("b4842f"), "m": C("ffe680"), "f": C("f6f9fc"), "x": C("e8b64c")},
    "eq_gsw_tales": {"M": C("e8b64c"), "m": C("fff6c8"), "f": C("9fd8ff"), "x": C("ffffff")},
}

def stamp(cells, grid, ox, oy):
    for j, row in enumerate(grid):
        for i, ch in enumerate(row):
            if ch != "." and ch in P:
                cells[(ox + i, oy + j)] = P[ch]


def sword(cells, hx, hy, ang_deg, length=15, glow=None, style="eq_wpn_01"):
    """손 위치에서 각도 ang 으로 검을 그린다 (0=오른쪽, -90=위). style 마다 모양이 다르다."""
    a = math.radians(ang_deg)
    dx, dy = math.cos(a), math.sin(a)
    nx, ny = -dy, dx
    blade, side, guard, gw = P["B"], P["K"], P["g"], 2
    if style.startswith("eq_gsw"):   # 수호자: 짧은 장검 + 방패
        length = length - 2
        if style == "eq_gsw_03":
            blade, side = C("fff6c8"), C("e8b64c")
    if style == "eq_wpn_02":      # 푸른 리본 검: 하늘색 날 + 늘어진 리본
        blade, side, length = C("cfe8ff"), C("6aa8e0"), length + 1
    elif style == "eq_wpn_03":    # 잉크를 베는 서문검: 넓고 긴 먹빛 날 + 흰 날끝
        blade, side, guard, gw, length = C("3a2a52"), C("e6ecf2"), C("b4842f"), 3, length + 3
    elif style == "eq_wpn_04":    # 은빛 기사단의 검: 은빛 날 + 넓은 금 가드 + 푸른 보석
        blade, side, guard, gw, length = C("f6f9fc"), C("aab6c6"), C("e8b64c"), 3, length + 2
    elif style in ("eq_wpn_tales", "eq_gsw_tales"):   # 테일즈: 빛나는 하늘빛 날 + 펼친 책 모양 가드
        blade, side, guard, gw = C("fff6c8"), C("9fd8ff"), C("e8b64c"), 3
        length = length + (5 if style == "eq_wpn_tales" else 1)
        glow = glow or C("bfe3ff", 120)
    elif style == "eq_wpn_05":    # 새벽빛 장검: 옅은 금빛 날 + 빛 번짐
        blade, side, guard, gw, length = C("fff6c8"), C("e8b64c"), C("ffe680"), 3, length + 4
        glow = glow or C("ffe680", 110)
    for k in range(1, 4):
        cells[(round(hx - dx * k), round(hy - dy * k))] = P["l"] if k < 3 else guard
    for k in range(2, length + 2):
        x, y = hx + dx * k, hy + dy * k
        cells[(round(x), round(y))] = blade
        cells[(round(x + nx), round(y + ny))] = side if k < length + 1 else blade
        if style == "eq_wpn_03" and k < length:
            cells[(round(x - nx), round(y - ny))] = side
        if glow:
            cells.setdefault((round(x - nx * (2 if style == "eq_wpn_03" else 1)), round(y - ny * (2 if style == "eq_wpn_03" else 1))), glow)
    for k in range(-gw, gw + 1):
        cells[(round(hx + dx * 1 + nx * k), round(hy + dy * 1 + ny * k))] = guard
    if style == "eq_wpn_02":
        for k, col in ((1, C("4fb3ff")), (2, C("c8524a")), (3, C("c8524a"))):
            cells.setdefault((round(hx + nx * 2), round(hy + ny * 2) + k), col)
    if style == "eq_wpn_03":
        cells[(round(hx + dx * (length + 2)), round(hy + dy * (length + 2)))] = C("e6ecf2")
    if style in ("eq_wpn_tales", "eq_gsw_tales"):   # 가드 위 책장(흰 종이) 두 장
        for k in (-2, -1, 1, 2):
            cells[(round(hx + dx * 2 + nx * k), round(hy + dy * 2 + ny * k))] = C("ffffff")
    if style in ("eq_wpn_04", "eq_wpn_05"):
        cells[(round(hx - dx * 3), round(hy - dy * 3))] = C("4fb3ff") if style == "eq_wpn_04" else C("ffffff")
        cells[(round(hx + dx * (length + 2)), round(hy + dy * (length + 2)))] = C("ffffff")
    if style in SHIELD_COL:       # 방패는 몸 앞(뒷팔)에
        sx, sy = ANCHOR[0] + SHIELD_OFF[0], ANCHOR[1] + SHIELD_OFF[1]
        for j, row in enumerate(SHIELD):
            for i, ch in enumerate(row):
                if ch != ".":
                    cells[(sx + i, sy + j)] = SHIELD_COL[style][ch]


def frame(legs="stand", ang=100, hand=(10, 12), bob=0, lean=0, glow=None, arm_back=False, trail=None, length=15, shield=(2, 11)):
    global SHIELD_OFF
    SHIELD_OFF = shield
    parts = gear.new_parts()
    cells = parts["body"]
    by = 44 - 23 + bob
    x = 17 + lean
    stamp(cells, HEAD, x, by)
    stamp(cells, TORSO, x, by + 9)
    stamp(cells, LEGS[legs], x, by + 18)
    hx, hy = x + hand[0], by + hand[1]
    # 팔
    arm = []
    if arm_back:
        cells[(x + 1, by + 11)] = P["A"]
        cells[(x, by + 12)] = P["s"]
        arm = [(x + 1, by + 11)]
    else:
        for k in range(3):
            p = (round(x + 8 + (hand[0] - 8) * k / 2), round(by + 11 + (hand[1] - 11) * k / 2))
            cells[p] = P["A"]
            arm.append(p)
    cells[(hx, hy)] = P["s"]
    gear.draw_gear(parts, GEAR, {"x": x, "by": by, "legs": LEGS[legs], "arm": arm, "hand": (hx, hy)})
    global ANCHOR
    ANCHOR = (x, by)
    wcells = parts["weapon"]
    if trail:
        # 검 궤적 (반투명 흰색 호)
        a0, a1 = trail
        for deg in range(min(a0, a1), max(a0, a1), 4):
            r = math.radians(deg)
            for rr in range(8, 18):
                p = (round(hx + math.cos(r) * rr), round(hy + math.sin(r) * rr))
                if p not in cells:
                    wcells[p] = C("f6f9fc", 120 if rr > 13 else 70)
    sword(wcells, hx, hy, ang, length, glow, GEAR.get("weapon", "eq_wpn_01"))
    return gear.compose(parts, LAYER)


def down_frame():
    im = Image.new("RGBA", (48, 48), (0, 0, 0, 0))
    if LAYER != "body" and LAYER != "full":
        return im
    cells = {}
    body = [
        "......hhhh............",
        "....hhhhhhh.ggaaaaaa..",
        "...hhhsssshaaattaaaDd.",
        "...hhsssessaaattAAADdd",
        "....SSSSSS.gggaaAADddd",
    ]
    stamp(cells, body, 10, 39)
    for k in range(14):
        cells[(31 + k, 44)] = P["B"]
    for (cx, cy), c in list(cells.items()):
        for ddx, ddy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            n = (cx + ddx, cy + ddy)
            if n not in cells and 0 <= n[0] < 48 and 0 <= n[1] < 48:
                im.putpixel(n, OL)
    for p, c in cells.items():
        im.putpixel(p, c)
    return im


GOLD = C("ffe680", 160)
# 줄: (키, [프레임...])  — 공격 줄은 3프레임: 준비 / 판정 / 마무리
def build_rows():
    return [
        ("idle", [frame(bob=0), frame(bob=0), frame(bob=1), frame(bob=1)]),
        ("run", [frame("run1", 150, (2, 13), arm_back=False), frame("run2", 150, (3, 13), bob=-1), frame("run3", 150, (3, 13), bob=-1),
                 frame("run4", 150, (2, 13)), frame("run2", 150, (3, 13), bob=-1), frame("run3", 150, (3, 13))]),
        ("air", [frame("air", -60, (9, 10), bob=-1), frame("fall", 120, (10, 12))]),
        ("dash", [frame("lunge", 165, (2, 14), bob=2, lean=2)]),
        ("atk_g1", [frame("stand", -150, (4, 9), lean=-1), frame("lunge", 5, (11, 12), bob=1, lean=1, trail=(-140, 5)), frame("stand", 45, (10, 13))]),
        ("atk_g2", [frame("stand", 70, (9, 14)), frame("lunge", -25, (11, 11), bob=1, lean=2, trail=(-25, 70)), frame("stand", -70, (9, 9))]),
        ("atk_g3", [frame("stand", -100, (7, 7), lean=-1), frame("lunge", 30, (11, 12), bob=1, lean=2, trail=(-100, 30)), frame("crouch", 75, (10, 14), bob=2, lean=1)]),
        ("atk_g4", [frame("crouch", -160, (3, 9), bob=2, lean=-2), frame("lunge", 0, (12, 11), bob=1, lean=3, trail=(-170, 10), length=17), frame("lunge", 55, (11, 14), bob=1, lean=2)]),
        ("atk_g5", [frame("crouch", 180, (2, 12), bob=1), frame("lunge", -10, (12, 11), bob=1, lean=2, trail=(-180, 180)), frame("crouch", 60, (11, 14), bob=2, lean=1)]),
        ("atk_up", [frame("crouch", 80, (9, 15), bob=2), frame("air", -80, (9, 6), bob=-2, trail=(-80, 80)), frame("air", -100, (8, 5), bob=-3)]),
        ("atk_down", [frame("air", -120, (6, 8), bob=-1), frame("fall", 90, (8, 14)), frame("crouch", 90, (9, 16), bob=2)]),
        ("atk_air", [frame("air", -130, (5, 8)), frame("air", 15, (11, 11), trail=(-120, 15)), frame("fall", 70, (10, 13))]),
        ("atk_dash", [frame("lunge", 180, (2, 12), bob=2, lean=2), frame("lunge", 0, (13, 12), bob=1, lean=3, length=17), frame("lunge", 20, (12, 13), bob=1, lean=2)]),
        ("atk_dash2", [frame("lunge", -140, (4, 8), bob=1, lean=1), frame("lunge", 40, (12, 13), bob=1, lean=3, trail=(-140, 40)), frame("crouch", 80, (10, 15), bob=2, lean=2)]),
        ("thrust", [frame("lunge", 0, (8, 12), bob=1), frame("lunge", -5, (13, 12), bob=1, lean=2, length=17), frame("lunge", 5, (12, 11), bob=1, lean=1, length=17)]),
        ("cast", [frame("stand", -90, (9, 5), glow=GOLD), frame("stand", -90, (9, 4), bob=-1, glow=GOLD), frame("stand", 20, (11, 12), glow=GOLD, trail=(-90, 20))]),
        ("guard", [frame("crouch", -80, (11, 9), bob=2, glow=C("bfe3ff", 150))]),
        ("hurt", [frame("crouch", 130, (8, 13), bob=2, lean=-2), down_frame(), frame("crouch", 100, (9, 14), bob=2)]),
        # ── v0.18 기술·꾹 누르기 모션 ──
        ("hold_charge", [frame("crouch", -165, (2, 10), bob=2, lean=-2, glow=GOLD), frame("crouch", -160, (2, 9), bob=2, lean=-2, glow=C("fff1b8", 200))]),
        ("hold_slash", [frame("crouch", -170, (2, 9), bob=2, lean=-2, glow=GOLD), frame("lunge", 10, (13, 11), bob=1, lean=4, trail=(-170, 40), length=19, glow=GOLD), frame("lunge", 70, (12, 14), bob=1, lean=3)]),
        ("parry", [frame("stand", -50, (11, 8), glow=C("bfe3ff", 160), shield=(5, 9)), frame("stand", -45, (11, 8), bob=1, glow=C("bfe3ff", 110), shield=(5, 9))]),
        ("parry_counter", [frame("crouch", 160, (3, 12), bob=1, lean=-1), frame("lunge", -40, (12, 10), lean=3, trail=(170, -40), glow=C("bfe3ff", 140)), frame("stand", 60, (10, 13))]),
        ("shield_up", [frame("crouch", 150, (3, 13), bob=2, shield=(7, 7)), frame("crouch", 150, (3, 13), bob=2, shield=(7, 8))]),
        ("shield_bash", [frame("stand", 150, (3, 13), shield=(3, 11)), frame("lunge", 150, (3, 13), lean=3, bob=1, shield=(10, 9)), frame("stand", 150, (3, 13), shield=(6, 10))]),
        ("wall_rush", [frame("crouch", 160, (2, 13), bob=2, shield=(7, 9)), frame("lunge", 160, (2, 13), lean=4, bob=1, shield=(11, 9)), frame("lunge", 160, (2, 13), lean=3, bob=1, shield=(10, 9))]),
        ("throw", [frame("stand", -130, (4, 7), lean=-1), frame("lunge", -10, (13, 10), lean=2, trail=(-130, -10)), frame("stand", 40, (10, 13))]),
        ("leap_slam", [frame("air", -100, (8, 5), bob=-3), frame("fall", 90, (9, 14), bob=-1, trail=(-100, 90)), frame("crouch", 95, (10, 16), bob=3, lean=1)]),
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
anims, GEAR_PATHS = gear.write_sheets(OUT, "silver", build_rows, _set_mode, WEAPONS, "eq_wpn_01", weapon_look)
with open(os.path.join(OUT, "_silver_rows.json"), "w") as _f:
    json.dump(anims, _f)


# 게임 연결표 조각 (sprites.json 에 반영)
def ph(key):
    return {"row": anims[key]["row"], "frames": 3, "phased": True}

link = {
    "sheet": "res://assets/sprites/hero_silver.png", "frame": [48, 48], "origin": [24, 44],
    "anims": {
        "idle": {"row": anims["idle"]["row"], "frames": 4, "fps": 4},
        "run": {"row": anims["run"]["row"], "frames": 6, "fps": 12},
        "air": {"row": anims["air"]["row"], "frames": 1, "col": 0},
        "dash": {"row": anims["dash"]["row"], "frames": 1},
        "atk": ph("atk_g1"),
        "atk_g1": ph("atk_g1"), "atk_g2": ph("atk_g2"), "atk_g3": ph("atk_g3"), "atk_g4": ph("atk_g4"), "atk_g5": ph("atk_g5"),
        "atk_up": ph("atk_up"), "atk_down": ph("atk_down"), "atk_air": ph("atk_air"),
        "atk_dash": ph("atk_dash"), "atk_dash2": ph("atk_dash2"), "atk_counter": ph("atk_g5"),
        "atk_mp1": ph("atk_g4"), "atk_mp2": ph("atk_g5"), "atk_mp3": ph("cast"),
        "atk_rush": ph("thrust"), "atk_crescent": ph("atk_g5"), "atk_thrust": {"row": anims["thrust"]["row"], "frames": 3, "fps": 20},
        "atk_cross": ph("atk_down"), "atk_oath": ph("cast"), "atk_dawn": ph("cast"),
        "guard": {"row": anims["guard"]["row"], "frames": 1},
        "hurt": {"row": anims["hurt"]["row"], "frames": 1, "col": 0},
        "down": {"row": anims["hurt"]["row"], "frames": 1, "col": 1},
    },
    "portrait": "res://assets/sprites/portrait_silver.png",
    "gear": GEAR_PATHS, "default_weapon": "eq_wpn_01", "default_weapons": {"1": "eq_wpn_01", "2": "eq_gsw_01"},
}
with open(os.path.join(OUT, "_silver_link.json"), "w") as f:
    json.dump(link, f, ensure_ascii=False, indent=1)

# ── 초상화 32x32 (컷인·HUD·카드) ──
PORTRAIT = [
    "................................",
    "...........hhhhhhhh.............",
    ".........hhHHHHHHhhhh...........",
    "........hhHHhhhhhhHhhh..........",
    ".......hhHhhhhhhhhhhHhh.........",
    "......hhhhhhhhhhhhhhhhhh........",
    "......hhhhhhhhhhhhhhihhh........",
    ".....hhhhhhhhhhhhhhhhihhh.......",
    ".....hhhhhhsshhhhhshhhihh.......",
    ".....hhhhssssssssssshhhhh.......",
    ".....hhhsssssssssssssshhh.......",
    ".....hhhsssssssssssssssh........",
    "......hsddsssssssddssss.........",
    "......hsseesssssseesssS.........",
    "......hsseeSsssssseSssS.........",
    "......hsssssssssssssssS.........",
    ".......ssssssSSsssssssS.........",
    ".......SsssdssssssdssS..........",
    "........SsssddddsssSS...........",
    ".........SSssssssSS.............",
    "..........SSSSSSSS..............",
    "......gggaaSSSSSSaaggg..........",
    "....gGGgaaaaaaaaaaaagGGg........",
    "...gGggaaaaattttaaaaaggGg.......",
    "..gGgaaaaaaattttaaaaaaagGg......",
    "..ggaaaAAaaattttaaaAAaaagg......",
    ".gaaaaAAaaaattttaaaaAAaaaag.....",
    ".aaaaAAaaaaaTttTaaaaaAAaaaa.....",
    "aaaaAAaaaaaaTttTaaaaaaAAaaaa....",
    "aaaAAaaaaaaagggggaaaaaaAAaaa....",
    "aaAAaaaaaaaaTttTaaaaaaaaAAaa....",
    "aAAaaaaaaaaaTttTaaaaaaaaaAAa....",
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
pp.save(os.path.join(OUT, "portrait_silver.png"))
print("silver sheets: base + %d gear layers, rows %d" % (len(GEAR_PATHS), len(ROWS)))
