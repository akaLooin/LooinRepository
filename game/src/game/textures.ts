import Phaser from 'phaser';
import { ORES, TILE } from './config';

// 그림은 전부 코드로 그린다. 지형·광물은 캔버스에 절차적으로, 캐릭터·건물은 SVG로.
// 기기 해상도(scale)에 맞춰 크게 그려서 확대해도 흐려지지 않게 한다.

type Ctx = CanvasRenderingContext2D;
const OUT = '#0e1215';

// 시드 고정 난수: 같은 그림이 매번 똑같이 나온다
const rng = (seed: number) => () => {
  seed = (seed + 0x6d2b79f5) | 0;
  let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
  t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
  return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
};

const canvasTex = (scene: Phaser.Scene, key: string, w: number, h: number, scale: number, draw: (ctx: Ctx) => void): void => {
  if (scene.textures.exists(key)) scene.textures.remove(key);
  const tex = scene.textures.createCanvas(key, Math.round(w * scale), Math.round(h * scale))!;
  const ctx = tex.getContext();
  ctx.scale(scale, scale);
  draw(ctx);
  tex.refresh();
};

export const SOIL_VARIANTS = 8;
export const EDGE_H = 22;
export const EDGE_ORIGIN = 16 / EDGE_H; // 이 지점이 타일 경계에 놓인다
export const GRASS_H = 16;
export const GRASS_ORIGIN = 11 / GRASS_H;

// 흙: 회색조로 그려 두고 지층 색으로 틴트한다. 알갱이, 자갈, 지층 결.
const drawSoil = (seed: number) => (ctx: Ctx) => {
  const r = rng(seed);
  ctx.fillStyle = '#c6c6c6';
  ctx.fillRect(0, 0, TILE, TILE);
  for (let i = 0; i < 110; i++) {
    const a = 0.03 + r() * 0.09;
    ctx.fillStyle = r() < 0.5 ? `rgba(255,255,255,${a})` : `rgba(0,0,0,${a})`;
    const s = 1 + r() * 4.5;
    ctx.fillRect(r() * TILE, r() * TILE, s, s * (0.5 + r() * 0.6));
  }
  ctx.lineWidth = 1.2;
  for (let i = 0; i < 2; i++) {
    const y0 = 8 + r() * 36;
    ctx.strokeStyle = `rgba(0,0,0,${0.07 + r() * 0.06})`;
    ctx.beginPath();
    ctx.moveTo(0, y0);
    ctx.bezierCurveTo(14, y0 + (r() - 0.5) * 9, 36, y0 + (r() - 0.5) * 9, TILE, y0 + (r() - 0.5) * 5);
    ctx.stroke();
  }
  const pebbles = 2 + Math.floor(r() * 4);
  for (let i = 0; i < pebbles; i++) {
    const x = 6 + r() * 40;
    const y = 6 + r() * 40;
    const rx = 2 + r() * 3.2;
    const ry = rx * (0.6 + r() * 0.3);
    const rot = r() * Math.PI;
    ctx.fillStyle = 'rgba(0,0,0,.28)';
    ctx.beginPath(); ctx.ellipse(x + 0.7, y + 1, rx, ry, rot, 0, Math.PI * 2); ctx.fill();
    ctx.fillStyle = '#dcdcdc';
    ctx.beginPath(); ctx.ellipse(x, y, rx, ry, rot, 0, Math.PI * 2); ctx.fill();
    ctx.fillStyle = 'rgba(255,255,255,.55)';
    ctx.beginPath(); ctx.ellipse(x - rx * 0.3, y - ry * 0.35, rx * 0.35, ry * 0.3, rot, 0, Math.PI * 2); ctx.fill();
  }
};

// 파낸 자리 뒤로 보이는 안쪽 벽: 어둡고 거친 암벽
const drawWall = (ctx: Ctx) => {
  const r = rng(77);
  ctx.fillStyle = '#8a8a8a';
  ctx.fillRect(0, 0, TILE, TILE);
  for (let i = 0; i < 70; i++) {
    ctx.fillStyle = `rgba(0,0,0,${0.05 + r() * 0.14})`;
    const s = 3 + r() * 9;
    ctx.fillRect(r() * TILE - 3, r() * TILE - 3, s, s * (0.4 + r() * 0.7));
  }
  ctx.strokeStyle = 'rgba(0,0,0,.3)';
  ctx.lineWidth = 1;
  for (let i = 0; i < 5; i++) {
    let x = r() * TILE;
    let y = r() * TILE;
    ctx.beginPath();
    ctx.moveTo(x, y);
    for (let k = 0; k < 3; k++) {
      x += (r() - 0.5) * 16;
      y += (r() - 0.3) * 12;
      ctx.lineTo(x, y);
    }
    ctx.stroke();
  }
};

