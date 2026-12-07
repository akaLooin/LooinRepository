import './style.css';
import { App } from './ui/app';
import { loadSprites, spriteSheetMarkup } from './ui/sprites';
import { ICON_SVG } from './ui/spriteData';

async function boot() {
  document.body.insertAdjacentHTML('afterbegin', spriteSheetMarkup(ICON_SVG));
  await loadSprites();
  const root = document.getElementById('app')!;
  new App(root);
}

boot();
