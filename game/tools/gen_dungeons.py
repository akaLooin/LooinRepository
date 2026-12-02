"""던전 생성기 (4장~17장, 권장 Lv10~75): python3 tools/gen_dungeons.py

책(세계) 5권을 더해 14개 던전을 만든다. 몬스터는 책마다 기존 몬스터를 바탕으로 한 변종 5종,
보스는 장마다 하나(기존 보스 3종의 행동을 바탕으로 이름·색·능력치를 바꾼 변종).

능력치는 '그 레벨의 평범한 플레이어'(권장 레벨, 그 레벨 장비 희귀+2)에 맞춰 정한다:
  기준 = 3장(권장 Lv7)에서 한 대 맞을 때 잃는 HP 비율과, 잡는 데 드는 타수.
  레벨이 오를수록 조금씩(레벨당 0.15%) 더 어렵게. (봇 측정으로 조정: 0.4%·5%는 Lv20부터 너무 어려웠다)
경험치는 권장 레벨에서 보통 클리어 2~3번이면 한 레벨이 오르도록.
"""
import json
import os

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..")
D = os.path.join(ROOT, "data")

# 권장 레벨별 '보통 플레이어'(가장 약한 루미나) 능력치 — autotest --lv N 의 출력
REF = {7: (2988, 295, 176), 10: (3849, 396, 248), 15: (5049, 507, 333), 20: (5911, 666, 412), 25: (6796, 785, 511),
       30: (7812, 897, 603), 35: (9435, 1040, 619), 40: (9842, 1134, 731), 45: (11258, 1229, 813), 50: (12995, 1443, 884),
       55: (14353, 1505, 939), 60: (15874, 1626, 974), 65: (15410, 1784, 1112), 70: (17872, 1899, 1177), 75: (20964, 2473, 1472)}
HIT_RATIO = 0.042      # 한 대에 최대 HP 의 약 4% (3장은 5%지만, 뒤 장은 몬스터 수가 많아 낮춘다)
MOB_ATK_BASE = 105.0   # 3장 몬스터 평균 기본 공격
MOB_HP_BASE = 715.0    # 3장 몬스터 평균 기본 HP
MOB_HP_CH3 = 1250.0    # 3장 몬스터 실제 HP (×1.75)
BOSS_HP_CH3 = 24000.0  # 3장 보스 HP

BASE_MON = {"blob": "mon_inkblob2", "crane": "mon_crane", "quill": "mon_quill", "scroll": "mon_scroll", "note": "mon_note"}
BASE_BOSS = {"binder": "boss_binder", "bell": "boss_bell", "eel": "boss_eel"}

BOOKS = [
    {"id": "book_2", "name": "모래시계 연대기", "pal": "sand", "mons": {
        "blob": ("모래 얼룩", "e0b86a"), "crane": ("사막 종이새", "d9a05a"), "quill": ("모래시계 파수꾼", "c9a06a"),
        "scroll": ("구르는 파피루스", "e8d2a0"), "note": ("시간의 초침", "b8864a")},
     "chapters": [
        (10, "모래가 흐르는 서문", "dune", ("binder", "모래 제본사", "d9b86a")),
        (15, "멈춘 시계탑", "clock", ("bell", "시계탑 종지기", "c9a06a")),
        (20, "사구 아래의 장서", "pyramid", ("eel", "사구 장어", "e0c07a")),
        (25, "시간을 먹는 방", "hourglass", ("binder", "시간을 먹는 골렘", "a8864a"))]},
    {"id": "book_3", "name": "심해 도감", "pal": "abyss", "mons": {
        "blob": ("해파리 잉크", "6ab0d8"), "crane": ("날치 종이", "5a9ac8"), "quill": ("산호 창병", "d86a7a"),
        "scroll": ("해초 두루마리", "4a8a6a"), "note": ("심해 등불", "3a6aa8")},
     "chapters": [
        (30, "가라앉은 목차", "wave", ("bell", "난파선의 종", "5a8ab8")),
        (35, "산호 서가", "coral", ("eel", "심연 장어", "3a5a9a")),
        (40, "빛이 닿지 않는 쪽", "shell", ("binder", "산호 거인", "d87a8a"))]},
    {"id": "book_4", "name": "잿빛 성채의 기사담", "pal": "ruin", "mons": {
        "blob": ("녹슨 갑옷 얼룩", "8a8a96"), "crane": ("까마귀 깃 문장", "5a5068"), "quill": ("망령 기사", "9aa3b8"),
        "scroll": ("굴러오는 방패", "a8a08a"), "note": ("저주받은 종소리", "7a5a8a")},
     "chapters": [
        (45, "무너진 성문", "castle", ("binder", "성채의 제본 기사", "8a8aa0")),
        (50, "검은 종루", "tower", ("bell", "검은 종루", "4a4258")),
        (55, "해자의 끝", "banner", ("eel", "해자의 용", "6a7a6a"))]},
    {"id": "book_5", "name": "별자리 서사시", "pal": "star", "mons": {
        "blob": ("별먼지", "9a8ae0"), "crane": ("유성 종이새", "e8d26a"), "quill": ("별자리 궁수", "6ab0e8"),
        "scroll": ("혜성 두루마리", "e89a6a"), "note": ("성운", "c87ae0")},
     "chapters": [
        (60, "황도를 걷는 쪽", "star", ("binder", "황도의 수호자", "e8d26a")),
        (65, "천구의 종", "moon", ("bell", "천구의 종", "9ab0e8")),
        (70, "은하의 여백", "comet", ("eel", "은하 장어", "8a6ae0"))]},
    {"id": "book_6", "name": "원전의 서고", "pal": "archive", "mons": {
        "blob": ("금서의 얼룩", "c8a040"), "crane": ("원전의 책장새", "f0e0a0"), "quill": ("서고의 집행자", "3a2a52"),
        "scroll": ("봉인된 두루마리", "8a2a3a"), "note": ("마지막 문장", "e8b64c")},
     "chapters": [
        (75, "원전 — 첫 문장의 방", "archive", ("binder", "잊힌 장서관장", "e8b64c"))]},
]

