class_name DungeonRun
extends Node2D
## 던전 한 판: 스테이지(페이지) 로드, 웨이브 스폰, 판정, 카메라, 포탈 분기, 결과 계산.

signal finished(result: Dictionary)

const COMBO_TIMEOUT := 90

var dungeon_id := ""
var dungeon: Dictionary = {}
var difficulty := "normal"
var diff: Dictionary = { "hp": 1.0, "atk": 1.0, "reward": 1.0 }
var stage_id := ""
var stage: Dictionary = {}
var width := 900
var platforms: Array = []
var portals: Array = []          # [{rect, to}]
var player: Player
var pet: Pet = null
var enemies: Array = []
var projectiles: Array = []
var fx_list: Array = []
var wave := 0
var rng := RandomNumberGenerator.new()
var run_id := ""
var ticks := 0
var hits_taken := 0
var combo := 0
var combo_timer := 0
var max_combo := 0
var exp_gain := 0
var gold_gain := 0
var stage_path: Array = []
var total_pages := 1
var last_input: Dictionary = InputRouter.empty_frame()
var show_hitboxes := false
var paused := false
## 연습실: 허수아비는 죽지 않고, 설정에 따라 무적·MP 무한, 왼쪽에 기술 명령표
var practice := false
var _cmd_panel: Control = null
var ended := false
var _end_timer := -1
var _transition := 0
var _pending_stage := ""
var _shake := 0.0
var _freeze := 0
var _font: Font

var world_layer: Node2D
var bg: Node2D
var cam: Camera2D
var hud: Hud
var touch: TouchControls
var overlay: Control


func _ready() -> void:
	_font = UiKit.font_pixel if UiKit.font_pixel else ThemeDB.fallback_font


func start(dgn_id: String, seed_v: int = -1, diff_id: String = "normal") -> void:
	dungeon_id = dgn_id
	dungeon = DataDB.get_row("dungeons", dgn_id)
	difficulty = diff_id
	diff = dungeon.get("difficulties", {}).get(diff_id, diff)
	rng.seed = seed_v if seed_v >= 0 else int(Time.get_unix_time_from_system() * 1000.0) % 2147483647
	run_id = "%s-%d-%d" % [dgn_id, Time.get_unix_time_from_system(), rng.randi() % 100000]
	show_hitboxes = bool(GameState.data["settings"].get("show_hitboxes", false))

	bg = StageBackground.new()
	add_child(bg)
	var danger := DangerLayer.new()
	danger.run = self
	add_child(danger)
	world_layer = Node2D.new()
	add_child(world_layer)
	cam = Camera2D.new()
	cam.position = Vector2(240, 135)
	add_child(cam)
	cam.make_current()

	var ui := CanvasLayer.new()
	ui.layer = 10
	add_child(ui)
	hud = Hud.new()
	hud.run = self
	ui.add_child(hud)
	touch = TouchControls.new()
	ui.add_child(touch)
	var ts: String = GameState.data["settings"].get("show_touch", "auto")
	touch.visible = ts == "on" or (ts == "auto" and (DisplayServer.is_touchscreen_available() or OS.has_feature("mobile")))
	overlay = Control.new()
	overlay.set_anchors_preset(Control.PRESET_FULL_RECT)
	overlay.mouse_filter = Control.MOUSE_FILTER_IGNORE
	ui.add_child(overlay)

	practice = dungeon.get("mode", "") == "practice"
	player = Player.new()
	player.world = self
	var st := GameState.stats()
	player.setup(GameState.current_class, st)
	if st["pet"] != "":
		pet = Pet.new()
		pet.world = self
		pet.setup(st["pet"])
	total_pages = _longest_path(dungeon["first_stage"])
	_load_stage(dungeon["first_stage"])


func _load_stage(id: String) -> void:
	stage_id = id
	stage_path.append(id)
	stage = dungeon["stages"][id]
	width = int(stage["width"])
	for c in world_layer.get_children():
		world_layer.remove_child(c)
		if c != player and c != pet:
			c.queue_free()
	enemies.clear()
	projectiles.clear()
	fx_list.clear()
	platforms.clear()
	portals.clear()
	for p in stage["platforms"]:
		platforms.append({ "rect": Rect2(p[0], p[1], p[2], p[3]), "oneway": p[4] == "oneway" })
	bg.setup(self, stage)
	world_layer.add_child(player)
	player.position = Vector2(stage["spawn"][0], stage["spawn"][1])
	if pet:
		world_layer.add_child(pet)
		pet.position = player.position + Vector2(-16, -34)
	player.vel = Vector2.ZERO
	player.facing = 1
	if not player.dead:
		player.set_state("idle")
	wave = 0
	_spawn_wave()
	hud.show_title(stage["title"])
	var is_boss_stage: bool = stage["waves"].size() > 0 and DataDB.get_row("monsters", stage["waves"][0][0][0]).get("boss", false)
	Sfx.bgm("bgm_boss" if is_boss_stage else "bgm_dungeon")
	if is_boss_stage:
		Sfx.play("boss_roar", 0.0)
	if is_boss_stage:
		var dlg_id: String = dungeon.get("dialogs", {}).get("pre_boss", "")
		if dlg_id != "":
			var dlg := DialogBox.show_once(overlay, dlg_id, func(): paused = false)
			if dlg:
				paused = true
	cam.limit_left = 0
	cam.limit_right = width
	cam.limit_top = 0
	cam.limit_bottom = 270


