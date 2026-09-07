/**
 * Shared Steam proxy core.
 *
 * Browsers can't call Steam directly because no Steam host sends CORS headers. This is
 * a dumb, stateless pass-through that adds CORS so the *web* build can reach Steam. It
 * stores nothing and logs nothing. (The Android app doesn't use it at all; it calls
 * Steam natively.)
 *
 * Mounted at three paths, all GET, all whitelisted:
 *   /steam/<path>      → api.steampowered.com     (rarity; optional key-based import)
 *   /community/<path>  → steamcommunity.com       (profile XML, achievements XML)
 *   /store/<path>      → store.steampowered.com   (keyless game search)
 *
 * Steam quirk handled here: /stats/<appid>/achievements/?xml=1 302s to the game's
 * friendly-name URL WITHOUT the suffix; redirects are followed manually and the
 * suffix re-appended.
 *
 * Two entry points wrap this one implementation:
 *   proxy/worker.ts        — standalone Cloudflare Worker
 *   functions/<mount>/[[path]].ts - Cloudflare Pages Functions (same-origin, no env vars)
 */

const ROUTES: Record<string, { origin: string; allow: RegExp[] }> = {
  steam: {
    origin: 'https://api.steampowered.com',
    allow: [/^ISteamUserStats\//, /^IPlayerService\//],
  },
  community: {
    origin: 'https://steamcommunity.com',
    allow: [
      /^(id|profiles)\/[A-Za-z0-9_-]+\/?$/, // profile XML (?xml=1)
      /^(id|profiles)\/[A-Za-z0-9_-]+\/stats\/[A-Za-z0-9_-]+\/achievements\/?$/,
    ],
  },
  store: {
    origin: 'https://store.steampowered.com',
    allow: [/^api\/storesearch\/?$/],
  },
};

const UA =
  'Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124 Safari/537.36';

const CORS_HEADERS: Record<string, string> = {
  'Access-Control-Allow-Origin': '*',
  'Access-Control-Allow-Methods': 'GET, OPTIONS',
  'Access-Control-Allow-Headers': 'Accept, Content-Type',
  'Access-Control-Max-Age': '86400',
};

function json(data: unknown, status: number): Response {
  return new Response(JSON.stringify(data), {
    status,
    headers: { ...CORS_HEADERS, 'Content-Type': 'application/json' },
  });
}

export async function handleSteamProxy(request: Request): Promise<Response> {
  if (request.method === 'OPTIONS') {
    return new Response(null, { status: 204, headers: CORS_HEADERS });
  }
  if (request.method !== 'GET') {
    return json({ error: 'Method not allowed' }, 405);
  }

  const url = new URL(request.url);
  const [, mount, ...rest] = url.pathname.split('/');
  const route = ROUTES[mount];
  const path = rest.join('/');

  if (!route || !route.allow.some((re) => re.test(path))) {
    return json({ error: 'Endpoint not allowed' }, 403);
  }

  try {
    let r = await fetch(`${route.origin}/${path}${url.search}`, {
      redirect: 'manual',
      headers: { 'User-Agent': UA, Accept: '*/*' },
    });
    for (let hop = 0; hop < 4 && r.status >= 300 && r.status < 400; hop++) {
      let loc = r.headers.get('location') ?? '';
      if (!loc) break;
      if (!/^https?:/i.test(loc)) loc = `${route.origin}${loc}`;
      if (/\/stats\//.test(loc) && !/achievements/.test(loc)) {
        loc = `${loc.replace(/\/$/, '')}/achievements/?xml=1`;
      }
      r = await fetch(loc, { redirect: 'manual', headers: { 'User-Agent': UA, Accept: '*/*' } });
    }
    const body = await r.arrayBuffer();
    return new Response(body, {
      status: r.status,
      headers: {
        ...CORS_HEADERS,
        'Content-Type': r.headers.get('Content-Type') ?? 'application/json',
        'Cache-Control': 'no-store',
      },
    });
  } catch {
    return json({ error: 'Upstream request failed' }, 502);
  }
}
