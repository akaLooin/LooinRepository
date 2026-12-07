import { ITEMS, MONSTERS, SCROLL_FAKE_NAMES, SCROLLS, SKILLS, xpForLevel } from './data';
import { eul, iga } from './josa';
import { computeFov } from './fov';
import { generateLevel, idx, tileAt, walkable } from './map';
import { DIRS, canStep, findPath } from './path';
import { Rng } from './rng';
import { Tile, type GameState, type Item, type ItemKind, type LogKind, type Monster, type Player, type Pos, type SkillId } from './types';

export const MAX_INV = 14;
const BASE_SIGHT = 5;
const TORCH_SIGHT = 3;

/** 원정과 원정 사이에 남는 캐릭터 정보 */
export interface Hero {
  name: string;
  level: number;
  xp: number;
}

export function statsForLevel(level: number) {
  return {
    maxHp: 30 + (level - 1) * 6,
    maxMp: 12 + (level - 1) * 3,
    atk: 3 + Math.floor((level - 1) / 2),
    def: Math.floor((level - 1) / 4)
  };
}

/** 화면이 그릴 짧은 효과(떠오르는 피해 숫자 등) */
export interface Fx {
  x: number;
  y: number;
  text: string;
  color: string;
}

export function newGame(seed: number, hero: Hero): GameState {
  const rng = new Rng(seed);
  const s = statsForLevel(hero.level);
  const player: Player = {
    name: hero.name,
    x: 0,
    y: 0,
    hp: s.maxHp,
    maxHp: s.maxHp,
    mp: s.maxMp,
    maxMp: s.maxMp,
    level: hero.level,
    xp: hero.xp,
    baseAtk: s.atk,
    baseDef: s.def,
    hunger: 900,
    thirst: 900,
    gold: 0,
    inv: [
      { kind: 'potionHeal', qty: 2 },
      { kind: 'bread', qty: 2 },
      { kind: 'torch', qty: 1 }
    ],
    weapon: 'dagger',
    armor: null,
    shieldUntil: 0,
    torchUntil: 0,
    poison: 0,
    cooldowns: {}
  };
  const fake = rng.shuffle([...SCROLL_FAKE_NAMES]);
  const scrollNames: GameState['scrollNames'] = {};
  SCROLLS.forEach((k, i) => (scrollNames[k] = fake[i]));
  const state: GameState = {
    version: 1,
    seed,
    rngState: 0,
    mode: 'solo',
    turn: 0,
    nextId: 1,
    player,
    level: null as unknown as GameState['level'],
    log: [],
    stats: { kills: 0, goldFound: 0, maxDepth: 1, xpGained: 0 },
    scrollNames,
    known: [],
    dead: null
  };
  const gen = generateLevel(rng, 1, () => state.nextId++);
  state.level = gen.level;
  player.x = gen.start.x;
  player.y = gen.start.y;
  state.rngState = rng.state;
  const g = new Game(state);
  g.say('차원의 문을 지나 지하 1층에 내려섰다.', 'sys');
  g.say('발소리가 돌벽에 울린다. 내 차례다.', 'sys');
  return g.state;
}

export class Game {
  state: GameState;
  rng: Rng;
  visible: Set<number> = new Set();
  fx: Fx[] = [];

  constructor(state: GameState) {
    this.state = state;
    this.rng = new Rng(1);
    this.rng.state = state.rngState;
    this.updateFov();
  }

  get p(): Player {
    return this.state.player;
  }
  get lv() {
    return this.state.level;
  }

  // ───────── 보조 ─────────

  say(t: string, k: LogKind = 'sys') {
    this.state.log.push({ t, k, turn: this.state.turn });
    if (this.state.log.length > 200) this.state.log.splice(0, this.state.log.length - 200);
  }

  itemName(kind: ItemKind): string {
    if (SCROLLS.includes(kind) && !this.state.known.includes(kind)) return this.state.scrollNames[kind] ?? '정체 모를 두루마리';
    return ITEMS[kind].name;
  }