// 바위: 흙에 박힌 불규칙한 돌덩이. 바탕은 투명하고 흙 타일 위에 얹는다.
export const ROCK_VARIANTS = 3;
const drawRock = (seed: number) => (ctx: Ctx) => {
  const r = rng(seed);
  const c = TILE / 2;
  const pts: [number, number][] = [];
  const n = 11;
  for (let k = 0; k < n; k++) {
    const a = (k / n) * Math.PI * 2 + (r() - 0.5) * 0.25;
    const d = 19 + r() * 6.5;
    pts.push([c + Math.cos(a) * d, c + 1 + Math.sin(a) * d * 0.94]);
  }
  const outline = (dx = 0, dy = 0) => {
    ctx.beginPath();
    pts.forEach(([x, y]) => ctx.lineTo(x + dx, y + dy));
    ctx.closePath();
  };
  // 돌이 흙에 박힌 자리의 그늘
  outline(1.5, 2.5);
  ctx.fillStyle = 'rgba(0,0,0,.4)';
  ctx.fill();
  outline();
  ctx.fillStyle = '#4d5861';
  ctx.fill();
  ctx.save();
  ctx.clip();
  const shades = ['#5b6871', '#414b53', '#56626b', '#39434a', '#64717b'];
  for (let i = 0; i < 8; i++) {
    const x = 6 + r() * 40;
    const y = 6 + r() * 40;
    ctx.fillStyle = shades[i % shades.length];
    ctx.beginPath();
    for (let k = 0; k < 5; k++) {
      const a = (k / 5) * Math.PI * 2 + r() * 0.5;
      const d = 6 + r() * 11;
      ctx.lineTo(x + Math.cos(a) * d, y + Math.sin(a) * d);
    }
    ctx.closePath();
    ctx.fill();
  }
  // 위쪽은 빛을 받고 아래쪽은 어둡다
  const g = ctx.createLinearGradient(0, 4, 0, TILE);
  g.addColorStop(0, 'rgba(255,255,255,.16)');
  g.addColorStop(0.45, 'rgba(255,255,255,0)');
  g.addColorStop(1, 'rgba(0,0,0,.34)');
  ctx.fillStyle = g;
  ctx.fillRect(0, 0, TILE, TILE);
  ctx.strokeStyle = '#242b30';
  ctx.lineWidth = 1.3;
  ctx.lineJoin = 'round';
  for (let i = 0; i < 3; i++) {
    let x = 12 + r() * 28;
    let y = 6 + r() * 12;
    ctx.beginPath();
    ctx.moveTo(x, y);
    for (let k = 0; k < 4; k++) {
      x += (r() - 0.5) * 15;
      y += 4 + r() * 8;
      ctx.lineTo(x, y);
    }
    ctx.stroke();
  }
  ctx.restore();
  outline();
  ctx.strokeStyle = '#1b2126';
  ctx.lineWidth = 1.4;
  ctx.stroke();
};

// 파낸 면의 가장자리: 바깥쪽으로는 그림자, 안쪽으로는 밝은 테
const drawEdge = (ctx: Ctx) => {
  const g = ctx.createLinearGradient(0, 0, 0, 16);
  g.addColorStop(0, 'rgba(0,0,0,0)');
  g.addColorStop(1, 'rgba(0,0,0,.5)');
  ctx.fillStyle = g;
  ctx.fillRect(0, 0, TILE, 16);
  ctx.fillStyle = 'rgba(0,0,0,.6)';
  ctx.fillRect(0, 16, TILE, 1.6);
  const rim = ctx.createLinearGradient(0, 17.6, 0, EDGE_H);
  rim.addColorStop(0, 'rgba(255,255,255,.26)');
  rim.addColorStop(1, 'rgba(255,255,255,0)');
  ctx.fillStyle = rim;
  ctx.fillRect(0, 17.6, TILE, EDGE_H - 17.6);
};

