class_name Meta
extends RefCounted
## 성장 시스템: 인벤토리·장비·강화·상점·스킬 트리·펫. 세이브(GameState.data)를 직접 다룬다.
## 실패 시 사람이 읽을 이유 문자열을, 성공 시 "" 를 돌려준다.

const SLOTS := ["weapon", "helm", "top", "bottom", "glove", "shoe"]
const SLOT_NAMES := { "weapon": "무기", "helm": "머리", "top": "상의", "bottom": "하의", "glove": "장갑", "shoe": "신발" }
## 등급은 레벨이 아니라 희귀도: 같은 이름의 장비라도 얻을 때마다 등급(= 추가 옵션 수)이 정해진다.
## 던전: 일반(0) / 희귀(1) / 유니크(2) / 에픽(3). 75레벨 「테일즈」 장비만 레전드(4).
const GRADE_NAMES := { "common": "일반", "rare": "희귀", "unique": "유니크", "epic": "에픽", "legend": "레전드" }
const GRADE_ORDER := ["common", "rare", "unique", "epic", "legend"]
const GRADE_OPTS := { "common": 0, "rare": 1, "unique": 2, "epic": 3, "legend": 4 }
const DROP_GRADE_W := { "normal": [0.55, 0.30, 0.12, 0.03], "hard": [0.40, 0.35, 0.19, 0.06] }
const STAT_NAMES := { "atk": "공격", "def": "방어", "hp": "HP", "crit": "치명",
	"atk_pct": "공격", "def_pct": "방어", "hp_pct": "HP", "mp_gain_pct": "MP 획득", "back_pct": "백어택 피해" }
## 추가 옵션: [키, 기본값, 레벨당] — 부위마다 붙을 수 있는 옵션
const OPT_POOL := {
	"weapon": [["atk", 4.0, 0.9], ["crit", 0.01, 0.0004], ["atk_pct", 0.02, 0.0004], ["mp_gain_pct", 0.03, 0.0004], ["back_pct", 0.04, 0.0005]],
	"helm": [["hp", 25.0, 9.0], ["def", 2.0, 0.5], ["hp_pct", 0.02, 0.0003], ["def_pct", 0.02, 0.0003], ["mp_gain_pct", 0.02, 0.0003]],
	"top": [["hp", 30.0, 11.0], ["def", 3.0, 0.7], ["hp_pct", 0.02, 0.0003], ["def_pct", 0.02, 0.0003]],
	"bottom": [["hp", 25.0, 9.0], ["def", 2.0, 0.6], ["hp_pct", 0.02, 0.0003], ["def_pct", 0.02, 0.0003]],
	"glove": [["atk", 3.0, 0.6], ["crit", 0.01, 0.0003], ["atk_pct", 0.02, 0.0004], ["back_pct", 0.03, 0.0004]],
	"shoe": [["hp", 20.0, 8.0], ["def", 2.0, 0.5], ["atk", 2.0, 0.4], ["mp_gain_pct", 0.02, 0.0003]],
}
const TRIAL_ID := "dgn_trial"
const TRIAL_LV := 70
const ENH_MAX := 5
const ENH_RATE := [1.0, 0.9, 0.75, 0.6, 0.45]
const ENH_BONUS := 0.12
const SHOP := [
	{ "kind": "potion", "name": "HP 포션", "price": 50 },
	{ "kind": "revive", "name": "부활 책갈피", "price": 300 },
	{ "kind": "page", "name": "페이지 조각 ×3", "price": 120, "amount": 3 },
	{ "kind": "item", "item": "eq_bow_01" },
	{ "kind": "item", "item": "eq_hel_01" },
	{ "kind": "item", "item": "eq_bot_01" },
	{ "kind": "item", "item": "eq_glv_01" },
	{ "kind": "item", "item": "eq_sho_01" },
	{ "kind": "item", "item": "eq_hel_02" },
	{ "kind": "item", "item": "eq_top_02" },
	{ "kind": "item", "item": "eq_staff_01" },
	{ "kind": "item", "item": "eq_gsw_01" },
	{ "kind": "item", "item": "eq_lbow_01" },
	{ "kind": "item", "item": "eq_book_01" },
]


static func acc() -> Dictionary:
	return GameState.data["account"]


static func inv() -> Array:
	return acc()["inventory"]