LAYOUTS = [
    [[0, 238, None, 40, "solid"], [160, 186, 120, 6, "oneway"], [360, 146, 120, 6, "oneway"], [600, 186, 120, 6, "oneway"]],
    [[0, 238, None, 40, "solid"], [120, 190, 90, 6, "oneway"], [300, 150, 100, 6, "oneway"], [500, 110, 100, 6, "oneway"], [700, 160, 120, 6, "oneway"]],
    [[0, 238, None, 40, "solid"], [220, 170, 140, 6, "oneway"], [480, 130, 120, 6, "oneway"], [700, 180, 100, 6, "oneway"]],
]


def ref(L):
    return REF[L]


def main():
    M = json.load(open(os.path.join(D, "monsters.json")))
    DG = json.load(open(os.path.join(D, "dungeons.json")))
    for k in [k for k in DG if k.startswith("dgn_") and k[4:].isdigit() and int(k[4:]) >= 4]:
        del DG[k]
    for k in [k for k in M if k.startswith("mon_b") or k.startswith("boss_c")]:
        del M[k]
    hp7, atk7, def7 = REF[7]
    books_out = [{"id": "book_1", "name": "얼룩진 동화책", "dungeons": ["dgn_01", "dgn_02", "dgn_03"],
                  "sketches": ["forest", "bell", "lighthouse"]}]
    ch = 3
    prev = "dgn_03"
    for bi, bk in enumerate(BOOKS):
        bno = bi + 2
        mids = {}
        for kind, (nm, tint) in bk["mons"].items():
            base = M[BASE_MON[kind]]
            mid = "mon_b%d_%s" % (bno, kind)
            mm = dict(base)
            mm.update({"name": nm, "base": BASE_MON[kind], "tint": tint})
            M[mid] = mm
            mids[kind] = mid
        book = {"id": bk["id"], "name": bk["name"], "dungeons": [], "sketches": []}
        for ci, (L, title, sketch, (bkind, bname, btint)) in enumerate(bk["chapters"]):
            ch += 1
            did = "dgn_%02d" % ch
            hp, atk, df = ref(L)
            d = 1.0 + 0.0015 * (L - 7)
            sc_atk = round((HIT_RATIO * d * hp + 0.5 * df) / MOB_ATK_BASE, 2)
            sc_hp = round(MOB_HP_CH3 * (atk / atk7) * d * 0.85 / MOB_HP_BASE, 2)
            bbase = M[BASE_BOSS[bkind]]
            boss_id = "boss_c%d" % ch
            bm = dict(bbase)
            bm.update({"name": bname, "base": BASE_BOSS[bkind], "tint": btint,
                       "hp": int(BOSS_HP_CH3 * (atk / atk7) * d * (1.15 if ch == 17 else 1.0)),
                       "stagger": int(float(bbase.get("stagger", 900)) * (BOSS_HP_CH3 / float(bbase["hp"])) * 0.5 * (atk / atk7)),
                       "summon": mids["blob"], "exp": int(bbase["exp"]), "gold": int(bbase["gold"])})
            M[boss_id] = bm
            # 장이 뒤일수록 강한 몬스터를 더 섞는다
            easy = [mids["blob"], mids["crane"], mids["quill"]]
            hard = [mids["scroll"], mids["note"], mids["quill"]]
            pal = bk["pal"]
            st = {}
            pre = "stg_%02d_" % ch

            def plats(li, w):
                return [[p[0], p[1], w if p[2] is None else p[2], p[3], p[4]] for p in LAYOUTS[li]]

            def waves(n_waves, pool, n, w, seed):
                out = []
                for wv in range(n_waves):
                    row = []
                    for i in range(n + wv):
                        mid = pool[(i + wv + seed) % len(pool)]
                        fly = M[mid]["fly"]
                        x = 220 + ((i * 137 + wv * 91 + seed * 53) % (w - 320))
                        row.append([mid, x, 110 if fly else 238])
                    out.append(row)
                return out
            n0 = 3 + ci // 2
            st[pre + "1"] = {"title": "1쪽 · %s" % title, "width": 920, "palette": pal, "platforms": plats(0, 920), "spawn": [40, 238],
                             "waves": waves(2, easy, n0, 920, ch), "next": [[pre + "2", 880, 238]]}
            st[pre + "2"] = {"title": "2쪽 · %s" % title, "width": 980, "palette": pal, "platforms": plats(1, 980) + [[860, 150, 120, 6, "oneway"]], "spawn": [40, 238],
                             "waves": waves(3, easy + hard, n0, 980, ch + 1), "next": [[pre + "3a", 940, 238], [pre + "3b", 920, 150]]}
            st[pre + "3a"] = {"title": "3쪽 · 아랫길", "width": 860, "palette": pal, "platforms": plats(2, 860), "spawn": [40, 238],
                              "waves": waves(2, hard, n0, 860, ch + 2), "next": [[pre + "boss", 820, 238]]}
            st[pre + "3b"] = {"title": "3쪽 · 윗길", "width": 860, "palette": pal, "platforms": plats(1, 860), "spawn": [40, 238],
                              "waves": waves(2, [mids["crane"], mids["note"], mids["blob"]], n0, 860, ch + 3), "next": [[pre + "boss", 820, 238]]}
            bwaves = [[[boss_id, 380, 238]]]
            if ch == 17:
                fin = "boss_c17b"
                fm = dict(M["boss_eel"])
                fm.update({"name": "원전의 그림자", "base": "boss_eel", "tint": "2a1840", "hp": int(bm["hp"] * 0.9),
                           "stagger": bm["stagger"], "summon": mids["note"]})
                M[fin] = fm
                bwaves.append([[fin, 320, 238]])
            st[pre + "boss"] = {"title": "마지막 쪽 · %s" % bname, "width": 640, "palette": pal + "_boss",
                                "platforms": [[0, 238, 640, 40, "solid"], [80, 170, 110, 6, "oneway"], [450, 170, 110, 6, "oneway"], [260, 120, 120, 6, "oneway"]],
                                "spawn": [60, 238], "waves": bwaves, "next": []}
            # 경험치: 권장 레벨에서 보통 클리어 2~3번에 한 레벨
            base_exp = sum(M[m[0]]["exp"] for s in (pre + "1", pre + "2", pre + "3a") for wv in st[s]["waves"] for m in wv) + sum(M[w[0][0]]["exp"] for w in bwaves)
            want = (60 + 25 * L * L) / 2.5
            DG[did] = {"book": bk["name"], "name": "%d장 — %s" % (ch, title), "rec_lv": L, "first_stage": pre + "1", "time_par": 300,
                       "unlock": prev, "drops": {"rolls": 2, "chance": 0.6},
                       "difficulties": {"normal": {"name": "보통", "hp": 1.0, "atk": 1.0, "reward": 1.0},
                                        "hard": {"name": "어려움", "hp": 1.7, "atk": 1.5, "reward": 1.6, "drop_rolls": 3, "unlock": "normal", "drop_lv": 5}},
                       "scale": {"atk": sc_atk, "hp": sc_hp, "boss_hp": 1.0},
                       "exp_mul": round(want / max(1, base_exp), 2), "gold_mul": round(1.0 + L / 8.0, 2),
                       "stages": st}
            book["dungeons"].append(did)
            book["sketches"].append(sketch)
            prev = did
        books_out.append(book)
    json.dump(M, open(os.path.join(D, "monsters.json"), "w"), ensure_ascii=False, indent=2)
    json.dump(DG, open(os.path.join(D, "dungeons.json"), "w"), ensure_ascii=False, indent=2)
    json.dump({"books": books_out}, open(os.path.join(D, "books.json"), "w"), ensure_ascii=False, indent=2)
    for b in books_out:
        print(b["name"], [(x, DG[x]["rec_lv"], DG[x].get("scale"), DG[x].get("exp_mul")) for x in b["dungeons"]])


main()
