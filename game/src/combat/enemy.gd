class_name Enemy
extends Fighter
## 일반 몬스터 AI: melee(근접 돌진형) / ranged(비행 사격형). 예고(번쩍임) → 공격 → 후딜.

var mon: Dictionary = {}
var mon_id := ""
## 변종 몬스터: 그림·동작은 base 몬스터, 색만 tint
var draw_id := ""
## 책마다 고유 몬스터 (v0.20)
var look := ""            # 그림 이름 (data "look")
var buried := false       # burrow: 땅속 (무적)
var front_guard := 0.0    # shield: 앞에서 맞으면 피해 감소
var _ai_t := 0
var _hop := false
var _dive_to := Vector2.ZERO
var _split_done := false
var ai := "melee"
var speed := 1.0
var reach := 22.0
var cooldown := 40
var _home_fly := false
var _bob := 0.0


func setup(id: String) -> void:
	team = 1
	mon_id = id
	mon = DataDB.get_row("monsters", id)
	ai = mon["ai"]
	w = float(mon["size"][0])
	h = float(mon["size"][1])
	max_hp = int(mon["hp"])
	hp = max_hp
	atk = float(mon["atk"])
	def = float(mon["def"])
	speed = float(mon["speed"])
	reach = float(mon["reach"])
	flying = bool(mon["fly"])
	_home_fly = flying
	gravity = 0.3
	cooldown = 30 + randi() % 40
	facing = -1
	draw_id = String(mon.get("base", id))
	look = String(mon.get("look", ""))
	front_guard = float(mon.get("guard", 0.0))
	if ai == "burrow":
		buried = true
	load_sprite(draw_id)
	if mon.has("tint"):
		self_modulate = Color(String(mon["tint"])).lerp(Color.WHITE, 0.25)


func melee_attack() -> Dictionary:
	return { "startup": 26, "active": 6, "recovery": 28, "cancel": 99,
		"hitbox": [0, -h, reach + 6, h], "mul": 1.0, "hitstop": 5, "hitstun": 24,
		"kb": [2.2, 0.0], "launch": 0.0, "mp": 0.0 }


func on_getup() -> void:
	flying = _home_fly


func take_hit(attacker: Fighter, a: Dictionary, res: Dictionary) -> void:
	if flying and float(a["launch"]) > 0.0 and ai not in ["bomber", "healer", "swimmer"]:
		flying = false   # 띄우는 공격에 맞으면 날개를 접고 떨어진다
	if front_guard > 0.0 and attacker != null and state not in ["down", "getup"]:
		if signf(attacker.position.x - position.x) == float(facing):
			res = res.duplicate()
			res["dmg"] = int(float(res["dmg"]) * (1.0 - front_guard))
			world.spawn_number(position + Vector2(facing * 6, -h - 4), "막힘", Tk.TEXT_DIM)
			a = a.duplicate()
			a["launch"] = 0.0
			a["hitstun"] = mini(int(a.get("hitstun", 0)), 6)
	super.take_hit(attacker, a, res)
	# 갈라지는 몬스터: 쓰러지면 작은 것 둘
	if dead and not _split_done and mon.has("split"):
		_split_done = true
		var sid: String = mon["split"]
		for dx in [-12.0, 12.0]:
			world.call_deferred("spawn_monster", sid, position + Vector2(dx, 0))


func think(_f: Dictionary) -> void:
	var p: Fighter = world.player
	if cooldown > 0:
		cooldown -= 1
	if ai == "dummy":
		# 연습용 허수아비: 움직이지도 공격하지도 않고 플레이어 쪽만 본다
		vel.x = 0.0
		if state in ["idle", "run"]:
			facing = 1 if p.position.x > position.x else -1
		return
	match ai:
		"ranged":
			_think_ranged(p)
		"charger":
			_think_charger(p)
		"burrow":
			_think_burrow(p)
		"hopper":
			_think_hopper(p)
		"turret":
			_think_turret(p)
		"phaser":
			_think_phaser(p)
		"bomber":
			_think_bomber(p)
		"swimmer":
			_think_swimmer(p)
		"healer":
			_think_healer(p)
		_:
			_think_melee(p)   # melee · shield · splitter