static func item_def(item_id: String) -> Dictionary:
	return DataDB.get_row("items", item_id)


static func find(uid: String) -> Dictionary:
	for it in inv():
		if it["uid"] == uid:
			return it
	return {}


## grade 가 비면 일반(테일즈는 레전드). opts 가 비고 등급에 옵션이 있으면 새로 굴린다.
static func add_item(item_id: String, grade: String = "", opts: Array = [], rng: RandomNumberGenerator = null) -> String:
	var a := acc()
	var uid := "i%d" % int(a["next_uid"])
	a["next_uid"] = int(a["next_uid"]) + 1
	if grade == "":
		grade = String(item_def(item_id).get("grade", "common"))
	if opts.is_empty() and int(GRADE_OPTS.get(grade, 0)) > 0:
		opts = roll_opts(item_id, grade, rng)
	inv().append({ "uid": uid, "item": item_id, "enh": 0, "grade": grade, "opts": opts })
	return uid


static func item_grade(it: Dictionary) -> String:
	return String(it.get("grade", item_def(it["item"]).get("grade", "common")))


## 등급만큼 서로 다른 추가 옵션을 굴린다. 값은 아이템 레벨에 비례 (레전드는 더 높게).
static func roll_opts(item_id: String, grade: String, rng: RandomNumberGenerator = null) -> Array:
	if rng == null:
		rng = RandomNumberGenerator.new()
		rng.randomize()
	var d := item_def(item_id)
	var pool: Array = (OPT_POOL.get(d["slot"], []) as Array).duplicate()
	var n := mini(int(GRADE_OPTS.get(grade, 0)), pool.size())
	var lv := float(d["lv"])
	var hi := 1.25 if grade == "legend" else 1.0
	var out: Array = []
	for i in range(n):
		var pick: Array = pool.pop_at(rng.randi_range(0, pool.size() - 1))
		var v := (float(pick[1]) + float(pick[2]) * lv) * rng.randf_range(0.8, 1.2) * hi
		var key: String = pick[0]
		if key in ["atk", "def", "hp"]:
			v = maxf(1.0, roundf(v))
		else:
			v = snappedf(v, 0.001)
		out.append([key, v])
	return out


static func opt_text(o: Array) -> String:
	var k: String = o[0]
	var v := float(o[1])
	if k in ["atk", "def", "hp"]:
		return "%s +%d" % [STAT_NAMES[k], int(v)]
	return "%s +%.1f%%" % [STAT_NAMES[k], v * 100.0]


static func equipped_by(uid: String) -> String:
	var chars: Dictionary = GameState.data["characters"]
	for cls in chars:
		if (chars[cls]["equip"] as Dictionary).values().has(uid):
			return cls
	return ""


static func equipped(cls: String, slot: String) -> Dictionary:
	var uid: String = GameState.char_data(cls)["equip"].get(slot, "")
	return find(uid) if uid != "" else {}


static func equip(cls: String, uid: String) -> String:
	var it := find(uid)
	if it.is_empty():
		return "없는 아이템입니다"
	var d := item_def(it["item"])
	var cd := GameState.char_data(cls)
	if d.has("class") and d["class"] != cls:
		return "%s 전용 장비입니다" % DataDB.get_row("classes", d["class"])["name"].split(" · ")[0]
	if int(d["lv"]) > int(cd["lv"]) and not GameState.sandbox:
		return "레벨 %d 이상 필요합니다" % int(d["lv"])
	var wj := int(d.get("job", 1))
	if d["slot"] == "weapon" and d.has("class") and wj != job(cls) and not job_open(cls, wj) and not GameState.sandbox:
		return "「%s」 전직 후 쓸 수 있는 무기입니다" % String(jobs(cls)[wj - 1]["name"])
	var owner := equipped_by(uid)
	if owner != "" and owner != cls:
		return "다른 캐릭터가 착용 중입니다"
	cd["equip"][d["slot"]] = uid
	# 무기가 곧 직업: 다른 직업의 무기를 들면 그 직업으로 싸운다
	if d["slot"] == "weapon" and d.has("class"):
		var jw: Dictionary = cd.get("job_weapons", {})
		jw[str(wj)] = uid
		cd["job_weapons"] = jw
		if wj != job(cls):
			cd["job"] = wj
			loadout(cls)
	return ""


