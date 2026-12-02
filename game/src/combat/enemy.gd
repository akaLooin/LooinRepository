class_name Enemy
extends Fighter
## 일반 몬스터 AI: melee(근접 돌진형) / ranged(비행 사격형). 예고(번쩍임) → 공격 → 후딜.

var mon: Dictionary = {}
var mon_id := ""
## 변종 몬스터: 그림·동작은 base 몬스터, 색만 tint
var draw_id := ""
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
	if flying and float(a["launch"]) > 0.0:
		flying = false   # 띄우는 공격에 맞으면 날개를 접고 떨어진다
	super.take_hit(attacker, a, res)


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
	if ai == "ranged":
		_think_ranged(p)
	elif ai == "charger":
		_think_charger(p)
	else:
		_think_melee(p)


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
