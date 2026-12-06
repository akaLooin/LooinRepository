import {
  METERS_PER_ROW, SURFACE_ROW, UPGRADES, UpgradeId, VIEW_H, biomeLabel, depthMeters,
  maxCargo, maxFuel, maxHull, stratumOf, upgradeCost,
} from '../game/config';
import { ArrivalReport, GameState } from '../game/state';

export interface UiHandlers {
  onReturn: () => void;
  onStart: (row: number) => void;
  onUpgrade: (id: UpgradeId) => void;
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
const LABELS: Record<string, string> = { up: '위로 이동', down: '아래로 굴착', left: '왼쪽으로 굴착', right: '오른쪽으로 굴착' };

const fmt = (n: number) => Math.floor(n).toLocaleString('ko-KR');
const $ = <T extends HTMLElement>(root: ParentNode, sel: string) => root.querySelector(sel) as T;

// 화면 위에 얹는 HUD · 방향 패드 · 기지 패널. 게임 그림은 Phaser가, 글자와 버튼은 DOM이 맡는다.
export class Ui {
  panelOpen = false;
  private root: HTMLElement;
  private held: string | null = null;
  private atSurface = true;
  private last: GameState | null = null;
  private startRow = 0;
  private report = '';

  constructor(private handlers: UiHandlers) {
    this.root = document.getElementById('ui')!;
    this.root.innerHTML = `
      <div class="top">
        <div class="pn depth"><span class="h" id="depth">0m</span><span id="biome"></span></div>
        <div class="pn meters">
          <label>연료<i class="bar"><b id="fuelBar" class="fuel"></b></i><span class="h" id="fuelTxt"></span></label>
          <label>화물<i class="bar"><b id="cargoBar" class="cargo"></b></i><span class="h" id="cargoTxt"></span></label>
          <label>선체<i class="bar short"><b id="hullBar" class="hull"></b></i></label>
        </div>
        <div class="pn gold"><i class="coin"></i><span class="h" id="gold">0</span></div>
      </div>
      <div class="dpad">
        ${['up', 'left', 'right', 'down'].map((d) => `<button class="k k-${d}" data-dir="${d}" aria-label="${LABELS[d]}"><svg width="20" height="20" viewBox="0 0 20 20" aria-hidden="true"><path d="${ARROWS[d]}" fill="currentColor"/></svg></button>`).join('')}
      </div>
      <div class="actions"><button id="ret" class="ret h"><span id="retLabel">귀환</span><small id="retSub"></small></button></div>
      <div id="base" class="base" hidden></div>
      <div id="rotate" class="rotate" hidden><span class="h">화면을 가로로 돌려 주세요</span></div>`;

    this.root.querySelectorAll<HTMLElement>('[data-dir]').forEach((btn) => {
      btn.addEventListener('pointerdown', (e) => {
        e.preventDefault();
        this.held = btn.dataset.dir!;
      });
    });
    const clear = () => { this.held = null; };
    window.addEventListener('pointerup', clear);
    window.addEventListener('pointercancel', clear);
    window.addEventListener('blur', clear);
    window.addEventListener('keydown', (e) => {
      const d = KEYS[e.key];
      if (d) { this.held = d; e.preventDefault(); }
    });
    window.addEventListener('keyup', (e) => {
      if (KEYS[e.key] === this.held) this.held = null;
    });
    this.root.addEventListener('contextmenu', (e) => e.preventDefault());

    $(this.root, '#ret').addEventListener('click', () => {
      if (this.atSurface) {
        if (this.last) this.openBase(this.last, null, false, 0);
      } else {
        this.handlers.onReturn();
      }
    });

    const base = $(this.root, '#base');
    base.addEventListener('click', (e) => {
      const el = (e.target as HTMLElement).closest<HTMLElement>('[data-up],[data-row],[data-start]');
      if (!el) return;
      if (el.dataset.up) this.handlers.onUpgrade(el.dataset.up as UpgradeId);
      else if (el.dataset.row) { this.startRow = Number(el.dataset.row); if (this.last) this.renderBase(this.last); }
      else this.handlers.onStart(this.startRow);
    });

    window.addEventListener('resize', () => this.layout());
    this.layout();
  }

  // 세로 390 기준으로 만든 UI를 화면 높이에 맞춰 통째로 확대한다
  private layout(): void {
    const w = window.innerWidth;
    const h = window.innerHeight;
    const s = h / VIEW_H;
    this.root.style.width = `${w / s}px`;
    this.root.style.height = `${VIEW_H}px`;
    this.root.style.transform = `scale(${s})`;
    $(this.root, '#rotate').hidden = w >= h;
  }