func _spawn_wave() -> void:
	var waves: Array = stage["waves"]
	if wave >= waves.size():
		return
	for sp in waves[wave]:
		spawn_monster(sp[0], Vector2(sp[1], sp[2]))


func spawn_monster(id: String, at: Vector2) -> Enemy:
	var mon: Dictionary = DataDB.get_row("monsters", id)
	var e: Enemy
	match mon["ai"]:
		"boss_bell":
			e = BossBell.new()
		"boss_eel":
			e = BossEel.new()
		"boss_x":
			e = BossX.new()
		_:
			e = Boss.new() if mon.get("boss", false) else Enemy.new()
	e.world = self
	e.setup(id)
	var sc: Dictionary = dungeon.get("scale", {})
	var hp_scale := float(sc.get("boss_hp", 1.0)) if mon.get("boss", false) else float(sc.get("hp", 1.0))
	e.max_hp = int(e.max_hp * float(diff.get("hp", 1.0)) * hp_scale)
	e.atk *= float(sc.get("atk", 1.0))
	e.hp = e.max_hp
	e.atk *= float(diff.get("atk", 1.0))
	e.position = at
	e.invuln = 30
	world_layer.add_child(e)
	enemies.append(e)
	for i in range(6):
		spawn_spark(at + Vector2(0, -e.h / 2.0), Tk.M_INK_HI, 2.0)
	return e


func boss() -> Boss:
	for e in enemies:
		if e is BossEel and not e.dead:
			return e
	for e in enemies:
		if e is Boss and not e.dead:
			return e
	return null


func _physics_process(_delta: float) -> void:
	if paused or ended and _end_timer < 0:
		return
	tick_once(InputRouter.poll())


## 게임 한 틱. 자동 테스트도 이 함수를 그대로 쓴다.
func tick_once(input: Dictionary) -> void:
	last_input = input
	if input["pause_p"] and not ended:
		set_paused(true)
		return
	if _transition > 0:
		_transition -= 1
		hud.fade = clampf(1.0 - absf(_transition - 15) / 15.0, 0.0, 1.0)
		if _transition == 15:
			_load_stage(_pending_stage)
		return
	if _end_timer >= 0:
		_end_timer -= 1
		_tick_fx()
		if _end_timer < 0:
			_finish(true)
		return
	ticks += 1
	if combo_timer > 0:
		combo_timer -= 1
		if combo_timer == 0:
			combo = 0

	if _freeze > 0:
		_freeze -= 1
		player.tick(input)
	else:
		player.tick(input)
		if pet:
			pet.tick()
		for e in enemies:
			e.tick(last_input)
		for pr in projectiles:
			pr.tick()
	_resolve_hits()
	_cleanup()
	_tick_fx()
	if practice:
		_tick_practice()
	_check_progress()
	_update_camera()
	touch.set_state(player.mp, int(GameState.data["account"]["potions"]), [player.skill_learned(0), player.skill_learned(1), player.skill_learned(2)])
	touch.show_element = not player.elements.is_empty()
	var td: Dictionary = player.tech()
	var tl := String(td.get("short", String(td.get("name", "기술")).substr(0, 2)))
	var tr := float(player.tech_cd) / maxf(1.0, float(td.get("cd", 60)))
	if tl != touch.tech_label or absf(tr - touch.tech_cd_ratio) > 0.02:
		touch.tech_label = tl
		touch.tech_cd_ratio = tr
		touch.queue_redraw()
	if touch.show_element and touch.element_col != player.ELEM_COL[player.elem()]:
		touch.element_col = player.ELEM_COL[player.elem()]
		touch.queue_redraw()
	hud.queue_redraw()

	if player.dead and player.state == "dead" and player.t == 30 and overlay.get_child_count() == 0:
		_show_revive()


