class_name BossX
extends Boss
## 책마다 고유한 보스 (v0.20): 패턴 도서관에서 보스마다 고른 패턴 묶음 + 고유 그림.
## monsters.json: "ai": "boss_x", "patterns": [...], "p2": [2페이즈에 더할 패턴], "look": 그림 이름,
##                "names": { 패턴: 경고 이름 }, "color": 공격 색
## 패턴: swipe 휘두르기 · slam 내려찍기 · charge 돌진 · spin 회전 · drops 낙하물 · pillars 솟구치는 기둥 ·
##       quake 땅울림 기둥 · fan 부채꼴 탄 · beam 수평 광선 · vortex 끌어당겨 폭발 · tide 해일 ·
##       timestop 시간 정지 · meteor 거대 낙하 · teleport 등 뒤 습격 · summon 부하 소환

var patterns: Array = []
var p2_extra: Array = []
var _last := ""
var _plan: Array = []        # 이번 패턴의 위치들 (x 또는 Vector2)
var _hide := false
var acol := Color("e2574c")

const LABELS := { "swipe": "휘두르기", "slam": "내려찍기 — 바닥 충격파", "charge": "돌진", "spin": "회전 공격",
	"drops": "낙하물", "pillars": "솟구치는 기둥", "quake": "땅울림", "fan": "부채꼴 탄막", "beam": "수평 광선 — 점프!",
	"vortex": "끌어당겨 폭발 — 멀어지세요", "tide": "해일 — 점프!", "timestop": "시간 정지 영역", "meteor": "거대 낙하",
	"teleport": "등 뒤 습격", "summon": "부하 소환" }
const MELEE := ["swipe", "spin", "slam"]


func setup(id: String) -> void:
	super.setup(id)
	patterns = mon.get("patterns", ["swipe", "slam", "charge"])
	p2_extra = mon.get("p2", [])
	acol = Color(String(mon.get("color", "e2574c")))
	summoned = true


func phase_text() -> String:
	return String(mon.get("phase_text", "%s이(가) 진짜 모습을 드러낸다!" % mon["name"]))


func think(_f: Dictionary) -> void:
	var p: Fighter = world.player
	if cooldown > 0:
		cooldown -= 1
	if state == "atk":
		_run_pattern(p)
		return
	if p.dead:
		vel.x = 0.0
		return
	var dx := p.position.x - position.x
	facing = 1 if dx > 0 else -1
	if cooldown <= 0:
		pattern = _choose(absf(dx))
		_last = pattern
		vel.x = 0.0
		_plan_pattern(p)
		start_attack("boss_" + pattern, _pattern_data(pattern))
		return
	if absf(dx) > 70.0:
		vel.x = facing * speed * (1.3 if phase == 2 else 1.0)
		if state != "run":
			set_state("run")
	else:
		vel.x = 0.0
		if state != "idle":
			set_state("idle")


func _choose(adx: float) -> String:
	var pool: Array = patterns.duplicate()
	if phase == 2:
		pool.append_array(p2_extra)
	var cands: Array = []
	for pt in pool:
		if pt == _last and pool.size() > 1:
			continue
		if pt in MELEE and adx > 120.0:
			continue
		if pt == "summon" and world.enemies.filter(func(e): return not e.dead).size() >= 4:
			continue
		cands.append(pt)
	if cands.is_empty():
		cands = pool
	return cands[randi() % cands.size()]


func _atk(startup: int, active: int, recovery: int, hb: Array, mul: float, launch: float = 2.0, hits: int = 1) -> Dictionary:
	var m := _speed_mul()
	return { "startup": int(startup * m), "active": active, "recovery": int(recovery * m), "cancel": 99, "hitbox": hb,
		"mul": mul, "hitstop": 6, "hitstun": 30, "kb": [3.0, 0.0], "launch": launch, "mp": 0.0, "hits": hits }