static func unequip(cls: String, slot: String) -> void:
	GameState.char_data(cls)["equip"].erase(slot)


static func sell_price(it: Dictionary) -> int:
	return int(int(item_def(it["item"])["price"]) / 4.0 * (1.0 + 0.5 * int(it["enh"])))


static func sell(uid: String) -> String:
	var it := find(uid)
	if it.is_empty():
		return "없는 아이템입니다"
	if equipped_by(uid) != "":
		return "착용 중인 장비는 팔 수 없습니다"
	acc()["gold"] = int(acc()["gold"]) + sell_price(it)
	inv().erase(it)
	return ""


static func item_stats(it: Dictionary) -> Dictionary:
	var base: Dictionary = item_def(it["item"])["stats"]
	var out := {}
	var mul := 1.0 + ENH_BONUS * int(it.get("enh", 0))
	for k in base:
		out[k] = float(base[k]) if k == "crit" else float(int(round(float(base[k]) * mul)))
	for o in it.get("opts", []):
		var k: String = o[0]
		if k in ["atk", "def", "hp", "crit"]:
			out[k] = float(out.get(k, 0.0)) + float(o[1])
	return out


## 퍼센트 옵션 (공격 % 등) — 능력치 계산에서 패시브 % 와 함께 더한다
static func item_pct(it: Dictionary) -> Dictionary:
	var out := {}
	for o in it.get("opts", []):
		var k: String = o[0]
		if k.ends_with("_pct"):
			out[k] = float(out.get(k, 0.0)) + float(o[1])
	return out


static func stat_text(st: Dictionary) -> String:
	var parts: PackedStringArray = []
	for k in ["atk", "def", "hp", "crit"]:
		if st.has(k):
			parts.append("%s +%d%s" % [STAT_NAMES[k], int(round(st[k] * 100.0)) if k == "crit" else int(st[k]), "%" if k == "crit" else ""])
	return " · ".join(parts)


static func item_label(it: Dictionary) -> String:
	var d := item_def(it["item"])
	var enh := int(it.get("enh", 0))
	return "[%s] %s%s" % [GRADE_NAMES[item_grade(it)], d["name"], (" +%d" % enh) if enh > 0 else ""]


# ---------- 강화 ----------

static func enhance_cost(it: Dictionary) -> Dictionary:
	var enh := int(it["enh"])
	var grade_mul := GRADE_ORDER.find(item_grade(it)) + 1
	return { "gold": 80 * (enh + 1) * grade_mul, "pages": enh + 1, "rate": ENH_RATE[mini(enh, ENH_RATE.size() - 1)] }


## 결과: "success" | "fail" | 실패 이유 문자열
static func try_enhance(uid: String, rng: RandomNumberGenerator) -> String:
	var it := find(uid)
	if it.is_empty():
		return "없는 아이템입니다"
	if int(it["enh"]) >= ENH_MAX:
		return "최대 강화입니다"
	var c := enhance_cost(it)
	if int(acc()["gold"]) < int(c["gold"]):
		return "골드가 부족합니다"
	if int(acc()["pages"]) < int(c["pages"]):
		return "페이지 조각이 부족합니다"
	acc()["gold"] = int(acc()["gold"]) - int(c["gold"])
	acc()["pages"] = int(acc()["pages"]) - int(c["pages"])
	if rng.randf() < float(c["rate"]):
		it["enh"] = int(it["enh"]) + 1
		return "success"
	return "fail"   # 데모: 실패해도 강화 수치는 유지 (재료만 소모)


# ---------- 상점 ----------

static func shop_price(entry: Dictionary) -> int:
	if entry["kind"] == "item":
		return int(item_def(entry["item"])["price"])
	return int(entry["price"])


static func shop_name(entry: Dictionary) -> String:
	if entry["kind"] == "item":
		return item_label({ "item": entry["item"], "enh": 0, "grade": "common" })
	return entry["name"]


static func buy(entry: Dictionary) -> String:
	var price := shop_price(entry)
	if int(acc()["gold"]) < price:
		return "골드가 부족합니다"
	acc()["gold"] = int(acc()["gold"]) - price
	match entry["kind"]:
		"potion":
			acc()["potions"] = int(acc()["potions"]) + 1
		"revive":
			acc()["revives"] = int(acc()["revives"]) + 1
		"page":
			acc()["pages"] = int(acc()["pages"]) + int(entry.get("amount", 1))
		"item":
			add_item(entry["item"])
	return ""