// 지표면의 풀
const drawGrass = (ctx: Ctx) => {
  const r = rng(9);
  ctx.fillStyle = '#2f4a2c';
  ctx.fillRect(0, 9, TILE, GRASS_H - 9);
  ctx.fillStyle = '#48703a';
  ctx.fillRect(0, 9, TILE, 3);
  for (let x = 0; x < TILE; x += 2.6) {
    const h = 3 + r() * 7;
    ctx.fillStyle = r() < 0.5 ? '#48703a' : '#5d8a45';
    ctx.beginPath();
    ctx.moveTo(x, 11);
    ctx.lineTo(x + 1.3 + (r() - 0.5) * 2, 11 - h);
    ctx.lineTo(x + 2.6, 11);
    ctx.fill();
  }
};

const GEMS = new Set(['emerald', 'ruby', 'diamond']);

const shard = (ctx: Ctx, x: number, y: number, ang: number, len: number, wid: number, light: string, dark: string) => {
  ctx.save();
  ctx.translate(x, y);
  ctx.rotate(ang);
  ctx.beginPath();
  ctx.moveTo(0, -len); ctx.lineTo(wid / 2, -len * 0.4); ctx.lineTo(wid * 0.38, 0); ctx.lineTo(-wid * 0.38, 0); ctx.lineTo(-wid / 2, -len * 0.4);
  ctx.closePath();
  ctx.fillStyle = dark;
  ctx.fill();
  ctx.strokeStyle = 'rgba(0,0,0,.55)';
  ctx.lineWidth = 1;
  ctx.stroke();
  ctx.beginPath();
  ctx.moveTo(0, -len); ctx.lineTo(-wid / 2, -len * 0.4); ctx.lineTo(-wid * 0.38, 0); ctx.lineTo(0, 0);
  ctx.closePath();
  ctx.fillStyle = light;
  ctx.fill();
  ctx.fillStyle = 'rgba(255,255,255,.75)';
  ctx.fillRect(-wid * 0.3, -len * 0.62, 1.4, len * 0.22);
  ctx.restore();
};

const nugget = (ctx: Ctx, r: () => number, x: number, y: number, rad: number, light: string, dark: string) => {
  const pts: [number, number][] = [];
  for (let k = 0; k < 7; k++) {
    const a = (k / 7) * Math.PI * 2;
    const d = rad * (0.75 + r() * 0.4);
    pts.push([x + Math.cos(a) * d, y + Math.sin(a) * d * 0.85]);
  }
  const path = (scale: number, ox: number, oy: number) => {
    ctx.beginPath();
    pts.forEach(([px, py]) => ctx.lineTo(x + (px - x) * scale + ox, y + (py - y) * scale + oy));
    ctx.closePath();
  };
  path(1, 0, 0);
  ctx.fillStyle = dark;
  ctx.fill();
  ctx.strokeStyle = 'rgba(0,0,0,.55)';
  ctx.lineWidth = 1;
  ctx.stroke();
  path(0.6, -rad * 0.2, -rad * 0.22);
  ctx.fillStyle = light;
  ctx.fill();
  ctx.fillStyle = 'rgba(255,255,255,.8)';
  ctx.fillRect(x - rad * 0.45, y - rad * 0.5, 1.5, 1.5);
};

// 광물: 보석은 뾰족한 결정 무리, 금속·석탄은 박혀 있는 덩어리
const drawOre = (id: string, light: string, dark: string) => (ctx: Ctx) => {
  const r = rng(id.length * 131 + id.charCodeAt(0));
  ctx.fillStyle = 'rgba(0,0,0,.28)';
  ctx.beginPath(); ctx.ellipse(26, 37, 17, 6, 0, 0, Math.PI * 2); ctx.fill();
  if (GEMS.has(id)) {
    shard(ctx, 17, 38, -0.75, 15, 9, light, dark);
    shard(ctx, 35, 38, 0.7, 16, 9, light, dark);
    shard(ctx, 22, 39, -0.2, 24, 11, light, dark);
    shard(ctx, 30, 39, 0.3, 19, 10, light, dark);
  } else {
    const spots: [number, number, number][] = [[17, 20, 6.5], [33, 17, 5.5], [27, 30, 8], [39, 31, 5], [14, 34, 4.5]];
    for (const [x, y, rad] of spots) nugget(ctx, r, x, y, rad, light, dark);
  }
};