func _pattern_data(pat: String) -> Dictionary:
	var none := [0, 0, 0, 0]
	match pat:
		"swipe":
			return _atk(30, 8, 34, [0, -h, w + 20, h], 1.2, 3.4)
		"slam":
			return _atk(44, 4, 40, [-w * 0.7, -20, w * 1.4, 20], 1.4, 4.0)
		"charge":
			return _atk(36, 50, 36, [-6, -h, w * 0.8, h], 1.1, 3.0)
		"spin":
			return _atk(30, 60, 30, [-w, -h, w * 2.0, h], 0.55, 1.0, 5)
		"teleport":
			return _atk(40, 8, 30, [0, -h, w + 26, h], 1.3, 3.6)
		"vortex":
			return _atk(70, 1, 36, none, 0.0)
		"meteor":
			return _atk(50, 1, 50, none, 0.0)
		"beam", "timestop":
			return _atk(40, 1, 40, none, 0.0)
		_:
			return _atk(34, 1, 36, none, 0.0)


func _shot(mul: float, extra: Dictionary = {}) -> Dictionary:
	var d := { "mul": mul, "hitstop": 5, "hitstun": 26, "kb": [2.4, 0.0], "launch": 2.6, "mp": 0.0, "color": acol.to_html(false) }
	d.merge(extra, true)
	return d


func _gy() -> float:
	return world.ground_below(position)


## 패턴을 시작할 때 위치를 정해 두고(경고 영역), 늦게 떨어지는 것은 미리 띄운다
func _plan_pattern(p: Fighter) -> void:
	_plan = []
	var s := int(_pattern_data(pattern)["startup"])
	match pattern:
		"drops":
			for i in range(6 if phase == 1 else 8):
				var x := clampf(p.position.x + (i - 2.5) * 42.0 + randf_range(-8, 8), 16.0, float(world.width) - 16.0)
				_plan.append(x)
				var d := _shot(0.9, { "radius": 20.0, "delay": maxi(1, s - 30) })
				var pr: Projectile = world.spawn_projectile(self, Vector2(x, 20), Vector2(0, 7.0), d, "drop")
				pr.ground_y = _gy()
		"pillars", "quake":
			if pattern == "pillars":
				for k in [-64.0, 0.0, 64.0]:
					_plan.append(clampf(p.position.x + k, 12.0, float(world.width) - 12.0))
			else:
				for i in range(5 if phase == 1 else 7):
					_plan.append(randf_range(30.0, float(world.width) - 30.0))
			for x in _plan:
				world.spawn_projectile(self, Vector2(x, _gy()), Vector2.ZERO, _shot(1.2, { "psize": [16, 74], "delay": s, "stay": 20, "launch": 4.2 }), "pillar")
		"beam":
			var by := _gy()
			_plan.append(by)
			world.spawn_projectile(self, Vector2(float(world.width) / 2.0, by), Vector2.ZERO, _shot(1.3, { "psize": [world.width, 14], "delay": s, "stay": 24 }), "beam")
		"meteor":
			var tgt := Vector2(p.position.x, _gy())
			_plan.append(tgt)
			var d2 := _shot(1.8, { "radius": 70.0, "delay": maxi(1, s - 28), "launch": 4.6 })
			var pr2: Projectile = world.spawn_projectile(self, Vector2(tgt.x, 10), Vector2(0, 8.0), d2, "drop")
			pr2.ground_y = tgt.y
		"timestop":
			_plan.append(p.position + Vector2(0, -12))
		"teleport":
			_plan.append(p.position.x)