func _shot_data(mul: float = 1.0) -> Dictionary:
	return { "mul": mul, "hitstop": 3, "hitstun": 20, "kb": [1.5, 0.0], "launch": 0.0, "mp": 0.0, "color": String(mon.get("tint", "c77dff")) }


func _end_atk(cd: int) -> void:
	cur_atk = {}
	cooldown = cd + randi() % 30
	set_state("idle")


## 모래 지렁이: 땅속(무적)에서 발밑으로 다가와 솟구쳐 띄운다
func _think_burrow(p: Fighter) -> void:
	if state == "atk":
		vel.x = 0.0
		if t == int(cur_atk["startup"]) - 10:
			world.spawn_dust(position, 4)
		if t >= atk_total(cur_atk):
			_end_atk(40)
		return
	if buried:
		invuln = maxi(invuln, 2)
		var dx := p.position.x - position.x
		if absf(dx) < 8.0 and cooldown <= 0 and not p.dead:
			buried = false
			vel.x = 0.0
			start_attack("mon_burst", { "startup": 22, "active": 6, "recovery": 40, "cancel": 99, "hitbox": [-14, -34, 28, 34],
				"mul": 1.2, "hitstop": 5, "hitstun": 30, "kb": [1.0, 0.0], "launch": 4.2, "mp": 0.0 })
		else:
			vel.x = signf(dx) * speed * 1.5 if absf(dx) < 360.0 else 0.0
			if t % 10 == 0:
				world.spawn_dust(position, 1)
		return
	_ai_t += 1
	vel.x = 0.0
	if _ai_t > 140:
		buried = true
		_ai_t = 0
		cooldown = 50


## 풍뎅이: 플레이어 쪽으로 크게 뛰어 착지 충격
func _think_hopper(p: Fighter) -> void:
	if state == "atk":
		vel.x *= 0.6
		if t >= atk_total(cur_atk):
			_end_atk(50)
		return
	if _hop and on_ground and vel.y >= 0.0:
		_hop = false
		vel.x = 0.0
		world.spawn_dust(position, 4)
		start_attack("mon_land", { "startup": 0, "active": 6, "recovery": 26, "cancel": 99, "hitbox": [-18, -16, 36, 16],
			"mul": 1.1, "hitstop": 4, "hitstun": 26, "kb": [2.0, 0.0], "launch": 2.6, "mp": 0.0 })
		return
	if not on_ground:
		return
	var dx := p.position.x - position.x
	facing = 1 if dx > 0 else -1
	vel.x = 0.0
	if cooldown <= 0 and absf(dx) < 260.0 * world.aggro_mul() and not p.dead:
		vel = Vector2(facing * clampf(absf(dx) / 34.0, 1.0, 3.4) * speed, -5.6)
		on_ground = false
		_hop = true
		cooldown = 70


## 포탑: 제자리에서 수평 구체 (spread 면 3갈래)
func _think_turret(p: Fighter) -> void:
	vel.x = 0.0
	if state == "atk":
		if t == int(cur_atk["startup"]):
			var n := int(mon.get("spread", 1))
			for i in range(n):
				var ang := 0.0 if n == 1 else (-14.0 + 28.0 * i / float(n - 1))
				var dir := Vector2(cos(deg_to_rad(ang)) * facing, sin(deg_to_rad(ang)))
				world.spawn_projectile(self, position + Vector2(facing * 10, -h * 0.6), dir * 2.8, _shot_data(), "eorb")
		if t >= atk_total(cur_atk):
			_end_atk(90)
		return
	var dx := p.position.x - position.x
	facing = 1 if dx > 0 else -1
	if cooldown <= 0 and absf(dx) < 320.0 * world.aggro_mul() and not p.dead:
		start_attack("mon_cast", { "startup": 30, "active": 0, "recovery": 28, "cancel": 99, "hitbox": [0, 0, 0, 0],
			"mul": 0.0, "hitstop": 0, "hitstun": 0, "kb": [0, 0], "launch": 0.0, "mp": 0.0 })


