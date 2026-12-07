import {
  ITEMS, ItemId, METERS_PER_ROW, SURFACE_ROW, UPGRADES, UpgradeId, VIEW_H, biomeLabel, depthMeters,
  maxCargo, maxFuel, maxHull, stratumOf, upgradeCost,
} from '../game/config';
import { ControlMode, Settings } from '../game/settings';
import { ArrivalReport, GameState } from '../game/state';

export interface UiHandlers {
  onMain: () => void; // 오른쪽 큰 버튼 (기지 열기 · 엘리베이터 타기)
  onStart: (row: number) => void;
  onUpgrade: (id: UpgradeId) => void;
  onBuyItem: (id: ItemId) => void;
  onUseItem: (id: ItemId) => void;
  onSettings: (s: Settings) => void;
  onReset: () => void;
  onTouch: () => void; // 첫 터치에 소리를 켠다
  onClick: () => void;
}

export interface HudFlags {
  atStation: boolean;
  lowFuel: boolean;
}

interface Dir { x: number; y: number }

const DIRS: Record<string, Dir> = {
  up: { x: 0, y: -1 }, down: { x: 0, y: 1 }, left: { x: -1, y: 0 }, right: { x: 1, y: 0 },
};
const KEYS: Record<string, string> = {
  ArrowUp: 'up', ArrowDown: 'down', ArrowLeft: 'left', ArrowRight: 'right',
  w: 'up', s: 'down', a: 'left', d: 'right',
};
const ARROWS: Record<string, string> = {
  up: 'M10 3 L17 15 H3 Z', down: 'M10 17 L17 5 H3 Z', left: 'M3 10 L15 3 V17 Z', right: 'M17 10 L5 3 V17 Z',
};
const LABELS: Record<string, string> = { up: '부스터로 상승', down: '아래로 굴착', left: '왼쪽으로 이동 · 굴착', right: '오른쪽으로 이동 · 굴착' };
const CONTROLS: { id: ControlMode; name: string; desc: string }[] = [
  { id: 'dpad', name: '방향 패드', desc: '왼쪽 버튼 + 오른쪽 부스터' },
  { id: 'stick', name: '조이스틱', desc: '스틱을 위로 밀면 부스터' },
  { id: 'swipe', name: '스와이프', desc: '아무 곳이나 끌고 유지' },
];
const DEAD_ZONE = 14; // 이만큼은 끌어야 방향으로 친다
const KNOB_REACH = 38;

const fmt = (n: number) => Math.floor(n).toLocaleString('ko-KR');
const $ = <T extends HTMLElement>(root: ParentNode, sel: string) => root.querySelector(sel) as T;

// 화면 위에 얹는 HUD · 조작 · 기지 패널 · 설정. 게임 그림은 Phaser가, 글자와 버튼은 DOM이 맡는다.
export class Ui {
  private baseOpen = false;
  private settingsOpen = false;
  private root: HTMLElement;
  private keys = new Set<string>(); // 키보드로 누르고 있는 방향
  private pads = new Map<number, string>(); // 손가락마다 누르고 있는 버튼 (동시에 여러 개 가능)
  private dragVec: Dir = { x: 0, y: 0 }; // 조이스틱 · 스와이프
  private drag: { id: number; x: number; y: number } | null = null;
  private scale = 1;
  private last: GameState | null = null;
  private startRow = 0;
  private report = '';
  private resetArmed = false;

