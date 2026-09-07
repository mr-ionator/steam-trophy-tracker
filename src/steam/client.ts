import { steamGet, storeGet } from './http';
import type { GlobalPctResponse, OwnedGamesResponse, StoreSearchResponse } from './types';
import type { Game } from '../data/models';

/**
 * OPTIONAL key-based path: full library import. Everything else in the app is keyless;
 * this is the one endpoint Steam only offers through the Web API.
 */
export async function getOwnedGames(key: string, steamId: string): Promise<Game[]> {
  const data = await steamGet<OwnedGamesResponse>('IPlayerService/GetOwnedGames/v1/', {
    key,
    steamid: steamId,
    include_appinfo: 1,
    include_played_free_games: 1,
    format: 'json',
  });
  return (data.response.games ?? []).map((g) => ({
    appid: g.appid,
    name: g.name,
    imgIconUrl: g.img_icon_url,
    playtimeForever: g.playtime_forever,
    hasAchievements: !!g.has_community_visible_stats,
  }));
}

/** Global unlock percentages (rarity). Keyless. Best-effort. */
export async function getGlobalPct(appid: number): Promise<Record<string, number>> {
  try {
    const data = await steamGet<GlobalPctResponse>(
      'ISteamUserStats/GetGlobalAchievementPercentagesForApp/v2/',
      { gameid: appid, format: 'json' },
    );
    const map: Record<string, number> = {};
    for (const a of data.achievementpercentages?.achievements ?? []) {
      // Steam returns percent as a string ("49.9"); coerce to a number.
      // Rarity keys come back UPPERCASE while the community XML uses lowercase
      // apinames, so normalise to lowercase for a case-insensitive join.
      map[a.name.toLowerCase()] = Number(a.percent);
    }
    return map;
  } catch {
    return {};
  }
}

/** Keyless store search, used by the "Add game" flow. */
export async function searchStore(
  term: string,
): Promise<Array<{ appid: number; name: string; tinyImage: string }>> {
  const data = await storeGet<StoreSearchResponse>('api/storesearch/', {
    term,
    l: 'english',
    cc: 'US',
  });
  return (data.items ?? [])
    .filter((i) => i.type === 'app')
    .map((i) => ({ appid: i.id, name: i.name, tinyImage: i.tiny_image ?? '' }));
}