# ---------- 스킬 트리 ----------

## 스킬 트리는 직업마다 따로 (j = 0 이면 지금 직업). SP 도 직업마다 따로 쓴다.
static func tree_id(cls: String, j: int = 0) -> String:
	if j <= 0:
		j = job(cls)
	var js: Array = jobs(cls)
	if j > 1 and j <= js.size() and js[j - 1].has("skill_tree"):
		return js[j - 1]["skill_tree"]
	return DataDB.get_row("classes", cls)["skill_tree"]


static func tree(cls: String, j: int = 0) -> Dictionary:
	return DataDB.get_row("skill_tree", tree_id(cls, j))["nodes"]


static func job_default_skills(cls: String, j: int = 0) -> Array:
	if j <= 0:
		j = job(cls)
	var js: Array = jobs(cls)
	if j > 1 and j <= js.size() and js[j - 1].has("skills"):
		return js[j - 1]["skills"]
	return DataDB.get_row("classes", cls)["skills"]


static func skill_lv(cls: String, sid: String) -> int:
	return int(GameState.char_data(cls)["skills"].get(sid, 0))


## 레벨마다 SP 2, 시작할 때 1 (직업마다 같은 양을 따로 받는다). 연습실에서는 무제한.
static func sp_total(cls: String) -> int:
	if GameState.sandbox:
		return 999
	return int(GameState.char_data(cls)["lv"]) * 2 + 1


static func node_cost(cls: String, sid: String, j: int = 0) -> int:
	return int(tree(cls, j).get(sid, {}).get("cost", 1))


static func sp_spent(cls: String, j: int = 0) -> int:
	var n := 0
	var sk: Dictionary = GameState.char_data(cls)["skills"]
	var tr := tree(cls, j)
	for sid in sk:
		if tr.has(sid):
			n += int(sk[sid]) * int(tr[sid].get("cost", 1))
	return n


static func sp_left(cls: String, j: int = 0) -> int:
	return sp_total(cls) - sp_spent(cls, j)


static func can_learn(cls: String, sid: String, j: int = 0) -> String:
	var tr := tree(cls, j)
	var node: Dictionary = tr.get(sid, {})
	if node.is_empty():
		return "없는 스킬입니다"
	if skill_lv(cls, sid) >= int(node["max"]):
		return "최대 레벨"
	var jj := job(cls) if j <= 0 else j
	if not job_open(cls, jj) and not GameState.sandbox:
		return "「%s」 전직 필요" % String(jobs(cls)[jj - 1]["name"])
	if int(GameState.char_data(cls)["lv"]) < int(node["req_lv"]) and not GameState.sandbox:
		return "Lv%d 필요" % int(node["req_lv"])
	for p in node["pre"]:
		if skill_lv(cls, p) < 1:
			return "%s 먼저" % tr[p]["name"]
	if sp_left(cls, j) < int(node.get("cost", 1)):
		return "SP %d 필요" % int(node.get("cost", 1))
	return ""


static func learn(cls: String, sid: String, j: int = 0) -> String:
	var why := can_learn(cls, sid, j)
	if why == "":
		GameState.char_data(cls)["skills"][sid] = skill_lv(cls, sid) + 1
		# 그 칸에 장착된 필살기가 아직 안 배운 것이면 새로 배운 것을 자동 장착
		var node: Dictionary = tree(cls, j)[sid]
		if node["kind"] == "active":
			var tier := int(DataDB.get_row("skills", sid)["tier"])
			var lo: Array = loadout(cls, j)
			if skill_lv(cls, lo[tier - 1]) <= 0:
				lo[tier - 1] = sid
	return why


## 그 직업 트리만 초기화 (첫 필살기 1레벨은 남긴다)
static func reset_skills(cls: String, j: int = 0) -> void:
	var sk: Dictionary = GameState.char_data(cls)["skills"]
	var tr := tree(cls, j)
	for sid in sk.keys():
		if tr.has(sid):
			sk.erase(sid)
	var defs := job_default_skills(cls, j)
	sk[defs[0]] = 1
	_loadouts(cls)[str(job(cls) if j <= 0 else j)] = defs.duplicate()


