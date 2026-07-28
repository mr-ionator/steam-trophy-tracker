import { Capacitor, CapacitorHttp } from '@capacitor/core';

const STEAM_BASE = 'https://api.steampowered.com';

// On the web, the browser can't call Steam directly (no CORS). Requests go through a
// proxy path: the Vite dev-server proxy in dev, or a Cloudflare Worker in production.
const PROXY_BASE = import.meta.env.VITE_STEAM_PROXY_BASE || '/steam';

export type SteamParams = Record<string, string | number | boolean | undefined | null>;

export class SteamHttpError extends Error {
  constructor(
    public status: number,
    public path: string,
  ) {
    super(`Steam request failed (HTTP ${status}) for ${path}`);
    this.name = 'SteamHttpError';
  }
}

function toStringParams(params: SteamParams): Record<string, string> {
  const out: Record<string, string> = {};
  for (const [k, v] of Object.entries(params)) {
    if (v !== undefined && v !== null) out[k] = String(v);
  }
  return out;
}

/**
 * Platform-aware GET against the Steam Web API.
 *  - Native: CapacitorHttp makes the request in the native layer, bypassing CORS
 *    entirely, so the Android app is fully local with no proxy.
 *  - Web: fetch() against the proxy base.
 */
export async function steamGet<T>(path: string, params: SteamParams): Promise<T> {
  const clean = toStringParams(params);

  if (Capacitor.isNativePlatform()) {
    const res = await CapacitorHttp.get({
      url: `${STEAM_BASE}/${path}`,
      params: clean,
      headers: { Accept: 'application/json' },
    });
    if (res.status < 200 || res.status >= 300) throw new SteamHttpError(res.status, path);
    return (typeof res.data === 'string' ? JSON.parse(res.data) : res.data) as T;
  }

  const qs = new URLSearchParams(clean).toString();
  const res = await fetch(`${PROXY_BASE}/${path}?${qs}`, {
    headers: { Accept: 'application/json' },
  });
  if (!res.ok) throw new SteamHttpError(res.status, path);
  return (await res.json()) as T;
}