  atk(): number {
    return this.p.baseAtk + (this.p.weapon ? ITEMS[this.p.weapon].atk ?? 0 : 0);
  }
  def(): number {
    return this.p.baseDef + (this.p.armor ? ITEMS[this.p.armor].def ?? 0 : 0);
  }

  sight(): number {
    return BASE_SIGHT + (this.p.torchUntil > this.state.turn ? TORCH_SIGHT : 0);
  }

  updateFov() {
    this.visible = computeFov(this.lv, this.p.x, this.p.y, this.sight());
    for (const i of this.visible) this.lv.seen[i] = true;
  }

  isVisible(x: number, y: number) {
    return this.visible.has(idx(this.lv, x, y));
  }

  monsterAt(x: number, y: number): Monster | undefined {
    return this.lv.monsters.find((m) => m.x === x && m.y === y);
  }

  visibleMonsters(): Monster[] {
    return this.lv.monsters.filter((m) => this.isVisible(m.x, m.y));
  }

  /** 가장 가까운 보이는 적 */
  nearestTarget(): Monster | null {
    let best: Monster | null = null;
    let bd = 1e9;
    for (const m of this.visibleMonsters()) {
      const d = dist(this.p, m);
      if (d < bd) {
        bd = d;
        best = m;
      }
    }
    return best;
  }

  itemsHere(): number[] {
    const out: number[] = [];
    this.lv.items.forEach((it, i) => {
      if (it.x === this.p.x && it.y === this.p.y) out.push(i);
    });
    return out;
  }

  hereTile(): Tile {
    return tileAt(this.lv, this.p.x, this.p.y);
  }

  canAct(): boolean {
    return !this.state.dead;
  }

  // ───────── 플레이어 행동: 하나가 끝나면 1턴 ─────────

  /** 한 칸 움직이거나, 그 칸에 적이 있으면 공격. 턴을 썼으면 true */
  move(dx: number, dy: number): boolean {
    if (!this.canAct()) return false;
    const nx = this.p.x + dx;
    const ny = this.p.y + dy;
    const m = this.monsterAt(nx, ny);
    if (m) {
      this.attackMonster(m, 1);
      this.endTurn();
      return true;
    }
    if (!canStep(this.lv, this.p.x, this.p.y, dx, dy)) {
      const t = tileAt(this.lv, nx, ny);
      if (t === Tile.Door || tileAt(this.lv, this.p.x, this.p.y) === Tile.Door) this.say('문틀에서는 대각선으로 움직일 수 없다.', 'sys');
      return false;
    }
    this.p.x = nx;
    this.p.y = ny;
    this.afterStep();
    this.endTurn();
    return true;
  }

  private afterStep() {
    const i = idx(this.lv, this.p.x, this.p.y);
    // 숨은 함정
    const trap = this.lv.hiddenTraps.indexOf(i);
    if (trap >= 0) {
      this.lv.hiddenTraps.splice(trap, 1);
      this.lv.tiles[i] = Tile.Trap;
      this.springTrap();
    } else if (this.lv.tiles[i] === Tile.Trap) {
      this.say('드러난 함정을 조심스럽게 밟고 지나갔다.', 'sys');
    }
    // 금화는 밟으면 바로 줍는다
    for (let k = this.lv.items.length - 1; k >= 0; k--) {
      const it = this.lv.items[k];
      if (it.x === this.p.x && it.y === this.p.y && it.item.kind === 'gold') {
        this.p.gold += it.item.qty;
        this.state.stats.goldFound += it.item.qty;
        this.say(`금화 ${it.item.qty}개를 주웠다.`, 'item');
        this.fx.push({ x: this.p.x, y: this.p.y, text: `+${it.item.qty}`, color: '#f2c14e' });
        this.lv.items.splice(k, 1);
      }
    }
    const here = this.itemsHere();
    if (here.length === 1) this.say(`여기에 ${iga(this.describeItem(this.lv.items[here[0]].item))} 있다.`, 'item');
    else if (here.length > 1) this.say(`여기에 물건이 ${here.length}개 있다.`, 'item');
    const t = this.hereTile();
    if (t === Tile.Stairs) this.say('아래로 내려가는 계단이 있다.', 'good');
    if (t === Tile.Water) this.say('발밑에 맑은 물이 고여 있다. 마실 수 있다.', 'sys');
  }

