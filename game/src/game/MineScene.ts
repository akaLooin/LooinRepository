import Phaser from 'phaser';
import {
  AIR_ACCEL, BASE_COL, BODY_HALF_H as HH, BODY_HALF_W as HW, BOOST_ACCEL, BOOST_SPEED, GRAVITY, MAX_FALL,
  SCAN_RADIUS, SKY_LIMIT, SURFACE_ROW, TILE, VIEW_H, WALK_ACCEL, WALK_SPEED, WORLD_W, biomeOf, CHOKE_DAMAGE, OXYGEN_REFILL,
  digMs, maxOxygen, oxygenPerSec, fallDamage, gasDamage, oreValue, speedScale, stratumOf, ItemId, METERS_PER_ROW, ORES, UpgradeId,
} from './config';
import { GameState } from './state';
import { AIR, GAS, ROCK, World, hash01 } from './world';
import {
  BASE_H, BASE_W, EDGE_H, EDGE_ORIGIN, GRASS_H, GRASS_ORIGIN, GLOW_SIZE, LIGHT_SIZE, MOUNTAIN_H, MOUNTAIN_W, Pose, ROCK_VARIANTS,
  SKY_BAND, SOIL_VARIANTS, loadTextures, oreKey, playerKey, crackKey, CRACK_STAGES, rockKey, soilKey,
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
// 그 칸 바닥에 서 있을 때의 몸 중심 높이
const standY = (row: number) => (row + 1) * TILE - HH - 0.01;
const approach = (v: number, target: number, step: number) => (v < target ? Math.min(target, v + step) : Math.max(target, v - step));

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
  private crack!: Phaser.GameObjects.Image;
  private light!: Phaser.GameObjects.Image;
  private glow!: Phaser.GameObjects.Image;
  private pose: Pose = 'front';
  private anim: 'idle' | 'walk' | 'drill' = 'idle';
  private frameKey = '';
  private flame!: Phaser.GameObjects.Image;
  // 움직임
  private vx = 0;
  private vy = 0;
  private grounded = true;
  private thrust = false;
  private facing = 1;
  private wentUnder = false; // 땅속에 다녀왔는지 (지상 도착 판정)
  private lastHud = 0;
  private tiles = new Map<number, TileView>();
  private pool: Phaser.GameObjects.Image[] = [];
  private revealed = new Set<number>(); // 탐지기로 찾아낸 가스 주머니
  private stations = new Map<number, Phaser.GameObjects.Image>();
  private lowAir = false;
  private choke = 0; // 산소가 없을 때 쌓이는 피해(소수점)
  private drill: { col: number; row: number; dx: number; dy: number; tile: number; ms: number; p: number; stage: number; chip: number; soil: number } | null = null;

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
    this.player = this.add.image(cx(this.px), standY(this.py), playerKey('front', 0, 0)).setDisplaySize(46, 50).setDepth(10);
    this.crack = this.add.image(0, 0, crackKey(0)).setDisplaySize(TILE, TILE).setDepth(4).setVisible(false);
    this.flame = this.add.image(0, 0, 'flame').setOrigin(0.5, 0).setDisplaySize(24, 26).setDepth(9).setVisible(false).setBlendMode(Phaser.BlendModes.ADD);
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

  update(time: number, delta: number): void {
    if (!this.player) return;
    const dt = Math.min(delta, 34) / 1000;
    if (!this.busy) this.stepPhysics(dt, this.ui.panelOpen ? { x: 0, y: 0 } : this.ui.direction());
    this.syncTiles();
    // 헤드램프: 땅속으로 들어갈수록 주변이 어두워지고 램프 빛만 남는다
    const under = Phaser.Math.Clamp((this.player.y / TILE + 0.6) / 3, 0, 1);
    this.light.setPosition(this.player.x, this.player.y).setAlpha(under);
    this.glow.setPosition(this.player.x, this.player.y - 6).setAlpha(under);
    this.applyAnim(time);
    if (time - this.lastHud > 140) {
      this.lastHud = time;
      this.refreshUi();
    }
  }

  // ---------- 움직임: 걷기, 부스터, 낙하 ----------

  // 몸통이 그 자리에 있으면 땅에 박히는가
  private hits(x: number, y: number): boolean {
    const c0 = Math.floor((x - HW) / TILE);
    const c1 = Math.floor((x + HW) / TILE);
    const r0 = Math.floor((y - HH) / TILE);
    const r1 = Math.floor((y + HH) / TILE);
    for (let r = r0; r <= r1; r++) for (let c = c0; c <= c1; c++) if (this.world.get(c, r) !== AIR) return true;
    return false;
  }

  private stepPhysics(dt: number, input: { x: number; y: number }): void {
    const l = this.state.levels;
    const sp = speedScale(l);
    const p = this.player;
    const underground = this.py >= 0;

    this.vx = approach(this.vx, input.x * WALK_SPEED * sp, (this.grounded ? WALK_ACCEL : AIR_ACCEL) * dt);
    if (input.x !== 0) this.facing = input.x;

    // 위를 누르면 발 부스터로 올라가고, 놓으면 떨어진다
    this.thrust = input.y < 0;
    if (this.thrust) {
      this.vy = approach(this.vy, -BOOST_SPEED * sp, BOOST_ACCEL * dt);
    } else {
      this.vy = Math.min(MAX_FALL, this.vy + GRAVITY * dt);
    }
    this.sfx.setThrust(this.thrust);

    let blocked = 0;
    let x = Phaser.Math.Clamp(p.x + this.vx * dt, HW, WORLD_W * TILE - HW);
    if (this.hits(x, p.y)) {
      blocked = Math.sign(this.vx) || input.x;
      x = blocked > 0 ? Math.floor((x + HW) / TILE) * TILE - HW - 0.01 : (Math.floor((x - HW) / TILE) + 1) * TILE + HW + 0.01;
      this.vx = 0;
    }

    const wasGrounded = this.grounded;
    this.grounded = false;
    let y = p.y + this.vy * dt;
    if (y < SKY_LIMIT) {
      y = SKY_LIMIT;
      this.vy = 0;
    }
    if (this.hits(x, y)) {
      if (this.vy > 0) {
        y = Math.floor((y + HH) / TILE) * TILE - HH - 0.01;
        this.grounded = true;
        if (!wasGrounded) this.land(this.vy);
      } else {
        y = (Math.floor((y - HH) / TILE) + 1) * TILE + HH + 0.01;
      }
      this.vy = 0;
    }
    p.setPosition(x, y);
    this.enterCell(Math.floor(x / TILE), Math.floor(y / TILE));

    // 산소: 땅속에서는 시간이 갈수록 줄고, 지상과 정거장에서는 다시 찬다. 바닥나면 선체가 깎인다.
    if (underground && !this.atStation()) {
      this.state.oxygen = Math.max(0, this.state.oxygen - oxygenPerSec(this.py) * dt);
      if (this.state.oxygen <= 0) {
        this.choke += CHOKE_DAMAGE * dt;
        const dmg = Math.floor(this.choke);
        this.choke -= dmg;
        this.state.hull -= dmg;
      }
    } else {
      this.state.oxygen = Math.min(maxOxygen(l), this.state.oxygen + OXYGEN_REFILL * dt);
      this.choke = 0;
    }
    if (this.py >= 0 && this.state.hull <= 0) {
      this.rescue();
      return;
    }
    if (this.py === SURFACE_ROW && this.wentUnder) {
      // 갱도 밖으로 올라오면 도착. 구멍 바로 옆 단단한 땅에 내려 준다(도로 떨어지지 않게).
      this.wentUnder = false;
      const col = this.solidSurfaceCol(this.px);
      this.vx = 0;
      this.vy = 0;
      this.grounded = true;
      this.thrust = false;
      this.sfx.setThrust(false);
      this.px = col;
      p.setPosition(cx(col), standY(SURFACE_ROW));
      this.arriveAtSurface(false);
      return;
    }
    // 굴착은 땅을 딛고 있을 때만: 아래를 누르면 발밑을, 벽에 붙어 밀면 옆을 판다
    // 누르고 있는 동안만 파 들어가고, 떼면 그만둔다
    if (this.grounded && !this.thrust && input.y > 0) this.drillAt(this.px, this.py + 1, 0, 1, dt);
    else if (this.grounded && !this.thrust && blocked !== 0 && input.x === blocked) this.drillAt(this.px + blocked, this.py, blocked, 0, dt);
    else this.stopDrill();
  }

  // 바닥에 닿았을 때: 빠르게 떨어졌으면 선체가 상한다
  private land(speed: number): void {
    if (speed > 240) {
      const row = Math.floor((this.player.y + HH + 2) / TILE);
      this.dust(this.player.x, this.player.y + HH, row >= 0 ? darken(biomeOf(stratumOf(row)).soil, 0.85) : 0x8a7a66, speed > 420 ? 8 : 4);
      this.sfx.play('crumble');
    }
    const dmg = fallDamage(speed);
    if (dmg > 0) {
      this.state.hull -= dmg;
      this.floatText(Math.floor(this.player.x / TILE), Math.floor(this.player.y / TILE), `추락 -${dmg}`, '#ff9d8a');
      this.cameras.main.shake(160, 0.007);
    }
  }

  // 서 있는 칸이 바뀌었을 때
  private enterCell(col: number, row: number): void {
    if (col === this.px && row === this.py) return;
    this.px = col;
    this.py = row;
    if (row >= 0) this.wentUnder = true;
    if (row > this.state.bestRow) {
      const before = this.state.checkpoints().length;
      this.state.bestRow = row;
      const stops = this.state.checkpoints();
      if (stops.length > before) {
        const station = stops[stops.length - 1];
        this.openStation(station);
        this.floatText(col, row, `${station * METERS_PER_ROW}m 엘리베이터 개통!`, '#b5f0dc');
        this.sfx.play('upgrade');
      }
    }
  }

  private applyAnim(time: number): void {
    if (this.drill) {
      this.anim = 'drill';
      this.pose = this.drill.dx !== 0 ? 'side' : 'front';
    } else if (!this.busy) {
      if (!this.grounded) {
        this.pose = 'front';
        this.anim = 'idle';
      } else if (Math.abs(this.vx) > 14) {
        this.pose = 'side';
        this.anim = 'walk';
      } else {
        this.anim = 'idle';
      }
    }
    const legs = this.anim === 'walk' ? 1 + (Math.floor(time / 150) % 2) : 0;
    const spin = this.anim === 'drill' ? Math.floor(time / 55) % 2 : 0;
    const key = playerKey(this.pose, legs, spin);
    if (key !== this.frameKey) {
      this.frameKey = key;
      this.player.setTexture(key);
    }
    this.player.setFlipX(this.pose === 'side' && this.facing < 0);
    // 공중에서는 가는 쪽으로 몸이 살짝 기운다
    const lean = !this.grounded && !this.busy ? (this.vx / WALK_SPEED) * 8 : 0;
    this.player.setAngle(this.player.angle + (lean - this.player.angle) * 0.2);
    const flameOn = this.thrust && !this.busy;
    this.flame.setVisible(flameOn);
    if (flameOn) {
      this.flame.setPosition(this.player.x, this.player.y + HH - 3).setDisplaySize(24, 20 + Math.random() * 12).setAlpha(0.75 + Math.random() * 0.25);
      if (Math.random() < 0.3) this.dust(this.player.x + (Math.random() - 0.5) * 10, this.player.y + HH + 14, 0xffb84a, 1);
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

  private stopDrill(): void {
    if (!this.drill) return;
    this.drill = null;
    this.crack.setVisible(false);
  }

  // 드릴을 대고 있는 동안 매 프레임 불린다. 칸에 금이 가다가 다 부서지면 길이 열린다.
  private drillAt(col: number, row: number, dx: number, dy: number, dt: number): void {
    const t = col < 0 || col >= WORLD_W ? AIR : this.world.get(col, row);
    if (t === AIR) return this.stopDrill();
    if (t === ROCK) {
      // 바위는 드릴이 들어가지 않는다: 헛도는 모션과 불꽃만 나온다
      if (!this.drill || this.drill.col !== col || this.drill.row !== row) {
        this.stopDrill();
        this.drill = { col, row, dx, dy, tile: t, ms: Infinity, p: 0, stage: 0, chip: 0, soil: 0x9aa4ab };
      }
      const d = this.drill;
      if (dx !== 0) this.facing = dx;
      d.chip -= dt;
      if (d.chip <= 0) {
        d.chip = 0.13;
        this.sfx.play('dig');
        this.dust(this.player.x + dx * 22, this.player.y + (dy ? HH : 4), Math.random() < 0.5 ? 0xffd27a : d.soil, 2);
      }
      return;
    }
    const stratum = stratumOf(row);
    let d = this.drill;
    if (!d || d.col !== col || d.row !== row) {
      d = this.drill = {
        col, row, dx, dy, tile: t, ms: digMs(this.state.levels, stratum, t), p: 0, stage: -1, chip: 0,
        soil: darken(biomeOf(stratum).soil, 0.8),
      };
    }
    if (dx !== 0) this.facing = dx;
    // 아래로 팔 때는 칸 가운데로 자리를 잡는다 (옆 칸에 걸쳐 서 있으면 못 내려가니까)
    if (dy !== 0) {
      const nx = this.player.x + (cx(this.px) - this.player.x) * Math.min(1, 12 * dt);
      if (!this.hits(nx, this.player.y)) this.player.x = nx;
      this.vx = 0;
    }
    d.p += (dt * 1000) / d.ms;
    const stage = Math.min(CRACK_STAGES - 1, Math.floor(d.p * CRACK_STAGES));
    if (stage !== d.stage) {
      // 단계가 넘어갈 때마다 조각이 떨어져 나간다
      d.stage = stage;
      this.crack.setTexture(crackKey(stage)).setVisible(true);
      if (stage > 0) {
        this.dust(cx(col) - dx * 14, cy(row) - dy * 14, d.soil, 3 + stage);
        this.sfx.play('crumble');
      }
    }
    // 드릴이 떠는 만큼 금도 떤다
    this.crack.setPosition(cx(col) + (Math.random() - 0.5) * 1.6, cy(row) + (Math.random() - 0.5) * 1.6);
    d.chip -= dt;
    if (d.chip <= 0) {
      d.chip = 0.13;
      this.sfx.play('dig');
      this.dust(this.player.x + dx * 22, this.player.y + (dy ? HH : 4), d.soil, 2);
    }
    if (d.p < 1) return;
    this.stopDrill();
    this.world.dig(col, row);
    this.dropAround(col, row);
    this.burst(col, row, d.soil);
    this.onDug(t, col, row, stratum, true);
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

  // 지상에서 발 디딜 수 있는 가장 가까운 칸 (갱도 입구 위에 내려놓으면 도로 떨어지니까)
  private solidSurfaceCol(from: number): number {
    for (let d = 0; d < WORLD_W; d++) {
      const c = [from + d, from - d].find((k) => k >= 0 && k < WORLD_W && this.world.get(k, 0) !== AIR);
      if (c !== undefined) return c;
    }
    return from;
  }

  private teleport(col: number, row: number): void {
    this.stopDrill();
    if (row === SURFACE_ROW) col = this.solidSurfaceCol(col);
    this.tweens.killTweensOf(this.player);
    this.px = col;
    this.py = row;
    this.vx = 0;
    this.vy = 0;
    this.grounded = true;
    this.wentUnder = row >= 0;
    this.player.setPosition(cx(col), standY(row)).setAngle(0);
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
    const need = this.state.climbOxygen(this.px, this.py);
    const low = this.py >= 0 && !this.atStation() && this.state.oxygen < need * 1.5 + 8;
    if (low && !this.lowAir) this.sfx.play('alarm');
    this.lowAir = low;
    this.ui.update(this.state, this.py, { atStation: this.atStation(), lowAir: low });
  }

  // ---------- 연출 ----------

  // 발밑이나 드릴 끝에서 튀는 작은 부스러기
  private dust(x: number, y: number, color: number, count: number): void {
    for (let i = 0; i < count; i++) {
      const size = 2 + Math.random() * 3.5;
      const bit = this.add.rectangle(x + (Math.random() - 0.5) * 16, y, size, size, color).setDepth(9);
      this.tweens.add({
        targets: bit, x: bit.x + (Math.random() - 0.5) * 36, y: bit.y - 6 - Math.random() * 16, alpha: 0,
        duration: 260 + Math.random() * 200, ease: 'Cubic.easeOut', onComplete: () => bit.destroy(),
      });
    }
  }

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