const drawGlint = (ctx: Ctx) => {
  ctx.fillStyle = '#ffffff';
  ctx.beginPath();
  ctx.moveTo(8, 0); ctx.lineTo(9.3, 6.7); ctx.lineTo(16, 8); ctx.lineTo(9.3, 9.3); ctx.lineTo(8, 16); ctx.lineTo(6.7, 9.3); ctx.lineTo(0, 8); ctx.lineTo(6.7, 6.7);
  ctx.fill();
};

const drawGas = (ctx: Ctx) => {
  for (const [x, y, rad] of [[19, 21, 11], [33, 29, 13], [22, 36, 8]] as const) {
    const g = ctx.createRadialGradient(x, y, 0, x, y, rad);
    g.addColorStop(0, 'rgba(190,235,70,.85)');
    g.addColorStop(0.6, 'rgba(150,200,50,.4)');
    g.addColorStop(1, 'rgba(150,200,50,0)');
    ctx.fillStyle = g;
    ctx.beginPath(); ctx.arc(x, y, rad, 0, Math.PI * 2); ctx.fill();
    ctx.strokeStyle = 'rgba(220,255,120,.7)';
    ctx.lineWidth = 1;
    ctx.beginPath(); ctx.arc(x, y, rad * 0.45, 0.3, 2.4); ctx.stroke();
  }
};

// 헤드램프 불빛: 가운데는 뚫려 있고 바깥은 어둡다
export const LIGHT_SIZE = 2800;
const drawLight = (ctx: Ctx) => {
  const g = ctx.createRadialGradient(256, 256, 0, 256, 256, 256);
  g.addColorStop(0, 'rgba(3,5,8,0)');
  g.addColorStop(0.055, 'rgba(3,5,8,0)');
  g.addColorStop(0.11, 'rgba(3,5,8,.42)');
  g.addColorStop(0.19, 'rgba(3,5,8,.8)');
  g.addColorStop(1, 'rgba(3,5,8,.9)');
  ctx.fillStyle = g;
  ctx.fillRect(0, 0, 512, 512);
};

// 굴착 중인 칸에 덧씌우는 금. 단계가 오를수록 금이 길어지고 조각이 떨어져 나간다.
export const CRACK_STAGES = 4;
const drawCrack = (stage: number) => (ctx: Ctx) => {
  let seed = 4242;
  const rnd = () => {
    seed = (seed * 1664525 + 1013904223) >>> 0;
    return seed / 4294967296;
  };
  const arms = 7;
  const paths: [number, number][][] = [];
  for (let a = 0; a < arms; a++) {
    // 모든 단계가 같은 금에서 자라나게, 길이만 단계에 따라 달라진다
    let ang = (a / arms) * Math.PI * 2 + rnd() * 0.5;
    const reach = 7 + rnd() * 5;
    let x = TILE / 2 + (rnd() - 0.5) * 6;
    let y = TILE / 2 + (rnd() - 0.5) * 6;
    const pts: [number, number][] = [[x, y]];
    for (let k = 0; k < 4; k++) {
      ang += (rnd() - 0.5) * 0.9;
      const len = reach * (0.7 + rnd() * 0.6);
      x += Math.cos(ang) * len;
      y += Math.sin(ang) * len;
      pts.push([x, y]);
    }
    const use = a % 2 === 0 || stage > 0 ? Math.min(4, stage + 1 + (a % 2 === 0 ? 1 : 0)) : 0;
    paths.push(pts.slice(0, use + 1));
  }
  // 떨어져 나간 조각 자리 (어두운 구멍)
  const holes = [0, 2, 5, 9][stage];
  for (let h = 0; h < holes; h++) {
    const hx = 8 + rnd() * (TILE - 16);
    const hy = 8 + rnd() * (TILE - 16);
    const r = 3.5 + rnd() * (3 + stage * 1.6);
    ctx.fillStyle = 'rgba(8,6,5,.78)';
    ctx.beginPath();
    for (let k = 0; k < 6; k++) {
      const an = (k / 6) * Math.PI * 2;
      const rr = r * (0.7 + rnd() * 0.5);
      if (k === 0) ctx.moveTo(hx + Math.cos(an) * rr, hy + Math.sin(an) * rr);
      else ctx.lineTo(hx + Math.cos(an) * rr, hy + Math.sin(an) * rr);
    }
    ctx.closePath();
    ctx.fill();
    ctx.strokeStyle = 'rgba(255,235,200,.22)';
    ctx.lineWidth = 0.8;
    ctx.stroke();
  }
  ctx.lineCap = 'round';
  ctx.lineJoin = 'round';
  for (const [color, width, off] of [['rgba(255,235,200,.28)', 1, 1], ['rgba(8,6,5,.9)', 1.6 + stage * 0.35, 0]] as const) {
    ctx.strokeStyle = color;
    ctx.lineWidth = width;
    for (const pts of paths) {
      if (pts.length < 2) continue;
      ctx.beginPath();
      ctx.moveTo(pts[0][0] + off, pts[0][1] + off);
      for (const [x, y] of pts.slice(1)) ctx.lineTo(x + off, y + off);
      ctx.stroke();
    }
  }
};