func _resolve_hits() -> void:
	var fighters: Array = [player]
	fighters.append_array(enemies)
	for f in fighters:
		var a: Dictionary = f.active_attack()
		if a.is_empty():
			continue
		var ar: Rect2 = f.attack_rect(a)
		for o in fighters:
			if o.team == f.team or o.dead or o.invuln > 0:
				continue
			if ar.intersects(o.hurtbox()) and f.can_hit(o):
				_apply_hit(f, o, a)
	# 투사체 베기: 플레이어의 공격 판정이 적 투사체에 닿으면 지운다
	var pa: Dictionary = player.active_attack()
	if player.cut_proj and not pa.is_empty():
		var par: Rect2 = player.attack_rect(pa)
		for pr in projectiles:
			if pr.team != 0 and pr.active() and not pr.remove_me and pr.kind != "bell" and par.intersects(pr.rect()):
				pr.remove_me = true
				for i in range(4):
					spawn_spark(pr.position, Tk.PAPER, 2.0)
	for pr in projectiles:
		if not is_instance_valid(pr.owner_f):
			pr.remove_me = true   # 쏜 몬스터가 이미 사라졌으면 탄도 사라진다
			continue
		if pr.remove_me or not pr.active():
			continue
		for o in fighters:
			if o.team == pr.team or o.dead or o.invuln > 0:
				continue
			if pr.rect().intersects(o.hurtbox()):
				if pr.kind in ["grenade", "trap", "meteor"]:
					explode(pr.owner_f, pr.position, pr.data)
					pr.remove_me = true
					break
				if pr.kind == "spike":
					var last := int(pr.hit_ids.get(o.get_instance_id(), -999))
					if ticks - last >= int(pr.data.get("interval", 24)):
						pr.hit_ids[o.get_instance_id()] = ticks
						_apply_hit(pr.owner_f, o, pr.data, pr.position)
					continue
				if pr.kind == "net":
					for e2 in enemies:
						if not e2.dead and e2.position.distance_to(pr.position) <= float(pr.data.get("radius", 24)):
							e2.root_t = int(pr.data["root"])
					_apply_hit(pr.owner_f, o, pr.data, pr.position)
					pr.remove_me = true
					break
				if pr.pierce:
					if pr.hit_ids.has(o.get_instance_id()):
						continue
					pr.hit_ids[o.get_instance_id()] = true
					_apply_hit(pr.owner_f, o, pr.data, pr.position)
					continue
				_apply_hit(pr.owner_f, o, pr.data, pr.position)
				if float(pr.data.get("blast", 0.0)) > 0.0:
					var bd: Dictionary = pr.data.duplicate()
					bd["radius"] = pr.data["blast"]
					bd["mul"] = float(pr.data["mul"]) * 0.6
					bd.erase("blast")
					explode(pr.owner_f, pr.position, bd)
				pr.remove_me = pr.kind != "wave"
				if pr.kind == "wave":
					o.invuln = maxi(o.invuln, 20)
				break


func _apply_hit(att: Fighter, o: Fighter, a: Dictionary, from_pos = null) -> void:
	var src: Vector2 = from_pos if from_pos != null else att.position
	var is_back := (o.facing > 0 and src.x < o.position.x - 1.0) or (o.facing < 0 and src.x > o.position.x + 1.0)
	if o is Boss:
		is_back = is_back and not o.is_attacking()
	if o == player and player.parry_t > 0:
		player.parry_trigger(att)
		return
	if o == player and player.state == "guard" and not player.guard_is_parry:
		player.guard_trigger()
		return
	if o == player and player.shield_blocks(src):
		player.shield_block()
		return
	var mul := float(a["mul"])
	var gold := false
	if att == player and from_pos == null:
		mul *= player.attack_mul(player.cur_atk_id)
		if a.get("special", false):
			mul *= 1.0 + player._fx("special_pct")
		gold = player.gold_attack
		if gold:
			mul *= player.gold_mul
	if att == player and o.team == 1:
		if player.ranged and o.arrows > 0:
			mul *= 1.0 + o.arrows * player.stack_pct
		if from_pos != null and absf(o.position.x - player.position.x) > 120.0:
			mul *= 1.0 + player._fx("far")
		if o.root_t > 0:
			mul *= 1.0 + player._fx("snare")
		if a.get("stick", false):
			o.arrows = mini(player.stack_max, o.arrows + 1)
			o.arrows_t = 360
	if o.team == 1 and o.state == "down":
		mul *= Fighter.DOWN_DMG_MUL
		if att == player:
			player._count("down_hit")
	var eff_def := o.def * (1.0 - o.def_down) if o.def_down_t > 0 else o.def
	var crit_now := att.crit
	if att == player:
		crit_now += float(player.skill_crit.get(player.cur_atk_id, 0.0))
		if player.aim_t > 0 and from_pos != null:
			crit_now += 0.2 + player._fx("aim_crit")
	var res := DamageCalc.resolve(att.atk, eff_def, mul, att.crit if crit_now == att.crit else crit_now, is_back, rng)
	if o == player and from_pos != null and player.ranged_cut > 0.0:
		res["dmg"] = maxi(1, int(res["dmg"] * (1.0 - player.ranged_cut)))
	if a.has("def_down") and o.team == 1:
		o.def_down = float(a["def_down"][0])
		o.def_down_t = int(a["def_down"][1])
		spawn_number(o.position + Vector2(0, -o.h - 14), "방어↓", Tk.MP)
	if att == player and from_pos == null and o.team == 1:
		player.on_landed_hit()
	if att == player and res["back"] and player.back_bonus > 0.0:
		res["dmg"] = int(res["dmg"] * (1.0 + player.back_bonus))
	o.take_hit(att, a, res)
	if att == player and o.team == 1 and not player.elements.is_empty() and not o.dead:
		var e: String = a.get("elem", player.elem() if a.get("element", false) else "")
		if e != "":
			apply_element(o, e, int(res["dmg"]), a)
	var hs := int(a["hitstop"])
	att.hitstop = maxi(att.hitstop, hs)
	o.hitstop = maxi(o.hitstop, hs)
	var col := Tk.TEXT
	if gold:
		col = Tk.GOLD
		for i in range(6):
			spawn_spark(Vector2(o.position.x, o.position.y - o.h / 2.0), Tk.GOLD, 2.0)
	elif res["crit"]:
		col = Tk.CRIT
	elif res["back"]:
		col = Tk.BACK_ATK
	Sfx.play("crit" if res["crit"] else ("hurt" if o == player else "hit"))
	if o.dead and o.team == 1:
		Sfx.play("enemy_die")
	if o == player:
		col = Tk.DANGER
		hits_taken += 1
		combo = 0
		shake(2.0)
	else:
		player.gain_mp(float(a.get("mp", 0.0)) * player.mp_gain_mul)
		combo += 1
		combo_timer = COMBO_TIMEOUT
		max_combo = maxi(max_combo, combo)
		if res["crit"]:
			shake(1.5)
	var label := str(res["dmg"])
	if res["crit"]:
		label += "!"
	spawn_number(o.position + Vector2(rng.randf_range(-6, 6), -o.h - 4), label, col)
	var mid := Vector2(o.position.x, o.position.y - o.h / 2.0)
	for i in range(4 if not res["crit"] else 8):
		spawn_spark(mid, Tk.M_INK_HI if o.team == 1 else Tk.DANGER, 2.0)
	if att == player and not a.has("hits") or att == player and int(a.get("hits", 1)) == 1:
		var sr := Rect2(mid.x - 10, mid.y - 2, 20, 4)
		_add_fx("slash", Vector2.ZERO, { "rect": sr, "color": Tk.PAPER, "life": 6 })
	if o.dead and o.team == 1:
		exp_gain += int(float(o.mon["exp"]) * float(dungeon.get("exp_mul", 1.0)))
		gold_gain += int(float(o.mon["gold"]) * float(dungeon.get("gold_mul", 1.0)))


