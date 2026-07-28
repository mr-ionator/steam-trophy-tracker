import { steamGet } from './http';
import type {
  GlobalPctResponse,
  OwnedGamesResponse,
  PlayerAchievementsResponse,
  SchemaForGameResponse,
} from './types';
import type { AchievementSchema, Game, PlayerAchievement } from '../data/models';

/** The user's owned games (requires a public profile). */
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

/** Achievement definitions for a game (names, descriptions, icons, hidden flags). */
export async function getSchemaForGame(key: string, appid: number): Promise<AchievementSchema[]> {
  const data = await steamGet<SchemaForGameResponse>('ISteamUserStats/GetSchemaForGame/v2/', {
    key,
    appid,
    format: 'json',
  });
  const list = data.game?.availableGameStats?.achievements ?? [];
  return list.map((a) => ({
    appid,
    apiName: a.name,
    displayName: a.displayName || a.name,
    description: a.description ?? '',
    iconUrl: a.icon,
    iconGrayUrl: a.icongray,
    hidden: a.hidden === 1,
  }));
}

/** The player's unlock state for a game. Returns [] when Steam has no stats for it. */
export async function getPlayerAchievements(
  key: string,
  steamId: string,
  appid: number,
): Promise<PlayerAchievement[]> {
  const data = await steamGet<PlayerAchievementsResponse>(
    'ISteamUserStats/GetPlayerAchievements/v1/',
    { key, steamid: steamId, appid, format: 'json' },
  );
  if (!data.playerstats?.success) return [];
  return (data.playerstats.achievements ?? []).map((a) => ({
    appid,
    apiName: a.apiname,
    achieved: a.achieved === 1,
    unlockTime: a.unlocktime,
  }));
}

/** Global unlock percentages (rarity). No key required. Best-effort. */
export async function getGlobalPct(appid: number): Promise<Record<string, number>> {
  try {
    const data = await steamGet<GlobalPctResponse>(
      'ISteamUserStats/GetGlobalAchievementPercentagesForApp/v2/',
      { gameid: appid, format: 'json' },
    );
    const map: Record<string, number> = {};
    for (const a of data.achievementpercentages?.achievements ?? []) {
      // Steam returns percent as a string ("49.9"); coerce to a number.
      map[a.name] = Number(a.percent);
    }
    return map;
  } catch {
    return {};
  }
}
