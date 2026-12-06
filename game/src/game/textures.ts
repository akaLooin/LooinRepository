import Phaser from 'phaser';
import { ORES, TILE } from './config';

// 그림은 전부 코드 안의 SVG로 그린다. 기기 해상도에 맞춰 크게 래스터화해서 흐려지지 않게 한다.
const INK = '#14191c';

const svg = (w: number, h: number, body: string) =>
  `<svg xmlns="http://www.w3.org/2000/svg" width="${w}" height="${h}" viewBox="0 0 ${w} ${h}">${body}</svg>`;

// 흙: 흰색으로 그려 두고 지층 색으로 틴트한다
const SOIL = svg(TILE, TILE,
  `<rect x="1" y="1" width="50" height="50" rx="5" fill="#ffffff"/>
   <path d="M1 44 H51 V46 Q51 51 46 51 H6 Q1 51 1 46 Z" fill="#d4d4d4"/>
   <circle cx="14" cy="16" r="2.2" fill="#e4e4e4"/><circle cx="36" cy="28" r="1.8" fill="#e4e4e4"/><circle cx="22" cy="36" r="1.5" fill="#e4e4e4"/>`);

const ROCK = svg(TILE, TILE,
  `<rect x="1" y="1" width="50" height="50" rx="5" fill="#5f7480"/>
   <path d="M1 44 H51 V46 Q51 51 46 51 H6 Q1 51 1 46 Z" fill="#4a5c66"/>
   <path d="M10 14 L20 22 L16 32 M34 10 L30 20 L40 28 M26 34 L34 42" fill="none" stroke="#3f4f58" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"/>`);

const GAS = svg(TILE, TILE,
  `<circle cx="18" cy="20" r="5" fill="#b8e04a" stroke="${INK}" stroke-width="2"/>
   <circle cx="33" cy="30" r="7" fill="#b8e04a" stroke="${INK}" stroke-width="2"/>
   <circle cx="20" cy="36" r="3" fill="#b8e04a" stroke="${INK}" stroke-width="2"/>`);

const gem = (light: string, dark: string) => svg(TILE, TILE,
  `<path d="M26 11 L41 22 L35 41 H17 L11 22 Z" fill="${dark}" stroke="${INK}" stroke-width="2.5" stroke-linejoin="round"/>
   <path d="M26 13 L14 22.5 L18.5 37 Z" fill="${light}"/>`);

const PLAYER = svg(46, 50,
  `<path d="M14 35 V45 H20 V35 Z M26 35 V45 H32 V35 Z" fill="#2c373d" stroke="${INK}" stroke-width="2.5" stroke-linejoin="round"/>
   <path d="M13 23 H33 L34 37 H12 Z" fill="#f2b632" stroke="${INK}" stroke-width="2.5" stroke-linejoin="round"/>
   <rect x="20" y="30" width="6" height="11" fill="#5f7480" stroke="${INK}" stroke-width="2"/>
   <path d="M18 40 H28 L23 49 Z" fill="#9fb0ba" stroke="${INK}" stroke-width="2" stroke-linejoin="round"/>
   <path d="M14 25 L17 32 L23 32 M32 25 L29 32 L23 32" fill="none" stroke="${INK}" stroke-width="6.5" stroke-linecap="round" stroke-linejoin="round"/>
   <path d="M14 25 L17 32 L23 32 M32 25 L29 32 L23 32" fill="none" stroke="#f2b632" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round"/>
   <circle cx="23" cy="14" r="8.5" fill="#f2e6cf" stroke="${INK}" stroke-width="2.5"/>
   <path d="M13.5 13 A9.5 9.5 0 0 1 32.5 13 Z" fill="#e5532d" stroke="${INK}" stroke-width="2.5" stroke-linejoin="round"/>
   <path d="M11 13 H35" stroke="${INK}" stroke-width="2.5" stroke-linecap="round"/>
   <circle cx="23" cy="7.5" r="2.5" fill="#f2e6cf" stroke="${INK}" stroke-width="1.5"/>
   <circle cx="20" cy="17.5" r="1.4" fill="${INK}"/><circle cx="26" cy="17.5" r="1.4" fill="${INK}"/>`);

// 엘리베이터 정거장 표지: 위로 가는 화살표가 달린 승강대
const STATION = svg(TILE, TILE,
  `<rect x="5" y="3" width="42" height="46" rx="4" fill="none" stroke="#5fd0b0" stroke-width="3" stroke-dasharray="6 5"/>
   <path d="M26 9 L37 22 H30 V34 H22 V22 H15 Z" fill="#5fd0b0" stroke="${INK}" stroke-width="2" stroke-linejoin="round"/>
   <rect x="8" y="41" width="36" height="7" rx="2" fill="#f2b632" stroke="${INK}" stroke-width="2"/>`);

// 지상 기지: 정비소 · 광물상 · 주유소
export const BASE_W = 400;
export const BASE_H = 110;
const BASE = svg(BASE_W, BASE_H,
  `<path d="M10 108 V52 L62 34 L114 52 V108 Z" fill="#e5532d" stroke="${INK}" stroke-width="3" stroke-linejoin="round"/>
   <rect x="48" y="74" width="28" height="34" fill="#f2e6cf" stroke="${INK}" stroke-width="3"/>
   <path d="M146 108 V18 L250 36 V108 Z" fill="#5fd0b0" stroke="${INK}" stroke-width="3" stroke-linejoin="round"/>
   <rect x="166" y="56" width="26" height="22" fill="#f2e6cf" stroke="${INK}" stroke-width="3"/><rect x="206" y="56" width="26" height="22" fill="#f2e6cf" stroke="${INK}" stroke-width="3"/>
   <rect x="284" y="50" width="104" height="58" fill="#f2b632" stroke="${INK}" stroke-width="3"/>
   <rect x="300" y="24" width="14" height="26" fill="#5f7480" stroke="${INK}" stroke-width="3"/>
   <circle cx="352" cy="78" r="13" fill="#f2e6cf" stroke="${INK}" stroke-width="3"/>`);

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

export const loadTextures = (scene: Phaser.Scene, scale: number): Promise<void[]> =>
  Promise.all([
    addSvg(scene, 'soil', SOIL, scale),
    addSvg(scene, 'rock', ROCK, scale),
    addSvg(scene, 'gas', GAS, scale),
    addSvg(scene, 'player', PLAYER, scale),
    addSvg(scene, 'base', BASE, scale),
    addSvg(scene, 'station', STATION, scale),
    ...ORES.map((o, i) => addSvg(scene, oreKey(i), gem(o.light, o.dark), scale)),
  ]);