static func _loadouts(cls: String) -> Dictionary:
	var cd := GameState.char_data(cls)
	if not cd.has("loadouts"):
		cd["loadouts"] = {}
		if cd.has("loadout"):
			cd["loadouts"]["1"] = cd["loadout"]
	return cd["loadouts"]


## 필살기 장착: 직업마다 따로, MP 칸(1~3)마다 그 직업 트리에서 배운 필살기 하나
static func loadout(cls: String, j: int = 0) -> Array:
	var jj := job(cls) if j <= 0 else j
	var los := _loadouts(cls)
	var defaults := job_default_skills(cls, jj)
	var key := str(jj)
	if not los.has(key) or (los[key] as Array).size() != 3:
		los[key] = defaults.duplicate()
	var lo: Array = los[key]
	var tr := tree(cls, jj)
	for i in range(3):
		if not tr.has(String(lo[i])):
			lo[i] = defaults[i]
	if jj == 1:
		GameState.char_data(cls)["loadout"] = lo
	return lo


## 지금 직업 트리에 있는 노드인가
static func skill_usable(cls: String, sid: String) -> bool:
	return tree(cls).has(sid)


static func equip_skill(cls: String, sid: String) -> String:
	if skill_lv(cls, sid) <= 0:
		return "먼저 배워야 해요"
	var tier := int(DataDB.get_row("skills", sid)["tier"])
	for j in range(1, jobs(cls).size() + 1):
		if tree(cls, j).has(sid):
			loadout(cls, j)[tier - 1] = sid
			return ""
	return "없는 필살기예요"


# ---------- 펫 ----------

static func equip_pet(cls: String, pid: String) -> void:
	GameState.char_data(cls)["pet"] = pid


# ---------- 드롭 ----------

## 던전 드롭: 던전 권장 레벨 ±4 (어려움은 +5) 안의 장비 중 하나 + 등급 굴림. 무기는 지금 인물·직업 것만.
static func drop_pool(dungeon_id: String, difficulty: String, cls: String) -> Array:
	var dd: Dictionary = DataDB.get_row("dungeons", dungeon_id)
	var center := int(dd.get("rec_lv", 1)) + int(dd.get("difficulties", {}).get(difficulty, {}).get("drop_lv", 0))
	var out: Array = []
	for iid in DataDB.tables["items"]:
		var d: Dictionary = DataDB.tables["items"][iid]
		if d.get("tales", false) or absi(int(d["lv"]) - center) > 4:
			continue
		if d.has("class") and (d["class"] != cls or int(d.get("job", 1)) != job(cls)):
			continue
		out.append(iid)
	return out


static func roll_dungeon_drops(dungeon_id: String, difficulty: String, cls: String, rng: RandomNumberGenerator) -> Array:
	var dd: Dictionary = DataDB.get_row("dungeons", dungeon_id)
	var dr: Dictionary = dd.get("drops", {})
	var rolls := int(dd.get("difficulties", {}).get(difficulty, {}).get("drop_rolls", dr.get("rolls", 0)))
	var pool := drop_pool(dungeon_id, difficulty, cls)
	var w: Array = DROP_GRADE_W.get(difficulty, DROP_GRADE_W["normal"])
	var out: Array = []
	if pool.is_empty():
		return out
	for i in range(rolls):
		if rng.randf() >= float(dr.get("chance", 0.0)):
			continue
		var iid: String = pool[rng.randi_range(0, pool.size() - 1)]
		var r := rng.randf()
		var g := "common"
		var acc_w := 0.0
		for gi in range(w.size()):
			acc_w += float(w[gi])
			if r < acc_w:
				g = GRADE_ORDER[gi]
				break
		out.append({ "item": iid, "grade": g, "opts": roll_opts(iid, g, rng) })
	return out


# ---------- 챌린지북: 증명 시험 · 테일즈 장비 상자 ----------

static func trial_done_today() -> bool:
	return String(GameState.data["progress"].get("trial_last", "")) == Time.get_date_string_from_system()


static func trial_can_enter(cls: String) -> String:
	if int(GameState.char_data(cls)["lv"]) < TRIAL_LV:
		return "Lv%d부터 도전할 수 있어요" % TRIAL_LV
	if trial_done_today():
		return "오늘은 이미 증명했어요. 내일 다시!"
	return ""