func _cleanup() -> void:
	for e in enemies.duplicate():
		if e.remove_me:
			enemies.erase(e)
			e.queue_free()
	for pr in projectiles.duplicate():
		if pr.remove_me:
			projectiles.erase(pr)
			pr.queue_free()


func _check_progress() -> void:
	var alive := 0
	for e in enemies:
		if not e.dead:
			alive += 1
	if alive > 0:
		return
	var waves: Array = stage["waves"]
	if wave < waves.size() - 1:
		wave += 1
		_spawn_wave()
		return
	var nexts: Array = stage["next"]
	if nexts.is_empty():
		if _end_timer < 0 and not ended:
			ended = true
			_end_timer = 150
			Engine.time_scale = 1.0
			hud.banner_text("페이지 정화 완료!", Tk.GOLD, 150)
			Sfx.play("fanfare", 0.0)
		return
	if portals.is_empty():
		for n in nexts:
			portals.append({ "rect": Rect2(float(n[1]) - 10.0, float(n[2]) - 34.0, 20, 34), "to": n[0] })
		hud.banner_text("다음 페이지가 열렸다 →" if nexts.size() == 1 else "갈림길! 넘길 페이지를 고르자", Tk.GOLD, 120)
		bg.portals = portals
		Sfx.play("portal", 0.0)
	for p in portals:
		if (p["rect"] as Rect2).intersects(player.hurtbox()) and not player.dead:
			_pending_stage = p["to"]
			_transition = 30
			Sfx.play("page", 0.0)
			return


func _update_camera() -> void:
	var vw := get_viewport_rect().size.x
	var target_x := clampf(player.position.x + player.facing * 30.0, vw / 2.0, float(width) - vw / 2.0)
	if float(width) < vw:
		target_x = float(width) / 2.0
	cam.position.x = lerpf(cam.position.x, target_x, 0.12)
	cam.position.y = 135
	if _shake > 0.1:
		cam.offset = Vector2(rng.randf_range(-_shake, _shake), rng.randf_range(-_shake, _shake))
		_shake *= 0.85
	else:
		cam.offset = Vector2.ZERO
	bg.cam_x = cam.position.x


# ---------- 이벤트 (플레이어/보스가 호출) ----------

func on_skill(p: Player, sk: Dictionary, a: Dictionary) -> void:
	hud.banner_text(sk["name"], Tk.MP, 50)
	if sk.get("cutin", false):
		_freeze = int(a["startup"])
		hud.cutin(sk["name"], int(a["startup"]))
		shake(3.0)
	_add_fx("ring", p.position + Vector2(0, -12), { "size": 40.0 + 30.0 * float(sk["mp_cost"]), "color": Tk.MP, "life": 24 })


func on_counter(p: Player) -> void:
	Sfx.play("counter", 0.0)
	hud.banner_text("반격!", Tk.GOLD, 40)
	_add_fx("ring", p.position + Vector2(0, -12), { "size": 50.0, "color": Tk.GOLD, "life": 20 })