  private springTrap() {
    if (this.rng.chance(0.5)) {
      this.p.poison += 6;
      this.say('딸깍! 독침이 다리에 박혔다. 독에 걸렸다.', 'hurt');
      this.fx.push({ x: this.p.x, y: this.p.y, text: '독!', color: '#7ee06a' });
    } else {
      const d = 2 + this.lv.depth + this.rng.int(0, 2);
      this.say(`딸깍! 벽에서 화살이 날아왔다. ${d}의 피해.`, 'hurt');
      this.hurtPlayer(d, '화살 함정');
    }
  }

  wait(): boolean {
    if (!this.canAct()) return false;
    this.endTurn();
    return true;
  }

  pickup(): boolean {
    if (!this.canAct()) return false;
    const here = this.itemsHere();
    if (!here.length) {
      this.say('여기에는 주울 것이 없다.', 'sys');
      return false;
    }
    let took = 0;
    for (const k of here.reverse()) {
      const fi = this.lv.items[k];
      if (!this.addToInv(fi.item)) {
        this.say('가방이 가득 찼다.', 'hurt');
        break;
      }
      this.say(`${eul(this.describeItem(fi.item))} 주웠다.`, 'item');
      this.lv.items.splice(k, 1);
      took++;
    }
    if (took) this.endTurn();
    return took > 0;
  }

  drink(): boolean {
    if (!this.canAct() || this.hereTile() !== Tile.Water) return false;
    this.p.thirst = 1000;
    this.say('차가운 물을 실컷 마셨다. 갈증이 풀렸다.', 'good');
    this.endTurn();
    return true;
  }

  addToInv(item: Item): boolean {
    if (ITEMS[item.kind].stack) {
      const same = this.p.inv.find((i) => i.kind === item.kind);
      if (same) {
        same.qty += item.qty;
        return true;
      }
    }
    if (this.p.inv.length >= MAX_INV) return false;
    this.p.inv.push({ ...item });
    return true;
  }

  describeItem(item: Item): string {
    const n = this.itemName(item.kind);
    return item.qty > 1 ? `${n} ${item.qty}개` : n;
  }

  descend(): boolean {
    if (!this.canAct() || this.hereTile() !== Tile.Stairs) return false;
    const depth = this.lv.depth + 1;
    const gen = generateLevel(this.rng, depth, () => this.state.nextId++);
    this.state.level = gen.level;
    this.p.x = gen.start.x;
    this.p.y = gen.start.y;
    this.state.stats.maxDepth = Math.max(this.state.stats.maxDepth, depth);
    this.say(`계단을 내려가 지하 ${depth}층에 도착했다.`, 'good');
    if (depth % 3 === 0) this.say('공기가 더 차가워졌다. 이 아래는 더 위험하다.', 'sys');
    this.endTurn();
    return true;
  }