## 망령 기사: 사라졌다가 플레이어 등 뒤에 나타나 벤다
func _think_phaser(p: Fighter) -> void:
	var dx := p.position.x - position.x
	if state != "atk" and cooldown <= 0 and absf(dx) < 280.0 * world.aggro_mul() and not p.dead and on_ground:
		for i in range(6):
			world.spawn_spark(position + Vector2(0, -h / 2.0), Color("9aa3b8"), 2.0)
		position.x = clampf(p.position.x - float(p.facing) * 26.0, 20.0, float(world.width) - 20.0)
		facing = 1 if p.position.x > position.x else -1
		var a := melee_attack()
		a["startup"] = 22
		start_attack("mon_melee", a)
		cooldown = 150
		return
	_think_melee(p)


## 폭탄새: 플레이어 위에서 폭탄을 떨어뜨린다
func _think_bomber(p: Fighter) -> void:
	_bob += 0.06
	flying = true
	if state == "atk":
		vel *= 0.8
		if t == int(cur_atk["startup"]):
			var d := _shot_data(1.2)
			d["radius"] = 26.0
			var pr: Projectile = world.spawn_projectile(self, position + Vector2(0, 2), Vector2(0, 2.6), d, "drop")
			pr.ground_y = world.ground_below(position)
		if t >= atk_total(cur_atk):
			_end_atk(100)
		return
	var target := p.position + Vector2(sin(_bob) * 50.0, -86.0)
	var to := target - position
	vel = to.limit_length(speed) if to.length() > 4.0 else vel * 0.8
	facing = 1 if p.position.x > position.x else -1
	if cooldown <= 0 and absf(p.position.x - position.x) < 36.0 and not p.dead:
		start_attack("mon_drop", { "startup": 16, "active": 0, "recovery": 24, "cancel": 99, "hitbox": [0, 0, 0, 0],
			"mul": 0.0, "hitstop": 0, "hitstun": 0, "kb": [0, 0], "launch": 0.0, "mp": 0.0 })


## 날치: 물결치듯 떠다니다 플레이어에게 내리꽂힌다
func _think_swimmer(p: Fighter) -> void:
	_bob += 0.09
	flying = true
	if state == "atk":
		var s := int(cur_atk["startup"])
		if t == s:
			_dive_to = (p.position + Vector2(0, -10) - position).normalized() * 4.2
		if t >= s and t < s + int(cur_atk["active"]):
			vel = _dive_to
		else:
			vel *= 0.85
		if t >= atk_total(cur_atk):
			_end_atk(80)
		return
	var side := -1.0 if position.x < p.position.x else 1.0
	var target := p.position + Vector2(side * 90.0, -70.0 + sin(_bob) * 18.0)
	var to := target - position
	vel = to.limit_length(speed * 1.2) if to.length() > 4.0 else vel * 0.8
	facing = 1 if p.position.x > position.x else -1
	if cooldown <= 0 and position.distance_to(p.position) < 200.0 and not p.dead:
		start_attack("mon_dive", { "startup": 22, "active": 30, "recovery": 24, "cancel": 99, "hitbox": [-8, -12, 16, 12],
			"mul": 1.0, "hitstop": 4, "hitstun": 24, "kb": [2.0, 0.0], "launch": 1.6, "mp": 0.0 })


## 성운: 멀찍이 떠서 주변 몬스터를 치유한다
func _think_healer(p: Fighter) -> void:
	_bob += 0.05
	flying = true
	var side := -1.0 if position.x < p.position.x else 1.0
	var target := p.position + Vector2(side * 150.0, -90.0 + sin(_bob) * 10.0)
	target.x = clampf(target.x, 30.0, float(world.width) - 30.0)
	var to := target - position
	vel = to.limit_length(speed) if to.length() > 4.0 else vel * 0.8
	facing = 1 if p.position.x > position.x else -1
	_ai_t += 1
	if _ai_t >= 180:
		_ai_t = 0
		for e in world.enemies:
			if e != self and not e.dead and e.position.distance_to(position) < 160.0:
				var amt := int(e.max_hp * 0.08)
				e.hp = mini(e.max_hp, e.hp + amt)
				world.spawn_number(e.position + Vector2(0, -e.h - 4), "+%d" % amt, Color("7ad36b"))
				world.spawn_spark(e.position + Vector2(0, -e.h / 2.0), Color("7ad36b"), 2.0)