func shake(v: float) -> void:
	_shake = maxf(_shake, v)


func banner(text: String, col: Color) -> void:
	hud.banner_text(text, col, 90)


func spawn_projectile(owner_f: Fighter, at: Vector2, v: Vector2, data: Dictionary, kind: String) -> Projectile:
	var pr := Projectile.new()
	pr.world = self
	pr.owner_f = owner_f
	pr.team = owner_f.team
	pr.position = at
	pr.vel = v
	pr.data = data
	pr.kind = kind
	pr.size = Vector2(12, 14) if kind == "wave" else Vector2(6, 6)
	if data.has("psize"):
		pr.size = Vector2(data["psize"][0], data["psize"][1])
	if data.has("delay"):
		pr.delay = int(data["delay"])
	if kind in ["pillar", "beam"]:
		pr.pierce = true
		pr.life = int(data.get("stay", 20))
	elif kind == "tide":
		pr.pierce = true
		pr.life = 400
	if kind == "page":
		pr.life = 90
	elif kind in ["arrow", "rainarrow"]:
		pr.size = Vector2(8, 10)
		pr.life = 90
	elif kind == "snipe":
		pr.size = Vector2(18, 14)
		pr.life = 60
	elif kind == "grenade":
		pr.size = Vector2(8, 8)
		pr.life = 240
	elif kind == "net":
		pr.size = Vector2(12, 12)
	elif kind == "trap":
		pr.size = Vector2(16, 8)
	elif kind == "spike":
		pr.size = Vector2(18, 8)
		pr.pierce = true
	elif kind in ["orb", "lance"]:
		pr.size = Vector2(8, 8)
		pr.life = 110
	elif kind == "meteor":
		pr.size = Vector2(24, 24)
	elif kind == "slash" or kind == "goldslash":
		pr.size = Vector2(12, 24)
		pr.life = 70
		pr.pierce = kind == "slash"
	elif kind == "sword":
		pr.size = Vector2(36, 40)
		pr.life = 120
		pr.pierce = true
	elif kind == "bell":
		pr.size = Vector2(16, 14)
		pr.life = 400
	elif kind == "orb":
		pr.size = Vector2(8, 8)
		pr.life = 300
	world_layer.add_child(pr)
	projectiles.append(pr)
	return pr


func spawn_number(at: Vector2, text: String, col: Color) -> void:
	_add_fx("number", at, { "text": text, "color": col, "life": 40, "vel": Vector2(0, -1.2) })


func spawn_spark(at: Vector2, col: Color, sz: float) -> void:
	_add_fx("spark", at, { "color": col, "size": sz, "life": 14 + rng.randi() % 8,
		"vel": Vector2(rng.randf_range(-2.2, 2.2), rng.randf_range(-2.6, 0.4)) })


func spawn_dust(at: Vector2, n: int) -> void:
	for i in range(n):
		_add_fx("dust", at + Vector2(rng.randf_range(-4, 4), -1), { "color": Tk.PAPER_DIM, "size": 2.0, "life": 14,
			"vel": Vector2(rng.randf_range(-0.6, 0.6), rng.randf_range(-0.5, -0.1)) })


func _add_fx(kind: String, at: Vector2, o: Dictionary) -> void:
	if fx_list.size() > 160:
		return
	var f := Fx.new()
	f.kind = kind
	f.position = at
	f.font = _font
	for k in o:
		f.set(k, o[k])
	f.max_life = f.life
	world_layer.add_child(f)
	fx_list.append(f)


func _tick_fx() -> void:
	for f in fx_list.duplicate():
		if f.tick():
			fx_list.erase(f)
			f.queue_free()


# ---------- 일시정지 / 부활 / 종료 ----------

func set_paused(v: bool) -> void:
	paused = v
	InputRouter.clear_touch()
	for c in overlay.get_children():
		c.queue_free()
	if not v:
		return
	var box := _overlay_box("일시정지")
	box.add_child(UiKit.button("계속하기", func(): set_paused(false), true))
	var hb_label := "판정 상자 숨기기" if show_hitboxes else "판정 상자 보기 (디버그)"
	box.add_child(UiKit.button(hb_label, func():
		show_hitboxes = not show_hitboxes
		GameState.data["settings"]["show_hitboxes"] = show_hitboxes
		set_paused(true)))
	if practice:
		box.add_child(UiKit.button("연습실로 돌아가기", func():
			paused = false
			Engine.time_scale = 1.0
			get_parent().go("practice")))
		return
	box.add_child(UiKit.button("던전 포기", func():
		paused = false
		_finish(false)))


func _overlay_box(title: String) -> VBoxContainer:
	var dim := ColorRect.new()
	dim.color = Tk.OVERLAY
	dim.set_anchors_preset(Control.PRESET_FULL_RECT)
	overlay.add_child(dim)
	var center := CenterContainer.new()
	center.set_anchors_preset(Control.PRESET_FULL_RECT)
	overlay.add_child(center)
	var panel := UiKit.panel()
	center.add_child(panel)
	var box := VBoxContainer.new()
	box.add_theme_constant_override("separation", 6)
	box.custom_minimum_size = Vector2(170, 0)
	panel.add_child(box)
	var t := UiKit.label(title, Tk.GOLD, 11)
	t.horizontal_alignment = HORIZONTAL_ALIGNMENT_CENTER
	box.add_child(t)
	return box


