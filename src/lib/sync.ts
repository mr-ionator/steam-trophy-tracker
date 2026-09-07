import { getGlobalPct, getOwnedGames } from '../steam/client';
import { fetchCommunityAchievements } from '../steam/community';
import { getRepository } from '../data/repository';
import type { Game } from '../data/models';
import { useSettings } from '../store/useSettings';

/**
 * Refresh one game's achievements — KEYLESS, via the public community XML, which
 * returns definitions + the player's unlock state in a single call. Rarity comes from
 * the (also keyless) global-percentages endpoint the first time, then is preserved.
 * Overrides are untouched, so manual edits always survive.
 */
export async function syncGame(appid: number): Promise<void> {
  const { profilePath } = useSettings.getState();
  const repo = await getRepository();

  const [{ schema, player }, existing] = await Promise.all([
    fetchCommunityAchievements(profilePath, appid),
    repo.getSchema(appid),
  ]);

  let full = schema;
  if (existing.length === 0) {
    const pct = await getGlobalPct(appid);
    full = schema.map((s) => ({ ...s, globalPct: pct[s.apiName.toLowerCase()] }));
  } else {
    const pctMap = new Map(existing.map((e) => [e.apiName, e.globalPct]));
    full = schema.map((s) => ({ ...s, globalPct: pctMap.get(s.apiName) }));
  }

  await repo.saveSchema(appid, full);
  await repo.savePlayerAchievements(appid, player);
}

/**
 * Refresh every tracked game with a small concurrency cap so it stays smooth and
 * doesn't hammer Steam.
 */
export async function syncAllAchievements(
  games: Game[],
  onProgress: (done: number, total: number) => void,
  concurrency = 4,
): Promise<void> {
  const targets = games.filter((g) => g.hasAchievements);
  const total = targets.length;
  let done = 0;
  let index = 0;

  onProgress(0, total);

  async function worker(): Promise<void> {
    while (index < targets.length) {
      const g = targets[index++];
      try {
        await syncGame(g.appid);
      } catch {
        // Skip games that fail (no achievements, private stats, transient errors).
      }
      done++;
      onProgress(done, total);
    }
  }

  const workers = Array.from({ length: Math.min(concurrency, total) }, () => worker());
  await Promise.all(workers);
}

/** OPTIONAL key-based full-library import (replaces the tracked list with everything owned). */
export async function importLibrary(): Promise<Game[]> {
  const { apiKey, steamId } = useSettings.getState();
  const repo = await getRepository();
  const games = await getOwnedGames(apiKey.trim(), steamId.trim());
  games.sort((a, b) => a.name.localeCompare(b.name));
  await repo.saveGames(games);
  return games;
}

/** Keyless path: track a single game picked from store search. */
export async function addGame(appid: number, name: string): Promise<void> {
  const repo = await getRepository();
  await repo.upsertGame({
    appid,
    name,
    imgIconUrl: '',
    playtimeForever: 0,
    hasAchievements: true,
  });
}