## 굴러오는 돌진형: 같은 높이에서 거리가 맞으면 예고 후 길게 굴러온다.
func _think_charger(p: Fighter) -> void:
	if state == "atk":
		var s := int(cur_atk["startup"])
		if t >= s and t < s + int(cur_atk["active"]):
			vel.x = facing * 3.4
			if position.x <= w / 2.0 + 1.0 or position.x >= float(world.width) - w / 2.0 - 1.0:
				t = s + int(cur_atk["active"])
		else:
			vel.x *= 0.8
		if t >= atk_total(cur_atk):
			cur_atk = {}
			cooldown = 70 + randi() % 40
			set_state("idle")
		return
	if not on_ground or p.dead:
		return
	var dx := p.position.x - position.x
	var dy := p.position.y - position.y
	facing = 1 if dx > 0 else -1
	if absf(dx) < reach and absf(dy) < 20.0 and cooldown <= 0:
		vel.x = 0.0
		start_attack("mon_roll", { "startup": 30, "active": 50, "recovery": 30, "cancel": 99, "hitbox": [-4, -h, w + 4, h],
			"mul": 1.0, "hits": 1, "hitstop": 5, "hitstun": 26, "kb": [3.0, 0.0], "launch": 2.6, "mp": 0.0 })
	elif absf(dx) < 300.0:
		vel.x = facing * speed * 0.6
		if state != "run":
			set_state("run")


func _think_melee(p: Fighter) -> void:
	if state == "atk":
		vel.x *= 0.7
		if t >= atk_total(cur_atk):
			cur_atk = {}
			cooldown = 50 + randi() % 30
			set_state("idle")
		return
	if not on_ground:
		return
	var dx := p.position.x - position.x
	var dy := p.position.y - position.y
	if p.dead:
		vel.x = 0.0
		return
	if absf(dx) < reach and absf(dy) < 26.0 and cooldown <= 0:
		facing = 1 if dx > 0 else -1
		vel.x = 0.0
		start_attack("mon_melee", melee_attack())
	elif absf(dx) < 320.0 * world.aggro_mul() and absf(dx) > reach * 0.6:
		facing = 1 if dx > 0 else -1
		vel.x = facing * speed
		if state != "run":
			set_state("run")
	else:
		vel.x = 0.0
		if state != "idle":
			set_state("idle")


func _think_ranged(p: Fighter) -> void:
	_bob += 0.08
	if not flying:
		# 땅에 떨어진 상태: 다시 날아오른다
		flying = true
		vel = Vector2.ZERO
	if state == "atk":
		vel *= 0.8
		if t == 20:
			var dir := (p.position + Vector2(0, -12) - (position + Vector2(0, -6))).normalized()
			world.spawn_projectile(self, position + Vector2(0, -6), dir * 2.3, { "mul": 1.0, "hitstop": 3,
				"hitstun": 20, "kb": [1.5, 0.0], "launch": 0.0, "mp": 0.0 }, "ink")
		if t >= 50:
			cur_atk = {}
			cooldown = 110 + randi() % 50
			set_state("idle")
		return
	var side := -1.0 if position.x < p.position.x else 1.0
	var target := p.position + Vector2(side * 100.0, -64.0 + sin(_bob) * 8.0)
	var to := target - position
	vel = to.limit_length(speed) if to.length() > 4.0 else vel * 0.8
	facing = 1 if p.position.x > position.x else -1
	if cooldown <= 0 and position.distance_to(p.position) < 220.0 * world.aggro_mul() and not p.dead:
		start_attack("mon_shot", { "startup": 20, "active": 0, "recovery": 30, "cancel": 99, "hitbox": [0, 0, 0, 0],
			"mul": 0.0, "hitstop": 0, "hitstun": 0, "kb": [0, 0], "launch": 0.0, "mp": 0.0 })


func _draw() -> void:
	var tele := state == "atk" and t < int(cur_atk.get("startup", 0)) and (t / 3) % 2 == 0
	if draw_sprite():
		draw_debug_boxes()
		return
	if draw_id.begins_with("mon_dummy"):
		_draw_dummy(tele)
		draw_debug_boxes()
		return
	if look != "":
		_draw_look(tele)
		draw_debug_boxes()
		return
	match draw_id:
		"mon_inkblob":
			_draw_inkblob(tele)
		"mon_crane":
			_draw_crane(tele)
		"mon_quill":
			_draw_quill(tele)
		"mon_inkblob2":
			_draw_inkblob(tele, true)
		"mon_note":
			_draw_note(tele)
		"mon_scroll":
			_draw_scroll(tele)
	draw_debug_boxes()


