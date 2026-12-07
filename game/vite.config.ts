import { defineConfig } from 'vite';

// base './' : 빌드 결과를 어느 경로에 올려도(아티팩트, 앱 껍데기 등) 그대로 열리게 한다.
export default defineConfig({
  base: './',
  build: { outDir: 'dist', assetsInlineLimit: 0 }
});