func _run_pattern(p: Fighter) -> void:
	var s := int(cur_atk["startup"])
	match pattern:
		"swipe":
			vel.x = facing * 1.2 if t > s - 4 and t < s + 4 else 0.0
		"slam":
			vel.x = 0.0
			if t == s:
				world.shake(5.0)
				for dir in [-1, 1]:
					world.spawn_projectile(self, position + Vector2(dir * (w / 2.0 + 4.0), -8), Vector2(dir * 2.7, 0), _shot(1.0), "wave")
		"charge":
			if t >= s and t < s + int(cur_atk["active"]):
				vel.x = facing * 4.2
				if position.x <= w / 2.0 + 1.0 or position.x >= float(world.width) - w / 2.0 - 1.0:
					t = s + int(cur_atk["active"])
					world.shake(3.0)
			else:
				vel.x *= 0.8
		"spin":
			if t >= s and t < s + int(cur_atk["active"]):
				vel.x = signf(p.position.x - position.x) * 1.4
			else:
				vel.x = 0.0
		"teleport":
			vel.x = 0.0
			if t == 2:
				_hide = true
				for i in range(8):
					world.spawn_spark(position + Vector2(0, -h / 2.0), acol, 3.0)
			if t == s - 14:
				position.x = clampf(p.position.x - float(p.facing) * 40.0, w / 2.0, float(world.width) - w / 2.0)
				facing = 1 if p.position.x > position.x else -1
				_hide = false
				for i in range(8):
					world.spawn_spark(position + Vector2(0, -h / 2.0), acol, 3.0)
			invuln = maxi(invuln, 2) if _hide else invuln
		"fan":
			vel.x = 0.0
			if t == s:
				var n := 7 if phase == 1 else 9
				var base := (p.position + Vector2(0, -12) - (position + Vector2(0, -h * 0.6))).angle()
				for i in range(n):
					var a := base + deg_to_rad(-32.0 + 64.0 * i / float(n - 1))
					world.spawn_projectile(self, position + Vector2(facing * w * 0.4, -h * 0.6), Vector2(cos(a), sin(a)) * 2.9, _shot(0.9), "eorb")
		"vortex":
			vel.x = 0.0
			if t < s and not p.dead and p.invuln <= 0:
				var pull := signf(position.x - p.position.x) * (0.9 if phase == 1 else 1.2)
				p.position.x += pull
				if t % 5 == 0:
					world.spawn_spark(p.position + Vector2(-pull * 8.0, -12), acol, 1.0)
			if t == s:
				world.explode(self, position + Vector2(0, -h / 2.0 + 6), _shot(1.6, { "radius": 84.0, "launch": 4.4 }))
		"tide":
			vel.x = 0.0
			if t == s:
				var dir := signf(p.position.x - position.x)
				world.spawn_projectile(self, Vector2(position.x, _gy()), Vector2(dir * 2.6, 0), _shot(1.2, { "psize": [26, 34] }), "tide")
				if phase == 2:
					var sx := float(world.width) - 10.0 if dir < 0 else 10.0
					world.spawn_projectile(self, Vector2(sx, _gy()), Vector2(-dir * 2.2, 0), _shot(1.2, { "psize": [26, 34] }), "tide")
		"timestop":
			vel.x = 0.0
			if t == s and not _plan.is_empty():
				var c: Vector2 = _plan[0]
				if p.position.distance_to(c + Vector2(0, 12)) < 70.0 and p.invuln <= 0:
					p.slow_t = 150
					world.banner("시간이 느려진다!", acol)
				for i in range(8):
					var a2 := TAU * i / 8.0
					world.spawn_projectile(self, c, Vector2(cos(a2), sin(a2)) * 2.2, _shot(0.8), "eorb")
		"summon":
			vel.x = 0.0
			if t == s:
				var sm: String = mon.get("summon", "mon_inkblob")
				world.spawn_monster(sm, Vector2(clampf(position.x - 90.0, 30.0, float(world.width) - 30.0), _gy()))
				world.spawn_monster(sm, Vector2(clampf(position.x + 90.0, 30.0, float(world.width) - 30.0), _gy()))
		_:
			vel.x = 0.0
	if t >= atk_total(cur_atk):
		cur_atk = {}
		_hide = false
		cooldown = int((55 + randi() % 40) * _speed_mul())
		set_state("idle")