  useItem(i: number): boolean {
    if (!this.canAct()) return false;
    const it = this.p.inv[i];
    if (!it) return false;
    const def = ITEMS[it.kind];
    const consume = () => {
      it.qty--;
      if (it.qty <= 0) this.p.inv.splice(i, 1);
    };
    switch (it.kind) {
      case 'potionHeal': {
        const h = Math.max(15, Math.round(this.p.maxHp * 0.4));
        const got = Math.min(h, this.p.maxHp - this.p.hp);
        this.p.hp += got;
        this.say(`치유 물약을 마셨다. 체력 ${got} 회복.`, 'good');
        this.fx.push({ x: this.p.x, y: this.p.y, text: `+${got}`, color: '#7ee06a' });
        consume();
        break;
      }
      case 'potionMana':
        this.p.mp = Math.min(this.p.maxMp, this.p.mp + 15);
        this.say('마나 물약을 마셨다. 머리가 맑아진다.', 'good');
        consume();
        break;
      case 'potionCure':
        this.p.poison = 0;
        this.p.thirst = Math.min(1000, this.p.thirst + 150);
        this.say('해독 물약을 마셨다. 독이 빠져나간다.', 'good');
        consume();
        break;
      case 'bread':
      case 'meat': {
        const amt = it.kind === 'bread' ? 450 : 350;
        this.p.hunger = Math.min(1000, this.p.hunger + amt);
        this.say(it.kind === 'bread' ? '빵을 먹었다. 든든하다.' : '말린 고기를 씹었다. 짜지만 힘이 난다.', 'good');
        consume();
        break;
      }
      case 'torch':
        this.p.torchUntil = Math.max(this.p.torchUntil, this.state.turn) + 300;
        this.say('횃불을 밝혔다. 더 멀리까지 보인다.', 'good');
        consume();
        break;
      case 'scrollTeleport':
      case 'scrollMap':
      case 'scrollFire':
        this.readScroll(it.kind);
        consume();
        break;
      default:
        if (def.use === 'wield') {
          const old = this.p.weapon;
          this.p.weapon = it.kind;
          this.p.inv.splice(i, 1);
          if (old) this.p.inv.push({ kind: old, qty: 1 });
          this.say(`${eul(def.name)} 손에 쥐었다. 공격 ${this.atk()}.`, 'good');
        } else if (def.use === 'wear') {
          const old = this.p.armor;
          this.p.armor = it.kind;
          this.p.inv.splice(i, 1);
          if (old) this.p.inv.push({ kind: old, qty: 1 });
          this.say(`${eul(def.name)} 입었다. 방어 ${this.def()}.`, 'good');
        } else return false;
    }
    this.endTurn();
    return true;
  }

  private readScroll(kind: ItemKind) {
    const wasKnown = this.state.known.includes(kind);
    const shown = this.itemName(kind);
    if (!wasKnown) this.state.known.push(kind);
    if (kind === 'scrollTeleport') {
      const spot = this.randomFloor();
      if (spot) {
        this.p.x = spot.x;
        this.p.y = spot.y;
      }
      this.say(`${eul(shown)} 읽었다. 몸이 휙 사라졌다가 다른 곳에 나타났다!`, 'good');
    } else if (kind === 'scrollMap') {
      this.lv.tiles.forEach((t, i) => {
        if (t !== Tile.Rock) this.lv.seen[i] = true;
      });
      this.say(`${eul(shown)} 읽었다. 이 층의 지도가 머릿속에 그려진다.`, 'good');
    } else {
      this.say(`${eul(shown)} 읽었다. 불꽃이 사방으로 터진다!`, 'crit');
      const dmg = 10 + this.lv.depth;
      for (const m of [...this.lv.monsters]) {
        if (dist(m, this.p) <= 3 && this.isVisible(m.x, m.y)) this.damageMonster(m, dmg, false);
      }
    }
    if (!wasKnown) this.say(`이것은 ${ITEMS[kind].name}였다.`, 'item');
  }

  dropItem(i: number): boolean {
    if (!this.canAct()) return false;
    const it = this.p.inv[i];
    if (!it) return false;
    this.p.inv.splice(i, 1);
    this.lv.items.push({ x: this.p.x, y: this.p.y, item: it });
    this.say(`${eul(this.describeItem(it))} 내려놓았다.`, 'item');
    this.endTurn();
    return true;
  }

  // ───────── 능력 ─────────

  skillState(id: SkillId): { ok: boolean; why: string } {
    const s = SKILLS[id];
    if (this.p.level < s.learn) return { ok: false, why: `Lv.${s.learn}에 배움` };
    const cd = (this.p.cooldowns[id] ?? 0) - this.state.turn;
    if (cd > 0) return { ok: false, why: `${cd}턴` };
    if (this.p.mp < s.mp) return { ok: false, why: '마나 부족' };
    return { ok: true, why: '' };
  }