func _show_revive() -> void:
	paused = true
	var revives := int(GameState.data["account"]["revives"])
	var box := _overlay_box("쓰러졌다…")
	box.add_child(UiKit.label("부활의 책갈피: %d개" % revives, Tk.TEXT_DIM))
	var rb := UiKit.button("책갈피로 부활", func():
		GameState.data["account"]["revives"] = int(GameState.data["account"]["revives"]) - 1
		for c in overlay.get_children():
			c.queue_free()
		player.revive()
		paused = false, true)
	rb.disabled = revives <= 0
	box.add_child(rb)
	box.add_child(UiKit.button("책 덮기 (실패)", func():
		paused = false
		_finish(false)))
	if not rb.disabled:
		rb.grab_focus()


func _finish(cleared: bool) -> void:
	if ended and not cleared and _end_timer >= 0:
		return
	ended = true
	_end_timer = -1
	var t_sec := float(ticks) / 60.0
	var sc := RankCalc.score(t_sec, float(dungeon["time_par"]), hits_taken, max_combo) if cleared else 0
	var result := {
		"run_id": run_id, "dungeon": dungeon_id, "cleared": cleared,
		"time": snappedf(t_sec, 0.1), "hits_taken": hits_taken, "max_combo": max_combo,
		"score": sc, "rank": RankCalc.rank_of(sc) if cleared else "-",
		"difficulty": difficulty,
		"exp": int((exp_gain if cleared else exp_gain / 3) * float(diff.get("reward", 1.0))),
		"gold": int((gold_gain if cleared else gold_gain / 3) * float(diff.get("reward", 1.0))),
		"path": stage_path,
		"drops": Meta.roll_dungeon_drops(dungeon_id, difficulty, GameState.current_class, rng) if cleared else [],
		"trial": dungeon.get("mode", "") == "trial",
		"pet": dungeon.get("first_clear_pet", "") if cleared else "",
	}
	finished.emit(result)


func _longest_path(st_id: String) -> int:
	var best := 0
	for n in dungeon["stages"][st_id]["next"]:
		best = maxi(best, _longest_path(n[0]))
	return best + 1


## 새벽 가르기: 화면을 가로지르는 거대한 빛줄기 (연출)
func flash_slash(at: Vector2, dir: int) -> void:
	_add_fx("bigslash", at, { "color": Color("f4f8fc"), "life": 22, "size": float(dir) })
	Sfx.play("crit", 0.0)


## 은빛 깃털비의 떨어지는 칼날 (연출)
func spawn_blade(x: float) -> void:
	_add_fx("blade", Vector2(x, cam.position.y - 150.0 + rng.randf_range(0, 30)), { "color": Color("f4f8fc"), "life": 26, "vel": Vector2(0, 9) })


## 바짝 붙은 적이 앞에 있는가 (활로 후려치기)
func enemy_near(f: Fighter, dist: float) -> bool:
	for e in enemies:
		if e.dead:
			continue
		var dx: float = (e.position.x - f.position.x) * f.facing
		if dx > -4.0 and dx < dist and absf(e.position.y - f.position.y) < 24.0:
			return true
	return false


## 서 있는 곳 아래의 바닥 높이
func ground_below(p: Vector2) -> float:
	var best := 238.0
	for pl in platforms:
		var r: Rect2 = pl["rect"]
		if p.x >= r.position.x and p.x <= r.end.x and r.position.y >= p.y - 2.0 and r.position.y < best:
			best = r.position.y
	return best


## 은신 패시브: 몬스터가 알아차리는 거리 배율
func aggro_mul() -> float:
	return maxf(0.4, 1.0 - player._fx("stealth"))