func pattern_label() -> String:
	return String(mon.get("names", {}).get(pattern, LABELS.get(pattern, "강한 공격")))


func danger_zones() -> Array:
	if not telegraphing():
		return []
	var gy := _gy()
	var out: Array = []
	match pattern:
		"swipe", "spin":
			out.append({ "rect": attack_rect(cur_atk) })
		"slam":
			out.append({ "rect": attack_rect(cur_atk) })
			out.append({ "rect": Rect2(0, gy - 16, float(world.width), 16) })
		"charge":
			var x1 := float(world.width) if facing > 0 else 0.0
			out.append({ "rect": Rect2(minf(position.x, x1), gy - h, absf(x1 - position.x), h) })
		"drops":
			for x in _plan:
				out.append({ "rect": Rect2(float(x) - 12.0, gy - 30, 24, 30) })
		"pillars", "quake":
			for x in _plan:
				out.append({ "rect": Rect2(float(x) - 8.0, gy - 74, 16, 74) })
		"beam":
			out.append({ "rect": Rect2(0, gy - 14, float(world.width), 14) })
		"vortex":
			out.append({ "circle": position + Vector2(0, -h / 2.0), "r": 84.0 })
		"tide":
			out.append({ "rect": Rect2(0, gy - 34, float(world.width), 34) })
		"timestop":
			if not _plan.is_empty():
				out.append({ "circle": _plan[0], "r": 70.0 })
		"meteor":
			if not _plan.is_empty():
				out.append({ "circle": _plan[0], "r": 70.0 })
		"teleport":
			if not _plan.is_empty():
				out.append({ "rect": Rect2(float(_plan[0]) - 50.0, gy - 40, 100, 40) })
		"fan":
			out.append({ "circle": position + Vector2(0, -h * 0.6), "r": 46.0 })
	return out


# ───────── 그림 ─────────