// 발 부스터 불꽃: 두 발에서 아래로 뿜는다
const drawFlame = (ctx: Ctx) => {
  for (const x of [7.5, 16.5]) {
    const g = ctx.createLinearGradient(0, 0, 0, 26);
    g.addColorStop(0, 'rgba(255,250,220,.95)');
    g.addColorStop(0.3, 'rgba(255,200,90,.85)');
    g.addColorStop(0.7, 'rgba(240,110,40,.5)');
    g.addColorStop(1, 'rgba(240,110,40,0)');
    ctx.fillStyle = g;
    ctx.beginPath();
    ctx.moveTo(x - 4, 0);
    ctx.quadraticCurveTo(x - 5, 12, x, 26);
    ctx.quadraticCurveTo(x + 5, 12, x + 4, 0);
    ctx.fill();
  }
};

// 램프의 따뜻한 빛 번짐
export const GLOW_SIZE = 380;
const drawGlow = (ctx: Ctx) => {
  const g = ctx.createRadialGradient(128, 128, 0, 128, 128, 128);
  g.addColorStop(0, 'rgba(255,196,110,.34)');
  g.addColorStop(0.5, 'rgba(255,170,80,.1)');
  g.addColorStop(1, 'rgba(255,170,80,0)');
  ctx.fillStyle = g;
  ctx.fillRect(0, 0, 256, 256);
};

export const SKY_BAND = 620;
const drawSky = (ctx: Ctx) => {
  const g = ctx.createLinearGradient(0, 0, 0, 256);
  g.addColorStop(0, '#111a26');
  g.addColorStop(0.55, '#2b3a4d');
  g.addColorStop(0.82, '#8a5f52');
  g.addColorStop(1, '#e09a55');
  ctx.fillStyle = g;
  ctx.fillRect(0, 0, 8, 256);
};

export const MOUNTAIN_W = 1040;
export const MOUNTAIN_H = 200;
const drawMountains = (seed: number, color: string, peak: number) => (ctx: Ctx) => {
  const r = rng(seed);
  ctx.fillStyle = color;
  ctx.beginPath();
  ctx.moveTo(0, MOUNTAIN_H);
  const steps = 26;
  const first = MOUNTAIN_H - peak * (0.4 + r() * 0.3);
  ctx.lineTo(0, first);
  for (let i = 1; i < steps; i++) {
    ctx.lineTo((i / steps) * MOUNTAIN_W, MOUNTAIN_H - peak * (0.25 + r() * 0.75));
  }
  ctx.lineTo(MOUNTAIN_W, first); // 양 끝 높이를 맞춰 이어 붙여도 티가 나지 않게
  ctx.lineTo(MOUNTAIN_W, MOUNTAIN_H);
  ctx.fill();
};

// ---------- SVG: 캐릭터와 건물 ----------

const svg = (w: number, h: number, body: string) =>
  `<svg xmlns="http://www.w3.org/2000/svg" width="${w}" height="${h}" viewBox="0 0 ${w} ${h}">${body}</svg>`;

const S = `stroke="${OUT}" stroke-width="1.4" stroke-linejoin="round" stroke-linecap="round"`;

