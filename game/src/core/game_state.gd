extends Node
## 플레이어 소유 데이터(세이브)와 진행 상태. 저장은 tmp -> rename, 직전본은 .bak 로 보존.

const SAVE_DIR := "user://save"
const SAVE_PATH := "user://save/slot0.json"
const SAVE_VERSION := 5
const LEVEL_CAP := 75

var data: Dictionary = {}
var current_class := "cls_silver"
var last_result: Dictionary = {}
## 자동 테스트 중이면 true (대화 자동 넘김)
var autoplay := false
## 연습실: 진짜 세이브를 복사해 두고 마음대로 바꿔 본 뒤, 나갈 때 되돌린다 (저장하지 않음)
var sandbox := false
var practice_opts := { "god": true, "inf_mp": true }
var _sandbox_backup: Dictionary = {}
var _sandbox_class := ""


func begin_sandbox() -> void:
	if sandbox:
		return
	_sandbox_backup = data.duplicate(true)
	_sandbox_class = current_class
	sandbox = true


func end_sandbox() -> void:
	if not sandbox:
		return
	data = _sandbox_backup
	current_class = _sandbox_class
	_sandbox_backup = {}
	sandbox = false


func _ready() -> void:
	load_game()


func _notification(what: int) -> void:
	if what == NOTIFICATION_APPLICATION_PAUSED or what == NOTIFICATION_WM_CLOSE_REQUEST:
		save_game()


static func new_char() -> Dictionary:
	return { "lv": 1, "exp": 0, "equip": {}, "skills": { "sk_mp1": 1 }, "pet": "", "loadout": ["sk_mp1", "sk_mp2", "sk_mp3"], "loadouts": {} }


static func new_save() -> Dictionary:
	var c := new_char()
	c["equip"] = { "weapon": "i1", "top": "i2" }
	return {
		"version": SAVE_VERSION,
		"saved_at": "",
		"account": { "gold": 300, "potions": 3, "revives": 1, "pages": 5, "applied_runs": [],
			"inventory": [ { "uid": "i1", "item": "eq_wpn_01", "enh": 0, "grade": "common", "opts": [] }, { "uid": "i2", "item": "eq_top_01", "enh": 0, "grade": "common", "opts": [] } ],
			"next_uid": 3, "pets": [], "tales_boxes": 0 },
		"characters": { "cls_silver": c },
		"progress": { "cleared": {}, "missions": {}, "seen": {}, "attend": { "last": "", "count": 0 }, "trial_last": "" },
		"settings": { "show_touch": "auto", "show_hitboxes": false, "charge_attack": false, "layout": {}, "bgm": 0.7, "sfx": 1.0 },
	}


func load_game() -> void:
	data = new_save()
	for path in [SAVE_PATH, SAVE_PATH + ".bak"]:
		if not FileAccess.file_exists(path):
			continue
		var f := FileAccess.open(path, FileAccess.READ)
		var parsed = JSON.parse_string(f.get_as_text())
		if typeof(parsed) == TYPE_DICTIONARY and int(parsed.get("version", 0)) >= 1:
			data = _migrate(parsed)
			return


func _migrate(d: Dictionary) -> Dictionary:
	var base := new_save()
	if int(d.get("version", 1)) < 2:
		# v1 -> v2: 인벤토리·장비·스킬·펫 추가. 기존 진행(레벨·골드)은 유지하고 기본 장비를 지급.
		d["account"]["inventory"] = base["account"]["inventory"]
		d["account"]["next_uid"] = 3
		for cls in d["characters"]:
			var nc := new_char()
			for k in nc:
				if not d["characters"][cls].has(k):
					d["characters"][cls][k] = nc[k]
		if d["characters"].has("cls_silver"):
			d["characters"]["cls_silver"]["equip"] = { "weapon": "i1", "top": "i2" }
		d["version"] = 2
	if int(d.get("version", 1)) < 3:
		# v2 -> v3: 임시 캐릭터가 실버로 교체됨. 레벨·장비는 그대로, 사라진 패시브에 쓴 SP 는 돌려준다.
		if d["characters"].has("cls_tbd_01"):
			d["characters"]["cls_silver"] = d["characters"]["cls_tbd_01"]
			d["characters"].erase("cls_tbd_01")
		for cls in d["characters"]:
			var sk: Dictionary = d["characters"][cls].get("skills", {})
			for sid in sk.keys():
				if sid in ["ps_mp", "ps_back", "ps_air"]:
					sk.erase(sid)
		d["version"] = 3
	if int(d.get("version", 1)) < 4:
		# v3 -> v4: 필살기 장착 칸 추가 (스킬 트리 확장)
		for cls in d["characters"]:
			if not d["characters"][cls].has("loadout"):
				d["characters"][cls]["loadout"] = ["sk_mp1", "sk_mp2", "sk_mp3"]
		d["version"] = 4
	if int(d.get("version", 1)) < 5:
		# v4 -> v5: 등급이 아이템 정의에서 가방 속 개체로 (옵션 수 = 등급). 기존 장비는 일반 등급.
		for it in d["account"].get("inventory", []):
			if not it.has("grade"):
				it["grade"] = "common"
				it["opts"] = []
		d["version"] = 5
	for k in base:
		if not d.has(k):
			d[k] = base[k]
	for sec in ["account", "progress", "settings"]:
		for k in base[sec]:
			if not d[sec].has(k):
				d[sec][k] = base[sec][k]
	return d