  constructor(private settings: Settings, private handlers: UiHandlers) {
    this.root = document.getElementById('ui')!;
    this.root.innerHTML = `
      <div id="zone" class="zone"><i class="stick-base"><b id="knob"></b></i></div>
      <div class="top">
        <div class="pn depth"><span class="h" id="depth">0m</span><span id="biome"></span></div>
        <div class="pn meters" id="meters">
          <label>연료<i class="bar"><b id="fuelBar" class="fuel"></b></i><span class="h" id="fuelTxt"></span></label>
          <label>화물<i class="bar"><b id="cargoBar" class="cargo"></b></i><span class="h" id="cargoTxt"></span></label>
          <label>선체<i class="bar short"><b id="hullBar" class="hull"></b></i></label>
        </div>
        <div class="tr">
          <div class="pn gold"><i class="coin"></i><span class="h" id="gold">0</span></div>
          <button id="gear" class="gear" aria-label="설정"><svg width="20" height="20" viewBox="0 0 20 20" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" aria-hidden="true"><circle cx="10" cy="10" r="3"/><path d="M10 1.5v3M10 15.5v3M1.5 10h3M15.5 10h3M4 4l2.1 2.1M13.9 13.9L16 16M16 4l-2.1 2.1M6.1 13.9L4 16"/></svg></button>
        </div>
      </div>
      <div class="dpad" id="dpad">
        ${['up', 'left', 'right', 'down'].map((d) => `<button class="k k-${d}" data-dir="${d}" aria-label="${LABELS[d]}"><svg width="20" height="20" viewBox="0 0 20 20" aria-hidden="true"><path d="${ARROWS[d]}" fill="currentColor"/></svg></button>`).join('')}
      </div>
      <div class="actions">
        ${ITEMS.map((i) => `<button class="it" data-use="${i.id}">${i.name}<br><span class="h" id="n-${i.id}">0</span>개</button>`).join('')}
        <button class="boost" data-dir="up" aria-label="부스터로 상승"><svg width="26" height="26" viewBox="0 0 26 26" aria-hidden="true"><path d="M13 2 L22 13 H16.5 V17 H9.5 V13 H4 Z" fill="currentColor"/><path d="M10 19.5 H16 L13 25 Z" fill="currentColor" opacity=".6"/></svg><small>부스터</small></button>
        <button id="main" class="ret h"><span id="mainLabel">기지</span><small id="mainSub"></small></button>
      </div>
      <div id="warn" class="warn h" hidden>연료 부족 · 올라가세요!</div>
      <div id="base" class="base" hidden></div>
      <div id="settings" class="base" hidden></div>
      <div id="rotate" class="rotate" hidden><span class="h">화면을 가로로 돌려 주세요</span></div>`;

    window.addEventListener('pointerdown', () => this.handlers.onTouch(), true);
    window.addEventListener('keydown', () => this.handlers.onTouch(), true);

    // 방향 패드 · 부스터 버튼 · 키보드. 왼손으로 좌우, 오른손으로 부스터를 동시에 누를 수 있다.
    this.root.querySelectorAll<HTMLElement>('[data-dir]').forEach((btn) => {
      btn.addEventListener('pointerdown', (e) => {
        e.preventDefault();
        this.pads.set(e.pointerId, btn.dataset.dir!);
        btn.classList.add('down');
      });
    });
    const lift = (e: PointerEvent) => {
      this.pads.delete(e.pointerId);
      const still = new Set(this.pads.values());
      this.root.querySelectorAll<HTMLElement>('[data-dir].down').forEach((b) => { if (!still.has(b.dataset.dir!)) b.classList.remove('down'); });
    };
    window.addEventListener('pointerup', lift);
    window.addEventListener('pointercancel', lift);
    window.addEventListener('blur', () => this.clearInput());
    window.addEventListener('keydown', (e) => {
      const d = KEYS[e.key] ?? (e.key === ' ' ? 'up' : undefined);
      if (d) { this.keys.add(d); e.preventDefault(); }
    });
    window.addEventListener('keyup', (e) => {
      const d = KEYS[e.key] ?? (e.key === ' ' ? 'up' : undefined);
      if (d) this.keys.delete(d);
    });
    this.root.addEventListener('contextmenu', (e) => e.preventDefault());

    // 조이스틱 · 스와이프: 누른 곳에서 끈 방향으로 움직이고, 떼면 멈춘다
    const zone = $(this.root, '#zone');
    zone.addEventListener('pointerdown', (e) => {
      if (this.settings.control === 'dpad') return;
      e.preventDefault();
      zone.setPointerCapture(e.pointerId);
      let ox = e.clientX;
      let oy = e.clientY;
      if (this.settings.control === 'stick') {
        const r = $(this.root, '.stick-base').getBoundingClientRect();
        ox = r.left + r.width / 2;
        oy = r.top + r.height / 2;
      }
      this.drag = { id: e.pointerId, x: ox, y: oy };
      this.moveDrag(e);
    });
    zone.addEventListener('pointermove', (e) => this.moveDrag(e));
    zone.addEventListener('pointerup', () => this.endDrag());
    zone.addEventListener('pointercancel', () => this.endDrag());

    this.root.querySelectorAll<HTMLElement>('[data-use]').forEach((btn) => {
      btn.addEventListener('click', () => this.handlers.onUseItem(btn.dataset.use as ItemId));
    });
    $(this.root, '#main').addEventListener('click', () => { this.handlers.onClick(); this.handlers.onMain(); });
    $(this.root, '#gear').addEventListener('click', () => { this.handlers.onClick(); this.openSettings(); });

    $(this.root, '#base').addEventListener('click', (e) => {
      const el = (e.target as HTMLElement).closest<HTMLElement>('[data-up],[data-buy],[data-row],[data-start]');
      if (!el) return;
      if (el.dataset.up) this.handlers.onUpgrade(el.dataset.up as UpgradeId);
      else if (el.dataset.buy) this.handlers.onBuyItem(el.dataset.buy as ItemId);
      else if (el.dataset.row) {
        this.handlers.onClick();
        this.startRow = Number(el.dataset.row);
        if (this.last) this.renderBase(this.last);
      } else this.handlers.onStart(this.startRow);
    });

    $(this.root, '#settings').addEventListener('click', (e) => {
      const el = (e.target as HTMLElement).closest<HTMLElement>('[data-control],[data-sound],[data-reset],[data-close]');
      if (!el) return;
      if (el.dataset.control) this.settings = { ...this.settings, control: el.dataset.control as ControlMode };
      else if (el.dataset.sound) this.settings = { ...this.settings, sound: el.dataset.sound === 'on' };
      else if (el.dataset.reset) {
        if (this.resetArmed) { this.handlers.onReset(); return; }
        this.resetArmed = true;
      } else {
        this.settingsOpen = false;
        $(this.root, '#settings').hidden = true;
        this.handlers.onClick();
        return;
      }
      this.handlers.onSettings(this.settings);
      this.handlers.onClick();
      this.applyControl();
      this.renderSettings();
    });

    window.addEventListener('resize', () => this.layout());
    this.layout();
    this.applyControl();
  }