// 정면: 드릴을 아래로 쥐고 있다 (아래로 팔 때, 오르내릴 때)
// legs: 0 서 있음, 1·2 걷는 두 박자 / spin: 드릴 홈이 돌아가는 두 박자
const playerFront = (legs: number, spin: number) => {
  const a = legs === 1 ? 2.6 : 0; // 왼발 들기
  const b = legs === 2 ? 2.6 : 0; // 오른발 들기
  const grooves = spin === 0
    ? 'M19.8 41 L26.4 40 M21 44 L25.4 43 M22.2 47 L24.2 46.4'
    : 'M19.3 39.5 L27 38.6 M20.4 42.5 L25.9 41.5 M21.6 45.5 L24.8 44.8';
  return svg(46, 50,
  `<path d="M16.5 33 H21.5 V${44 - a} H16.5 Z M24.5 33 H29.5 V${44 - b} H24.5 Z" fill="#27424d" ${S}/>
   <path d="M15 ${43.5 - a} H22 V${47 - a} H15 Z M24 ${43.5 - b} H31 V${47 - b} H24 Z" fill="#1b2227" ${S}/>
   <path d="M14.5 19.5 Q23 17 31.5 19.5 L30 34.5 H16 Z" fill="#33606f" ${S}/>
   <path d="M18 19 L19.5 34.5 H26.5 L28 19 Q23 18 18 19 Z" fill="#d9772b" ${S}/>
   <path d="M19 26 H27" stroke="#ffd98a" stroke-width="1.6"/>
   <rect x="20" y="27" width="6" height="11" rx="1" fill="#6d7a84" ${S}/>
   <path d="M20 30 H26 M20 33 H26" stroke="${OUT}" stroke-width="1"/>
   <path d="M18.5 38 H27.5 L23 49.5 Z" fill="#aab6bf" ${S}/>
   <path d="${grooves}" stroke="#56626b" stroke-width="1.1"/>
   <path d="M15 21 L13 28 L19.5 30 M31 21 L33 28 L26.5 30" fill="none" stroke="${OUT}" stroke-width="5.6" stroke-linecap="round" stroke-linejoin="round"/>
   <path d="M15 21 L13 28 L19.5 30 M31 21 L33 28 L26.5 30" fill="none" stroke="#3f7686" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"/>
   <circle cx="19.8" cy="30" r="2.1" fill="#2a3238" ${S}/><circle cx="26.2" cy="30" r="2.1" fill="#2a3238" ${S}/>
   <path d="M17.5 12 Q17.5 19 23 19 Q28.5 19 28.5 12 Z" fill="#e6bf9a" ${S}/>
   <path d="M20.3 14.2 H21.7 M24.3 14.2 H25.7" stroke="${OUT}" stroke-width="1.5" stroke-linecap="round"/>
   <path d="M16 12 Q16 4.5 23 4.5 Q30 4.5 30 12 Z" fill="#edb021" ${S}/>
   <path d="M14.8 12 H31.2" stroke="${OUT}" stroke-width="2.2" stroke-linecap="round"/>
   <path d="M17.5 9 Q20 6 23 6" fill="none" stroke="#ffe08a" stroke-width="1.2" stroke-linecap="round"/>
   <rect x="20.6" y="6.6" width="4.8" height="3.6" rx="1" fill="#fff6d6" ${S}/>`);
};