## 상자 하나를 열어 테일즈 장비 하나 (방어구 5종 + 지금 인물·직업의 테일즈 무기 중 무작위)
static func open_tales_box(cls: String, rng: RandomNumberGenerator = null) -> String:
	if int(acc().get("tales_boxes", 0)) <= 0:
		return ""
	if rng == null:
		rng = RandomNumberGenerator.new()
		rng.randomize()
	var pool: Array = []
	for iid in DataDB.tables["items"]:
		var d: Dictionary = DataDB.tables["items"][iid]
		if not d.get("tales", false):
			continue
		if d.has("class") and (d["class"] != cls or int(d.get("job", 1)) != job(cls)):
			continue
		pool.append(iid)
	if pool.is_empty():
		return ""
	acc()["tales_boxes"] = int(acc()["tales_boxes"]) - 1
	return add_item(pool[rng.randi_range(0, pool.size() - 1)], "legend", [], rng)


static func roll_drops(drops: Dictionary, rng: RandomNumberGenerator) -> Array:
	var out: Array = []
	for i in range(int(drops.get("rolls", 0))):
		var r := rng.randf()
		var acc_p := 0.0
		for row in drops.get("table", []):
			acc_p += float(row[1])
			if r < acc_p:
				out.append(row[0])
				break
	return out


# ---------- 미션 ----------

static func mission_done(mid: String) -> bool:
	var c: Dictionary = DataDB.get_row("missions", mid)["cond"]
	var cls := GameState.current_class
	match c["type"]:
		"clear":
			return GameState.data["progress"]["cleared"].has("%s:%s" % [c["dungeon"], c.get("difficulty", "normal")])
		"level":
			for k in GameState.data["characters"]:
				if int(GameState.data["characters"][k]["lv"]) >= int(c["value"]):
					return true
			return false
		"skill":
			return skill_lv(cls, c["skill"]) > 0
		"enhance":
			for it in inv():
				if int(it["enh"]) >= int(c["value"]):
					return true
			return false
		"equip_grade":
			var order := GRADE_ORDER
			for slot in SLOTS:
				var it := equipped(cls, slot)
				if not it.is_empty() and order.find(item_grade(it)) >= order.find(c["grade"]):
					return true
			return false
	return false


## 미션 진행도 [현재, 목표]
static func mission_progress(mid: String) -> Array:
	var c: Dictionary = DataDB.get_row("missions", mid)["cond"]
	if mission_done(mid):
		return [1, 1]
	match c["type"]:
		"level":
			var best := 0
			for k in GameState.data["characters"]:
				best = maxi(best, int(GameState.data["characters"][k]["lv"]))
			return [best, int(c["value"])]
		"enhance":
			var best := 0
			for it in inv():
				best = maxi(best, int(it["enh"]))
			return [best, int(c["value"])]
	return [0, 1]


static func mission_state(mid: String) -> String:
	if GameState.data["progress"]["missions"].get(mid, "") == "claimed":
		return "claimed"
	return "done" if mission_done(mid) else "open"


static func claim_mission(mid: String) -> String:
	if mission_state(mid) != "done":
		return "아직 완료하지 않았습니다"
	var r: Dictionary = DataDB.get_row("missions", mid)["reward"]
	for k in r:
		acc()[k] = int(acc().get(k, 0)) + int(r[k])
	GameState.data["progress"]["missions"][mid] = "claimed"
	return ""


static func claimable_count() -> int:
	var n := 0
	for mid in DataDB.tables["missions"]:
		if mission_state(mid) == "done":
			n += 1
	return n


static func reward_text(r: Dictionary) -> String:
	var names := { "gold": "골드", "pages": "페이지 조각", "potions": "포션", "revives": "부활 책갈피" }
	var parts: PackedStringArray = []
	for k in r:
		parts.append("%s %d" % [names.get(k, k), int(r[k])])
	return ", ".join(parts)


static func difficulty_unlocked(did: String, diff: String) -> bool:
	var dd: Dictionary = DataDB.get_row("dungeons", did).get("difficulties", {}).get(diff, {})
	if not dd.has("unlock"):
		return true
	return GameState.data["progress"]["cleared"].has("%s:%s" % [did, dd["unlock"]])


# ---------- 전직 ----------

static func jobs(cls: String) -> Array:
	return DataDB.get_row("classes", cls).get("jobs", [{ "name": "" }])