func save_game() -> bool:
	if sandbox:
		return true
	DirAccess.make_dir_recursive_absolute(SAVE_DIR)
	data["saved_at"] = Time.get_datetime_string_from_system(true)
	var tmp := SAVE_PATH + ".tmp"
	var f := FileAccess.open(tmp, FileAccess.WRITE)
	if f == null:
		push_error("save failed: " + str(FileAccess.get_open_error()))
		return false
	f.store_string(JSON.stringify(data, "  "))
	f.close()
	if FileAccess.file_exists(SAVE_PATH):
		DirAccess.copy_absolute(SAVE_PATH, SAVE_PATH + ".bak")
		DirAccess.remove_absolute(SAVE_PATH)
	return DirAccess.rename_absolute(tmp, SAVE_PATH) == OK


func reset_save() -> void:
	data = new_save()
	save_game()


# ---------- 캐릭터 성장 ----------

func char_data(cls: String = "") -> Dictionary:
	if cls == "":
		cls = current_class
	if not data["characters"].has(cls):
		data["characters"][cls] = _create_char(cls)
	return data["characters"][cls]


## 처음 고른 인물: 그 클래스의 기본 필살기와 시작 장비(무기·상의)를 준다.
func _create_char(cls: String) -> Dictionary:
	var c := new_char()
	var row: Dictionary = DataDB.tables.get("classes", {}).get(cls, {})
	if row.is_empty():
		return c
	var sk: Array = row["skills"]
	c["skills"] = { sk[0]: 1 }
	c["loadout"] = sk.duplicate()
	for item_id in row.get("start_gear", []):
		var a: Dictionary = data["account"]
		var uid := "i%d" % int(a["next_uid"])
		a["next_uid"] = int(a["next_uid"]) + 1
		a["inventory"].append({ "uid": uid, "item": item_id, "enh": 0 })
		c["equip"][DataDB.get_row("items", item_id)["slot"]] = uid
	return c


static func exp_to_next(lv: int) -> int:
	return 60 + lv * lv * 25


