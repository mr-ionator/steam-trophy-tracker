/**
 * Stateless Steam Web API proxy (Cloudflare Worker).
 *
 * The browser can't call the Steam Web API directly because Steam sends no CORS
 * headers. This Worker is a dumb pass-through that adds CORS so the *web* build can
 * reach Steam. It stores nothing and logs nothing — the user's API key only transits
 * it in flight. (The Android app doesn't use this at all; it calls Steam natively.)
 *
 * Only read-only stats endpoints are whitelisted.
 *
 * Deploy:  npx wrangler deploy   (from the /proxy directory)
 */

const STEAM_ORIGIN = 'https://api.steampowered.com';
const ALLOWED_PREFIXES = ['ISteamUserStats/', 'IPlayerService/'];

const CORS_HEADERS: Record<string, string> = {
  'Access-Control-Allow-Origin': '*',
  'Access-Control-Allow-Methods': 'GET, OPTIONS',
  'Access-Control-Allow-Headers': 'Accept, Content-Type',
  'Access-Control-Max-Age': '86400',
};

export default {
  async fetch(request: Request): Promise<Response> {
    if (request.method === 'OPTIONS') {
      return new Response(null, { status: 204, headers: CORS_HEADERS });
    }
    if (request.method !== 'GET') {
      return json({ error: 'Method not allowed' }, 405);
    }

    const url = new URL(request.url);
    // Support both "/steam/<path>" and "/<path>" mounting.
    const path = url.pathname.replace(/^\/steam\/?/, '').replace(/^\//, '');

    if (!ALLOWED_PREFIXES.some((p) => path.startsWith(p))) {
      return json({ error: 'Endpoint not allowed' }, 403);
    }

    const target = `${STEAM_ORIGIN}/${path}${url.search}`;
    try {
      const upstream = await fetch(target, { headers: { Accept: 'application/json' } });
      const body = await upstream.text();
      return new Response(body, {
        status: upstream.status,
        headers: {
          ...CORS_HEADERS,
          'Content-Type': upstream.headers.get('Content-Type') ?? 'application/json',
          'Cache-Control': 'no-store',
        },
      });
    } catch {
      return json({ error: 'Upstream request failed' }, 502);
    }
  },
};

function json(data: unknown, status: number): Response {
  return new Response(JSON.stringify(data), {
    status,
    headers: { ...CORS_HEADERS, 'Content-Type': 'application/json' },
  });
}