  useSkill(id: SkillId, target: Monster | null): boolean {
    if (!this.canAct()) return false;
    const st = this.skillState(id);
    if (!st.ok) {
      this.say(`${SKILLS[id].name}: 지금은 쓸 수 없다 (${st.why}).`, 'sys');
      return false;
    }
    const s = SKILLS[id];
    const adjacent = this.lv.monsters.filter((m) => dist(m, this.p) === 1);
    switch (id) {
      case 'dash': {
        if (!target || dist(target, this.p) > 3 || !this.isVisible(target.x, target.y)) {
          this.say('돌진할 대상이 3칸 안에 없다.', 'sys');
          return false;
        }
        const path = findPath(this.lv, this.p, target, { blocked: this.monsterCells(), maxLen: 4 });
        if (!path || path.length > 3) {
          this.say('돌진할 길이 막혀 있다.', 'sys');
          return false;
        }
        const steps = path.slice(0, -1);
        const last = steps[steps.length - 1];
        if (last) {
          this.p.x = last.x;
          this.p.y = last.y;
        }
        this.say(`${MONSTERS[target.kind].name}에게 돌진했다!`, 'hit');
        this.attackMonster(target, 1.5);
        break;
      }
      case 'spin':
        if (!adjacent.length) {
          this.say('주위에 벨 적이 없다.', 'sys');
          return false;
        }
        this.say('검을 크게 휘둘러 회전 베기!', 'hit');
        for (const m of adjacent) this.attackMonster(m, 1);
        break;
      case 'shield':
        this.p.shieldUntil = this.state.turn + 5;
        this.say('방패를 들어 올렸다. 5턴 동안 받는 피해가 절반.', 'good');
        break;
      case 'shout': {
        const vis = this.visibleMonsters();
        for (const m of vis) {
          m.stunnedUntil = this.state.turn + 2;
          m.awake = true;
        }
        this.say(vis.length ? `우렁찬 함성! 적 ${vis.length}마리가 얼어붙었다.` : '함성이 빈 복도에 메아리친다.', 'hit');
        break;
      }
      case 'firstAid': {
        const h = Math.round(this.p.maxHp * 0.3);
        const got = Math.min(h, this.p.maxHp - this.p.hp);
        this.p.hp += got;
        this.p.poison = Math.max(0, this.p.poison - 3);
        this.say(`상처를 묶었다. 체력 ${got} 회복.`, 'good');
        this.fx.push({ x: this.p.x, y: this.p.y, text: `+${got}`, color: '#7ee06a' });
        break;
      }
      case 'execute': {
        if (!target || dist(target, this.p) !== 1) {
          this.say('처형하려면 대상이 바로 옆에 있어야 한다.', 'sys');
          return false;
        }
        if (target.hp > target.maxHp * 0.3) {
          this.say('아직 너무 쌩쌩하다. 체력이 30% 이하일 때만 가능하다.', 'sys');
          return false;
        }
        this.say(`${eul(MONSTERS[target.kind].name)} 단칼에 처형했다!`, 'crit');
        this.damageMonster(target, target.hp, true);
        break;
      }
    }
    this.p.mp -= s.mp;
    if (s.cd) this.p.cooldowns[id] = this.state.turn + s.cd + 1;
    this.endTurn();
    return true;
  }

  // ───────── 전투 ─────────

  private monsterCells(): Set<number> {
    return new Set(this.lv.monsters.map((m) => idx(this.lv, m.x, m.y)));
  }

  private attackMonster(m: Monster, mult: number) {
    const md = MONSTERS[m.kind];
    m.awake = true;
    const hitChance = 0.85 - md.def * 0.03;
    if (!this.rng.chance(hitChance)) {
      this.say(`${eul(md.name)} 노렸지만 빗나갔다.`, 'sys');
      this.fx.push({ x: m.x, y: m.y, text: '빗나감', color: '#a59cb3' });
      return;
    }
    const crit = this.rng.chance(0.1);
    let dmg = Math.max(1, this.atk() + this.rng.int(0, 2) - md.def);
    dmg = Math.round(dmg * mult * (crit ? 2 : 1));
    this.say(crit ? `${eul(md.name)} 깊게 벴다. 치명타! ${dmg}의 피해.` : `${eul(md.name)} 벴다. ${dmg}의 피해.`, crit ? 'crit' : 'hit');
    this.damageMonster(m, dmg, crit);
  }

  private damageMonster(m: Monster, dmg: number, crit: boolean) {
    m.hp -= dmg;
    this.fx.push({ x: m.x, y: m.y, text: `-${dmg}${crit ? '!' : ''}`, color: crit ? '#ffd23f' : '#ffffff' });
    if (m.hp <= 0) this.killMonster(m);
  }

