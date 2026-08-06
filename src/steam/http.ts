import { Capacitor, CapacitorHttp } from '@capacitor/core';

// Three Steam hosts, all CORS-less for browsers:
//  - api.steampowered.com    → global rarity (keyless) + optional key-based library import
//  - steamcommunity.com      → profile XML + per-game achievements XML (keyless scrape)
//  - store.steampowered.com  → keyless game search (for "add game")
// Native calls them directly (CapacitorHttp bypasses CORS). Web goes through the
// proxy (Vite dev middleware in dev, Cloudflare Worker in prod).

const API_ORIGIN = 'https://api.steampowered.com';
const COMMUNITY_ORIGIN = 'https://steamcommunity.com';
const STORE_ORIGIN = 'https://store.steampowered.com';

const API_BASE = import.meta.env.VITE_STEAM_PROXY_BASE || '/steam';
const COMMUNITY_BASE = import.meta.env.VITE_COMMUNITY_PROXY_BASE || '/community';
const STORE_BASE = import.meta.env.VITE_STORE_PROXY_BASE || '/store';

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

/** GET against api.steampowered.com, JSON response. */
export async function steamGet<T>(path: string, params: SteamParams): Promise<T> {
  const clean = toStringParams(params);

  if (Capacitor.isNativePlatform()) {
    const res = await CapacitorHttp.get({
      url: `${API_ORIGIN}/${path}`,
      params: clean,
      headers: { Accept: 'application/json' },
    });
    if (res.status < 200 || res.status >= 300) throw new SteamHttpError(res.status, path);
    return (typeof res.data === 'string' ? JSON.parse(res.data) : res.data) as T;
  }

  const qs = new URLSearchParams(clean).toString();
  const res = await fetch(`${API_BASE}/${path}?${qs}`, { headers: { Accept: 'application/json' } });
  if (!res.ok) throw new SteamHttpError(res.status, path);
  return (await res.json()) as T;
}

function headerValue(headers: Record<string, string> | undefined, name: string): string {
  if (!headers) return '';
  const key = Object.keys(headers).find((k) => k.toLowerCase() === name.toLowerCase());
  return key ? headers[key] : '';
}

/**
 * Steam quirk: requesting `/stats/<appid>/achievements/?xml=1` 302s to the game's
 * friendly-name stats URL *without* the suffix. Re-append it to the redirect target.
 */
export function reappendAchievementsSuffix(location: string): string {
  if (/\/stats\//.test(location) && !/achievements/.test(location)) {
    return `${location.replace(/\/$/, '')}/achievements/?xml=1`;
  }
  return location;
}

/**
 * GET against steamcommunity.com, raw text response (the community endpoints speak XML).
 * On web the proxy handles Steam's stats redirect; natively we follow it manually
 * (CapacitorHttp + disableRedirects) so the achievements suffix isn't lost.
 */
export async function communityGetText(path: string): Promise<string> {
  if (Capacitor.isNativePlatform()) {
    let url = `${COMMUNITY_ORIGIN}/${path}`;
    for (let hop = 0; hop < 4; hop++) {
      const res = await CapacitorHttp.get({
        url,
        headers: { Accept: '*/*' },
        disableRedirects: true,
        responseType: 'text',
      });
      if (res.status >= 300 && res.status < 400) {
        let loc = headerValue(res.headers, 'location');
        if (!loc) throw new SteamHttpError(res.status, path);
        if (!/^https?:/i.test(loc)) loc = `${COMMUNITY_ORIGIN}${loc}`;
        url = reappendAchievementsSuffix(loc);
        continue;
      }
      if (res.status < 200 || res.status >= 300) throw new SteamHttpError(res.status, path);
      return typeof res.data === 'string' ? res.data : String(res.data);
    }
    throw new SteamHttpError(310, path); // too many redirects
  }

  const res = await fetch(`${COMMUNITY_BASE}/${path}`, { headers: { Accept: '*/*' } });
  if (!res.ok) throw new SteamHttpError(res.status, path);
  return res.text();
}

/** GET against store.steampowered.com, JSON response (keyless search). */
export async function storeGet<T>(path: string, params: SteamParams): Promise<T> {
  const clean = toStringParams(params);
  const qs = new URLSearchParams(clean).toString();

  if (Capacitor.isNativePlatform()) {
    const res = await CapacitorHttp.get({
      url: `${STORE_ORIGIN}/${path}`,
      params: clean,
      headers: { Accept: 'application/json' },
    });
    if (res.status < 200 || res.status >= 300) throw new SteamHttpError(res.status, path);
    return (typeof res.data === 'string' ? JSON.parse(res.data) : res.data) as T;
  }

  const res = await fetch(`${STORE_BASE}/${path}?${qs}`, {
    headers: { Accept: 'application/json' },
  });
  if (!res.ok) throw new SteamHttpError(res.status, path);
  return (await res.json()) as T;
}
