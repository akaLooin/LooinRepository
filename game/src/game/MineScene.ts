import Phaser from 'phaser';
import {
  BASE_COL, SURFACE_ROW, TILE, VIEW_H, WORLD_W, biomeOf, digFuel, digMs, gasDamage,
  moveFuel, moveMs, oreValue, stratumOf, ORES, UpgradeId,
} from './config';
import { GameState } from './state';
import { AIR, GAS, ROCK, World } from './world';
import { BASE_H, BASE_W, loadTextures, oreKey } from './textures';
import { Ui } from '../ui/ui';

interface TileView {
  base: Phaser.GameObjects.Image;
  over?: Phaser.GameObjects.Image;
}

// 저장소 접근 자체가 막힌 환경(일부 내장 브라우저)에서도 게임은 돌아가야 한다
const safeStorage = (): Storage | null => {
  try {
    return window.localStorage;
  } catch {
    return null;
  }
};

const SKY_H = 3000;
const cx = (col: number) => col * TILE + TILE / 2;
const cy = (row: number) => row * TILE + TILE / 2;

export class MineScene extends Phaser.Scene {
  state!: GameState;
  world!: World;
  ui!: Ui;
  px = BASE_COL;
  py = SURFACE_ROW;
  busy = true; // 텍스처가 준비될 때까지 잠근다
  private player!: Phaser.GameObjects.Image;
  private digFx!: Phaser.GameObjects.Rectangle;
  private tiles = new Map<number, TileView>();
  private pool: Phaser.GameObjects.Image[] = [];

  constructor() {
    super('mine');
  }

  create(): void {
    const loaded = GameState.load(safeStorage());
    this.state = loaded.state;
    this.world = new World(this.state.seed, loaded.dug);
    this.ui = new Ui({
      onReturn: () => this.returnToSurface(),
      onStart: (row) => this.startAt(row),
      onUpgrade: (id) => this.buyUpgrade(id),
    });

    const worldPx = WORLD_W * TILE;
    this.cameras.main.setBackgroundColor(0x162025);
    this.add.rectangle(0, -SKY_H, worldPx, SKY_H, 0xe9dcc0).setOrigin(0).setDepth(-10);
    this.add.circle(cx(BASE_COL) + 330, -210, 34, 0xf2b632).setStrokeStyle(3, 0x14191c).setDepth(-9);
    this.add.rectangle(0, -3, worldPx, 3, 0x14191c).setOrigin(0).setDepth(5);
    this.cameras.main.setBounds(0, -SKY_H, worldPx, SKY_H + 1e7);

    // 앱이 가려지거나 닫힐 때도 저장한다
    document.addEventListener('visibilitychange', () => { if (document.hidden) this.save(); });
    window.addEventListener('pagehide', () => this.save());
    this.scale.on('resize', () => this.applyZoom());
    this.applyZoom();
    // 그림은 시작할 때 한 번, 화면 확대 배율에 맞춰 만든다
    const texScale = Math.min(4, Math.max(2, Math.ceil(this.cameras.main.zoom)));
    loadTextures(this, texScale).then(() => this.onTexturesReady());
  }

  // 화면 세로가 항상 VIEW_H(7.5칸)가 되게 확대한다. 가로는 기기 비율만큼 넓게 보인다.
  private applyZoom(): void {
    this.cameras.main.setZoom(this.scale.height / VIEW_H);
  }

  private onTexturesReady(): void {
    this.add.image(cx(BASE_COL), 0, 'base').setOrigin(0.5, 1).setDisplaySize(BASE_W, BASE_H).setDepth(-5);
    this.player = this.add.image(cx(this.px), cy(this.py), 'player').setDisplaySize(46, 50).setDepth(10);
    this.digFx = this.add.rectangle(0, 0, TILE - 2, TILE - 2, 0x14191c, 0).setDepth(8);
    this.cameras.main.startFollow(this.player, false, 0.18, 0.18);
    this.busy = false;
    this.arriveAtSurface(false); // 저장된 화물이 있으면 판다
  }