## 폭발: 반경 안의 모든 적에게 피해. data 에 radius, shrapnel
func explode(owner_f: Fighter, at: Vector2, data: Dictionary) -> void:
	if owner_f != null and not is_instance_valid(owner_f):
		return
	var rad := float(data.get("radius", 36.0))
	if owner_f != null and owner_f.team != player.team:
		# 몬스터·보스의 폭발: 플레이어를 맞힌다
		var pc: Vector2 = player.position + Vector2(0, -player.h / 2.0)
		if not player.dead and player.invuln <= 0 and pc.distance_to(at + Vector2(0, -6)) <= rad + player.w / 2.0:
			_apply_hit(owner_f, player, data, at)
		_add_fx("ring", at + Vector2(0, -6), { "size": rad, "color": Color(String(data.get("color", "e2574c"))), "life": 18 })
		for i in range(8):
			spawn_spark(at + Vector2(0, -6), Color(String(data.get("color", "e2574c"))), 3.0)
		shake(3.0)
		return
	for e in enemies.duplicate():
		if e.dead or (owner_f.team == e.team):
			continue
		var c: Vector2 = e.position + Vector2(0, -e.h / 2.0)
		if c.distance_to(at + Vector2(0, -6)) <= rad + e.w / 2.0:
			_apply_hit(owner_f, e, data, at)
			if data.has("freeze") and not e.dead and not (e is Boss):
				e.root_t = int(data["freeze"])
				e.frozen = true
	var ring_col: Color = ELEM_FX.get(data.get("elem", ""), Color("ffb347"))
	_add_fx("ring", at + Vector2(0, -6), { "size": rad, "color": ring_col, "life": 18 })
	_add_fx("ring", at + Vector2(0, -6), { "size": rad * 0.6, "color": Tk.GOLD, "life": 12 })
	for i in range(10):
		spawn_spark(at + Vector2(0, -6), Color("ffb347") if i % 2 == 0 else Tk.INK, 3.0)
	shake(4.0)
	Sfx.play("enemy_die", 0.1)
	if owner_f == player:
		player._count("boom")
	if data.get("shrapnel", false) and owner_f == player:
		for i in range(6):
			var a := -PI + PI * i / 5.0
			spawn_projectile(player, at + Vector2(0, -8), Vector2(cos(a), sin(a)) * 5.0,
				{ "mul": float(data["mul"]) * 0.25, "hitstop": 2, "hitstun": 16, "kb": [1.0, 0.0], "launch": 0.0, "mp": 0.0 }, "rainarrow")


# ───────── 원소 마법 (루미나) ─────────

const ELEM_FX := { "fire": Color("ff7a3c"), "ice": Color("9fd8ff"), "bolt": Color("ffe76a"), "light": Color("fff6c8"), "dark": Color("a070e0"), "nature": Color("7ad36b") }


## 원소 효과: 불 = 화상, 얼음 = 둔화(+확률 빙결), 번개 = 옆 적에게 연쇄,
## 빛 = 피해 +15%(시전 쪽), 어둠 = 방어 -25%, 자연 = 속박(보스는 둔화)
func apply_element(o: Fighter, e: String, dmg: int, a: Dictionary) -> void:
	var dur := 1.0 + player._fx("elem_dur")
	var staff := 1.0 + (player._fx("staff_elem") if a.get("element", false) else 0.0)
	match e:
		"fire":
			o.burn_t = int(180 * dur)
			o.burn_dmg = maxi(1, int(dmg * 0.12 * staff * (1.0 + player._fx("burn_pct"))))
		"ice":
			o.slow_t = int(150 * dur)
			var fz := int(a.get("freeze", 0))
			if fz == 0 and randf() < (0.12 + player._fx("freeze_add")) * staff:
				fz = 60
			if fz > 0 and not (o is Boss):
				o.root_t = int(fz * dur)
				o.frozen = true
		"bolt":
			if not a.get("chained", false):
				var d := a.duplicate()
				d["chained"] = true
				d["mul"] = float(a.get("mul", 1.0)) * 0.5 * staff
				chain_bolt(player, o.position + Vector2(0, -o.h / 2.0), 90.0, 1 + int(player._fx("chain_add")), d, o)
		"light":
			spawn_spark(o.position + Vector2(0, -o.h / 2.0), ELEM_FX["light"], 2.0)
		"dark":
			o.def_down = maxf(o.def_down, 0.25)
			o.def_down_t = maxi(o.def_down_t, int(240 * dur))
		"nature":
			if o is Boss:
				o.slow_t = int(120 * dur)
			else:
				o.root_t = maxi(o.root_t, int(50 * dur * staff))


## 화상 같은 지속 피해
func dot_damage(o: Fighter, dmg: int) -> void:
	if o.dead or dmg <= 0:
		return
	o.hp -= dmg
	o.flash = 2
	spawn_number(o.position + Vector2(rng.randf_range(-4, 4), -o.h - 2), str(dmg), ELEM_FX["fire"])
	if o.hp <= 0:
		o.hp = 1
		o.take_hit(player, { "kb": [0.5, 0.0], "launch": 0.0, "hitstun": 0 }, { "dmg": 1 })
		if o.dead and o.team == 1:
			exp_gain += int(float(o.mon["exp"]) * float(dungeon.get("exp_mul", 1.0)))
			gold_gain += int(float(o.mon["gold"]) * float(dungeon.get("gold_mul", 1.0)))
			Sfx.play("enemy_die")


## 번개가 가까운 적들 사이를 튄다
func chain_bolt(owner_f: Fighter, from: Vector2, rng_d: float, jumps: int, data: Dictionary, skip: Fighter = null) -> void:
	var hit: Array = [skip] if skip else []
	var p := from
	for j in range(jumps):
		var best: Fighter = null
		var bd := rng_d
		for e in enemies:
			if e.dead or hit.has(e):
				continue
			var c: Vector2 = e.position + Vector2(0, -e.h / 2.0)
			var dd := c.distance_to(p)
			if dd < bd:
				bd = dd
				best = e
		if best == null:
			break
		var to: Vector2 = best.position + Vector2(0, -best.h / 2.0)
		_add_fx("bolt", p, { "rect": Rect2(Vector2.ZERO, to - p), "color": ELEM_FX["bolt"], "life": 10 })
		var d := data.duplicate()
		d["chained"] = true
		_apply_hit(owner_f, best, d, p)
		hit.append(best)
		p = to
	if owner_f == player:
		player._count("chain")
	Sfx.play("counter", 0.2)


