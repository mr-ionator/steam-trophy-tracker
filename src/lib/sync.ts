import { getGlobalPct, getOwnedGames, getPlayerAchievements, getSchemaForGame } from '../steam/client';
import { getRepository } from '../data/repository';
import type { Game } from '../data/models';
import { useSettings } from '../store/useSettings';

function creds(): { apiKey: string; steamId: string } {
  const { apiKey, steamId } = useSettings.getState();
  return { apiKey: apiKey.trim(), steamId: steamId.trim() };
}

/** Refresh the owned-games list only (fast: one API call). */
export async function syncGamesList(): Promise<Game[]> {
  const { apiKey, steamId } = creds();
  const repo = await getRepository();
  const games = await getOwnedGames(apiKey, steamId);
  games.sort((a, b) => a.name.localeCompare(b.name));
  await repo.saveGames(games);
  return games;
}

/**
 * Refresh one game's achievements. The schema (definitions) is cached and only
 * fetched if we don't already have it, since it rarely changes; the player's unlock
 * state is always re-fetched. Overrides are untouched.
 */
export async function syncGame(appid: number): Promise<void> {
  const { apiKey, steamId } = creds();
  const repo = await getRepository();

  let schema = await repo.getSchema(appid);
  if (schema.length === 0) {
    schema = await getSchemaForGame(apiKey, appid);
    if (schema.length > 0) {
      const pct = await getGlobalPct(appid);
      schema = schema.map((s) => ({ ...s, globalPct: pct[s.apiName] }));
      await repo.saveSchema(appid, schema);
    }
  }

  const players = await getPlayerAchievements(apiKey, steamId, appid);
  await repo.savePlayerAchievements(appid, players);
}

/**
 * Heavy full sync used to populate every library card's progress bar. Runs with a
 * small concurrency cap so it stays smooth and doesn't hammer the API.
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
        // Skip games that fail (private stats, transient errors) and keep going.
      }
      done++;
      onProgress(done, total);
    }
  }

  const workers = Array.from({ length: Math.min(concurrency, total) }, () => worker());
  await Promise.all(workers);
}