  update(): void {
    if (!this.player) return;
    this.syncTiles();
    if (this.busy || this.ui.panelOpen) return;
    const d = this.ui.direction();
    if (d) this.tryStep(d.x, d.y);
  }

  // ---------- 타일 그리기 ----------

  private take(key: string): Phaser.GameObjects.Image {
    const img = this.pool.pop();
    if (img) return img.setTexture(key).setVisible(true).clearTint();
    return this.add.image(0, 0, key);
  }

  private release(v: TileView): void {
    v.base.setVisible(false);
    this.pool.push(v.base);
    if (v.over) {
      v.over.setVisible(false);
      this.pool.push(v.over);
    }
  }

  private syncTiles(): void {
    const view = this.cameras.main.worldView;
    const x0 = Math.max(0, Math.floor(view.x / TILE) - 1);
    const x1 = Math.min(WORLD_W - 1, Math.floor(view.right / TILE) + 1);
    const y0 = Math.max(0, Math.floor(view.y / TILE) - 1);
    const y1 = Math.floor(view.bottom / TILE) + 1;
    for (const [key, v] of this.tiles) {
      const y = Math.floor(key / WORLD_W);
      const x = key - y * WORLD_W;
      if (x < x0 || x > x1 || y < y0 || y > y1) {
        this.release(v);
        this.tiles.delete(key);
      }
    }
    for (let y = y0; y <= y1; y++) {
      for (let x = x0; x <= x1; x++) {
        const key = World.key(x, y);
        if (this.tiles.has(key)) continue;
        const t = this.world.get(x, y);
        if (t === AIR) continue;
        const base = this.take(t === ROCK ? 'rock' : 'soil').setPosition(cx(x), cy(y)).setDisplaySize(TILE, TILE).setDepth(0);
        if (t !== ROCK) base.setTint(biomeOf(stratumOf(y)).soil);
        const v: TileView = { base };
        if (t >= 0 || t === GAS) {
          v.over = this.take(t === GAS ? 'gas' : oreKey(t)).setPosition(cx(x), cy(y)).setDisplaySize(TILE, TILE).setDepth(1);
        }
        this.tiles.set(key, v);
      }
    }
  }

  private dropTile(x: number, y: number): void {
    const key = World.key(x, y);
    const v = this.tiles.get(key);
    if (v) {
      this.release(v);
      this.tiles.delete(key);
    }
  }

  // ---------- 이동과 굴착 ----------

  private tryStep(dx: number, dy: number): void {
    const nx = this.px + dx;
    const ny = this.py + dy;
    if (ny < SURFACE_ROW || nx < 0 || nx >= WORLD_W) return;
    const t = this.world.get(nx, ny);
    if (dx !== 0) this.player.setFlipX(dx < 0);

    if (t === AIR) {
      const onSurface = this.py === SURFACE_ROW && ny === SURFACE_ROW;
      if (!onSurface) this.state.fuel -= moveFuel(this.state.levels);
      this.moveTo(nx, ny);
      return;
    }
    if (dy < 0) return; // 위로는 팔 수 없다

    this.busy = true;
    const stratum = stratumOf(ny);
    const ms = digMs(this.state.levels, stratum, t === ROCK);
    this.digFx.setPosition(cx(nx), cy(ny)).setAlpha(0);
    this.tweens.add({ targets: this.digFx, alpha: 0.55, duration: ms });
    this.tweens.add({
      targets: this.player, x: cx(this.px) + dx * 7, y: cy(this.py) + dy * 7,
      duration: 70, yoyo: true, repeat: Math.max(0, Math.floor(ms / 140) - 1),
    });
    this.time.delayedCall(ms, () => {
      this.digFx.setAlpha(0);
      this.world.dig(nx, ny);
      this.dropTile(nx, ny);
      this.state.fuel -= digFuel(this.state.levels, stratum);
      this.onDug(t, nx, ny, stratum);
      this.moveTo(nx, ny);
    });
  }

