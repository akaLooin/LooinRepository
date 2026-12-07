import { ITEMS, MONSTERS, SKILLS, SKILL_ORDER, xpForLevel } from '../core/data';
import { eul, iga } from '../core/josa';
import { Game, dist, newGame } from '../core/game';
import { idx, tileAt } from '../core/map';
import { loadMeta, loadRun, saveMeta, saveRun, settleRun, type Meta, type RunRecord } from '../core/save';
import { Tile, type ItemKind, type LogLine, type Monster, type Pos, type SkillId } from '../core/types';
import { LOBBY_SCENE } from './lobbyScene';
import { MapView } from './render';
import { spriteKeyForItem } from './sprites';

type Screen = 'lobby' | 'game' | 'death' | 'records';

const use = (key: string, size: number, style = '') =>
  `<svg width="${size}" height="${size}" viewBox="0 0 12 12" shape-rendering="crispEdges" aria-hidden="true" style="${style}"><use href="#s-${key}"/></svg>`;
const icon = (key: string, size: number) => `<svg width="${size}" height="${size}" viewBox="0 0 24 24" aria-hidden="true"><use href="#k-${key}"/></svg>`;
const fmt = (n: number) => n.toLocaleString('ko-KR');
const esc = (s: string) => s.replace(/[&<>"]/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' })[c]!);

const QUICK: ItemKind[] = ['potionHeal', 'bread', 'torch', 'potionMana'];
const STEP_MS = 110;

export class App {
  private screen: Screen = 'lobby';
  private meta: Meta = loadMeta();
  private game: Game | null = null;
  private map: MapView | null = null;
  private lastRecord: RunRecord | null = null;
  private ui = {
    ascii: false,
    skills: false,
    bag: false,
    bagSel: 0,
    log: false,
    menu: false,
    help: false,
    toast: '',
    path: [] as Pos[],
    chase: null as number | null,
    targetId: null as number | null,
    recOpen: null as number | null,
    recTab: 0
  };
  private autoTimer = 0;
  private toastTimer = 0;

  constructor(private root: HTMLElement) {
    root.addEventListener('click', (e) => this.onClick(e));
    window.addEventListener('keydown', (e) => this.onKey(e));
    window.addEventListener('resize', () => this.fitScene());
    this.show('lobby');
  }

  // ───────── 화면 전환 ─────────

  private show(s: Screen) {
    this.stopAuto();
    this.screen = s;
    this.map = null;
    if (s === 'lobby') this.root.innerHTML = this.lobbyHtml();
    else if (s === 'records') this.root.innerHTML = this.recordsHtml();
    else if (s === 'death') this.root.innerHTML = this.deathHtml();
    else {
      this.root.innerHTML = this.gameShellHtml();
      const host = this.root.querySelector<HTMLElement>('.map-wrap')!;
      this.map = new MapView(host);
      this.map.canvas.addEventListener('click', (e) => this.onMapTap(e));
      this.refresh();
    }
    this.fitScene();
  }

  /** 384px짜리 도서관 장면을 좁은 화면에 맞게 줄인다 */
  private fitScene() {
    const box = this.root.querySelector<HTMLElement>('.scene-fit');
    if (!box) return;
    const sc = Math.min(1, (box.parentElement!.clientWidth - 0) / 384);
    box.style.transform = `scale(${sc})`;
    box.parentElement!.style.height = 260 * sc + 'px';
  }

  private startRun(fresh: boolean) {
    const saved = fresh ? null : loadRun();
    const state = saved ?? newGame((Date.now() ^ (Math.random() * 1e9)) >>> 0, this.meta.hero);
    this.game = new Game(state);
    this.ui = { ...this.ui, skills: false, bag: false, log: false, menu: false, path: [], chase: null, targetId: null, toast: '' };
    saveRun(state);
    this.show('game');
    if (!saved) this.toast('지하 1층 · 내가 움직일 때만 시간이 흘러요');
  }

  // ───────── 입력 ─────────

  private onClick(e: Event) {
    const el = (e.target as Element).closest<HTMLElement>('[data-act]');
    if (!el || el.hasAttribute('disabled')) return;
    const a = el.dataset.act!;
    const g = this.game;
    switch (a) {
      case 'start':
        return this.startRun(false);
      case 'start-new':
        saveRun(null);
        return this.startRun(true);
      case 'nav-lobby':
        return this.show('lobby');
      case 'nav-records':
        return this.show('records');
      case 'soon':
        return this.toast(el.dataset.msg ?? '준비 중이에요');
      case 'rec-toggle': {
        const no = Number(el.dataset.no);
        this.ui.recOpen = this.ui.recOpen === no ? null : no;
        return this.show('records');
      }
      case 'rec-tab':
        this.ui.recTab = Number(el.dataset.i);
        return this.show('records');
      case 'death-home':
        return this.show('lobby');
    }
    if (!g) return;
    switch (a) {
      case 'move':
        this.stopAuto();
        return this.act(() => g.move(Number(el.dataset.dx), Number(el.dataset.dy)));
      case 'wait':
        this.stopAuto();
        return this.act(() => g.wait());
      case 'context':
        return this.contextAction();
      case 'look':
        return this.look();
      case 'attack':
        return this.attack();
      case 'skills':
        this.ui.skills = !this.ui.skills;
        return this.refresh();
      case 'skill': {
        const id = el.dataset.id as SkillId;
        this.ui.skills = false;
        const ok = this.act(() => g.useSkill(id, this.target()));
        if (ok) this.toast(`${SKILLS[id].name}!`);
        return;
      }
      case 'quick': {
        const kind = el.dataset.kind as ItemKind;
        const i = g.p.inv.findIndex((it) => it.kind === kind);
        if (i < 0) return this.toast(`${iga(ITEMS[kind].name)} 없어요`);
        return this.act(() => g.useItem(i));
      }
      case 'bag':
        this.ui.bag = true;
        this.ui.bagSel = 0;
        return this.refresh();
      case 'bag-sel':
        this.ui.bagSel = Number(el.dataset.i);
        return this.refresh();
      case 'item-use': {
        const i = Number(el.dataset.i);
        this.act(() => g.useItem(i));
        this.ui.bagSel = Math.min(this.ui.bagSel, Math.max(0, g.p.inv.length - 1));
        return this.refresh();
      }
      case 'item-drop': {
        const i = Number(el.dataset.i);
        this.act(() => g.dropItem(i));
        this.ui.bagSel = Math.min(this.ui.bagSel, Math.max(0, g.p.inv.length - 1));
        return this.refresh();
      }
      case 'log':
        this.ui.log = true;
        return this.refresh();
      case 'menu':
        this.ui.menu = true;
        return this.refresh();
      case 'help':
        this.ui.help = true;
        this.ui.menu = false;
        return this.refresh();
      case 'close':
        this.ui.bag = this.ui.log = this.ui.menu = this.ui.help = this.ui.skills = false;
        return this.refresh();
      case 'ascii':
        this.ui.ascii = el.dataset.on === '1';
        return this.refresh();
      case 'cancel-path':
        this.stopAuto();
        return this.refresh();
      case 'give-up':
        if (!g.state.dead) {
          g.state.dead = { cause: '스스로 도서관으로 돌아감', depth: g.lv.depth, turn: g.state.turn };
          g.say('원정을 멈추고 차원의 문으로 돌아섰다.', 'sys');
        }
        return this.afterAction();
    }
  }

  private onKey(e: KeyboardEvent) {
    if (this.screen !== 'game' || !this.game) return;
    const k = e.key;
    const dirs: Record<string, [number, number]> = {
      ArrowUp: [0, -1], ArrowDown: [0, 1], ArrowLeft: [-1, 0], ArrowRight: [1, 0],
      k: [0, -1], j: [0, 1], h: [-1, 0], l: [1, 0], y: [-1, -1], u: [1, -1], b: [-1, 1], n: [1, 1],
      '8': [0, -1], '2': [0, 1], '4': [-1, 0], '6': [1, 0], '7': [-1, -1], '9': [1, -1], '1': [-1, 1], '3': [1, 1]
    };
    if (k === 'Escape') {
      this.ui.bag = this.ui.log = this.ui.menu = this.ui.help = this.ui.skills = false;
      this.stopAuto();
      return this.refresh();
    }
    if (this.ui.bag || this.ui.log || this.ui.menu || this.ui.help) return;
    const g = this.game;
    if (dirs[k]) {
      e.preventDefault();
      this.stopAuto();
      const [dx, dy] = dirs[k];
      this.act(() => g.move(dx, dy));
    } else if (k === '.' || k === '5' || k === 's') this.act(() => g.wait());
    else if (k === 'g' || k === ',') this.contextAction();
    else if (k === '>') this.act(() => g.descend());
    else if (k === 'i') {
      this.ui.bag = true;
      this.refresh();
    } else if (k === 'a' || k === 'f') this.attack();
    else if (k === 'z') {
      this.ui.skills = !this.ui.skills;
      this.refresh();
    } else if (k === 'x') this.look();
  }

  private onMapTap(e: MouseEvent) {
    const g = this.game;
    if (!g || !this.map || g.state.dead) return;
    const t = this.map.tileFromClient(e.clientX, e.clientY);
    if (t.x === g.p.x && t.y === g.p.y) {
      if (this.ui.path.length) this.stopAuto();
      else this.contextAction();
      return this.refresh();
    }
    const m = g.monsterAt(t.x, t.y);
    if (m && g.isVisible(m.x, m.y)) {
      this.ui.targetId = m.id;
      if (dist(m, g.p) === 1) {
        this.stopAuto();
        return this.act(() => g.move(m.x - g.p.x, m.y - g.p.y));
      }
      this.ui.chase = m.id;
      this.startAuto(m);
      return;
    }
    if (!g.lv.seen[idx(g.lv, t.x, t.y)]) return this.toast('가 본 적 없는 곳으로는 길을 그릴 수 없어요');
    const path = g.pathTo(t);
    if (!path || !path.length) return this.toast('그곳으로 가는 길이 없어요');
    this.ui.chase = null;
    this.startAuto(t);
  }

  // ───────── 눌러서 이동: 한 칸씩 자동으로 걷는다 ─────────

  private startAuto(to: Pos) {
    const g = this.game!;
    this.stopAuto();
    const seenAtStart = new Set(g.visibleMonsters().map((m) => m.id));
    const hpAtStart = g.p.hp;
    const plan = () => {
      if (this.ui.chase !== null) {
        const m = g.lv.monsters.find((o) => o.id === this.ui.chase);
        if (!m || !g.isVisible(m.x, m.y)) return null;
        return g.pathTo(m) ?? null;
      }
      return g.pathTo(to);
    };
    this.ui.path = plan() ?? [];
    this.refresh();
    const step = () => {
      this.autoTimer = 0;
      const path = plan();
      if (!path || !path.length) return this.stopAuto(true);
      const next = path[0];
      const m = g.monsterAt(next.x, next.y);
      if (m && this.ui.chase === null) return this.stopAuto(true);
      const ok = this.act(() => g.move(next.x - g.p.x, next.y - g.p.y));
      if (!ok || g.state.dead) return this.stopAuto(true);
      if (m) return this.stopAuto(true); // 쫓던 적을 한 대 쳤으면 멈춘다
      const fresh = g.visibleMonsters().filter((o) => !seenAtStart.has(o.id));
      if (fresh.length) {
        this.toast(`${iga(MONSTERS[fresh[0].kind].name)} 보여서 멈췄어요`);
        this.ui.targetId = fresh[0].id;
        return this.stopAuto(true);
      }
      if (g.p.hp < hpAtStart) {
        this.toast('공격받아서 멈췄어요');
        return this.stopAuto(true);
      }
      const rest = plan();
      this.ui.path = rest ?? [];
      if (!rest || !rest.length) return this.stopAuto(true);
      this.refresh();
      this.autoTimer = window.setTimeout(step, STEP_MS);
    };
    this.autoTimer = window.setTimeout(step, STEP_MS);
  }

  private stopAuto(redraw = false) {
    if (this.autoTimer) clearTimeout(this.autoTimer);
    this.autoTimer = 0;
    this.ui.path = [];
    this.ui.chase = null;
    if (redraw) this.refresh();
  }

  // ───────── 행동 ─────────

  /** 게임 행동 하나를 실행하고 화면·저장을 갱신한다 */
  private act(fn: () => boolean): boolean {
    const g = this.game;
    if (!g || g.state.dead) return false;
    const ok = fn();
    this.afterAction();
    return ok;
  }

  private afterAction() {
    const g = this.game!;
    if (g.fx.length) {
      this.map?.addFx(g.fx);
      g.fx = [];
    }
    const t = this.target();
    if (t && !g.isVisible(t.x, t.y)) this.ui.targetId = null;
    if (g.state.dead) {
      this.stopAuto();
      saveRun(null);
      this.lastRecord = settleRun(this.meta, g.state);
      saveMeta(this.meta);
      this.refresh();
      window.setTimeout(() => this.show('death'), 900);
      return;
    }
    saveRun(g.state);
    this.refresh();
  }

  private target(): Monster | null {
    const g = this.game;
    if (!g) return null;
    const chosen = g.lv.monsters.find((m) => m.id === this.ui.targetId && g.isVisible(m.x, m.y));
    return chosen ?? g.nearestTarget();
  }

  private attack() {
    const g = this.game!;
    this.stopAuto();
    const t = this.target();
    if (!t) return this.toast('보이는 적이 없어요');
    this.ui.targetId = t.id;
    if (dist(t, g.p) === 1) {
      const ok = this.act(() => g.move(t.x - g.p.x, t.y - g.p.y));
      if (!ok) this.toast('문틀에서는 대각선으로 공격할 수 없어요');
      return;
    }
    const path = g.pathTo(t);
    if (!path || !path.length) return this.toast('대상에게 가는 길이 없어요');
    this.act(() => g.move(path[0].x - g.p.x, path[0].y - g.p.y));
  }

  private contextAction() {
    const g = this.game!;
    this.stopAuto();
    if (g.itemsHere().length) return void this.act(() => g.pickup());
    const t = g.hereTile();
    if (t === Tile.Stairs) return void this.act(() => g.descend());
    if (t === Tile.Water) return void this.act(() => g.drink());
    this.toast('여기에는 할 일이 없어요');
  }

  private look() {
    const g = this.game!;
    const t = this.target();
    if (t) {
      const md = MONSTERS[t.kind];
      const r = t.hp / t.maxHp;
      const state = r > 0.75 ? '멀쩡하다' : r > 0.4 ? '다쳤다' : '비틀거린다';
      g.say(`${md.name}: ${t.awake ? '당신을 노려본다' : '잠들어 있다'}. ${state}. (공격 ${md.atk}, 방어 ${md.def})`, 'sys');
    } else {
      const items = g.visibleMonsters().length ? '' : '주위에 적은 보이지 않는다.';
      const here = g.itemsHere().map((i) => g.describeItem(g.lv.items[i].item));
      g.say(here.length ? `발밑: ${here.join(', ')}.` : items || '조용하다.', 'sys');
    }
    this.refresh();
  }

  private toast(msg: string) {
    this.ui.toast = msg;
    clearTimeout(this.toastTimer);
    this.toastTimer = window.setTimeout(() => {
      this.ui.toast = '';
      if (this.screen === 'game') this.refresh();
      else this.root.querySelector('.toast')?.remove();
    }, 1700);
    if (this.screen === 'game') this.refresh();
    else {
      this.root.querySelector('.toast')?.remove();
      this.root.querySelector('.screen')?.insertAdjacentHTML('beforeend', `<div class="toast pop"><span>${esc(msg)}</span></div>`);
    }
  }

  // ───────── 게임 화면 ─────────

  private refresh() {
    if (this.screen !== 'game' || !this.game) return;
    const g = this.game;
    const set = (sel: string, html: string) => {
      const el = this.root.querySelector(sel);
      if (el && el.innerHTML !== html) el.innerHTML = html;
    };
    set('.hud-top', this.hudTopHtml());
    set('.chips', this.chipsHtml());
    set('.map-ov', this.mapOverlayHtml());
    set('.logline', this.loglineHtml());
    set('.quick', this.quickHtml());
    set('.act', this.actHtml());
    set('.sheets', this.sheetsHtml());
    this.map?.draw(g, { ascii: this.ui.ascii, path: this.ui.path, targetId: this.target()?.id ?? null });
  }

  private gameShellHtml(): string {
    const pad = (dx: number, dy: number, label: string, big: boolean) => {
      const tri = big
        ? ({ '0,-1': 'M9 3l7 10H2z', '0,1': 'M9 15L2 5h14z', '-1,0': 'M3 9l10-7v14z', '1,0': 'M15 9L5 16V2z' } as Record<string, string>)[`${dx},${dy}`]
        : null;
      const small = ({ '-1,-1': 'M1 1h9L1 10z', '1,-1': 'M11 1H2l9 9z', '-1,1': 'M1 11h9L1 2z', '1,1': 'M11 11H2l9-9z' } as Record<string, string>)[`${dx},${dy}`];
      return `<button class="pad" data-act="move" data-dx="${dx}" data-dy="${dy}" aria-label="${label}">${
        big ? `<svg width="18" height="18" viewBox="0 0 18 18" aria-hidden="true"><path d="${tri}" fill="#c9c0d6"/></svg>` : `<svg width="12" height="12" viewBox="0 0 12 12" aria-hidden="true"><path d="${small}" fill="#6f667c"/></svg>`
      }</button>`;
    };
    return `<div class="screen game">
      <div class="hud-top"></div>
      <div class="chips"></div>
      <div class="map-wrap"><div class="map-ov"></div></div>
      <button class="logline" data-act="log"></button>
      <div class="quick"></div>
      <div class="dpad">
        ${pad(-1, -1, '왼쪽 위로 이동', false)}${pad(0, -1, '위로 이동', true)}${pad(1, -1, '오른쪽 위로 이동', false)}
        ${pad(-1, 0, '왼쪽으로 이동', true)}<button class="pad rest" data-act="wait" aria-label="한 턴 쉬기">쉬기</button>${pad(1, 0, '오른쪽으로 이동', true)}
        ${pad(-1, 1, '왼쪽 아래로 이동', false)}${pad(0, 1, '아래로 이동', true)}${pad(1, 1, '오른쪽 아래로 이동', false)}
      </div>
      <div class="act"></div>
      <div class="sheets"></div>
    </div>`;
  }

  private hudTopHtml(): string {
    const p = this.game!.p;
    const g = this.game!;
    const xpNeed = xpForLevel(p.level);
    return `<div class="avatar">${use('hero', 36)}<span class="lvl">${p.level}</span></div>
      <div class="bars">
        <div class="name-row"><span class="nm">${esc(p.name)} <small>전사</small></span><span class="hpnum">${p.hp} / ${p.maxHp}</span></div>
        <div class="bar hp"><i style="width:${(100 * p.hp) / p.maxHp}%"></i></div>
        <div class="bar mp"><i style="width:${(100 * p.mp) / p.maxMp}%"></i></div>
        <div class="bar xp" title="경험치"><i style="width:${(100 * p.xp) / xpNeed}%"></i></div>
      </div>
      <div class="floor"><b>지하 ${g.lv.depth}층</b><span class="mode-solo">솔로 · 턴 ${fmt(g.state.turn)}</span></div>
      <button class="icon-btn" data-act="menu" aria-label="메뉴"><svg width="20" height="20" viewBox="0 0 20 20" fill="none" stroke="#e8e2f0" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M3 5h14M3 10h14M3 15h14"/></svg></button>`;
  }

  private chipsHtml(): string {
    const p = this.game!.p;
    const g = this.game!;
    const meter = (label: string, v: number, color: string, bg: string) =>
      `<div class="chip"><span style="color:${color}">${label}</span><div class="mini" style="background:${bg}"><i style="width:${v / 10}%;background:${color}"></i></div></div>`;
    let out = meter('허기', p.hunger, p.hunger < 150 ? '#ff6a6a' : '#f0a05a', '#2a1d10') + meter('갈증', p.thirst, p.thirst < 150 ? '#ff6a6a' : '#4ac0d8', '#10222a');
    if (p.poison) out += `<div class="chip bad">독 ${p.poison}</div>`;
    if (p.torchUntil > g.state.turn) out += `<div class="chip warm">횃불 ${p.torchUntil - g.state.turn}</div>`;
    if (p.shieldUntil > g.state.turn) out += `<div class="chip cool">방패 ${p.shieldUntil - g.state.turn}</div>`;
    return out;
  }

  private mapOverlayHtml(): string {
    const g = this.game!;
    let out = `<div class="turn-chip"><span class="dot"></span>지하 ${g.lv.depth}층 · 턴 ${fmt(g.state.turn)} · 내 차례</div>
      <div class="seg-box"><button class="seg ${this.ui.ascii ? '' : 'on'}" data-act="ascii" data-on="0">픽셀</button><button class="seg ${this.ui.ascii ? 'on' : ''}" data-act="ascii" data-on="1">ASCII</button></div>`;
    if (this.ui.path.length) {
      const d = this.ui.path[this.ui.path.length - 1];
      const m = g.monsterAt(d.x, d.y);
      const it = g.lv.items.find((o) => o.x === d.x && o.y === d.y);
      const name = m ? MONSTERS[m.kind].name : it ? g.itemName(it.item.kind) : tileAt(g.lv, d.x, d.y) === Tile.Stairs ? '계단' : '고른 곳';
      out += `<div class="dest-chip"><span>${esc(name)}까지 ${this.ui.path.length}칸 · 한 칸에 1턴씩</span><button data-act="cancel-path">멈추기</button></div>`;
    }
    if (this.ui.toast) out += `<div class="toast pop"><span>${esc(this.ui.toast)}</span></div>`;
    if (g.state.dead) out += `<div class="dead-veil"><b>쓰러졌다</b></div>`;
    return out;
  }

  private loglineHtml(): string {
    const lines = this.game!.state.log.slice(-2);
    return `<div class="ll">${lines.map((l) => `<div class="lg-${l.k}">${esc(l.t)}</div>`).join('')}</div><svg width="16" height="16" viewBox="0 0 16 16" fill="none" stroke="#8a8197" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M6 3l5 5-5 5"/></svg>`;
  }

  private quickHtml(): string {
    const g = this.game!;
    const slots = QUICK.map((k) => {
      const it = g.p.inv.find((i) => i.kind === k);
      return `<button class="slot ${it ? '' : 'empty'}" data-act="quick" data-kind="${k}" aria-label="${ITEMS[k].name} ${it?.qty ?? 0}개">${use(spriteKeyForItem(k), 30)}<span class="cnt">${it?.qty ?? 0}</span></button>`;
    }).join('');
    return `${slots}<button class="bag-btn" data-act="bag"><svg width="18" height="18" viewBox="0 0 20 20" fill="none" stroke="#ffd27a" stroke-width="2" stroke-linejoin="round" aria-hidden="true"><path d="M4 7h12l-1 10H5z"/><path d="M7 7V5a3 3 0 016 0v2"/></svg>가방<small>${g.p.inv.length}/14</small></button>`;
  }

  private actHtml(): string {
    const g = this.game!;
    const t = this.target();
    let ctx = { label: '줍기', icon: '<path d="M10 3v9M6 8l4 4 4-4M4 16h12"/>', on: false };
    if (g.itemsHere().length) ctx = { ...ctx, on: true };
    else if (g.hereTile() === Tile.Stairs) ctx = { label: '내려가기', icon: '<path d="M4 4h4v4h4v4h4v4"/>', on: true };
    else if (g.hereTile() === Tile.Water) ctx = { label: '마시기', icon: '<path d="M10 3c3 4 5 7 5 9a5 5 0 01-10 0c0-2 2-5 5-9z"/>', on: true };
    return `<svg class="arc" width="184" height="156" viewBox="0 0 184 156" fill="none" aria-hidden="true"><path d="M62.7 118.6 A76 76 0 0 1 148.6 32.7" stroke="#2e2836" stroke-width="58" stroke-linecap="round"/><path d="M62.7 118.6 A76 76 0 0 1 148.6 32.7" stroke="#16131a" stroke-width="56" stroke-linecap="round"/><circle cx="138" cy="108" r="51" fill="#16131a" stroke="#2e2836"/></svg>
      <button class="rb ring ${ctx.on ? 'hot' : ''}" data-act="context" style="left:39px;top:85px;width:46px;height:46px" aria-label="${ctx.label}"><svg width="16" height="16" viewBox="0 0 20 20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${ctx.icon}</svg><span>${ctx.label}</span></button>
      <button class="rb ring abil ${this.ui.skills ? 'on' : ''}" data-act="skills" style="left:59px;top:29px;width:50px;height:50px" aria-label="능력 목록 열기">${icon('spin', 18)}<span>능력</span></button>
      <button class="rb ring" data-act="look" style="left:115px;top:9px;width:46px;height:46px" aria-label="살펴보기"><svg width="16" height="16" viewBox="0 0 20 20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" aria-hidden="true"><circle cx="9" cy="9" r="5"/><path d="M13 13l4 4"/></svg><span>살펴보기</span></button>
      <button class="attack ${t ? '' : 'idle'}" data-act="attack" aria-label="${t ? MONSTERS[t.kind].name + ' 공격' : '공격'}">${use('longsword', 26)}공격<small>${t ? esc(MONSTERS[t.kind].name) : '대상 없음'}</small></button>`;
  }

  private sheetsHtml(): string {
    const g = this.game!;
    let out = '';
    if (this.ui.skills) {
      const cells = SKILL_ORDER.map((id) => {
        const s = SKILLS[id];
        const st = g.skillState(id);
        const locked = g.p.level < s.learn;
        return `<button class="sk ${st.ok ? '' : 'off'}" ${st.ok ? `data-act="skill" data-id="${id}"` : 'disabled'} aria-label="${s.name}, 마나 ${s.mp}${st.ok ? '' : ', ' + st.why}">${icon(locked ? 'lock' : s.icon, 22)}<span class="skn">${s.name}</span><span class="skc">${locked ? st.why : '마나 ' + s.mp}</span>${!st.ok && !locked ? `<span class="skcd">${st.why}</span>` : ''}</button>`;
      }).join('');
      out += `<div class="skill-panel pop"><div class="sp-head"><b>능력 고르기</b><span>마나 ${g.p.mp} / ${g.p.maxMp}</span><button class="x" data-act="close" aria-label="닫기">${xIcon}</button></div><div class="sk-grid">${cells}</div><div class="mode-solo sp-note">솔로 모드: 고르는 동안 시간이 멈춰요 · 대상: ${this.target() ? MONSTERS[this.target()!.kind].name : '없음'}</div></div>`;
    }
    if (this.ui.bag) out += this.bagHtml();
    if (this.ui.log) out += this.logHtml();
    if (this.ui.menu)
      out += `<div class="veil" data-act="close"></div><div class="sheet menu pop"><div class="sh-head"><b>메뉴</b><button class="x" data-act="close" aria-label="닫기">${xIcon}</button></div>
        <button class="menu-item" data-act="help">조작법 보기</button>
        <button class="menu-item danger" data-act="give-up">원정을 멈추고 도서관으로 돌아가기<small>쓰러진 것과 똑같이 정산돼요</small></button></div>`;
    if (this.ui.help)
      out += `<div class="veil" data-act="close"></div><div class="sheet menu pop"><div class="sh-head"><b>조작법</b><button class="x" data-act="close" aria-label="닫기">${xIcon}</button></div><div class="help">
        <p><b>이동</b> 방향 패드로 한 칸씩, 또는 지도를 눌러 그곳까지 자동으로 걸어가요. 새 적이 보이면 멈춰요.</p>
        <p><b>공격</b> 적에게 부딪히거나 공격 버튼. 지도에서 적을 누르면 대상이 돼요.</p>
        <p><b>턴제</b> 내가 행동할 때만 1턴이 흘러요. 쉬기도 1턴이에요.</p>
        <p><b>생존</b> 허기는 빵·고기로, 갈증은 물웅덩이에서 마시기로 채워요.</p>
        <p><b>키보드</b> 방향키·hjklyubn 이동, . 쉬기, g 줍기/계단/마시기, a 공격, z 능력, i 가방, x 살펴보기</p></div></div>`;
    return out;
  }

  private bagHtml(): string {
    const g = this.game!;
    const p = g.p;
    const inv = p.inv;
    const sel = inv[this.ui.bagSel];
    const cells = Array.from({ length: 16 }, (_, i) => {
      const it = inv[i];
      if (!it) return `<div class="bcell empty"></div>`;
      return `<button class="bcell ${i === this.ui.bagSel ? 'on' : ''}" data-act="bag-sel" data-i="${i}" aria-label="${esc(g.describeItem(it))}">${use(spriteKeyForItem(it.kind), 32)}${it.qty > 1 ? `<span class="cnt">${it.qty}</span>` : ''}</button>`;
    }).join('');
    let detail = '<div class="bdetail muted">가방이 비어 있어요.</div>';
    if (sel) {
      const d = ITEMS[sel.kind];
      const verb = { drink: '마시기', eat: '먹기', light: '불 밝히기', read: '읽기', wield: '손에 쥐기', wear: '입기', none: '' }[d.use];
      const stat = d.atk ? `공격 ${p.baseAtk + (p.weapon ? ITEMS[p.weapon].atk ?? 0 : 0)} → ${p.baseAtk + d.atk}` : d.def ? `방어 ${g.def()} → ${p.baseDef + d.def}` : '';
      detail = `<div class="bdetail"><div class="bd-top">${use(spriteKeyForItem(sel.kind), 44)}<div><b>${esc(g.describeItem(sel))}</b>${stat ? `<span class="st">${stat}</span>` : ''}</div></div>
        <div class="bd-btns">${verb ? `<button class="btn gold" data-act="item-use" data-i="${this.ui.bagSel}">${verb}</button>` : ''}<button class="btn" data-act="item-drop" data-i="${this.ui.bagSel}">내려놓기</button></div></div>`;
    }
    return `<div class="veil" data-act="close"></div><div class="sheet bag pop">
      <div class="sh-head"><b>가방</b><span class="muted">${inv.length} / 14칸 · 금화 ${fmt(p.gold)}</span><button class="x" data-act="close" aria-label="닫기">${xIcon}</button></div>
      <div class="equip"><div>${use(p.weapon ? spriteKeyForItem(p.weapon) : 'dagger', 22)}<span>${p.weapon ? ITEMS[p.weapon].name : '맨손'}</span><b>공격 ${g.atk()}</b></div><div>${use(p.armor ? spriteKeyForItem(p.armor) : 'leather', 22, p.armor ? '' : 'opacity:.3')}<span>${p.armor ? ITEMS[p.armor].name : '갑옷 없음'}</span><b>방어 ${g.def()}</b></div></div>
      <div class="bgrid">${cells}</div>${detail}
      <div class="mode-solo sp-note">솔로 모드: 가방을 여는 동안 시간이 멈춰요</div></div>`;
  }

  private logHtml(): string {
    const log = this.game!.state.log.slice(-80);
    return `<div class="veil" data-act="close"></div><div class="sheet log pop"><div class="sh-head"><b>모험 기록</b><span class="muted">턴 ${fmt(this.game!.state.turn)}</span><button class="x" data-act="close" aria-label="닫기">${xIcon}</button></div>
      <div class="log-list">${log.map((l) => `<div class="lg-${l.k}"><i>${l.turn}</i>${esc(l.t)}</div>`).join('')}</div></div>`;
  }

  // ───────── 로비: 차원의 도서관 ─────────

  private lobbyHtml(): string {
    const m = this.meta;
    const h = m.hero;
    const saved = loadRun();
    const need = xpForLevel(h.level);
    return `<div class="screen lobby">
      <div class="lb-head"><div class="avatar">${use('hero', 36)}<span class="lvl">${h.level}</span></div>
        <div class="grow"><b>${esc(h.name)}</b> <small>전사</small><div class="muted sm">최고 기록 지하 ${m.best.depth || '-'}층</div></div>
        <div class="coin">${use('gold', 20)}${fmt(m.bank)}</div></div>
      <div class="scene-wrap"><div class="scene-fit">${LOBBY_SCENE}</div></div>
      <div class="tip"><span class="tag">사서</span>쓰러져도 괜찮아요. 당신의 이야기는 책이 되어 이 도서관으로 돌아와요.</div>
      <div class="sec"><b>원정 고르기</b><span class="muted sm">시작 층: 지하 1층</span></div>
      <div class="modes">
        <div class="mc on">${'<div class="mic">' + use('hero', 30) + '</div>'}<div class="grow"><div><b>솔로 원정</b> <span class="tg tg-tb">턴제</span></div><div class="muted sm">혼자 · 내가 움직일 때만 시간이 흘러요</div></div><span class="radio"></span></div>
        <button class="mc locked" data-act="soon" data-msg="파티 원정은 서버를 붙이는 다음 단계에서 열려요"><div class="mic">${use('ally', 30)}</div><div class="grow"><div><b>파티 원정</b> <span class="tg tg-rt">실시간</span></div><div class="muted sm">서버 연결 후 열려요</div></div><span class="lock">준비 중</span></button>
        <button class="mc locked" data-act="soon" data-msg="오늘의 도전도 서버를 붙인 뒤에 열려요"><div class="mic">${use('skeleton', 30)}</div><div class="grow"><div><b>오늘의 도전</b> <span class="tg tg-rt">실시간</span></div><div class="muted sm">서버 연결 후 열려요</div></div><span class="lock">준비 중</span></button>
      </div>
      <div class="hero-card"><div class="grow"><div class="sm"><b>Lv.${h.level}</b> <span class="muted">다음 레벨까지 ${need - h.xp}</span></div><div class="bar xp"><i style="width:${(100 * h.xp) / need}%"></i></div></div><div class="muted sm right">원정 ${m.runs.length}번<br>쓰러뜨린 적 ${fmt(m.totalKills)}</div></div>
      <div class="start-row">
        ${saved ? `<button class="btn ghost" data-act="start-new">새로 시작</button>` : ''}
        <button class="start" data-act="start"><b>${saved ? `이어하기 · 지하 ${saved.level.depth}층` : '차원의 문으로 들어가기'}</b><small>${saved ? `솔로 · 턴 ${fmt(saved.turn)}에서 멈춤` : '솔로 · 턴제 · 지하 1층부터'}</small></button>
      </div>
      ${this.navHtml('lobby')}
    </div>`;
  }

  private navHtml(on: string): string {
    const item = (id: string, label: string, path: string, act: string) =>
      `<button class="nav ${on === id ? 'on' : ''}" data-act="${act}" ${act === 'soon' ? `data-msg="${label}은(는) 다음 단계에서 열려요"` : ''}><svg width="22" height="22" viewBox="0 0 20 20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${path}</svg>${label}</button>`;
    return `<nav class="navbar">
      ${item('lobby', '로비', '<path d="M3 9l7-6 7 6v8H3z"/>', 'nav-lobby')}
      ${item('stash', '창고', '<path d="M3 6h14v11H3zM3 10h14M8 13h4"/>', 'soon')}
      ${item('shop', '상점', '<path d="M3 8l1-4h12l1 4M4 8v9h12V8M3 8h14"/>', 'soon')}
      ${item('friends', '친구', '<circle cx="7" cy="7" r="3"/><circle cx="14" cy="8" r="2.5"/><path d="M2 17c0-3 2-5 5-5s5 2 5 5M12 13c3 0 6 1 6 4"/>', 'soon')}
      ${item('records', '기록', '<path d="M5 17V9M10 17V4M15 17v-6"/>', 'nav-records')}
    </nav>`;
  }

  // ───────── 쓰러짐 ─────────

  private deathHtml(): string {
    const r = this.lastRecord;
    if (!r) return this.lobbyHtml();
    const gave = r.cause === '스스로 도서관으로 돌아감';
    return `<div class="screen death">
      <div class="dh"><div class="place">솔로 원정 · 지하 ${r.depth}층</div><div class="big ${gave ? 'calm' : ''}">${gave ? '귀환' : '쓰러졌다'}</div><div class="cause">${gave ? '스스로 원정을 멈추고 돌아왔다' : esc(causeText(r.cause))}</div></div>
      <div class="d-figure">${use('hero', 60, 'transform:rotate(-90deg);filter:grayscale(.8) brightness(.7)')}<div class="soul"></div></div>
      <div class="book">${bookSvg}<div>이번 원정은 한 권의 책으로 묶여<br><b>차원의 도서관</b> 서가에 꽂혔어요. <span class="muted">(기록 #${r.no})</span></div></div>
      <div class="dstats"><div><b class="gold-t">${r.depth}층</b><span>도달</span></div><div><b>${r.kills}</b><span>처치</span></div><div><b>${fmt(r.turns)}</b><span>턴</span></div><div><b>Lv.${r.level}</b><span>+${r.xpGained} 경험</span></div></div>
      <div class="kl"><div class="kc keep"><div class="kh">가지고 돌아온 것</div><div>금화 절반 <b>+${fmt(r.goldKept)}</b></div><div>경험치와 레벨</div><div>기록 한 권</div></div>
        <div class="kc lose"><div class="kh">던전에 두고 온 것</div><div>가방 속 물건</div><div>금화 절반 <b>${fmt(r.goldFound - r.goldKept)}</b></div><div>장비와 생존 상태</div></div></div>
      <div class="last">${r.lastLog.map((l) => `<div class="lg-${l.k}">${esc(l.t)}</div>`).join('')}</div>
      <button class="start violet" data-act="death-home"><b>차원의 도서관으로 돌아가기</b></button>
      <button class="btn ghost wide" data-act="nav-records">기록 자세히 보기</button>
    </div>`;
  }

  // ───────── 기록 ─────────

  private recordsHtml(): string {
    const m = this.meta;
    const runs = m.runs;
    const tabs = ['원정', '통계'].map((n, i) => `<button class="tab ${i === this.ui.recTab ? 'on' : ''}" data-act="rec-tab" data-i="${i}">${n}</button>`).join('');
    let body = '';
    if (this.ui.recTab === 0) {
      body = runs.length
        ? runs
            .map((r) => {
              const open = this.ui.recOpen === r.no;
              const depth = Array.from({ length: Math.max(10, r.depth) }, (_, i) => `<span class="dp ${i + 1 < r.depth ? 'on' : i + 1 === r.depth ? 'end' : ''}"></span>`).join('');
              return `<div class="run ${open ? 'open' : ''}"><button class="rh" data-act="rec-toggle" data-no="${r.no}"><div class="rbadge">${use('skeleton', 24)}</div><div class="grow"><div><b>지하 ${r.depth}층</b> <span class="tg tg-tb">솔로 · 턴제</span> <span class="muted xs">#${r.no} · ${ago(r.date)}</span></div><div class="e-dead">${esc(r.cause)}</div></div><span class="muted sm">${fmt(r.turns)}턴</span></button>
                ${open ? `<div class="rd"><div class="depth">${depth}</div><div class="ms3"><div><b>${r.kills}</b><span>처치</span></div><div><b>+${fmt(r.goldKept)}</b><span>남긴 금화</span></div><div><b>+${r.xpGained}</b><span>경험치</span></div></div><div class="last">${r.lastLog.map((l: LogLine) => `<div class="lg-${l.k}">${esc(l.t)}</div>`).join('')}</div></div>` : ''}</div>`;
            })
            .join('')
        : `<div class="empty-note">아직 서가가 비어 있어요.<br>첫 원정을 떠나 보세요.</div>`;
    } else {
      const causes = new Map<string, number>();
      runs.forEach((r) => causes.set(r.cause, (causes.get(r.cause) ?? 0) + 1));
      const top = [...causes.entries()].sort((a, b) => b[1] - a[1]).slice(0, 5);
      body = `<div class="card"><div class="ch">자주 쓰러진 이유</div>${top.length ? top.map(([c, n], i) => `<div class="li"><span class="rk">${i + 1}</span><span class="grow">${esc(c)}</span><b>${n}번</b></div>`).join('') : '<div class="muted sm">아직 기록이 없어요</div>'}</div>
        <div class="card"><div class="ch">모드별</div><div class="li"><span class="tg tg-tb">턴제</span><span class="grow">솔로 원정</span><b>${runs.length}번 · 최고 ${m.best.depth || 0}층</b></div><div class="li muted"><span class="tg tg-rt">실시간</span><span class="grow">파티 원정 · 오늘의 도전</span><b>준비 중</b></div></div>`;
    }
    return `<div class="screen records">
      <div class="lb-head"><button class="icon-btn" data-act="nav-lobby" aria-label="로비로 돌아가기"><svg width="18" height="18" viewBox="0 0 16 16" fill="none" stroke="#e8e2f0" stroke-width="2" stroke-linecap="round" aria-hidden="true"><path d="M10 3L5 8l5 5"/></svg></button><div class="grow"><b class="lg">기록</b><div class="muted sm">${esc(m.hero.name)} · 원정 ${runs.length}번</div></div></div>
      <div class="kpis"><div><b class="gold-t">${m.best.depth || 0}<small>층</small></b><span>최고 깊이</span></div><div><b>${fmt(m.best.turns)}</b><span>최장 턴</span></div><div><b>${fmt(m.totalKills)}</b><span>쓰러뜨린 적</span></div><div><b class="coin-t">${fmt(m.bank)}</b><span>맡긴 금화</span></div></div>
      <div class="tabs">${tabs}</div>
      <div class="rec-body">${body}</div>
      ${this.navHtml('records')}
    </div>`;
  }
}

const xIcon = '<svg width="14" height="14" viewBox="0 0 18 18" fill="none" stroke="#e8e2f0" stroke-width="2.4" stroke-linecap="round" aria-hidden="true"><path d="M4 4l10 10M14 4L4 14"/></svg>';
const bookSvg =
  '<svg class="float" width="40" height="32" viewBox="0 0 10 8" shape-rendering="crispEdges" aria-hidden="true"><rect x="0" y="1" width="4" height="6" fill="#7a4ad6"/><rect x="6" y="1" width="4" height="6" fill="#7a4ad6"/><rect x="1" y="2" width="3" height="4" fill="#f4ecd8"/><rect x="6" y="2" width="3" height="4" fill="#f4ecd8"/><rect x="4" y="2" width="2" height="5" fill="#3a2a10"/><rect x="2" y="3" width="2" height="1" fill="#8a7a6a"/><rect x="6" y="4" width="2" height="1" fill="#8a7a6a"/></svg>';

function causeText(cause: string): string {
  if (cause === '굶주림' || cause === '갈증' || cause === '독') return `${eul(cause)} 이기지 못했다`;
  if (cause.includes('함정')) return `${cause}에 당했다`;
  return `${cause}에게 쓰러졌다`;
}

function ago(iso: string): string {
  const s = (Date.now() - new Date(iso).getTime()) / 1000;
  if (s < 60) return '방금';
  if (s < 3600) return `${Math.floor(s / 60)}분 전`;
  if (s < 86400) return `${Math.floor(s / 3600)}시간 전`;
  return `${Math.floor(s / 86400)}일 전`;
}