  direction(): Dir | null {
    return this.held ? DIRS[this.held] : null;
  }

  update(state: GameState, row: number): void {
    this.last = state;
    this.atSurface = row <= SURFACE_ROW;
    const l = state.levels;
    $(this.root, '#depth').textContent = `${fmt(depthMeters(row))}m`;
    $(this.root, '#biome').textContent = this.atSurface ? '지상 기지' : biomeLabel(stratumOf(row));
    const fuelPct = Math.max(0, state.fuel / maxFuel(l));
    $(this.root, '#fuelBar').style.width = `${fuelPct * 100}%`;
    $(this.root, '#fuelTxt').textContent = `${Math.round(fuelPct * 100)}%`;
    $(this.root, '#cargoBar').style.width = `${(state.cargo.length / maxCargo(l)) * 100}%`;
    $(this.root, '#cargoTxt').textContent = `${state.cargo.length}/${maxCargo(l)}`;
    $(this.root, '#hullBar').style.width = `${Math.max(0, state.hull / maxHull(l)) * 100}%`;
    $(this.root, '#gold').textContent = fmt(state.gold);

    const ret = $<HTMLButtonElement>(this.root, '#ret');
    if (this.atSurface) {
      $(this.root, '#retLabel').textContent = '기지';
      $(this.root, '#retSub').textContent = '강화 · 엘리베이터';
      ret.disabled = false;
      ret.classList.remove('warn');
    } else {
      const cost = state.returnCost(row);
      const can = state.fuel >= cost;
      $(this.root, '#retLabel').textContent = '귀환';
      $(this.root, '#retSub').textContent = can ? `연료 ${Math.ceil(cost)} 사용` : '연료 부족';
      ret.disabled = !can;
      ret.classList.toggle('warn', can && state.fuel < cost * 2);
    }
  }

  openBase(state: GameState, report: ArrivalReport | null, rescued: boolean, lost: number): void {
    this.last = state;
    this.held = null;
    const lines: string[] = [];
    if (rescued) lines.push(`<p class="bad">구조되었습니다. 화물 ${lost}개를 잃었습니다.</p>`);
    if (report && report.soldCount > 0) lines.push(`<p>광물 ${report.soldCount}개 판매 <b class="h plus">+${fmt(report.sold)}</b></p>`);
    if (report && report.service > 0) lines.push(`<p>연료 · 수리 <b class="h minus">-${fmt(report.service)}</b></p>`);
    if (lines.length === 0) lines.push('<p>방향 패드로 땅을 파 내려가세요. 연료가 떨어지기 전에 귀환!</p>');
    this.report = lines.join('');
    const stops = state.checkpoints();
    if (!stops.includes(this.startRow)) this.startRow = 0;
    this.panelOpen = true;
    $(this.root, '#base').hidden = false;
    this.renderBase(state);
  }

  renderBase(state: GameState): void {
    const stops = state.checkpoints();
    const chips = stops.map((row) =>
      `<button class="chip${row === this.startRow ? ' on' : ''}" data-row="${row}">${row === 0 ? '지상' : `${fmt(row * METERS_PER_ROW)}m`}</button>`).join('');
    const ups = UPGRADES.map((u) => {
      const lv = state.levels[u.id];
      const cost = upgradeCost(u.id, lv);
      return `<button class="up" data-up="${u.id}" ${state.gold >= cost ? '' : 'disabled'}>
        <span class="h name">${u.name} <em>Lv.${lv + 1}</em></span><span class="desc">${u.desc}</span><span class="h cost">${fmt(cost)}</span></button>`;
    }).join('');
    $(this.root, '#base').innerHTML = `
      <div class="sheet">
        <section class="left">
          <h2 class="h">지상 기지</h2>
          <div class="report">${this.report}</div>
          <p class="best">최고 기록 <b class="h">${fmt(depthMeters(state.bestRow))}m</b> · 보유 <b class="h">${fmt(state.gold)}</b></p>
          <div class="stops"><span>엘리베이터</span>${chips}</div>
          <button class="start h" data-start="1">굴착 시작</button>
        </section>
        <section class="right"><h3 class="h">강화</h3><div class="ups">${ups}</div></section>
      </div>`;
  }

  closeBase(): void {
    this.panelOpen = false;
    $(this.root, '#base').hidden = true;
  }
}