  private onDug(t: number, x: number, y: number, stratum: number): void {
    if (t >= 0) {
      if (this.state.cargoFull()) {
        this.floatText(x, y, '화물칸 가득!', '#ff9d8a');
      } else {
        this.state.cargo.push({ ore: t, stratum });
        this.floatText(x, y, `${ORES[t].name} +${oreValue(t, stratum)}`, '#ffe08a');
      }
    } else if (t === GAS) {
      const dmg = gasDamage(stratum);
      this.state.hull -= dmg;
      this.floatText(x, y, `가스 폭발 -${dmg}`, '#ff9d8a');
      this.cameras.main.shake(180, 0.008);
    }
  }

  private moveTo(nx: number, ny: number): void {
    this.busy = true;
    const fromBelow = this.py >= 0;
    this.tweens.killTweensOf(this.player);
    this.tweens.add({
      targets: this.player, x: cx(nx), y: cy(ny), duration: moveMs(this.state.levels),
      onComplete: () => {
        this.px = nx;
        this.py = ny;
        this.busy = false;
        this.afterStep(fromBelow);
      },
    });
  }

  private afterStep(fromBelow: boolean): void {
    if (this.py > this.state.bestRow) this.state.bestRow = this.py;
    if (this.py >= 0 && (this.state.fuel <= 0 || this.state.hull <= 0)) {
      this.rescue();
      return;
    }
    if (this.py === SURFACE_ROW && fromBelow) this.arriveAtSurface(false);
    this.refreshUi();
  }

  private teleport(col: number, row: number): void {
    this.tweens.killTweensOf(this.player);
    this.px = col;
    this.py = row;
    this.player.setPosition(cx(col), cy(row));
    this.cameras.main.centerOn(cx(col), cy(row));
    this.cameras.main.fadeIn(250, 22, 32, 37);
  }

  private arriveAtSurface(rescued: boolean, lost = 0): void {
    const report = this.state.arrive();
    this.save();
    this.ui.openBase(this.state, report, rescued, lost);
    this.refreshUi();
  }

  private rescue(): void {
    const lost = this.state.rescue();
    this.teleport(BASE_COL, SURFACE_ROW);
    this.arriveAtSurface(true, lost);
  }

  // ---------- UI에서 오는 명령 ----------

  private returnToSurface(): void {
    if (this.busy || this.py < 0) return;
    const cost = this.state.returnCost(this.py);
    if (this.state.fuel < cost) return;
    this.state.fuel -= cost;
    this.teleport(BASE_COL, SURFACE_ROW);
    this.arriveAtSurface(false);
  }

  private startAt(row: number): void {
    if (row > 0 && this.state.checkpoints().includes(row)) {
      this.world.dig(BASE_COL, row);
      this.dropTile(BASE_COL, row);
      this.teleport(BASE_COL, row);
    }
    this.ui.closeBase();
    this.refreshUi();
  }

  private buyUpgrade(id: UpgradeId): void {
    if (this.state.upgrade(id)) {
      this.save();
      this.ui.renderBase(this.state);
      this.refreshUi();
    }
  }

  private save(): void {
    this.state.save(safeStorage(), this.world.dug);
  }

  private refreshUi(): void {
    this.ui.update(this.state, this.py);
  }

  private floatText(col: number, row: number, text: string, color: string): void {
    const t = this.add.text(cx(col), cy(row) - 18, text, {
      fontFamily: "'Black Han Sans', 'Noto Sans KR', sans-serif", fontSize: '15px', color,
      stroke: '#14191c', strokeThickness: 4,
    }).setOrigin(0.5).setDepth(20).setResolution(Math.max(1, this.cameras.main.zoom));
    this.tweens.add({ targets: t, y: t.y - 34, alpha: 0, duration: 900, ease: 'Cubic.easeOut', onComplete: () => t.destroy() });
  }
}
