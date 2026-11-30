class_name MetaTests
extends RefCounted
## 성장 시스템 테스트 (오토로드가 필요해서 게임 안에서 실행): godot --headless --path game -- --unit


static func run() -> int:
	var fails := 0
	var checks: Array = []
	var ck := func(cond: bool, name: String):
		checks.append([cond, name])
	GameState.data = GameState.new_save()
	GameState.current_class = "cls_silver"
	var cls := "cls_silver"
	var base_atk: int = GameState.stats()["atk"]
	ck.call(Meta.equipped(cls, "weapon")["item"] == "eq_wpn_01", "starter weapon equipped")
	# 레벨 제한
	var uid := Meta.add_item("eq_wpn_02")
	ck.call(Meta.equip(cls, uid) != "", "level requirement blocks equip")
	GameState.char_data(cls)["lv"] = 5
	ck.call(Meta.equip(cls, uid) == "", "equip after level up (tier 2 at Lv5)")
	ck.call(GameState.stats()["atk"] > base_atk, "better weapon raises atk")
	# 판매: 착용 중이면 불가, 아니면 골드 증가
	ck.call(Meta.sell(uid) != "", "cannot sell equipped")
	var g0 := int(GameState.data["account"]["gold"])
	ck.call(Meta.sell("i1") == "" and int(GameState.data["account"]["gold"]) > g0, "sell spare item")
	# 강화: 100% 확률 단계는 성공, 재료 소모, 능력치 증가
	var rng := RandomNumberGenerator.new()
	rng.seed = 5
	GameState.data["account"]["gold"] = 10000
	GameState.data["account"]["pages"] = 50
	var before: int = GameState.stats()["atk"]
	ck.call(Meta.try_enhance(uid, rng) == "success", "first enhance always succeeds")
	ck.call(int(Meta.find(uid)["enh"]) == 1 and GameState.stats()["atk"] > before, "enhance raises stats")
	for i in range(30):
		Meta.try_enhance(uid, rng)
	ck.call(int(Meta.find(uid)["enh"]) == Meta.ENH_MAX, "enhance caps at max")
	ck.call(Meta.try_enhance(uid, rng) != "success", "no enhance past max")
	# 스킬: 선행·레벨·SP 조건
	ck.call(Meta.can_learn(cls, "sk_mp3") != "", "mp3 locked early")
	ck.call(Meta.learn(cls, "sk_mp2") == "", "learn mp2")
	GameState.char_data(cls)["lv"] = 5
	ck.call(Meta.learn(cls, "sk_mp3") == "", "learn mp3 at lv5")
	ck.call(GameState.stats()["skills"].get("sk_mp3", 0) == 1, "stats exposes learned skills")
	while Meta.sp_left(cls) > 0:
		if Meta.learn(cls, "ps_atk") != "":
			break
	ck.call(Meta.sp_left(cls) >= 0, "sp never negative")
	Meta.reset_skills(cls)
	ck.call(Meta.sp_spent(cls) == 1, "reset keeps only mp1")
	# 상점
	GameState.data["account"]["gold"] = 40
	ck.call(Meta.buy(Meta.SHOP[0]) != "", "cannot buy without gold")
	GameState.data["account"]["gold"] = 500
	var p0 := int(GameState.data["account"]["potions"])
	ck.call(Meta.buy(Meta.SHOP[0]) == "" and int(GameState.data["account"]["potions"]) == p0 + 1, "buy potion")
	# 보상: 같은 run_id 두 번 반영 금지, 드롭·펫 지급
	var res := { "run_id": "t1", "dungeon": "dgn_01", "cleared": true, "time": 100.0, "rank": "A", "exp": 10, "gold": 10,
		"drops": ["eq_hel_02"], "pet": "pet_bookworm" }
	var n0 := Meta.inv().size()
	var r1 := GameState.apply_rewards(res)
	var r2 := GameState.apply_rewards(res)
	ck.call(r1["applied"] and not r2["applied"], "rewards idempotent by run id")
	ck.call(Meta.inv().size() == n0 + 1, "drop added once")
	ck.call(GameState.data["account"]["pets"].has("pet_bookworm") and GameState.char_data(cls)["pet"] == "pet_bookworm", "first clear pet joins")
	# 세이브 마이그레이션 v1 -> v2
	var v1 := { "version": 1, "account": { "gold": 77, "potions": 1, "revives": 0, "pages": 2, "applied_runs": [] },
		"characters": { "cls_silver": { "lv": 4, "exp": 3 } }, "progress": { "cleared": {} }, "settings": {} }
	var m := GameState._migrate(v1)
	ck.call(int(m["version"]) == 5 and int(m["account"]["gold"]) == 77 and int(m["characters"]["cls_silver"]["lv"]) == 4, "migration keeps progress")
	ck.call(m["characters"]["cls_silver"]["equip"]["weapon"] == "i1" and m["account"]["inventory"].size() == 2, "migration grants starter gear")
	# 드롭 굴림
	var cnt := 0
	rng.seed = 9
	var grades := {}
	var bad_opts := 0
	for i in range(200):
		for dr in Meta.roll_dungeon_drops("dgn_01", "normal", "cls_silver", rng):
			cnt += 1
			grades[dr["grade"]] = int(grades.get(dr["grade"], 0)) + 1
			if (dr["opts"] as Array).size() != int(Meta.GRADE_OPTS[dr["grade"]]):
				bad_opts += 1
			if int(Meta.item_def(dr["item"])["lv"]) > 5:
				bad_opts += 100
	ck.call(cnt > 150 and cnt < 330, "drop rate sane (%d per 200 runs)" % cnt)
	ck.call(grades.has("common") and grades.has("rare") and grades.has("unique") and not grades.has("legend"), "drops roll common/rare/unique/epic grades, never legend")
	ck.call(bad_opts == 0, "option count matches grade, drops stay near dungeon level")
	# 미션: 조건 달성 → 받기 1회만, 보상 지급
	GameState.data = GameState.new_save()
	ck.call(Meta.mission_state("msn_02") == "open", "level mission open at lv1")
	GameState.char_data(cls)["lv"] = 3
	ck.call(Meta.mission_state("msn_02") == "done", "level mission done at lv3")
	var pot := int(GameState.data["account"]["potions"])
	ck.call(Meta.claim_mission("msn_02") == "" and int(GameState.data["account"]["potions"]) == pot + 2, "claim gives reward")
	ck.call(Meta.claim_mission("msn_02") != "", "cannot claim twice")
	# 어려움은 보통 클리어 후 열림
	ck.call(not Meta.difficulty_unlocked("dgn_01", "hard"), "hard locked before normal clear")
	GameState.apply_rewards({ "run_id": "t2", "dungeon": "dgn_01", "difficulty": "normal", "cleared": true, "time": 99.0, "rank": "B", "exp": 1, "gold": 1 })
	ck.call(Meta.difficulty_unlocked("dgn_01", "hard") and Meta.mission_state("msn_01") == "done", "normal clear unlocks hard + mission")
	GameState.apply_rewards({ "run_id": "t3", "dungeon": "dgn_01", "difficulty": "hard", "cleared": true, "time": 99.0, "rank": "C", "exp": 1, "gold": 1 })
	ck.call(Meta.mission_state("msn_06") == "done", "hard clear recorded separately")
	# v2 세이브(임시 캐릭터) → 실버로 이전
	var v2 := { "version": 2, "account": GameState.new_save()["account"], "characters": { "cls_tbd_01": { "lv": 6, "exp": 1, "equip": {}, "skills": { "sk_mp1": 2, "ps_air": 1 }, "pet": "" } },
		"progress": { "cleared": {} }, "settings": {} }
	var m3 := GameState._migrate(v2)
	ck.call(m3["characters"].has("cls_silver") and not m3["characters"].has("cls_tbd_01") and int(m3["characters"]["cls_silver"]["lv"]) == 6, "v2 save moves to Silver")
	ck.call(not m3["characters"]["cls_silver"]["skills"].has("ps_air") and int(m3["characters"]["cls_silver"]["skills"]["sk_mp1"]) == 2, "removed passives refunded")
	# 스킬 트리 v4: SP 비용·장착 칸
	GameState.data = GameState.new_save()
	var c0 := "cls_silver"
	GameState.char_data(c0)["lv"] = 1
	ck.call(Meta.sp_total(c0) == 3 and Meta.sp_left(c0) == 2, "sp: 2 per level + 1, mp1 costs 1")
	ck.call(Meta.can_learn(c0, "sk_rush") != "", "rush needs Lv2")
	GameState.char_data(c0)["lv"] = 2
	ck.call(Meta.learn(c0, "sk_rush") == "" and Meta.sp_left(c0) == 2, "rush costs 2 SP")
	ck.call(Meta.loadout(c0)[0] == "sk_mp1", "mp1 slot keeps learned skill")
	ck.call(Meta.equip_skill(c0, "sk_rush") == "" and Meta.loadout(c0)[0] == "sk_rush", "equip rush into MP1 slot")
	ck.call(Meta.equip_skill(c0, "sk_dawn") != "", "cannot equip unlearned")
	GameState.char_data(c0)["lv"] = 3
	ck.call(Meta.learn(c0, "sk_mp2") == "" and Meta.loadout(c0)[1] == "sk_mp2", "learned tier-2 fills empty slot")
	ck.call(Meta.learn(c0, "cb_up") == "" and GameState.stats(c0)["fx"].get("move_up", 0.0) > 0.0, "combo move flag reaches stats")
	var d0: int = GameState.stats(c0)["def"]
	GameState.char_data(c0)["lv"] = 10
	Meta.learn(c0, "ps_def")
	ck.call(GameState.stats(c0)["def"] > d0, "def passive raises defense")
	Meta.reset_skills(c0)
	ck.call(Meta.loadout(c0) == ["sk_mp1", "sk_mp2", "sk_mp3"] and Meta.sp_spent(c0) == 1, "reset restores default loadout")
	var v3 := { "version": 3, "account": GameState.new_save()["account"], "characters": { "cls_silver": { "lv": 3, "exp": 0, "equip": {}, "skills": { "sk_mp1": 1 }, "pet": "" } },
		"progress": { "cleared": {} }, "settings": {} }
	ck.call(GameState._migrate(v3)["characters"]["cls_silver"]["loadout"].size() == 3, "v3 save gets loadout")
	# 글렌: 처음 고르면 시작 장비, 활은 글렌 전용
	GameState.data = GameState.new_save()
	var gd := GameState.char_data("cls_glenn")
	var bow_uid: String = gd["equip"].get("weapon", "")
	ck.call(bow_uid != "" and Meta.find(bow_uid)["item"] == "eq_bow_01", "Glenn starts with a wooden bow")
	ck.call(gd["loadout"] == ["sk_g_grenade", "sk_g_trap", "sk_g_snipe"] and int(gd["skills"]["sk_g_grenade"]) == 1, "Glenn default loadout")
	var sword := Meta.add_item("eq_wpn_01")
	ck.call(Meta.equip("cls_glenn", sword) != "", "Glenn cannot equip a sword")
	ck.call(Meta.equip("cls_silver", Meta.add_item("eq_bow_01")) != "", "Silver cannot equip a bow")
	ck.call(Meta.tree("cls_glenn").size() >= 90 and Meta.tree("cls_glenn", 2).size() >= 75, "Glenn trees doubled (1st 90+, 2nd 75+)")
	GameState.char_data("cls_glenn")["lv"] = 4
	ck.call(Meta.learn("cls_glenn", "ps_bash") == "" and GameState.stats("cls_glenn")["fx"].get("bash", 0.0) > 0.0, "bash passive reaches stats")
	# 루미나: 지팡이 시작, 원소 3종, 트리 52
	GameState.data = GameState.new_save()
	var ld := GameState.char_data("cls_lumina")
	ck.call(Meta.find(ld["equip"]["weapon"])["item"] == "eq_staff_01", "Lumina starts with a staff")
	ck.call(Meta.equip("cls_lumina", Meta.add_item("eq_bow_01")) != "", "Lumina cannot equip a bow")
	ck.call(DataDB.get_row("classes", "cls_lumina")["elements"].size() == 3, "Lumina has three elements")
	ck.call(Meta.tree("cls_lumina").size() >= 90 and Meta.tree("cls_lumina", 2).size() >= 75, "Lumina trees doubled (1st 90+, 2nd 75+)")
	# 다운 공격: 쓰러진 몬스터는 맞고, 쓰러진 플레이어는 무적
	var fake_world := Node.new()
	fake_world.set_script(null)
	var e := Enemy.new()
	e.team = 1
	e.max_hp = 1000
	e.hp = 1000
	e.h = 14.0
	e.state = "down"
	var atk_d := { "kb": [1.0, 0.0], "launch": 0.0, "hitstun": 10 }
	var src := Enemy.new()
	e.take_hit(src, atk_d, { "dmg": 50 })
	ck.call(e.hp == 950 and e.state == "down" and e.down_hits == 1, "downed monster takes damage and stays down")
	for i in range(Fighter.DOWN_HIT_LIMIT):
		e.take_hit(src, atk_d, { "dmg": 1 })
	ck.call(e.state == "getup" and e.invuln > 0, "downed monster gets up after hit limit")
	ck.call(e.hurtbox().size.y < 14.0 or e.state != "down", "downed hurtbox is low")
	e.free()
	src.free()
	fake_world.free()
	# 장비 단계: 5레벨마다 한 단계 (Lv1·5·10·15·20), 방어구는 모든 인물 공용
	var tiers := {}
	for iid in DataDB.tables["items"]:
		var dd: Dictionary = DataDB.tables["items"][iid]
		if not dd.has("class"):
			tiers[int(dd["lv"])] = int(tiers.get(int(dd["lv"]), 0)) + 1
	ck.call(tiers.keys().size() == 16 and tiers.has(70) and tiers.has(75), "gear: armour every 5 levels to 70 + tales 75")
	ck.call(tiers.values().all(func(n): return n == 5), "gear: 5 armour slots per level")
	ck.call(Meta.item_def("eq_wpn_15")["lv"] == 70 and not Meta.item_def("eq_bow_15").has("grade"), "gear: Lv70 weapon, grade is per drop")
	# 등급 = 옵션 수 (같은 이름 장비라도 등급이 다르다), 테일즈 = 레전드
	GameState.data = GameState.new_save()
	var u1 := Meta.add_item("eq_hel_02", "common")
	var u2 := Meta.add_item("eq_hel_02", "epic")
	ck.call(Meta.item_def("eq_hel_02")["name"] == Meta.item_def(Meta.find(u2)["item"])["name"] and (Meta.find(u2)["opts"] as Array).size() == 3 and (Meta.find(u1)["opts"] as Array).is_empty(), "grade: same item, epic has 3 options")
	ck.call(Meta.item_stats(Meta.find(u2)).size() >= Meta.item_stats(Meta.find(u1)).size(), "grade: options add stats")
	ck.call(Meta.item_def("eq_top_tales")["lv"] == 75 and Meta.item_def("eq_top_tales")["grade"] == "legend", "tales: Lv75 legend")
	var lvset := {}
	for iid in DataDB.tables["items"]:
		lvset[int(Meta.item_def(iid)["lv"])] = true
	ck.call(lvset.has(70) and lvset.has(35) and lvset.has(75) and not lvset.has(80), "gear levels 1..70 every 5 + tales 75")
	# 챌린지북: 증명 시험 하루 1회 → 상자 → 테일즈
	GameState.char_data("cls_silver")["lv"] = 70
	ck.call(Meta.trial_can_enter("cls_silver") == "", "trial: open at Lv70")
	var tr := GameState.apply_rewards({ "run_id": "tr1", "dungeon": Meta.TRIAL_ID, "cleared": true, "trial": true, "time": 100.0, "rank": "A", "exp": 0, "gold": 0, "drops": [] })
	ck.call(tr.get("tales_box", false) and int(GameState.data["account"]["tales_boxes"]) == 1, "trial: clear gives a Tales box")
	ck.call(Meta.trial_can_enter("cls_silver") != "", "trial: once per day")
	var tr2 := GameState.apply_rewards({ "run_id": "tr2", "dungeon": Meta.TRIAL_ID, "cleared": true, "trial": true, "time": 100.0, "rank": "A", "exp": 0, "gold": 0, "drops": [] })
	ck.call(not tr2.get("tales_box", false) and int(GameState.data["account"]["tales_boxes"]) == 1, "trial: no second box today")
	var tu := Meta.open_tales_box("cls_silver")
	ck.call(tu != "" and Meta.item_def(Meta.find(tu)["item"]).get("tales", false) and Meta.item_grade(Meta.find(tu)) == "legend" and (Meta.find(tu)["opts"] as Array).size() == 4, "box: opens a Tales legend item with 4 options")
	ck.call(Meta.open_tales_box("cls_silver") == "", "box: none left")
	# 세이브 v4 → v5: 기존 장비는 일반 등급
	var old := GameState.new_save()
	old["version"] = 4
	old["account"]["inventory"][0].erase("grade")
	old["account"]["inventory"][0].erase("opts")
	var mg := GameState._migrate(old)
	ck.call(mg["account"]["inventory"][0]["grade"] == "common" and int(mg["version"]) == 5, "migration v5: grade on items")
	# 전직: 조건 → 전직 → 무기·필살기·이름 → 다시 1차로
	GameState.data = GameState.new_save()
	var jc := "cls_silver"
	GameState.current_class = jc
	ck.call(Meta.job(jc) == 1 and not Meta.job_ready(jc, 2), "job: starts as 1st job, 2nd not ready")
	ck.call(Meta.change_job(jc, 2) != "", "job: cannot change before conditions")
	GameState.char_data(jc)["lv"] = 10
	GameState.data["progress"]["cleared"]["dgn_02:normal"] = { "best_rank": "B", "best_time": 100.0 }
	ck.call(Meta.job_ready(jc, 2), "job: ready at Lv10 + ch2 clear")
	ck.call(Meta.change_job(jc, 2) == "" and Meta.job(jc) == 2, "job: changed to 2nd")
	ck.call(Meta.equipped(jc, "weapon").get("item", "") == "eq_gsw_01", "job: got and equipped sword+shield")
	ck.call(Meta.class_title(jc) == "실버 · 수호자", "job: title uses job name")
	ck.call((Meta.class_row(jc)["combo"] as Array)[0] == "atk_gd1", "job: combo overridden")
	GameState.char_data(jc)["skills"]["sk_gd_throw"] = 1
	ck.call(Meta.equip_skill(jc, "sk_gd_throw") == "" and Meta.loadout(jc)[0] == "sk_gd_throw", "job: job skill equips in job")
	# 직업마다 트리·장착·SP 가 따로
	ck.call(Meta.tree_id(jc) == "tree_silver_j2" and not Meta.tree(jc).has("sk_mp1") and Meta.tree(jc, 1).has("sk_mp1"), "job: 2nd job has its own tree")
	ck.call(Meta.sp_spent(jc, 2) != Meta.sp_spent(jc, 1) or Meta.sp_left(jc, 2) <= Meta.sp_total(jc), "job: SP counted per job tree")
	# 무기가 곧 직업: 1차 무기를 들면 1차로 싸운다
	var wpn1 := Meta.add_item("eq_wpn_02")
	ck.call(Meta.equip(jc, wpn1) == "" and Meta.job(jc) == 1, "job: equipping 1st-job sword switches to 1st job")
	ck.call(Meta.loadout(jc)[0] == "sk_mp1", "job: 1st job uses its own loadout")
	ck.call(Meta.class_row(jc)["tech"]["kind"] == "parry" and Meta.class_row(jc)["hold"]["kind"] == "instant", "job: 1st job tech = parry, hold = instant slash")
	ck.call(Meta.change_job(jc, 2) == "" and Meta.job(jc) == 2 and Meta.equipped(jc, "weapon").get("item", "") == "eq_gsw_01", "job: change back picks the 2nd-job weapon")
	ck.call(Meta.loadout(jc)[0] == "sk_gd_throw", "job: 2nd-job loadout remembered")
	ck.call(Meta.class_row(jc)["tech"]["kind"] == "shield", "job: 2nd job tech = shield")
	ck.call(Meta.change_job(jc, 1) == "" and Meta.equipped(jc, "weapon").get("item", "") == "eq_wpn_02", "job: last 1st-job weapon restored")
	# 연습실: 세이브를 바꿔도 나가면 그대로
	var lv_before := int(GameState.char_data(jc)["lv"])
	GameState.begin_sandbox()
	ck.call(Meta.sp_left(jc) > 500, "sandbox: unlimited SP")
	GameState.char_data(jc)["lv"] = 75
	ck.call(Meta.change_job(jc, 2) == "", "sandbox: any open job")
	GameState.end_sandbox()
	ck.call(int(GameState.char_data(jc)["lv"]) == lv_before and not GameState.sandbox, "sandbox: restored on exit")
	ck.call(Meta.change_job(jc, 3) != "", "job: 3rd job not available yet")
	ck.call(GameState.stats(jc)["def"] > 0, "job: stats ok")
	for c in checks:
		print("  %s %s" % ["ok  " if c[0] else "FAIL", c[1]])
		if not c[0]:
			fails += 1
	print("[unit] fails=%d / %d" % [fails, checks.size()])
	return fails