func _draw_note(tele: bool) -> void:
	if state in ["down", "dead"]:
		px(-6, -4, 12, 4, Tk.M_INK)
		return
	var bob := 1.0 if (t / 8) % 2 == 0 else 0.0
	px(-6, -7 + bob, 8, 6, Tk.M_INK)
	px(-5, -6 + bob, 3, 2, Tk.M_INK_HI)
	px(1, -18 + bob, 2, 12, Tk.M_INK)
	px(1, -18 + bob, 7, 3, Tk.M_INK)
	px(6, -15 + bob, 2, 3, Tk.M_INK)
	px(-3, -5 + bob, 2, 2, Tk.DANGER if tele else Tk.M_EYE)


func _draw_scroll(tele: bool) -> void:
	if state in ["down", "dead"]:
		px(-12, -5, 24, 5, Color("cdbf9a"))
		return
	var rolling := state == "atk" and t >= int(cur_atk.get("startup", 0))
	var spin := (t / 3) % 4 if rolling else 0
	px(-10, -14, 20, 14, Color("d9c9a2"))
	px(-10, -14, 20, 2, Color("efe3c2"))
	px(-10, -2, 20, 2, Color("a8946a"))
	px(-12, -12, 2, 10, Tk.LEATHER)
	px(10, -12, 2, 10, Tk.LEATHER)
	for i in range(3):
		px(-7 + ((i * 6 + spin * 2) % 16), -9, 3, 1, Color("6f8a9a"))
	px(-6, -6, 12, 2, Color(Tk.MP, 0.5))   # 물 얼룩
	if tele and (t / 3) % 2 == 0:
		px(-4, -18, 8, 2, Tk.DANGER)


func _draw_inkblob(tele: bool, dark: bool = false) -> void:
	var squash := 1.0 if (t / 8) % 2 == 0 else 0.0
	if state in ["down", "dead"]:
		px(-10, -6, 20, 6, (Color("1a1230") if dark else Tk.M_INK))
		return
	px(-9, -12 + squash, 18, 12 - squash, (Color("1a1230") if dark else Tk.M_INK))
	px(-7, -14 + squash, 14, 2, (Color("1a1230") if dark else Tk.M_INK))
	px(-6, -12 + squash, 4, 2, (Color("8a3a5a") if dark else Tk.M_INK_HI))
	var eye := Tk.DANGER if tele else Tk.M_EYE
	px(1, -10 + squash, 2, 3, eye)
	px(5, -10 + squash, 2, 3, eye)
	px(-11, -2, 4, 2, (Color("1a1230") if dark else Tk.M_INK))
	px(8, -2, 4, 2, (Color("1a1230") if dark else Tk.M_INK))


func _draw_crane(tele: bool) -> void:
	var flap := (t / 6) % 2 == 0
	if state in ["down", "dead"]:
		px(-8, -4, 16, 4, Tk.M_PAPER)
		return
	px(-6, -8, 12, 5, Tk.M_PAPER)
	px(4, -11, 5, 3, Tk.M_PAPER)
	px(8, -10, 2, 1, Tk.RIBBON if tele else Tk.INK)
	px(-9, -7, 4, 2, Tk.M_PAPER_SH)
	if flap:
		px(-4, -14, 8, 6, Tk.M_PAPER_SH)
	else:
		px(-4, -4, 8, 5, Tk.M_PAPER_SH)


func _draw_quill(tele: bool) -> void:
	if state in ["down", "dead"]:
		px(-13, -5, 26, 5, Tk.M_QUILL)
		return
	var step := 1.0 if state == "run" and (t / 6) % 2 == 0 else 0.0
	px(-3, -6, 2, 6 - step, Tk.M_INK)
	px(2, -6, 2, 6 - (1.0 - step), Tk.M_INK)
	px(-5, -20, 10, 14, Tk.M_QUILL)
	px(-4, -26, 8, 6, Tk.M_PAPER)
	px(1, -24, 2, 2, Tk.DANGER if tele else Tk.INK)
	# 깃펜 창
	if state == "atk" and t >= int(cur_atk["startup"]) and t < int(cur_atk["startup"]) + 10:
		px(4, -15, 22, 2, Tk.M_PAPER)
		px(25, -16, 3, 4, Tk.M_INK)
	else:
		px(5, -32, 2, 24, Tk.M_PAPER)
		px(4, -34, 4, 4, Tk.M_PAPER_SH)


