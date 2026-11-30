"""스킬 트리 확장(v0.17) 아이콘: 기존 16x16 아이콘을 바탕으로 만든다.
- 강화 노드(md_<스킬>_p/_c): 그 필살기 아이콘 + 오른쪽 아래 표식 (위력 = 빨간 화살표, 급소 = 금별)
- 2차 필살기·패시브: 효과 종류가 같은 기존 아이콘을 직업 색으로 물들임
- 기술 탭: 모래시계(재사용)·별(위력)·방패·과녁·구슬 등 새 그림
사용: python3 tools/gen_tree_icons.py   (assets/ui/skill_*.png 중 없는 것만 만든다)
"""
import colorsys
import json
import os

from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
UI = os.path.join(ROOT, "assets", "ui")
INK = (27, 21, 48, 255)


def C(h, a=255):
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def load(name):
    p = os.path.join(UI, "skill_%s.png" % name)
    return Image.open(p).convert("RGBA") if os.path.exists(p) else None


def tint(im, hue, amount=0.6):
    im = im.copy()
    px = im.load()
    for y in range(im.height):
        for x in range(im.width):
            r, g, b, a = px[x, y]
            if a == 0 or (r, g, b) == INK[:3]:
                continue
            h, s, v = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
            if s < 0.15:
                continue
            h = h + (hue - h) * amount
            r2, g2, b2 = colorsys.hsv_to_rgb(h % 1.0, s, v)
            px[x, y] = (int(r2 * 255), int(g2 * 255), int(b2 * 255), a)
    return im


def badge(im, kind):
    im = im.copy()
    pts = {"p": [(13, 9), (12, 10), (13, 10), (14, 10), (11, 11), (12, 11), (13, 11), (14, 11), (15, 11), (13, 12), (13, 13), (13, 14)],
           "c": [(13, 9), (12, 11), (13, 11), (14, 11), (11, 11), (15, 11), (13, 10), (12, 12), (14, 12), (13, 12), (12, 13), (14, 13)]}[kind]
    col = C("e2574c") if kind == "p" else C("ffd23f")
    for (x, y) in pts:
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            n = (x + dx, y + dy)
            if n not in pts and 0 <= n[0] < 16 and 0 <= n[1] < 16:
                im.putpixel(n, INK)
    for p in pts:
        im.putpixel(p, col)
    return im


def draw(cells):
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for (x, y) in list(cells):
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            n = (x + dx, y + dy)
            if n not in cells and 0 <= n[0] < 16 and 0 <= n[1] < 16:
                im.putpixel(n, INK)
    for p, c in cells.items():
        if 0 <= p[0] < 16 and 0 <= p[1] < 16:
            im.putpixel(p, c)
    return im


def hourglass():
    c = {}
    G, S = C("e8b64c"), C("efe3c2")
    for x in range(3, 13):
        c[(x, 2)] = G
        c[(x, 13)] = G
    for k in range(5):
        for x in range(4 + k, 12 - k):
            c[(x, 3 + k)] = S if k > 1 else C("c9b48a")
            c[(x, 12 - k)] = S if k < 2 else C("c9b48a")
    return draw(c)


def star(col):
    c = {}
    for k in range(-5, 6):
        c[(8 + k, 8)] = col
        c[(8, 8 + k)] = col
        if abs(k) < 4:
            c[(8 + k, 8 + k)] = col
            c[(8 + k, 8 - k)] = col
    c[(8, 8)] = C("ffffff")
    return draw(c)