func _draw() -> void:
	if _hide:
		return
	var tele := telegraphing() and (t / 4) % 2 == 0
	var eye := Tk.DANGER if tele or phase == 2 else Color("fff1b8")
	if state in ["down", "dead"]:
		px(-w / 2.0, -14, w, 14, acol.darkened(0.3))
		px(-w / 2.0 + 4, -16, w - 8, 3, acol)
		draw_debug_boxes()
		return
	var bob := 1.0 if (t / 10) % 2 == 0 else 0.0
	var lift := -5.0 if telegraphing() and pattern in ["slam", "quake", "pillars"] else 0.0
	match String(mon.get("look", "")):
		"sand_golem":
			px(-16, -12, 12, 12, Color("a8804a"))
			px(4, -12, 12, 12, Color("a8804a"))
			px(-20, -48 + lift, 40, 36, Color("d9b06a"))
			for i in range(5):
				px(-18, -44 + i * 7 + lift, 36, 2, Color("c09850"))
			px(-10, -58 + lift, 20, 10, Color("8a6a3a"))
			px(-6, -55 + lift, 4, 3, eye)
			px(3, -55 + lift, 4, 3, eye)
			px(20, -42 + lift, 10, 24, Color("c09850"))
			px(-30, -42 + lift, 10, 24, Color("c09850"))
		"clock_keeper":
			px(-14, -40, 28, 38, Color("6a4a2a"))
			px(-12, -36, 24, 30, Color("8a6a3a"))
			draw_circle(Vector2(0, -50), 13, Color("e8d2a0"))
			draw_circle(Vector2(0, -50), 13, Color("6a4a2a"), false, 2.0)
			var ang := t * 0.08
			draw_line(Vector2(0, -50), Vector2(0, -50) + Vector2(cos(ang), sin(ang)) * 10, Color("3a2a22"), 2.0)
			draw_line(Vector2(0, -50), Vector2(0, -50) + Vector2(cos(ang * 0.1), sin(ang * 0.1)) * 7, eye, 2.0)
			px(14, -34, 6, 22, Color("b8864a"))
			px(18, -14, 8, 6, Color("e8b64c"))
		"sand_serpent":
			for i in range(6):
				var yy := -8 - i * 8 + sin(t * 0.1 + i) * 2.0
				px(-12 + i * 2, yy, 20, 9, Color("e0c07a") if i % 2 == 0 else Color("c9a060"))
			px(-2, -62, 24, 12, Color("b8864a"))
			px(14, -60, 3, 3, eye)
			px(18, -52, 8, 2, Color("e6ecf2"))
		"sphinx":
			px(-26, -20, 52, 18, Color("c9a06a"))
			px(-24, -22, 48, 4, Color("e0c48a"))
			px(8, -50, 20, 30, Color("d9b06a"))
			px(6, -54, 24, 8, Color("3f6fc0"))
			for i in range(3):
				px(6, -46 + i * 6, 2, 4, Color("e8b64c"))
			px(14, -44, 4, 3, eye)
			px(22, -44, 4, 3, eye)
		"captain":
			var a := 0.6 + 0.25 * sin(t * 0.12)
			px(-14, -46, 28, 40, Color(Color("3a5a7a"), a))
			px(-16, -56, 32, 8, Color("2a2a3a"))
			px(-8, -60, 16, 5, Color("2a2a3a"))
			px(-4, -58, 8, 2, Color("e8b64c"))
			px(-6, -48, 4, 3, eye)
			px(3, -48, 4, 3, eye)
			px(14, -34, 16, 4, Color("6b4a2e"))
			px(28, -36, 4, 8, Color("8a96a6"))
			for i in range(4):
				px(-12 + i * 7, -6, 4, 6 - i % 2 * 2, Color(Color("3a5a7a"), a * 0.6))
		"angler_king":
			px(-24, -36, 48, 32, Color("1e2e4a"))
			px(-24, -36, 48, 4, Color("3a5a8a"))
			for i in range(6):
				px(-18 + i * 7, -12, 3, 5, Color("e6ecf2"))
			px(6, -28, 5, 4, eye)
			px(-2, -52, 2, 16, Color("3a5a8a"))
			draw_circle(Vector2(-1 if facing > 0 else 1, -55), 5 + bob, Color("fff1b8") if (t / 12) % 2 == 0 else Color("e8b64c"))
		"coral_giant":
			px(-18, -50, 36, 48, Color("d86a7a"))
			for i in range(5):
				px(-20 + i * 9, -60 - (i % 2) * 6 + lift, 4, 14, Color("f08a9a"))
			px(-8, -40, 5, 4, eye)
			px(4, -40, 5, 4, eye)
			px(18, -38 + lift, 12, 26, Color("c85a6a"))
			px(-30, -38 + lift, 12, 26, Color("c85a6a"))
		"iron_knight":
			px(-12, -46, 24, 44, Color("3a3a48"))
			px(-12, -46, 24, 3, Color("8a8aa0"))
			px(-10, -58, 20, 13, Color("5a5a6a"))
			px(-6, -53, 12, 2, eye)
			px(12, -54, 4, 50, Color("c9d2dc"))
			px(10, -16, 8, 3, Color("e8b64c"))
			px(-22, -40, 10, 28, Color("5a5068"))
		"bell_ghost":
			var a2 := 0.55 + 0.25 * sin(t * 0.1)
			px(-18, -50, 36, 34, Color(Color("4a4258"), a2 + 0.2))
			px(-22, -18, 44, 6, Color("3a3440"))
			px(-6, -42, 4, 4, eye)
			px(3, -42, 4, 4, eye)
			px(-3, -12 + bob, 6, 6, Color("8a8aa0"))
			for i in range(3):
				px(-16 + i * 12, -6, 6, 6, Color(Color("7a5a8a"), a2))
		"moat_dragon":
			for i in range(5):
				px(-20 + i * 6, -10 - i * 6, 18, 10, Color("4a6a5a") if i % 2 == 0 else Color("3a5a4a"))
			px(8, -50, 26, 14, Color("5a7a6a"))
			px(26, -46, 10, 6, Color("3a5a4a"))
			px(18, -48, 4, 3, eye)
			px(10, -56, 4, 6, Color("e6ecf2"))
			px(20, -56, 4, 6, Color("e6ecf2"))
		"zodiac":
			draw_circle(Vector2(0, -32), 26, Color(Color("e8d26a"), 0.18))
			for i in range(8):
				var a3 := TAU * i / 8.0 + t * 0.01
				draw_rect(Rect2(Vector2(cos(a3), sin(a3)) * 22 + Vector2(-2, -34), Vector2(4, 4)), Color("fff1b8"))
			px(-10, -46, 20, 30, Color("2a2a5a"))
			px(-8, -52, 16, 8, Color("e8d26a"))
			px(-5, -42, 3, 3, eye)
			px(3, -42, 3, 3, eye)
		"orrery":
			draw_arc(Vector2(0, -34), 24, 0, TAU, 32, Color("9ab0e8"), 2.0)
			draw_arc(Vector2(0, -34), 16, 0, TAU, 24, Color("e8d26a"), 1.0)
			draw_circle(Vector2(0, -34), 9, Color("3a3a6a"))
			draw_circle(Vector2(cos(t * 0.05), sin(t * 0.05)) * 24 + Vector2(0, -34), 4, Color("e89a6a"))
			draw_circle(Vector2(cos(t * 0.09 + 2), sin(t * 0.09 + 2)) * 16 + Vector2(0, -34), 3, Color("6ab0e8"))
			px(-3, -36, 2, 2, eye)
			px(2, -36, 2, 2, eye)
			px(-6, -10, 12, 8, Color("6a5a8a"))
		"star_whale":
			px(-30, -40 + bob, 56, 26, Color("3a2a6a"))
			px(-30, -40 + bob, 56, 4, Color("6a5aaa"))
			px(-36, -34 + bob, 8, 12, Color("2a1a4a"))
			px(14, -30 + bob, 4, 3, eye)
			for i in range(6):
				px(-24 + i * 8, -34 + bob + (i % 2) * 6, 1, 1, Color("ffffff"))
			px(-6, -16 + bob, 22, 3, Color("8a7ae0"))
		"librarian":
			px(-12, -50, 24, 48, Color("2a1a30"))
			px(-12, -50, 24, 4, Color("e8b64c"))
			px(-8, -62, 16, 12, Color("efe3c2"))
			px(-6, -58, 12, 2, Color("3a2a52"))
			px(-4, -57, 3, 2, eye)
			px(2, -57, 3, 2, eye)
			px(12, -40, 14, 10, Color("8a2a3a"))
			px(14, -38, 10, 6, Color("efe3c2"))
			for i in range(3):
				var bx := cos(t * 0.06 + i * 2.1) * 26.0
				px(bx - 4, -66 + sin(t * 0.06 + i * 2.1) * 6.0, 8, 6, [Color("c8524a"), Color("3f6fc0"), Color("e8b64c")][i])
		"shadow":
			var a4 := 0.7 + 0.2 * sin(t * 0.2)
			px(-18, -60, 36, 58, Color(Color("1a1028"), a4))
			px(-14, -56, 28, 50, Color(Color("2a1840"), a4))
			px(-8, -48, 6, 3, eye)
			px(3, -48, 6, 3, eye)
			for i in range(5):
				px(-22 + i * 10, -64 - (i % 2) * 6, 3, 10, Color(Color("e8b64c"), 0.5))
		_:
			super._draw()
			return
	draw_debug_boxes()
