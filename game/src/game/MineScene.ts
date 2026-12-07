import Phaser from 'phaser';
import {
  BASE_COL, SCAN_RADIUS, SURFACE_ROW, TILE, VIEW_H, WORLD_W, biomeOf, digFuel, digMs, gasDamage,
  moveFuel, moveMs, oreValue, stratumOf, ItemId, METERS_PER_ROW, ORES, UpgradeId,
} from './config';
import { GameState } from './state';
import { AIR, GAS, ROCK, World, hash01 } from './world';
import {
  BASE_H, BASE_W, EDGE_H, EDGE_ORIGIN, GRASS_H, GRASS_ORIGIN, GLOW_SIZE, LIGHT_SIZE, MOUNTAIN_H, MOUNTAIN_W, Pose, ROCK_VARIANTS,
  SKY_BAND, SOIL_VARIANTS, loadTextures, oreKey, playerKey, rockKey, soilKey,
} from './textures';
import { Sfx } from './audio';
import { loadSettings, safeStorage, saveSettings, Settings } from './settings';
import { Ui } from '../ui/ui';

interface TileView {
  imgs: Phaser.GameObjects.Image[];
  over?: Phaser.GameObjects.Image; // 광물 그림 (탐지기 반짝임용)
}

// 타일의 네 변: [dx, dy, 가장자리 그림 회전각]
const SIDES: [number, number, number][] = [[0, -1, 0], [1, 0, 90], [0, 1, 180], [-1, 0, 270]];
const GLINT_FROM = 3; // 은부터는 어둠 속에서도 반짝인다

const darken = (color: number, k: number): number => {
  const r = Math.round(((color >> 16) & 255) * k);
  const g = Math.round(((color >> 8) & 255) * k);
  const b = Math.round((color & 255) * k);
  return (r << 16) | (g << 8) | b;
};

const SKY_H = 3000;
const cx = (col: number) => col * TILE + TILE / 2;
const cy = (row: number) => row * TILE + TILE / 2;

export class MineScene extends Phaser.Scene {
  state!: GameState;
  world!: World;
  ui!: Ui;
  settings!: Settings;
  sfx = new Sfx();
  px = BASE_COL;
  py = SURFACE_ROW;
  busy = true; // 텍스처가 준비될 때까지 잠근다
  private player!: Phaser.GameObjects.Image;
  private digFx!: Phaser.GameObjects.Rectangle;
  private light!: Phaser.GameObjects.Image;
  private glow!: Phaser.GameObjects.Image;
  private pose: Pose = 'front';
  private anim: 'idle' | 'walk' | 'drill' = 'idle';
  private frameKey = '';
  private tiles = new Map<number, TileView>();
  private pool: Phaser.GameObjects.Image[] = [];
  private revealed = new Set<number>(); // 탐지기로 찾아낸 가스 주머니
  private stations = new Map<number, Phaser.GameObjects.Image>();
  private lowFuel = false;

  constructor() {
    super('mine');
  }