## 파이어 뱅: 주변 적에게 마법진을 새기고, 나중에 그 자리마다 폭발 (겹치면 여러 번 맞음)
var _marks: Array = []


func mark_enemies(owner_f: Fighter, n: int, rng_d: float) -> void:
	_marks.clear()
	var cands: Array = enemies.filter(func(e): return not e.dead and e.position.distance_to(owner_f.position) < rng_d)
	cands.sort_custom(func(x, y): return x.position.distance_to(owner_f.position) < y.position.distance_to(owner_f.position))
	for i in range(mini(n, cands.size())):
		_marks.append(cands[i])
		_add_fx("ring", cands[i].position + Vector2(0, -2), { "size": 18.0, "color": ELEM_FX["fire"], "life": 40 })


func detonate_marks(owner_f: Fighter, data: Dictionary) -> void:
	for m in _marks:
		if is_instance_valid(m) and not m.dead:
			explode(owner_f, m.position, data)
	_marks.clear()


## 낙뢰 기둥: x 에 떨어져 그 줄의 적에게 피해
func lightning_column(owner_f: Fighter, x: float, data: Dictionary, big: bool = false) -> void:
	_add_fx("bolt", Vector2(x, 0), { "rect": Rect2(Vector2.ZERO, Vector2(0, 238)), "color": ELEM_FX["bolt"], "life": 12 if not big else 20 })
	var half := 14.0 if not big else 22.0
	for e in enemies.duplicate():
		if not e.dead and absf(e.position.x - x) < half + e.w / 2.0:
			_apply_hit(owner_f, e, data, Vector2(x, e.position.y - 40))
	shake(2.0 if not big else 4.0)
	Sfx.play("hit", 0.2)


## 영겁의 빙하
func freeze_all(owner_f: Fighter, frames: int) -> void:
	for e in enemies:
		if not e.dead:
			e.root_t = frames
			e.frozen = true
	_add_fx("ring", owner_f.position + Vector2(0, -12), { "size": 300.0, "color": ELEM_FX["ice"], "life": 30 })


func shatter_all(owner_f: Fighter, data: Dictionary) -> void:
	for e in enemies.duplicate():
		if not e.dead:
			e.root_t = 0
			e.frozen = false
			_apply_hit(owner_f, e, data, e.position + Vector2(0, -30))
			for i in range(6):
				spawn_spark(e.position + Vector2(0, -e.h / 2.0), ELEM_FX["ice"], 3.0)
	shake(6.0)
	Sfx.play("crit", 0.0)



# ---------- 연습실 ----------

func _tick_practice() -> void:
	var po: Dictionary = GameState.practice_opts
	if po.get("inf_mp", true):
		player.mp = player.MP_MAX
	player.god = po.get("god", true)
	for e in enemies:
		if e.hp < e.max_hp / 4:
			e.hp = e.max_hp
	if _cmd_panel == null:
		_build_cmd_panel()


func _build_cmd_panel() -> void:
	var cls := GameState.current_class
	var j := Meta.job(cls)
	var cmds: Array = Meta.jobs(cls)[j - 1].get("commands", [])
	var wrap := VBoxContainer.new()
	wrap.position = Vector2(4, 44)
	wrap.mouse_filter = Control.MOUSE_FILTER_IGNORE
	overlay.get_parent().add_child(wrap)
	var panel := PanelContainer.new()
	panel.add_theme_stylebox_override("panel", UiKit.box(Color(Tk.INK, 0.72), Color(Tk.GOLD, 0.5), 3))
	var toggle := UiKit.button("명령표 숨기기", func(): pass)
	toggle.custom_minimum_size = Vector2(70, 14)
	toggle.size_flags_horizontal = Control.SIZE_SHRINK_BEGIN
	toggle.pressed.connect(func():
		panel.visible = not panel.visible
		toggle.text = "명령표 숨기기" if panel.visible else "명령표 보기")
	wrap.add_child(toggle)
	wrap.add_child(panel)
	var v := VBoxContainer.new()
	v.add_theme_constant_override("separation", -1)
	panel.add_child(v)
	v.add_child(UiKit.label("%s 기술" % Meta.class_title(cls), Tk.GOLD, 10, false, true))
	for c in cmds:
		var row := HBoxContainer.new()
		var k := UiKit.label(String(c[0]), Tk.GOLD.lightened(0.3), 8)
		k.custom_minimum_size = Vector2(56, 0)
		row.add_child(k)
		var dsc := String(c[1]).split(" — ")[0]
		row.add_child(UiKit.label(dsc, Tk.PAPER, 8))
		v.add_child(row)
	_cmd_panel = wrap
