import type { ItemKind, MonsterKind } from '../core/types';
import { PIXEL_SVG } from './spriteData';

// 시안에 없던 그림은 12×12 글자 격자로 그린다. 글자 하나 = 픽셀 하나.
const GRIDS: Record<string, { rows: string[]; pal: Record<string, string> }> = {
  rat: {
    pal: { k: '#140f16', g: '#8a7a6a', l: '#b0a090', p: '#e8a0a0', e: '#ff4d4d' },
    rows: [
      '............',
      '............',
      '............',
      '...kk.......',
      '..kgpk......',
      '.kgggkkkk...',
      'kegggggggk..',
      'kgglllgggk..',
      '.kkggggggk.k',
      '..kpk..kpk.k',
      '..........k.',
      '............'
    ]
  },
  bat: {
    pal: { k: '#140f16', d: '#4a3a5a', b: '#6a5a7a', e: '#ff4d4d' },
    rows: [
      '............',
      '............',
      'k..........k',
      'kk..k..k..kk',
      'kdk.kbbk.kdk',
      'kddkebbekddk',
      'kdddbbbbdddk',
      '.kddbbbbddk.',
      '..kkdbbdkk..',
      '....kkkk....',
      '............',
      '............'
    ]
  }
};

function gridToSvg(g: { rows: string[]; pal: Record<string, string> }): string {
  let out = '';
  g.rows.forEach((row, y) => {
    for (let x = 0; x < row.length; x++) {
      const c = g.pal[row[x]];
      if (c) out += `<rect x="${x}" y="${y}" width="1" height="1" fill="${c}"/>`;
    }
  });
  return out;
}

function recolor(svg: string, map: Record<string, string>): string {
  let out = svg;
  for (const [a, b] of Object.entries(map)) out = out.split(a).join(b);
  return out;
}

const P = PIXEL_SVG;
const SOURCES: Record<string, string> = {
  hero: P.hero,
  ally: P.ally,
  mage: P.mage,
  rat: gridToSvg(GRIDS.rat),
  bat: gridToSvg(GRIDS.bat),
  goblin: P.gob,
  goblinWarrior: recolor(P.gob, { '#5fae3e': '#3d8a2a', '#8a5a34': '#6a6f7a' }),
  goblinShaman: recolor(P.gob, { '#5fae3e': '#4a9a9a', '#ffd23f': '#ff6aff', '#8a5a34': '#5a3a8a' }),
  skeleton: P.skel,
  skeletonKnight: recolor(P.skel, { '#e6e0cf': '#b8a8e8' }),
  gold: P.gold,
  potionHeal: P.pot,
  potionMana: recolor(P.pot, { '#d03a4a': '#3a6ad0' }),
  potionCure: recolor(P.pot, { '#d03a4a': '#3ab04a' }),
  bread: P.bread,
  meat: recolor(P.bread, { '#c98a3e': '#a04a3a', '#e0a458': '#c0604a', '#f6d39a': '#e09080', '#9a6428': '#6a2a20' }),
  torch: P.torch,
  scroll: P.scroll,
  dagger: recolor(P.sword, { '#f2c14e': '#8a8f9a' }),
  longsword: P.sword,
  axe: recolor(P.sword, { '#c7cfdb': '#e8a890', '#f2c14e': '#c04a3a' }),
  leather: P.armor,
  chain: recolor(P.armor, { '#8a5a34': '#8a8f9a', '#a0704a': '#b0b5c0', '#6a4226': '#5a5f6a' }),
  plate: recolor(P.armor, { '#8a5a34': '#c0c8d8', '#a0704a': '#e8eef8', '#6a4226': '#7a8290' })
};

export function spriteKeyForItem(kind: ItemKind): string {
  if (kind.startsWith('scroll')) return 'scroll';
  return kind;
}

export function spriteKeyForMonster(kind: MonsterKind): string {
  return kind;
}

export function svgMarkup(key: string, size: number, extraAttr = ''): string {
  return `<svg width="${size}" height="${size}" viewBox="0 0 12 12" shape-rendering="crispEdges" aria-hidden="true" ${extraAttr}>${SOURCES[key] ?? ''}</svg>`;
}

const cache = new Map<string, HTMLCanvasElement>();

/** 픽셀 그림을 48×48 캔버스에 한 번 그려 두고 계속 재사용한다 */
export async function loadSprites(): Promise<void> {
  await Promise.all(
    Object.entries(SOURCES).map(
      ([key, inner]) =>
        new Promise<void>((resolve) => {
          const img = new Image();
          const svg = `<svg xmlns="http://www.w3.org/2000/svg" width="48" height="48" viewBox="0 0 12 12" shape-rendering="crispEdges">${inner}</svg>`;
          img.onload = () => {
            const c = document.createElement('canvas');
            c.width = 48;
            c.height = 48;
            const ctx = c.getContext('2d')!;
            ctx.imageSmoothingEnabled = false;
            ctx.drawImage(img, 0, 0, 48, 48);
            cache.set(key, c);
            resolve();
          };
          img.onerror = () => resolve();
          img.src = 'data:image/svg+xml;charset=utf-8,' + encodeURIComponent(svg);
        })
    )
  );
}

export function sprite(key: string): HTMLCanvasElement | undefined {
  return cache.get(key);
}

/** 화면 HTML에서 <use href="#s-이름">으로 쓰는 스프라이트 시트 */
export function spriteSheetMarkup(icons: Record<string, string>): string {
  let out = '<svg width="0" height="0" style="position:absolute" aria-hidden="true">';
  for (const [k, v] of Object.entries(SOURCES)) out += `<symbol id="s-${k}" viewBox="0 0 12 12">${v}</symbol>`;
  for (const [k, v] of Object.entries(icons)) out += `<symbol id="k-${k}" viewBox="0 0 24 24">${v}</symbol>`;
  return out + '</svg>';
}