static func job(cls: String) -> int:
	return int(GameState.char_data(cls).get("job", 1))


static func job_open(cls: String, j: int) -> bool:
	return j == 1 or (GameState.char_data(cls).get("jobs_open", []) as Array).has(j)


## 전직 조건 [[설명, 충족?], ...]
static func job_conditions(cls: String, j: int) -> Array:
	var out: Array = []
	var js: Array = jobs(cls)
	if j < 1 or j > js.size():
		return out
	for c in js[j - 1].get("req", []):
		if c.has("lv"):
			out.append(["Lv%d 달성" % int(c["lv"]), int(GameState.char_data(cls)["lv"]) >= int(c["lv"])])
		elif c.has("clear"):
			var dd: Dictionary = DataDB.get_row("dungeons", c["clear"])
			out.append(["「%s」 클리어" % String(dd["name"]).split(" — ")[0], GameState.data["progress"]["cleared"].has(String(c["clear"]) + ":normal")])
	return out


static func job_ready(cls: String, j: int) -> bool:
	var js: Array = jobs(cls)
	if j < 2 or j > js.size() or js[j - 1].get("soon", false) or job_open(cls, j):
		return false
	for c in job_conditions(cls, j):
		if not c[1]:
			return false
	return true


static func any_job_ready(cls: String) -> bool:
	for j in range(2, jobs(cls).size() + 1):
		if job_ready(cls, j):
			return true
	return false


## 전직(처음) 또는 이미 연 직업으로 바꾼다 = 그 직업의 무기를 든다.
## 마지막으로 들었던 그 직업 무기 → 없으면 가진 것 중 가장 높은 레벨 → 없으면 맨손(기본 무기 모양).
static func change_job(cls: String, j: int) -> String:
	var js: Array = jobs(cls)
	if j < 1 or j > js.size() or js[j - 1].get("soon", false):
		return "아직 준비 중인 직업이에요"
	var cd := GameState.char_data(cls)
	if not job_open(cls, j):
		if not job_ready(cls, j) and not GameState.sandbox:
			return "전직 조건을 먼저 채워 주세요"
		var opened: Array = cd.get("jobs_open", [])
		opened.append(j)
		cd["jobs_open"] = opened
		var defs := job_default_skills(cls, j)
		if skill_lv(cls, defs[0]) <= 0:
			cd["skills"][defs[0]] = 1
		if js[j - 1].has("start_weapon"):
			var jw0: Dictionary = cd.get("job_weapons", {})
			jw0[str(j)] = add_item(js[j - 1]["start_weapon"])
			cd["job_weapons"] = jw0
	if job(cls) == j and not cd["equip"].get("weapon", "").is_empty():
		return ""
	var pick := ""
	var jw: Dictionary = cd.get("job_weapons", {})
	var last: String = jw.get(str(j), "")
	if last != "" and not find(last).is_empty() and equipped_by(last) in ["", cls]:
		pick = last
	else:
		var best_lv := -1
		for it in inv():
			var d := item_def(it["item"])
			if d["slot"] == "weapon" and d.get("class", "") == cls and int(d.get("job", 1)) == j and (int(d["lv"]) <= int(cd["lv"]) or GameState.sandbox) and int(d["lv"]) > best_lv and equipped_by(it["uid"]) in ["", cls]:
				pick = it["uid"]
				best_lv = int(d["lv"])
	if pick != "" and equip(cls, pick) == "":
		return ""
	cd["equip"].erase("weapon")
	cd["job"] = j
	loadout(cls)
	return ""


## 직업을 반영한 전투용 클래스 정보 (콤보·특수 공격·원소 등 덮어쓰기)
static func class_row(cls: String) -> Dictionary:
	var row: Dictionary = DataDB.get_row("classes", cls).duplicate(true)
	var j := job(cls)
	var js: Array = row.get("jobs", [])
	if j > 1 and j <= js.size():
		var ov: Dictionary = js[j - 1].get("override", {})
		for k in ov:
			row[k] = ov[k]
	return row


static func class_title(cls: String) -> String:
	var nm: String = DataDB.get_row("classes", cls)["name"]
	var js: Array = jobs(cls)
	var j := job(cls)
	if j > 1 and j <= js.size():
		return "%s · %s" % [nm.split(" · ")[0], js[j - 1]["name"]]
	return nm