  create(): void {
    const loaded = GameState.load(safeStorage());
    this.state = loaded.state;
    this.world = new World(this.state.seed, loaded.dug);
    this.settings = loadSettings(safeStorage());
    this.sfx.enabled = this.settings.sound;
    this.ui = new Ui(this.settings, {
      onMain: () => this.mainAction(),
      onStart: (row) => this.startAt(row),
      onUpgrade: (id) => this.buyUpgrade(id),
      onBuyItem: (id) => this.buyItem(id),
      onUseItem: (id) => this.useItem(id),
      onSettings: (s) => this.applySettings(s),
      onReset: () => this.resetGame(),
      onTouch: () => this.sfx.unlock(),
      onClick: () => this.sfx.play('click'),
    });

    this.cameras.main.setBackgroundColor(0x0b0f12);
    this.cameras.main.setBounds(0, -SKY_H, WORLD_W * TILE, SKY_H + 1e7);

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
    this.buildSurface();
    this.player = this.add.image(cx(this.px), cy(this.py), playerKey('front', 0, 0)).setDisplaySize(46, 50).setDepth(10);
    this.digFx = this.add.rectangle(0, 0, TILE, TILE, 0x000000, 0).setDepth(8);
    this.light = this.add.image(0, 0, 'light').setDisplaySize(LIGHT_SIZE, LIGHT_SIZE).setDepth(30).setAlpha(0);
    this.glow = this.add.image(0, 0, 'glow').setDisplaySize(GLOW_SIZE, GLOW_SIZE).setDepth(9).setAlpha(0).setBlendMode(Phaser.BlendModes.ADD);
    // 램프 불빛이 살짝 일렁인다
    this.tweens.add({ targets: this.light, scale: this.light.scale * 1.035, duration: 900, yoyo: true, repeat: -1, ease: 'Sine.easeInOut' });
    this.cameras.main.startFollow(this.player, false, 0.18, 0.18);
    for (const row of this.state.checkpoints()) if (row > 0) this.openStation(row);
    this.busy = false;
    this.arriveAtSurface(false); // 저장된 화물이 있으면 판다
  }

  // 지상 풍경: 해 질 녘 하늘, 멀리 겹쳐 보이는 산, 기지
  private buildSurface(): void {
    const worldPx = WORLD_W * TILE;
    this.add.rectangle(0, -SKY_H, worldPx, SKY_H - SKY_BAND + 2, 0x111a26).setOrigin(0).setDepth(-12);
    this.add.image(0, -SKY_BAND, 'sky').setOrigin(0).setDisplaySize(worldPx, SKY_BAND).setDepth(-11);
    this.add.circle(cx(BASE_COL) + 250, -250, 20, 0xf3ead2).setDepth(-10);
    this.add.circle(cx(BASE_COL) + 250, -250, 44, 0xf3ead2, 0.08).setDepth(-10);
    const texScale = this.textures.get('mtn-far').getSourceImage().width / MOUNTAIN_W;
    this.add.tileSprite(0, 0, worldPx, MOUNTAIN_H, 'mtn-far').setOrigin(0, 1).setTileScale(1 / texScale).setScrollFactor(0.35, 1).setDepth(-9);
    this.add.tileSprite(0, 0, worldPx, MOUNTAIN_H, 'mtn-near').setOrigin(0, 1).setTileScale(1 / texScale).setScrollFactor(0.65, 1).setDepth(-8).setTilePosition(300, 0);
    this.add.image(cx(BASE_COL), 0, 'base').setOrigin(0.5, 1).setDisplaySize(BASE_W, BASE_H).setDepth(-5);
  }

  update(time: number): void {
    if (!this.player) return;
    this.syncTiles();
    // 헤드램프: 땅속으로 들어갈수록 주변이 어두워지고 램프 빛만 남는다
    const under = Phaser.Math.Clamp((this.player.y / TILE + 0.6) / 3, 0, 1);
    this.light.setPosition(this.player.x, this.player.y).setAlpha(under);
    this.glow.setPosition(this.player.x, this.player.y - 6).setAlpha(under);
    if (!this.busy && !this.ui.panelOpen) {
      const d = this.ui.direction();
      if (d) this.tryStep(d.x, d.y);
    }
    this.applyAnim(time);
  }

  // 걷는 두 박자, 드릴이 도는 두 박자를 번갈아 보여 준다
  private applyAnim(time: number): void {
    const legs = this.anim === 'walk' ? 1 + (Math.floor(time / 105) % 2) : 0;
    const spin = this.anim === 'drill' ? Math.floor(time / 45) % 2 : 0;
    const key = playerKey(this.pose, legs, spin);
    if (key !== this.frameKey) {
      this.frameKey = key;
      this.player.setTexture(key);
    }
  }

  // ---------- 타일 그리기 ----------

