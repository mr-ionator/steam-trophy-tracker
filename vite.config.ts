import { defineConfig, type Plugin } from 'vite';
import react from '@vitejs/plugin-react';

// Browsers can't call Steam directly (no CORS headers on any Steam host), so in dev
// the Vite server forwards requests server-side. In production the web build points at
// the Cloudflare Worker in /proxy instead (via VITE_*_PROXY_BASE env vars).

const UA =
  'Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124 Safari/537.36';

/**
 * Dev middleware for steamcommunity.com and store.steampowered.com.
 * A plain proxy isn't enough for the community achievements XML: Steam 302s
 * `/stats/<appid>/achievements/?xml=1` to the friendly-name URL *without* the suffix,
 * so redirects must be followed manually and the suffix re-appended (mirrors
 * proxy/worker.ts).
 */
function steamDevProxy(): Plugin {
  return {
    name: 'steam-dev-proxy',
    configureServer(server) {
      server.middlewares.use((req, res, next) => {
        const url = req.url ?? '';
        let target: string | null = null;
        if (url.startsWith('/community/')) {
          target = `https://steamcommunity.com/${url.slice('/community/'.length)}`;
        } else if (url.startsWith('/store/')) {
          target = `https://store.steampowered.com/${url.slice('/store/'.length)}`;
        }
        if (!target) return next();

        void (async () => {
          try {
            let r = await fetch(target!, {
              redirect: 'manual',
              headers: { 'User-Agent': UA, Accept: '*/*' },
            });
            for (let hop = 0; hop < 4 && r.status >= 300 && r.status < 400; hop++) {
              let loc = r.headers.get('location') ?? '';
              if (!loc) break;
              if (!/^https?:/i.test(loc)) loc = `https://steamcommunity.com${loc}`;
              if (/\/stats\//.test(loc) && !/achievements/.test(loc)) {
                loc = `${loc.replace(/\/$/, '')}/achievements/?xml=1`;
              }
              r = await fetch(loc, {
                redirect: 'manual',
                headers: { 'User-Agent': UA, Accept: '*/*' },
              });
            }
            res.statusCode = r.status;
            res.setHeader('Content-Type', r.headers.get('content-type') ?? 'text/xml');
            res.end(Buffer.from(await r.arrayBuffer()));
          } catch {
            res.statusCode = 502;
            res.end('steam dev proxy error');
          }
        })();
      });
    },
  };
}

// https://vitejs.dev/config/
export default defineConfig({
  plugins: [react(), steamDevProxy()],
  server: {
    proxy: {
      // api.steampowered.com never redirects, so a plain pass-through proxy suffices.
      '/steam': {
        target: 'https://api.steampowered.com',
        changeOrigin: true,
        rewrite: (path) => path.replace(/^\/steam/, ''),
      },
    },
  },
});