// 옆모습: 드릴을 앞으로 내민다 (좌우로 팔 때). 오른쪽을 보는 그림이고 왼쪽은 뒤집어 쓴다.
const playerSide = (legs: number, spin: number) => {
  // 뒷다리와 앞다리를 서로 엇갈려 내딛는다
  const back = legs === 1 ? [-3, 0] : legs === 2 ? [2.6, -1.6] : [0, 0];
  const front = legs === 1 ? [2.6, -1.6] : legs === 2 ? [-3, 0] : [0, 0];
  const grooves = spin === 0
    ? 'M38.4 22.2 L39.6 30.6 M41 23.8 L41.8 29 M43.4 25.2 L43.8 27.6'
    : 'M37.2 21.4 L38.2 31.4 M39.8 23 L40.8 29.8 M42.3 24.5 L42.9 28.3';
  return svg(46, 50,
  `<g transform="translate(${back[0]} ${back[1]})"><path d="M13 33 H18.5 V44 H13 Z" fill="#1f3640" ${S}/><path d="M12 43.5 H20 V47 H12 Z" fill="#1b2227" ${S}/></g>
   <g transform="translate(${front[0]} ${front[1]})"><path d="M18.5 33 H24 V44 H18.5 Z" fill="#27424d" ${S}/><path d="M18 43.5 H26.5 V47 H18 Z" fill="#1b2227" ${S}/></g>
   <path d="M12.5 20 Q18 17.5 24.5 20 L24 34.5 H12.5 Z" fill="#33606f" ${S}/>
   <path d="M18 19 H24.5 L24 34.5 H19 Z" fill="#d9772b" ${S}/>
   <rect x="8.5" y="20.5" width="5" height="10" rx="1.5" fill="#6d7a84" ${S}/>
   <rect x="26" y="22" width="10" height="9" rx="1" fill="#6d7a84" ${S}/>
   <path d="M29 22 V31 M32.5 22 V31" stroke="${OUT}" stroke-width="1"/>
   <path d="M36 20.5 V32.5 L46 26.5 Z" fill="#aab6bf" ${S}/>
   <path d="${grooves}" stroke="#56626b" stroke-width="1.1"/>
   <path d="M18.5 22 L24 28 L29 27" fill="none" stroke="${OUT}" stroke-width="5.6" stroke-linecap="round" stroke-linejoin="round"/>
   <path d="M18.5 22 L24 28 L29 27" fill="none" stroke="#3f7686" stroke-width="3" stroke-linecap="round" stroke-linejoin="round"/>
   <circle cx="29" cy="27" r="2.1" fill="#2a3238" ${S}/>
   <path d="M14 12 Q14 19 19.5 19 Q25.5 19 25.5 13 L25.5 12 Z" fill="#e6bf9a" ${S}/>
   <path d="M22.4 14.2 H23.8" stroke="${OUT}" stroke-width="1.5" stroke-linecap="round"/>
   <path d="M12.5 12 Q12.5 4.5 19.5 4.5 Q26.5 4.5 26.5 12 Z" fill="#edb021" ${S}/>
   <path d="M11.5 12 H29" stroke="${OUT}" stroke-width="2.2" stroke-linecap="round"/>
   <rect x="24.4" y="6.8" width="4" height="3.6" rx="1" fill="#fff6d6" ${S}/>`);
};

export type Pose = 'front' | 'side';
export const playerKey = (pose: Pose, legs: number, spin: number) => `player-${pose}-${legs}-${spin}`;

// 엘리베이터 정거장: 철제 승강대와 위쪽 표시등
const STATION = svg(TILE, TILE,
  `<path d="M6 2 V50 M46 2 V50" stroke="#59666f" stroke-width="3"/>
   <path d="M6 10 L46 22 M46 10 L6 22 M6 26 L46 38 M46 26 L6 38" stroke="#3a444b" stroke-width="1.6"/>
   <rect x="4" y="43" width="44" height="6" rx="1" fill="#6d7a84" ${S}/>
   <path d="M8 43 V49 M16 43 V49 M24 43 V49 M32 43 V49 M40 43 V49" stroke="${OUT}" stroke-width="1"/>
   <circle cx="26" cy="17" r="11" fill="#ffb84a" opacity=".22"/>
   <path d="M26 8 L34 18 H29.5 V27 H22.5 V18 H18 Z" fill="#ffb84a" ${S}/>`);

// 지상 기지: 창고, 권양탑(갱도 위의 철탑과 도르래), 연료 탱크
export const BASE_W = 420;
export const BASE_H = 170;
const BASE = svg(BASE_W, BASE_H,
  `<g ${S}>
   <rect x="18" y="104" width="118" height="66" fill="#3b4650"/>
   <path d="M10 106 L24 84 H130 L144 106 Z" fill="#7a4230"/>
   <path d="M38 84 L28 106 M56 84 L50 106 M76 84 V106 M96 84 L102 106 M114 84 L124 106" stroke-width="1"/>
   <rect x="32" y="120" width="26" height="20" fill="#ffc35a"/><path d="M45 120 V140 M32 130 H58"/>
   <rect x="84" y="126" width="34" height="44" fill="#262e35"/><path d="M84 137 H118 M84 148 H118 M84 159 H118" stroke-width="1"/>
   <path d="M176 170 L198 34 H222 L244 170" fill="none" stroke="#59666f" stroke-width="5"/>
   <path d="M176 170 L198 34 H222 L244 170" fill="none" stroke-width="1"/>
   <path d="M194 60 H226 M189 92 H231 M183 128 H237 M194 60 L231 92 M226 60 L189 92 M189 92 L237 128 M231 92 L183 128 M183 128 L244 170 M237 128 L176 170" fill="none" stroke="#59666f" stroke-width="2.4"/>
   <circle cx="210" cy="30" r="15" fill="#262e35"/><circle cx="210" cy="30" r="10.5" fill="none" stroke="#8b99a3" stroke-width="2.4"/>
   <path d="M210 19.5 V40.5 M199.5 30 H220.5 M202.6 22.6 L217.4 37.4 M217.4 22.6 L202.6 37.4" stroke="#8b99a3" stroke-width="1.4"/>
   <circle cx="210" cy="30" r="3" fill="#ffb84a"/>
   <path d="M210 45 V170" stroke="#1b2227" stroke-width="2"/>
   <rect x="190" y="150" width="40" height="20" fill="#3b4650"/><path d="M190 158 H230" stroke-width="1"/>
   <rect x="292" y="100" width="92" height="56" rx="26" fill="#566570"/>
   <path d="M318 100 V156 M358 100 V156" stroke-width="1"/>
   <rect x="326" y="118" width="24" height="16" rx="2" fill="#ffb84a"/>
   <path d="M304 156 V170 M372 156 V170" stroke="#3b4650" stroke-width="5"/>
   <path d="M292 128 H270 V170" fill="none" stroke="#7a4230" stroke-width="4"/>
   <path d="M404 170 V92" stroke="#3b4650" stroke-width="3"/><circle cx="404" cy="88" r="5" fill="#ffe2a0"/>
   </g>
   <circle cx="404" cy="88" r="18" fill="#ffd98a" opacity=".25"/>
   <circle cx="45" cy="130" r="26" fill="#ffc35a" opacity=".14"/>`);