  private take(key: string): Phaser.GameObjects.Image {
    const img = this.pool.pop();
    if (img) {
      return img.setTexture(key).setVisible(true).clearTint().setAlpha(1).setAngle(0).setOrigin(0.5).setFlip(false, false).setBlendMode(Phaser.BlendModes.NORMAL);
    }
    return this.add.image(0, 0, key);
  }

  private release(v: TileView): void {
    for (const img of v.imgs) {
      this.tweens.killTweensOf(img);
      img.setVisible(false);
      this.pool.push(img);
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
        if (!this.tiles.has(key)) this.tiles.set(key, this.buildCell(x, y, key));
      }
    }
  }

  // 한 칸을 그린다: 바탕(흙·바위·파낸 벽) + 광물 + 파낸 면 가장자리
  private buildCell(x: number, y: number, key: number): TileView {
    const t = this.world.get(x, y);
    const soil = biomeOf(stratumOf(y)).soil;
    const put = (tex: string, depth: number) => {
      const img = this.take(tex).setPosition(cx(x), cy(y)).setDisplaySize(TILE, TILE).setDepth(depth);
      v.imgs.push(img);
      return img;
    };
    const v: TileView = { imgs: [] };
    if (t === AIR) {
      put('wall', 0).setTint(darken(soil, 0.4));
      return v;
    }
    if (t === ROCK) {
      const h = hash01(this.state.seed, x, y, 9);
      put(soilKey(Math.floor(h * SOIL_VARIANTS)), 0).setTint(soil);
      put(rockKey(Math.floor(h * 97) % ROCK_VARIANTS), 1).setFlip(((h * 64) | 0) % 2 === 1, false);
    } else {
      // 무늬 8종을 좌우·상하로 뒤집어 섞어서 같은 타일이 반복돼 보이지 않게 한다
      const h = hash01(this.state.seed, x, y, 7);
      put(soilKey(Math.floor(h * SOIL_VARIANTS)), 0).setTint(soil).setFlip(((h * 64) | 0) % 2 === 1, ((h * 128) | 0) % 2 === 1);
    }

    if (t >= 0) {
      v.over = put(oreKey(t), 1);
      if (t >= GLINT_FROM) {
        const glint = put('glint', 31).setDisplaySize(12, 12).setBlendMode(Phaser.BlendModes.ADD).setAlpha(0.15);
        glint.setPosition(cx(x) + (hash01(1, x, y) - 0.5) * 18, cy(y) - 6 + (hash01(2, x, y) - 0.5) * 14);
        this.tweens.add({ targets: glint, alpha: 0.95, duration: 500 + hash01(3, x, y) * 900, yoyo: true, repeat: -1, repeatDelay: 600 + hash01(4, x, y) * 1800 });
      }
    } else if (t === GAS && this.revealed.has(key)) {
      // 가스 주머니는 탐지기로 찾기 전에는 그냥 흙처럼 보인다
      v.over = put('gas', 1);
    }

    for (const [dx, dy, angle] of SIDES) {
      if (this.world.get(x + dx, y + dy) !== AIR) continue;
      if (dy === -1 && y === 0) {
        put('grass', 3).setOrigin(0.5, GRASS_ORIGIN).setPosition(cx(x), 0).setDisplaySize(TILE, GRASS_H);
      } else {
        put('edge', 3).setOrigin(0.5, EDGE_ORIGIN).setAngle(angle)
          .setPosition(cx(x) + (dx * TILE) / 2, cy(y) + (dy * TILE) / 2).setDisplaySize(TILE, EDGE_H);
      }
    }
    return v;
  }

  // 지형이 바뀐 칸과 그 둘레를 다시 그리게 한다 (가장자리 그림이 이웃에 달려 있어서)
  private dropAround(x: number, y: number, reach = 1): void {
    for (let dy = -reach; dy <= reach; dy++) for (let dx = -reach; dx <= reach; dx++) this.dropTile(x + dx, y + dy);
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
    this.pose = dx !== 0 ? 'side' : 'front';
    this.player.setFlipX(dx < 0);

    if (t === AIR) {
      const onSurface = this.py === SURFACE_ROW && ny === SURFACE_ROW;
      if (!onSurface) this.state.fuel -= moveFuel(this.state.levels);
      this.moveTo(nx, ny);
      return;
    }
    if (dy < 0) return; // 위로는 팔 수 없다. 올라갈 때는 파 놓은 길로.

    this.busy = true;
    this.anim = 'drill';
    const stratum = stratumOf(ny);
    const ms = digMs(this.state.levels, stratum, t === ROCK);
    this.sfx.play('dig');
    this.digFx.setPosition(cx(nx), cy(ny)).setAlpha(0);
    this.tweens.add({ targets: this.digFx, alpha: 0.6, duration: ms });
    this.tweens.add({
      targets: this.player, x: cx(this.px) + dx * 7, y: cy(this.py) + dy * 7,
      duration: 70, yoyo: true, repeat: Math.max(0, Math.floor(ms / 140) - 1),
      onRepeat: () => this.sfx.play('dig'),
    });
    this.time.delayedCall(ms, () => {
      this.digFx.setAlpha(0);
      this.world.dig(nx, ny);
      this.dropAround(nx, ny);
      this.burst(nx, ny, t === ROCK ? 0x7d8b95 : darken(biomeOf(stratum).soil, 0.8));
      if (t === ROCK) this.cameras.main.shake(90, 0.004);
      this.state.fuel -= digFuel(this.state.levels, stratum);
      this.onDug(t, nx, ny, stratum, true);
      this.moveTo(nx, ny);
    });
  }

  // 캐낸 타일의 결과. byDrill이 아니면(폭약) 가스는 피해 없이 날아간다.
  private onDug(t: number, x: number, y: number, stratum: number, byDrill: boolean): void {
    if (t >= 0) {
      if (this.state.cargoFull()) {
        this.floatText(x, y, '화물칸 가득!', '#ff9d8a');
        this.sfx.play('full');
      } else {
        this.state.cargo.push({ ore: t, stratum });
        this.floatText(x, y, `${ORES[t].name} +${oreValue(t, stratum)}`, '#ffe08a');
        this.sfx.play('ore');
      }
    } else if (t === GAS && byDrill) {
      const dmg = gasDamage(stratum);
      this.state.hull -= dmg;
      this.floatText(x, y, `가스 폭발 -${dmg}`, '#ff9d8a');
      this.cameras.main.shake(180, 0.008);
      this.sfx.play('boom');
    } else if (byDrill) {
      this.sfx.play('crumble');
    }
  }

  private moveTo(nx: number, ny: number): void {
    this.busy = true;
    this.anim = 'walk';
    const fromBelow = this.py >= 0;
    this.tweens.killTweensOf(this.player);
    this.tweens.add({
      targets: this.player, x: cx(nx), y: cy(ny), duration: moveMs(this.state.levels),
      onComplete: () => {
        this.px = nx;
        this.py = ny;
        this.busy = false;
        this.anim = 'idle';
        this.afterStep(fromBelow);
      },
    });
  }

  private afterStep(fromBelow: boolean): void {
    if (this.py > this.state.bestRow) {
      const before = this.state.checkpoints().length;
      this.state.bestRow = this.py;
      const stops = this.state.checkpoints();
      if (stops.length > before) {
        const row = stops[stops.length - 1];
        this.openStation(row);
        this.floatText(this.px, this.py, `${row * METERS_PER_ROW}m 엘리베이터 개통!`, '#b5f0dc');
        this.sfx.play('upgrade');
      }
    }
    if (this.py >= 0 && (this.state.fuel <= 0 || this.state.hull <= 0)) {
      this.rescue();
      return;
    }
    if (this.py === SURFACE_ROW && fromBelow) this.arriveAtSurface(false);
    this.refreshUi();
  }

  // ---------- 엘리베이터 ----------

  // 정거장 칸을 비우고 표지를 세운다. 정거장은 기지 바로 아래 줄기에 있다.
  private openStation(row: number): void {
    this.world.dig(BASE_COL, row);
    this.dropAround(BASE_COL, row);
    if (!this.stations.has(row)) {
      this.stations.set(row, this.add.image(cx(BASE_COL), cy(row), 'station').setDisplaySize(TILE, TILE).setDepth(2));
    }
  }

  private atStation(): boolean {
    return this.py > 0 && this.px === BASE_COL && this.stations.has(this.py);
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
    if (rescued) this.sfx.play('rescue');
    else if (report.soldCount > 0) this.sfx.play('sell');
    this.ui.openBase(this.state, report, rescued, lost);
    this.refreshUi();
  }

  private rescue(): void {
    const lost = this.state.rescue();
    this.teleport(BASE_COL, SURFACE_ROW);
    this.arriveAtSurface(true, lost);
  }

  // ---------- UI에서 오는 명령 ----------

  // 오른쪽 큰 버튼: 지상에서는 기지 열기, 정거장에서는 엘리베이터 타기
  private mainAction(): void {
    if (this.busy) return;
    if (this.py === SURFACE_ROW) {
      this.ui.openBase(this.state, null, false, 0);
    } else if (this.atStation()) {
      this.sfx.play('elevator');
      this.teleport(BASE_COL, SURFACE_ROW);
      this.arriveAtSurface(false);
    }
  }

  private startAt(row: number): void {
    if (row > 0 && this.stations.has(row)) {
      this.sfx.play('elevator');
      this.teleport(BASE_COL, row);
    }
    this.ui.closeBase();
    this.refreshUi();
  }

  private buyUpgrade(id: UpgradeId): void {
    if (!this.state.upgrade(id)) return;
    this.sfx.play('upgrade');
    this.save();
    this.ui.renderBase(this.state);
    this.refreshUi();
  }

  private buyItem(id: ItemId): void {
    if (!this.state.buyItem(id)) return;
    this.sfx.play('sell');
    this.save();
    this.ui.renderBase(this.state);
    this.refreshUi();
  }

  private useItem(id: ItemId): void {
    if (this.busy || this.ui.panelOpen) return;
    if (this.py < 0 || this.state.items[id] <= 0) {
      this.sfx.play('deny');
      return;
    }
    this.state.items[id] -= 1;
    if (id === 'bomb') this.explode();
    else this.scan();
    this.refreshUi();
  }

  // 폭약: 주변 8칸을 부순다. 바위도 부서지고, 광물은 화물칸에 담긴다.
  private explode(): void {
    this.sfx.play('boom');
    this.cameras.main.shake(260, 0.012);
    const flash = this.add.circle(cx(this.px), cy(this.py), TILE * 1.5, 0xffe08a, 0.85).setDepth(32);
    this.tweens.add({ targets: flash, alpha: 0, scale: 1.3, duration: 320, onComplete: () => flash.destroy() });
    for (let dy = -1; dy <= 1; dy++) {
      for (let dx = -1; dx <= 1; dx++) {
        const x = this.px + dx;
        const y = this.py + dy;
        if ((dx === 0 && dy === 0) || y < 0 || x < 0 || x >= WORLD_W) continue;
        const t = this.world.dig(x, y);
        if (t === AIR) continue;
        this.burst(x, y, t === ROCK ? 0x7d8b95 : darken(biomeOf(stratumOf(y)).soil, 0.8));
        this.onDug(t, x, y, stratumOf(y), false);
      }
    }
    this.dropAround(this.px, this.py, 2);
  }

  // 탐지기: 반경 안의 숨은 가스 주머니를 드러내고, 광물을 반짝이게 한다.
  private scan(): void {
    this.sfx.play('scan');
    const ring = this.add.circle(cx(this.px), cy(this.py), TILE * SCAN_RADIUS, 0x5fd0b0, 0).setStrokeStyle(4, 0x5fd0b0).setDepth(32).setScale(0.05);
    this.tweens.add({ targets: ring, scale: 1, alpha: 0, duration: 700, ease: 'Cubic.easeOut', onComplete: () => ring.destroy() });
    let found = 0;
    for (let dy = -SCAN_RADIUS; dy <= SCAN_RADIUS; dy++) {
      for (let dx = -SCAN_RADIUS; dx <= SCAN_RADIUS; dx++) {
        if (dx * dx + dy * dy > SCAN_RADIUS * SCAN_RADIUS) continue;
        const x = this.px + dx;
        const y = this.py + dy;
        if (y < 0 || x < 0 || x >= WORLD_W) continue;
        const t = this.world.get(x, y);
        const key = World.key(x, y);
        if (t === GAS && !this.revealed.has(key)) {
          this.revealed.add(key);
          this.dropTile(x, y); // 다음 프레임에 가스 표시와 함께 다시 그려진다
          found++;
        } else if (t >= 0) {
          const over = this.tiles.get(key)?.over;
          if (over) {
            const s = over.scaleX;
            this.tweens.add({ targets: over, scale: s * 1.25, duration: 180, yoyo: true, repeat: 2, onComplete: () => over.setScale(s) });
          }
        }
      }
    }
    this.floatText(this.px, this.py, found > 0 ? `가스 주머니 ${found}곳 발견` : '근처에 가스 없음', '#b5f0dc');
  }

  private applySettings(s: Settings): void {
    this.settings = s;
    this.sfx.enabled = s.sound;
    saveSettings(safeStorage(), s);
  }

  private resetGame(): void {
    this.state = new GameState();
    this.world = new World(this.state.seed);
    this.save();
    window.location.reload();
  }

  private save(): void {
    if (!this.state) return;
    this.state.save(safeStorage(), this.world.dug);
  }

  private refreshUi(): void {
    const need = this.state.climbFuel(this.px, this.py);
    const low = this.py >= 0 && this.state.fuel < need * 1.4 + 3;
    if (low && !this.lowFuel) this.sfx.play('alarm');
    this.lowFuel = low;
    this.ui.update(this.state, this.py, { atStation: this.atStation(), lowFuel: low });
  }

  // ---------- 연출 ----------

  private burst(col: number, row: number, color: number): void {
    for (let i = 0; i < 9; i++) {
      const size = 3 + Math.random() * 6;
      const bit = this.add.rectangle(cx(col) + (Math.random() - 0.5) * 24, cy(row) + (Math.random() - 0.5) * 24, size, size, i % 3 === 0 ? darken(color, 0.6) : color).setDepth(9).setAngle(Math.random() * 90);
      const a = Math.random() * Math.PI * 2;
      const d = 14 + Math.random() * 26;
      this.tweens.add({
        targets: bit, x: bit.x + Math.cos(a) * d, y: bit.y + Math.sin(a) * d + 16, alpha: 0, angle: bit.angle + 200,
        duration: 300 + Math.random() * 220, ease: 'Cubic.easeOut', onComplete: () => bit.destroy(),
      });
    }
  }

  private floatText(col: number, row: number, text: string, color: string): void {
    const t = this.add.text(cx(col), cy(row) - 18, text, {
      fontFamily: "'Chakra Petch', 'IBM Plex Sans KR', sans-serif", fontStyle: 'bold', fontSize: '15px', color,
      stroke: '#0b0f12', strokeThickness: 4,
    }).setOrigin(0.5).setDepth(40).setResolution(Math.max(1, this.cameras.main.zoom));
    this.tweens.add({ targets: t, y: t.y - 34, alpha: 0, duration: 900, ease: 'Cubic.easeOut', onComplete: () => t.destroy() });
  }
}
