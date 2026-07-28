import { defineConfig } from 'vite';
import react from '@vitejs/plugin-react';

// https://vitejs.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    // Local-dev proxy: the browser can't call Steam directly (no CORS headers),
    // so the Vite dev server forwards /steam/* to the Steam Web API server-side.
    // In production the web build points at the Cloudflare Worker in /proxy instead
    // (via VITE_STEAM_PROXY_BASE).
    proxy: {
      '/steam': {
        target: 'https://api.steampowered.com',
        changeOrigin: true,
        rewrite: (path) => path.replace(/^\/steam/, ''),
      },
    },
  },
});
