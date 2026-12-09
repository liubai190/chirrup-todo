import { defineConfig } from 'vite';
import neutralino from 'vite-plugin-neutralino';

export default defineConfig({
  plugins: [neutralino()],
  publicDir: 'public',
  build: {
    outDir: 'dist',
    // 必须是 true：dist 里还存着上一次 neu build 的产物（dist/ChirrupTodo），
    // 不清掉的话 neu 会把整个 dist 连同它自己打进的 resources.neu 再打包一遍，
    // 体积从 120KB 涨到 3MB，运行时资源索引全乱。
    emptyOutDir: true
  }
});