  private killMonster(m: Monster) {
    const md = MONSTERS[m.kind];
    this.lv.monsters = this.lv.monsters.filter((o) => o !== m);
    this.state.stats.kills++;
    this.say(`${eul(md.name)} 쓰러뜨렸다. 경험치 +${md.xp}.`, 'good');
    if (this.rng.chance(0.3)) {
      const qty = this.rng.int(3, 8) * this.lv.depth;
      this.lv.items.push({ x: m.x, y: m.y, item: { kind: 'gold', qty } });
    }
    this.gainXp(md.xp);
  }

  private gainXp(n: number) {
    this.p.xp += n;
    this.state.stats.xpGained += n;
    while (this.p.xp >= xpForLevel(this.p.level)) {
      this.p.xp -= xpForLevel(this.p.level);
      this.p.level++;
      const s = statsForLevel(this.p.level);
      this.p.maxHp = s.maxHp;
      this.p.maxMp = s.maxMp;
      this.p.baseAtk = s.atk;
      this.p.baseDef = s.def;
      this.p.hp = Math.min(this.p.maxHp, this.p.hp + 6);
      this.say(`레벨이 올랐다! 이제 Lv.${this.p.level}.`, 'crit');
      for (const id of Object.keys(SKILLS) as SkillId[])
        if (SKILLS[id].learn === this.p.level) this.say(`새 능력 ${eul(SKILLS[id].name)} 배웠다.`, 'good');
      this.fx.push({ x: this.p.x, y: this.p.y, text: 'LEVEL UP', color: '#ffd23f' });
    }
  }

  private hurtPlayer(dmg: number, cause: string) {
    if (this.p.shieldUntil > this.state.turn) dmg = Math.ceil(dmg / 2);
    this.p.hp -= dmg;
    this.fx.push({ x: this.p.x, y: this.p.y, text: `-${dmg}`, color: '#ff6a6a' });
    if (this.p.hp <= 0 && !this.state.dead) {
      this.p.hp = 0;
      this.state.dead = { cause, depth: this.lv.depth, turn: this.state.turn };
      this.say(`당신은 쓰러졌다… 지하 ${this.lv.depth}층.`, 'hurt');
    }
  }

  private monsterAttack(m: Monster) {
    const md = MONSTERS[m.kind];
    const hitChance = 0.75 - this.def() * 0.02;
    if (!this.rng.chance(hitChance)) {
      this.say(`${md.name}의 공격을 피했다.`, 'sys');
      return;
    }
    const dmg = Math.max(1, md.atk + this.rng.int(-1, 1) - this.def());
    const shown = this.p.shieldUntil > this.state.turn ? Math.ceil(dmg / 2) : dmg;
    this.say(`${md.name}의 공격! ${shown}의 피해.`, 'hurt');
    this.hurtPlayer(dmg, md.name);
  }

  // ───────── 턴 끝: 괴물이 움직이고 시간이 흐른다 ─────────

  private endTurn() {
    if (this.state.dead) return this.finish();
    this.state.turn++;
    const turn = this.state.turn;
    this.updateFov();

    for (const m of [...this.lv.monsters]) {
      if (this.state.dead) break;
      if (!this.lv.monsters.includes(m)) continue;
      this.monsterAct(m);
    }

    // 생존 수치
    const p = this.p;
    p.hunger = Math.max(0, p.hunger - 1);
    if (turn % 2 === 0) p.thirst = Math.max(0, p.thirst - 1);
    if (p.hunger === 150) this.say('배가 고프다. 뭔가 먹어야 한다.', 'hurt');
    if (p.thirst === 150) this.say('목이 탄다. 물을 찾아야 한다.', 'hurt');
    if (p.hunger === 0 && turn % 5 === 0) {
      this.say('굶주림에 힘이 빠진다.', 'hurt');
      this.hurtPlayer(1, '굶주림');
    }
    if (p.thirst === 0 && turn % 4 === 0) {
      this.say('목이 말라 정신이 흐려진다.', 'hurt');
      this.hurtPlayer(1, '갈증');
    }
    if (p.poison > 0 && !this.state.dead) {
      p.poison--;
      this.hurtPlayer(1, '독');
      if (p.poison === 0) this.say('독이 다 빠졌다.', 'good');
    }
    if (turn % 4 === 0) p.mp = Math.min(p.maxMp, p.mp + 1);
    if (turn % 8 === 0 && p.hunger > 0 && p.thirst > 0 && p.poison === 0) p.hp = Math.min(p.maxHp, p.hp + 1);
    if (p.torchUntil === turn) this.say('횃불이 다 타 버렸다. 주위가 어두워졌다.', 'sys');
    if (p.shieldUntil === turn) this.say('방패를 내렸다.', 'sys');

    this.updateFov();
    this.finish();
  }