def orbs(cols):
    c = {}
    for i, col in enumerate(cols):
        cx = 4 + i * (8 // max(1, len(cols) - 1)) if len(cols) > 1 else 8
        for y in range(16):
            for x in range(16):
                if (x - cx) ** 2 + (y - 8) ** 2 <= 6:
                    c[(x, y)] = col
    return draw(c)


def target():
    c = {}
    for y in range(16):
        for x in range(16):
            d = ((x - 8) ** 2 + (y - 8) ** 2) ** 0.5
            if abs(d - 6) < 0.6 or abs(d - 3) < 0.6:
                c[(x, y)] = C("e2574c")
    for k in range(1, 15):
        c[(8, k)] = C("efe3c2")
        c[(k, 8)] = C("efe3c2")
    return draw(c)


SPECIAL = {"hourglass": hourglass, "star": lambda: star(C("ffd23f")), "target": target,
           "orbs3": lambda: orbs([C("ff7a3c"), C("9fd8ff"), C("ffe76a")]), "orbs2": lambda: orbs([C("a070e0"), C("fff6c8")]),
           "hold": lambda: star(C("7fc0ff"))}
# 효과 키 → 바탕 아이콘
BY_EFFECT = {"atk_pct": "ps_atk", "hp_pct": "ps_hp", "def_pct": "ps_def", "crit_add": "ps_crit", "mp_gain_pct": "ps_mpgain",
             "back_pct": "ps_back", "potion_pct": "ps_potion", "ranged_cut": "ps_armor", "getup_fast": "ps_getup", "firm": "ps_firm",
             "counter_cost": "ps_counter", "last_stand": "ps_last", "afterglow": "ps_afterglow", "gold_hits": "ps_gold",
             "gold_mul_add": "ps_goldpow", "gold_wave": "ps_goldwave", "block_add": "ps_gd_block", "special_pct": "sp_power",
             "special_range": "sp_reach", "special_invuln": "sp_guard", "special_mp": "sp_mana", "charge_pct": "ps_g_charge",
             "arrow_spd": "ps_arrowspd", "stick": "ps_stick", "multi": "cb_multi", "far": "ps_far", "dodge": "ps_dodge",
             "stealth": "ps_stealth", "pierce": "ps_pierce", "boom_pct": "ps_trap_pow", "snare": "ps_snare", "boom_radius": "ps_trap_radius",
             "swap_buff": "ps_swap", "charge_spd": "ps_charge_spd", "elem_dur": "ps_elem_dur", "burn_pct": "ps_burn",
             "chain_add": "ps_chain", "freeze_add": "ps_freeze", "staff_elem": "ps_combo_elem", "elem_buff": "ps_elem_buff",
             "mp_regen": "ps_regen", "shield_pct": "ps_shield", "auto_shield": "ps_auto_shield",
             "tech_cd": "@hourglass", "tech_pow": "@star", "hold_fast": "@hourglass", "hold_pow": "@hold", "tech_invuln": "sp_guard",
             "hold_mp": "sp_mana", "parry_win": "ps_cut", "parry_mp": "ps_mpgain", "shield_move": "ps_gd_block", "bash_pow": "ps_gd_bash",
             "blast_radius": "ps_trap_radius", "pierce_pow": "ps_pierce", "aim_pow": "@target", "aim_crit": "@target",
             "burst_count": "@orbs3", "burst_mp": "ps_regen", "fusion_size": "@orbs2", "stream_fast": "@hold"}
HUE = {"tree_silver": None, "tree_glenn": None, "tree_lumina": None, "tree_silver_j2": 0.58, "tree_glenn_j2": 0.30, "tree_lumina_j2": 0.80}


def base_for(tree_id, nid, node, skills, attacks_src):
    if nid.startswith("md_"):
        return None
    eff = node.get("effect", {})
    if node["kind"] == "active":
        return attacks_src.get(nid)
    for k in eff:
        if k in BY_EFFECT:
            return BY_EFFECT[k]
    return "ps_atk"


def main():
    T = json.load(open(os.path.join(ROOT, "data", "skill_tree.json")))
    S = json.load(open(os.path.join(ROOT, "data", "skills.json")))
    # 새 필살기 → 처리기(handler)가 같은 기존 필살기 아이콘
    handler_icon = {"projectile": "sk_mp1", "rush": "sk_rush", "waves": "sk_cross", "buff": "sk_oath", "rain": "sk_mp3",
                    "fan": "sk_g_fan", "net": "sk_g_net", "throw": "sk_g_grenade", "arrowrain": "sk_g_rain", "spikes": "sk_g_spikes",
                    "snipe": "sk_g_snipe", "hunt": "sk_g_hunt", "split": "sk_l_split", "lance": "sk_l_frost", "chain": "sk_l_chain",
                    "ring": "sk_l_ring", "bang": "sk_l_bang", "storm": "sk_l_storm", "judgment": "sk_l_judgment", "meteor": "sk_l_meteor"}
    act_src = {}
    for sid, sk in S.items():
        for h, ic in handler_icon.items():
            if h in sk:
                act_src[sid] = ic
                break
        act_src.setdefault(sid, "sk_dawn")
    made = 0
    for tid, tr in T.items():
        for nid, n in tr["nodes"].items():
            out = os.path.join(UI, "skill_%s.png" % nid)
            if os.path.exists(out):
                continue
            if nid.startswith("md_"):
                parent = nid[3:-2]
                base = load(parent) or load("ps_atk")
                im = badge(base, nid[-1])
            else:
                b = base_for(tid, nid, n, S, act_src)
                if b and b.startswith("@"):
                    im = SPECIAL[b[1:]]()
                else:
                    im = load(b) or load("ps_atk")
                    if HUE.get(tid) is not None:
                        im = tint(im, HUE[tid], 0.55)
            im.save(out)
            made += 1
    print("tree icons made:", made)


main()