  get panelOpen(): boolean {
    return this.baseOpen || this.settingsOpen;
  }

  // 세로 390 기준으로 만든 UI를 화면 높이에 맞춰 통째로 확대한다
  private layout(): void {
    const w = window.innerWidth;
    const h = window.innerHeight;
    this.scale = h / VIEW_H;
    this.root.style.width = `${w / this.scale}px`;
    this.root.style.height = `${VIEW_H}px`;
    this.root.style.transform = `scale(${this.scale})`;
    $(this.root, '#rotate').hidden = w >= h;
  }

  private applyControl(): void {
    this.root.dataset.control = this.settings.control;
    this.clearInput();
  }

  private clearInput(): void {
    this.keys.clear();
    this.pads.clear();
    this.root.querySelectorAll('[data-dir].down').forEach((b) => b.classList.remove('down'));
    this.endDrag();
  }

  private moveDrag(e: PointerEvent): void {
    if (!this.drag || e.pointerId !== this.drag.id) return;
    const dx = (e.clientX - this.drag.x) / this.scale;
    const dy = (e.clientY - this.drag.y) / this.scale;
    const len = Math.hypot(dx, dy);
    // 8방향: 대각선으로 끌면 부스터를 켠 채 옆으로 갈 수 있다
    const on = (a: number, b: number) => len >= DEAD_ZONE && Math.abs(a) > Math.abs(b) * 0.42;
    this.dragVec = { x: on(dx, dy) ? Math.sign(dx) : 0, y: on(dy, dx) ? Math.sign(dy) : 0 };
    const k = len > KNOB_REACH ? KNOB_REACH / len : 1;
    $(this.root, '#knob').style.transform = `translate(${dx * k}px, ${dy * k}px)`;
  }

  private endDrag(): void {
    this.drag = null;
    this.dragVec = { x: 0, y: 0 };
    $(this.root, '#knob').style.transform = '';
  }

  // 지금 누르고 있는 방향. x는 좌우, y는 위(-1: 부스터) · 아래(1: 굴착).
  direction(): Dir {
    let x = this.dragVec.x;
    let y = this.dragVec.y;
    for (const d of [...this.keys, ...this.pads.values()]) {
      x += DIRS[d].x;
      y += DIRS[d].y;
    }
    return { x: Math.sign(x), y: y < 0 ? -1 : Math.sign(y) };
  }

  update(state: GameState, row: number, flags: HudFlags): void {
    this.last = state;
    const atSurface = row <= SURFACE_ROW;
    const l = state.levels;
    $(this.root, '#depth').textContent = `${fmt(depthMeters(row))}m`;
    $(this.root, '#biome').textContent = atSurface ? '지상 기지' : biomeLabel(stratumOf(row));
    const fuelPct = Math.max(0, state.fuel / maxFuel(l));
    $(this.root, '#fuelBar').style.width = `${fuelPct * 100}%`;
    $(this.root, '#fuelTxt').textContent = `${Math.round(fuelPct * 100)}%`;
    $(this.root, '#cargoBar').style.width = `${(state.cargo.length / maxCargo(l)) * 100}%`;
    $(this.root, '#cargoTxt').textContent = `${state.cargo.length}/${maxCargo(l)}`;
    $(this.root, '#hullBar').style.width = `${Math.max(0, state.hull / maxHull(l)) * 100}%`;
    $(this.root, '#gold').textContent = fmt(state.gold);
    $(this.root, '#warn').hidden = !flags.lowFuel;
    for (const i of ITEMS) {
      $(this.root, `#n-${i.id}`).textContent = String(state.items[i.id]);
      $<HTMLButtonElement>(this.root, `[data-use="${i.id}"]`).disabled = atSurface || state.items[i.id] <= 0;
    }

    const main = $(this.root, '#main');
    main.style.visibility = atSurface || flags.atStation ? 'visible' : 'hidden';
    $(this.root, '#mainLabel').textContent = atSurface ? '기지' : '지상으로';
    $(this.root, '#mainSub').textContent = atSurface ? '강화 · 엘리베이터' : '엘리베이터 탑승';
  }