  private finish() {
    this.state.rngState = this.rng.state;
  }

  private monsterAct(m: Monster) {
    const md = MONSTERS[m.kind];
    const seen = this.isVisible(m.x, m.y);
    if (!m.awake) {
      if (seen && this.rng.chance(dist(m, this.p) <= 3 ? 0.6 : 0.25)) {
        m.awake = true;
        if (seen) this.say(`${iga(md.name)} 당신을 알아챘다!`, 'hurt');
      }
      return;
    }
    if (m.stunnedUntil > this.state.turn) return;
    const d = dist(m, this.p);
    // 주술사: 3칸 안에서 보이면 멀리서 저주를 쏜다
    if (m.kind === 'goblinShaman' && seen && d <= 3 && d > 1 && this.rng.chance(0.5)) {
      this.say('고블린 주술사가 저주의 화살을 쏜다!', 'hurt');
      this.monsterAttack(m);
      return;
    }
    if (md.erratic && this.rng.chance(md.erratic)) {
      this.randomStep(m);
      return;
    }
    if (d === 1 && canStep(this.lv, m.x, m.y, this.p.x - m.x, this.p.y - m.y)) {
      this.monsterAttack(m);
      return;
    }
    if (d > 12) return;
    const blocked = this.monsterCells();
    blocked.delete(idx(this.lv, m.x, m.y));
    const path = findPath(this.lv, m, this.p, { blocked, maxLen: 16 });
    if (path && path.length) {
      const step = path[0];
      if (step.x === this.p.x && step.y === this.p.y) this.monsterAttack(m);
      else if (!this.monsterAt(step.x, step.y)) {
        m.x = step.x;
        m.y = step.y;
      }
    } else this.randomStep(m);
  }

  private randomStep(m: Monster) {
    const dirs = this.rng.shuffle([...DIRS]);
    for (const dd of dirs) {
      const nx = m.x + dd.x;
      const ny = m.y + dd.y;
      if (nx === this.p.x && ny === this.p.y) {
        this.monsterAttack(m);
        return;
      }
      if (canStep(this.lv, m.x, m.y, dd.x, dd.y) && !this.monsterAt(nx, ny)) {
        m.x = nx;
        m.y = ny;
        return;
      }
    }
  }

  private randomFloor(): Pos | null {
    for (let k = 0; k < 500; k++) {
      const x = this.rng.int(1, this.lv.w - 2);
      const y = this.rng.int(1, this.lv.h - 2);
      const t = tileAt(this.lv, x, y);
      if ((t === Tile.Floor || t === Tile.Corridor) && !this.monsterAt(x, y)) return { x, y };
    }
    return null;
  }

  // ───────── 눌러서 이동 ─────────

  /** 이미 본 칸만 지나 목적지까지 가는 길 */
  pathTo(to: Pos): Pos[] | null {
    if (!walkable(tileAt(this.lv, to.x, to.y)) || !this.lv.seen[idx(this.lv, to.x, to.y)]) return null;
    const blocked = new Set(this.visibleMonsters().map((m) => idx(this.lv, m.x, m.y)));
    return findPath(this.lv, this.p, to, { known: this.lv.seen, blocked });
  }
}

export function dist(a: Pos, b: Pos): number {
  return Math.max(Math.abs(a.x - b.x), Math.abs(a.y - b.y));
}