const addSvg = (scene: Phaser.Scene, key: string, source: string, scale: number): Promise<void> =>
  new Promise((resolve, reject) => {
    const sized = source.replace(/width="(\d+)" height="(\d+)"/, (_m, w, h) => `width="${Math.round(w * scale)}" height="${Math.round(h * scale)}"`);
    const img = new Image();
    img.onload = () => {
      if (scene.textures.exists(key)) scene.textures.remove(key);
      scene.textures.addImage(key, img);
      resolve();
    };
    img.onerror = () => reject(new Error(`texture ${key}`));
    img.src = 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(sized);
  });

export const oreKey = (i: number) => `ore-${ORES[i].id}`;
export const soilKey = (variant: number) => `soil-${variant}`;
export const crackKey = (stage: number) => `crack-${stage}`;
export const rockKey = (variant: number) => `rock-${variant}`;

export const loadTextures = (scene: Phaser.Scene, scale: number): Promise<void[]> => {
  for (let v = 0; v < SOIL_VARIANTS; v++) canvasTex(scene, soilKey(v), TILE, TILE, scale, drawSoil(100 + v * 17));
  canvasTex(scene, 'wall', TILE, TILE, scale, drawWall);
  for (let v = 0; v < ROCK_VARIANTS; v++) canvasTex(scene, rockKey(v), TILE, TILE, scale, drawRock(500 + v * 31));
  canvasTex(scene, 'edge', TILE, EDGE_H, scale, drawEdge);
  canvasTex(scene, 'grass', TILE, GRASS_H, scale, drawGrass);
  canvasTex(scene, 'gas', TILE, TILE, scale, drawGas);
  canvasTex(scene, 'glint', 16, 16, scale, drawGlint);
  canvasTex(scene, 'light', 512, 512, 1, drawLight);
  canvasTex(scene, 'glow', 256, 256, 1, drawGlow);
  for (let v = 0; v < CRACK_STAGES; v++) canvasTex(scene, crackKey(v), TILE, TILE, scale, drawCrack(v));
  canvasTex(scene, 'flame', 24, 26, scale, drawFlame);
  canvasTex(scene, 'sky', 8, 256, 1, drawSky);
  canvasTex(scene, 'mtn-far', MOUNTAIN_W, MOUNTAIN_H, scale, drawMountains(5, '#27323f', 150));
  canvasTex(scene, 'mtn-near', MOUNTAIN_W, MOUNTAIN_H, scale, drawMountains(11, '#18212a', 95));
  ORES.forEach((o, i) => canvasTex(scene, oreKey(i), TILE, TILE, scale, drawOre(o.id, o.light, o.dark)));
  return Promise.all([
    ...[0, 1, 2].flatMap((legs) => [0, 1].flatMap((spin) => [
      addSvg(scene, playerKey('front', legs, spin), playerFront(legs, spin), scale),
      addSvg(scene, playerKey('side', legs, spin), playerSide(legs, spin), scale),
    ])),
    addSvg(scene, 'base', BASE, scale),
    addSvg(scene, 'station', STATION, scale),
  ]);
};