  openBase(state: GameState, report: ArrivalReport | null, rescued: boolean, lost: number): void {
    this.last = state;
    this.clearInput();
    const lines: string[] = [];
    if (rescued) lines.push(`<p class="bad">구조되었습니다. 화물 ${lost}개를 잃었습니다.</p>`);
    if (report && report.soldCount > 0) lines.push(`<p>광물 ${report.soldCount}개 판매 <b class="h plus">+${fmt(report.sold)}</b></p>`);
    if (report && report.service > 0) lines.push(`<p>연료 · 수리 <b class="h minus">-${fmt(report.service)}</b></p>`);
    if (lines.length === 0) lines.push('<p>아래를 눌러 땅을 파고, 부스터로 날아올라 돌아오세요. 높은 곳에서 떨어지면 선체가 상합니다.</p>');
    this.report = lines.join('');
    if (!state.checkpoints().includes(this.startRow)) this.startRow = 0;
    this.baseOpen = true;
    $(this.root, '#base').hidden = false;
    this.renderBase(state);
  }

  renderBase(state: GameState): void {
    const chips = state.checkpoints().slice(-5).map((row) =>
      `<button class="chip${row === this.startRow ? ' on' : ''}" data-row="${row}">${row === 0 ? '지상' : `${fmt(row * METERS_PER_ROW)}m`}</button>`).join('');
    const ups = UPGRADES.map((u) => {
      const lv = state.levels[u.id];
      const cost = upgradeCost(u.id, lv);
      return `<button class="up" data-up="${u.id}" ${state.gold >= cost ? '' : 'disabled'}>
        <span class="h name">${u.name} <em>Lv.${lv + 1}</em></span><span class="desc">${u.desc}</span><span class="h cost">${fmt(cost)}</span></button>`;
    }).join('');
    const items = ITEMS.map((i) =>
      `<button class="chip buy" data-buy="${i.id}" title="${i.desc}" ${state.gold >= i.price ? '' : 'disabled'}>${i.name} <b class="h">${i.price}</b> · 보유 ${state.items[i.id]}</button>`).join('');
    $(this.root, '#base').innerHTML = `
      <div class="sheet">
        <section class="left">
          <h2 class="h">지상 기지</h2>
          <div class="report">${this.report}</div>
          <p class="best">최고 기록 <b class="h">${fmt(depthMeters(state.bestRow))}m</b> · 보유 <b class="h">${fmt(state.gold)}</b></p>
          <div class="stops"><span>상점</span>${items}</div>
          <div class="stops"><span>출발</span>${chips}</div>
          <button class="start h" data-start="1">굴착 시작</button>
        </section>
        <section class="right"><h3 class="h">강화</h3><div class="ups">${ups}</div></section>
      </div>`;
  }

  closeBase(): void {
    this.baseOpen = false;
    $(this.root, '#base').hidden = true;
  }

  private openSettings(): void {
    this.settingsOpen = true;
    this.resetArmed = false;
    this.clearInput();
    $(this.root, '#settings').hidden = false;
    this.renderSettings();
  }

  private renderSettings(): void {
    const controls = CONTROLS.map((c) =>
      `<button class="opt${c.id === this.settings.control ? ' on' : ''}" data-control="${c.id}"><span class="h">${c.name}</span><small>${c.desc}</small></button>`).join('');
    $(this.root, '#settings').innerHTML = `
      <div class="sheet set">
        <h2 class="h">설정</h2>
        <div class="setrow"><span>조작 방식</span><div class="opts">${controls}</div></div>
        <div class="setrow"><span>소리</span><div class="opts">
          <button class="opt${this.settings.sound ? ' on' : ''}" data-sound="on"><span class="h">켜기</span></button>
          <button class="opt${this.settings.sound ? '' : ' on'}" data-sound="off"><span class="h">끄기</span></button>
        </div></div>
        <div class="setrow end">
          <button class="chip danger" data-reset="1">${this.resetArmed ? '정말 지울까요? 한 번 더 누르면 삭제' : '처음부터 다시 하기'}</button>
          <button class="start h" data-close="1">닫기</button>
        </div>
      </div>`;
  }
}
