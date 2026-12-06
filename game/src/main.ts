import Phaser from 'phaser';
import './style.css';
import { MineScene } from './game/MineScene';

// 캔버스는 기기 실제 픽셀 크기로 그리고(선명하게), CSS로 화면에 맞춘다
const dpr = () => Math.min(3, window.devicePixelRatio || 1);
const size = () => ({ w: Math.round(window.innerWidth * dpr()), h: Math.round(window.innerHeight * dpr()) });

const first = size();
const game = new Phaser.Game({
  type: Phaser.AUTO,
  parent: 'game',
  backgroundColor: '#162025',
  scale: { mode: Phaser.Scale.NONE, width: first.w, height: first.h, zoom: 1 / dpr() },
  scene: [MineScene],
});

window.addEventListener('resize', () => {
  const s = size();
  game.scale.setZoom(1 / dpr());
  game.scale.resize(s.w, s.h);
});

// 자동 테스트와 디버깅용
(window as unknown as { __game: Phaser.Game }).__game = game;
