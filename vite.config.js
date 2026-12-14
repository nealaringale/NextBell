import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

export default defineConfig(({ command, mode }) => ({
  // GitHub Pages uses its repository subpath; Electron loads the build from file://.
  base: mode === 'desktop' ? './' : command === 'build' ? '/NextBell/' : '/',
  plugins: [react()],
}));