## 최종 능력치 = 기본 + 성장 + 장비(강화 포함) → 패시브/펫 % 보너스. 전투 보조 수치도 함께 돌려준다.
func stats(cls: String = "") -> Dictionary:
	if cls == "":
		cls = current_class
	var c: Dictionary = DataDB.get_row("classes", cls)
	var cd := char_data(cls)
	var lv: int = int(cd["lv"]) - 1
	var st := {
		"hp": float(c["base"]["hp"] + c["growth"]["hp"] * lv),
		"atk": float(c["base"]["atk"] + c["growth"]["atk"] * lv),
		"def": float(c["base"]["def"] + c["growth"]["def"] * lv),
		"crit": float(c["base"]["crit"]),
	}
	var pct := { "atk_pct": 0.0, "hp_pct": 0.0, "def_pct": 0.0, "crit_add": 0.0, "mp_gain_pct": 0.0, "back_pct": 0.0 }
	for slot in cd["equip"]:
		var it := Meta.find(cd["equip"][slot])
		if it.is_empty():
			continue
		var ist := Meta.item_stats(it)
		for k in ist:
			st[k] = float(st.get(k, 0.0)) + float(ist[k])
		var ip := Meta.item_pct(it)
		for k in ip:
			pct[k] = float(pct.get(k, 0.0)) + float(ip[k])
	var nodes := Meta.tree(cls)
	for sid in cd["skills"]:
		if not Meta.skill_usable(cls, sid):
			continue
		var eff: Dictionary = nodes.get(sid, {}).get("effect", {})
		for k in eff:
			pct[k] = float(pct.get(k, 0.0)) + float(eff[k]) * int(cd["skills"][sid])
	var jn := Meta.job(cls)
	var jl: Array = c.get("jobs", [])
	if jn > 1 and jn <= jl.size():
		var jb: Dictionary = jl[jn - 1].get("bonus", {})
		for k in jb:
			pct[k] = float(pct.get(k, 0.0)) + float(jb[k])
	var pet_id: String = cd.get("pet", "")
	if pet_id != "":
		var bonus: Dictionary = DataDB.get_row("pets", pet_id).get("bonus", {})
		for k in bonus:
			pct[k] = float(pct.get(k, 0.0)) + float(bonus[k])
	var skill_mul := {}
	var skill_crit := {}
	for sid in cd["skills"]:
		if nodes.get(sid, {}).get("kind", "") == "active":
			var atk_id: String = DataDB.get_row("skills", sid)["attack"]
			skill_mul[atk_id] = 1.0 + 0.12 * (int(cd["skills"][sid]) - 1) + float(pct.get("sk_pct__" + sid, 0.0))
			skill_crit[atk_id] = float(pct.get("sk_crit__" + sid, 0.0))
	return {
		"hp": int(st["hp"] * (1.0 + pct["hp_pct"])),
		"atk": int(st["atk"] * (1.0 + pct["atk_pct"])),
		"def": int(st["def"] * (1.0 + pct["def_pct"])),
		"crit": float(st["crit"]) + pct["crit_add"],
		"mp_gain_mul": 1.0 + pct["mp_gain_pct"],
		"back_bonus": pct["back_pct"],
		"fx": pct,
		"loadout": Meta.loadout(cls).duplicate(),
		"skill_mul": skill_mul,
		"skill_crit": skill_crit,
		"skills": (cd["skills"] as Dictionary).duplicate(),
		"pet": pet_id,
	}


## 보상 반영. 같은 run_id 는 두 번 반영하지 않는다 (앱이 결과 화면에서 꺼졌다 켜지는 경우 대비).
func apply_rewards(result: Dictionary) -> Dictionary:
	var receipt := { "level_ups": 0, "applied": false }
	var applied: Array = data["account"]["applied_runs"]
	if applied.has(result["run_id"]):
		return receipt
	applied.append(result["run_id"])
	while applied.size() > 20:
		applied.pop_front()
	data["account"]["gold"] += int(result["gold"])
	var cd := char_data()
	cd["exp"] = int(cd["exp"]) + int(result["exp"])
	while int(cd["lv"]) < LEVEL_CAP and int(cd["exp"]) >= exp_to_next(int(cd["lv"])):
		cd["exp"] = int(cd["exp"]) - exp_to_next(int(cd["lv"]))
		cd["lv"] = int(cd["lv"]) + 1
		receipt["level_ups"] += 1
	if result.get("cleared", false):
		var key: String = result["dungeon"] + ":" + String(result.get("difficulty", "normal"))
		var prev: Dictionary = data["progress"]["cleared"].get(key, {})
		if prev.is_empty() or RankCalc.rank_value(result["rank"]) > RankCalc.rank_value(prev["best_rank"]):
			data["progress"]["cleared"][key] = { "best_rank": result["rank"], "best_time": result["time"] }
	for dr in result.get("drops", []):
		if dr is Dictionary:
			Meta.add_item(dr["item"], dr.get("grade", "common"), dr.get("opts", []))
		else:
			Meta.add_item(String(dr))
	if result.get("trial", false) and result.get("cleared", false) and not Meta.trial_done_today():
		data["progress"]["trial_last"] = Time.get_date_string_from_system()
		data["account"]["tales_boxes"] = int(data["account"].get("tales_boxes", 0)) + 1
		receipt["tales_box"] = true
	var pet: String = result.get("pet", "")
	if pet != "" and not data["account"]["pets"].has(pet):
		data["account"]["pets"].append(pet)
		receipt["new_pet"] = pet
		if char_data()["pet"] == "":
			char_data()["pet"] = pet
	receipt["applied"] = true
	save_game()
	return receipt


func grant_card(card: Dictionary) -> void:
	match card["kind"]:
		"gold":
			data["account"]["gold"] += int(card["amount"])
		"potion":
			data["account"]["potions"] += int(card["amount"])
		"revive":
			data["account"]["revives"] += int(card["amount"])
		"page":
			data["account"]["pages"] += int(card["amount"])
	save_game()