## 허수아비: 나무 기둥 + 짚 몸통 + 자루 머리 (때리는 허수아비는 빨간 띠)
func _draw_dummy(tele: bool) -> void:
	if state in ["down", "dead"]:
		px(-12, -5, 24, 5, Color("c9a86a"))
		return
	var hy := -h
	px(-1, hy + 6, 3, h - 6, Color("6b4a2e"))
	px(-6, hy + 9, 13, 10, Color("d9b86a"))
	px(-6, hy + 9, 13, 2, Color("b8964a"))
	px(-9, hy + 11, 19, 2, Color("6b4a2e"))
	px(-4, hy, 9, 8, Color("efe3c2"))
	px(-2, hy + 3, 2, 2, Tk.INK)
	px(2, hy + 3, 2, 2, Tk.INK)
	if mon_id == "mon_dummy_atk":
		px(-6, hy + 15, 13, 2, Tk.DANGER if not tele else Tk.GOLD)



# ───────── 책마다 고유 몬스터 그림 (코드 픽셀) ─────────

func _c(h: String) -> Color:
	return Color(h)


func _draw_look(tele: bool) -> void:
	var eye := Tk.DANGER if tele else Color("fff1b8")
	var bob := 1.0 if (t / 8) % 2 == 0 else 0.0
	var down := state in ["down", "dead"]
	var mini := look.ends_with("_mini")
	if mini:
		draw_set_transform(Vector2(0, 0), 0.0, Vector2(0.6, 0.6))
	var lk := look.trim_suffix("_mini")
	if down:
		px(-12, -5, 24, 5, Color(String(mon.get("tint", "6b5a7a"))))
		draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)
		return
	match lk:
		# ── 모래시계 연대기 ──
		"sandworm":
			if buried:
				px(-10, -4, 20, 4, _c("c9a06a"))
				px(-6, -6, 12, 2, _c("e0c48a"))
				px(-2, -7 - bob, 4, 1, _c("8a6a3a"))
			else:
				for i in range(4):
					px(-6 + (i % 2), -8 - i * 7, 12, 8, _c("d9b06a") if i % 2 == 0 else _c("c09850"))
				px(-7, -34, 14, 6, _c("8a5a3a"))
				px(-5, -32, 3, 2, eye)
				px(2, -32, 3, 2, eye)
		"scarab":
			px(-10, -12 + bob, 20, 9, _c("3a5a6a"))
			px(-10, -12 + bob, 20, 2, _c("6a9aaa"))
			px(-1, -12 + bob, 1, 9, _c("1a2a32"))
			px(8, -10 + bob, 5, 5, _c("2a3a44"))
			px(10, -9 + bob, 2, 2, eye)
			for i in range(3):
				px(-8 + i * 6, -3, 2, 3, _c("1a2a32"))
		"hourglass":
			px(-7, -26, 14, 3, _c("8a6a3a"))
			px(-7, -3, 14, 3, _c("8a6a3a"))
			px(-6, -23, 12, 8, _c("e8d2a0"))
			px(-2, -15, 4, 4, _c("e8d2a0"))
			px(-6, -11, 12, 8, _c("d9b06a"))
			px(-1, -16, 2, 10, _c("c9a06a") if (t / 6) % 2 == 0 else _c("f0dcae"))
			px(-8, -24, 1, 20, _c("6a4a2a"))
			px(7, -24, 1, 20, _c("6a4a2a"))
			px(3, -21, 2, 2, eye)
		"mummy":
			px(-6, -28, 12, 26, _c("e0d6b8"))
			for i in range(6):
				px(-6, -26 + i * 4, 12, 1, _c("b8ac8a"))
			px(-5, -24, 10, 3, _c("3a2a22"))
			px(1, -24, 2, 2, eye)
			px(6, -18 + bob, 6, 3, _c("e0d6b8"))
		"clockhand":
			px(-2, -20 + bob, 4, 18, _c("3a2a22"))
			px(-6, -22 + bob, 12, 4, _c("b8864a"))
			px(-3, -24 + bob, 6, 2, _c("e8b64c"))
			px(-1, -2 + bob, 2, 4, _c("e8b64c"))
			px(-1, -19 + bob, 2, 2, eye)
		# ── 심해 도감 ──
		"jelly":
			px(-9, -18 + bob, 18, 10, _c("8ad0f0"))
			px(-7, -20 + bob, 14, 2, _c("bfe3ff"))
			px(-4, -14 + bob, 2, 2, eye)
			px(2, -14 + bob, 2, 2, eye)
			for i in range(4):
				px(-7 + i * 4, -8 + bob, 2, 6 + (i + t / 6) % 3, _c("6ab0d8"))
		"flyfish":
			px(-9, -10, 16, 7, _c("5a9ac8"))
			px(-9, -10, 16, 2, _c("9ad0f0"))
			px(-14, -9, 5, 5, _c("3a6aa8"))
			px(-4, -16 - bob * 2, 8, 6, _c("bfe3ff"))
			px(4, -8, 2, 2, eye)
		"coral_spear":
			px(-5, -26, 10, 24, _c("d86a7a"))
			px(-5, -26, 10, 3, _c("f0a0aa"))
			px(-3, -22, 2, 2, eye)
			px(2, -22, 2, 2, eye)
			px(4, -18, 22 if state == "atk" and not tele else 14, 2, _c("e8d2a0"))
			px(-8, -30, 3, 6, _c("d86a7a"))
			px(6, -32, 3, 8, _c("f08a9a"))
		"angler":
			px(-10, -16, 20, 14, _c("2a3a5a"))
			px(-10, -16, 20, 2, _c("3a5a8a"))
			px(4, -8, 7, 2, _c("e6ecf2"))
			px(4, -12, 2, 2, eye)
			px(0, -24, 1, 8, _c("3a5a8a"))
			px(-1, -27, 4, 4, _c("fff1b8") if (t / 10) % 2 == 0 else _c("e8b64c"))
		"hermit":
			px(-10, -20, 14, 18, _c("c8a070"))
			for i in range(3):
				px(-9 + i * 4, -18 + i * 4, 10 - i * 3, 2, _c("8a6a3a"))
			px(4, -10, 8, 8, _c("d86a5a"))
			px(10, -12, 4, 4, _c("e88a7a"))
			px(8, -9, 2, 2, eye)
		# ── 잿빛 성채의 기사담 ──
		"shieldman":
			px(-5, -28, 10, 26, _c("6a6a78"))
			px(-4, -30, 8, 6, _c("8a8a96"))
			px(0, -27, 3, 1, eye)
			px(5, -26, 7, 20, _c("5a5068"))
			px(6, -25, 5, 18, _c("8a8aa0"))
			px(7, -18, 3, 3, _c("e8b64c"))
		"wraith_knight":
			var a := 0.55 + 0.25 * sin(t * 0.15)
			px(-6, -30, 12, 22, Color(_c("9aa3b8"), a))
			px(-5, -32, 10, 7, Color(_c("c9d2dc"), a))
			px(-2, -29, 6, 1, eye)
			for i in range(3):
				px(-6 + i * 4, -8, 3, 4 - i, Color(_c("9aa3b8"), a * 0.6))
			px(6, -26, 2, 18, _c("e6ecf2"))
		"crossbow":
			px(-5, -24, 10, 22, Color(_c("7a8090"), 0.75))
			px(-4, -26, 8, 5, _c("c9d2dc"))
			px(1, -24, 2, 2, eye)
			px(4, -16, 12, 2, _c("6b4a2e"))
			px(12, -20, 2, 10, _c("6b4a2e"))
		"crow":
			px(-8, -8 + bob, 14, 6, _c("2a2830"))
			px(-12, -12 + bob * 2, 8, 4, _c("3a3440"))
			px(4, -12 + bob * 2, 8, 4, _c("3a3440"))
			px(6, -9 + bob, 4, 2, _c("e8b64c"))
			px(4, -9 + bob, 2, 2, eye)
		"armor_roll":
			var spin := (t / 3) % 4 if state == "atk" else 0
			px(-10, -18, 20, 16, _c("8a8a96"))
			px(-10, -18 + spin * 3, 20, 3, _c("c9d2dc"))
			px(-3, -12, 6, 4, _c("3a3440"))
			px(-1, -11, 2, 2, eye)
		# ── 별자리 서사시 ──
		"meteor_bird":
			px(-8, -8 + bob, 14, 6, _c("e8d26a"))
			px(-14, -12 + bob * 2, 8, 3, _c("fff1b8"))
			px(4, -12 + bob * 2, 8, 3, _c("fff1b8"))
			px(-16, -6, 8, 2, Color(_c("e89a6a"), 0.7))
			px(4, -7 + bob, 2, 2, eye)
		"stardust":
			px(-8, -14 + bob, 16, 12, _c("9a8ae0"))
			px(-6, -16 + bob, 12, 2, _c("c8baff"))
			for i in range(4):
				px(-10 + (i * 7 + t / 4) % 20, -18 + (i * 5) % 14, 1, 1, _c("ffffff"))
			px(-3, -10 + bob, 2, 2, eye)
			px(2, -10 + bob, 2, 2, eye)
		"star_archer":
			px(-5, -26, 10, 24, _c("2a3a6a"))
			px(-4, -28, 8, 6, _c("6ab0e8"))
			px(1, -26, 2, 2, eye)
			px(6, -24, 2, 18, _c("e8d26a"))
			px(5, -24, 1, 1, _c("ffffff"))
			px(5, -7, 1, 1, _c("ffffff"))
		"nebula":
			var r := 9.0 + sin(t * 0.08) * 2.0
			draw_circle(Vector2(0, -14), r + 3.0, Color(_c("c87ae0"), 0.25))
			draw_circle(Vector2(0, -14), r, Color(_c("e0a0ff"), 0.6))
			px(-3, -16, 2, 2, eye)
			px(2, -16, 2, 2, eye)
		"comet":
			px(-8, -14, 16, 12, _c("e89a6a"))
			px(-6, -12, 6, 6, _c("fff1b8"))
			px(-20, -12, 12, 3, Color(_c("e8d26a"), 0.6))
			px(-26, -9, 10, 2, Color(_c("e8d26a"), 0.35))
			px(2, -10, 2, 2, eye)
		# ── 원전의 서고 ──
		"tome_blot":
			px(-9, -14 + bob, 18, 12, _c("1a1018"))
			px(-7, -16 + bob, 14, 2, _c("c8a040"))
			px(-3, -10 + bob, 2, 2, eye)
			px(2, -10 + bob, 2, 2, eye)
			px(-9, -3, 18, 1, _c("c8a040"))
		"executor":
			px(-6, -30, 12, 28, _c("2a1a30"))
			px(-6, -30, 12, 3, _c("e8b64c"))
			px(-3, -26, 6, 2, eye)
			px(6, -34, 2, 30, _c("c9d2dc"))
			px(4, -34, 8, 6, _c("e6ecf2"))
		"sealed_scroll":
			var sp := (t / 3) % 4 if state == "atk" else 0
			px(-12, -14, 24, 12, _c("efe3c2"))
			px(-12, -14 + sp * 2, 24, 2, _c("c9b48a"))
			px(-2, -14, 4, 12, _c("8a2a3a"))
			px(-1, -10, 2, 2, eye)
		"last_line":
			for i in range(5):
				px(-10 + i * 4, -10 + bob + (i % 2), 3, 3, _c("e8b64c"))
			px(10, -10 + bob, 2, 2, eye)
		"shelf_golem":
			px(-12, -34, 24, 32, _c("6b4a2e"))
			for r in range(3):
				px(-10, -32 + r * 10, 20, 1, _c("3a2818"))
				for k in range(5):
					px(-10 + k * 4, -31 + r * 10, 3, 8, [_c("c8524a"), _c("3f6fc0"), _c("5b9a5a"), _c("e8b64c"), _c("8a5ac8")][(k + r) % 5])
			px(-4, -38, 3, 3, eye)
			px(2, -38, 3, 3, eye)
		_:
			px(-8, -14, 16, 12, Color(String(mon.get("tint", "6b5a7a"))))
			px(2, -10, 2, 2, eye)
	draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)
