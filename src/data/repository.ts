import { Capacitor } from '@capacitor/core';
import type {
  AchievementSchema,
  Game,
  GameProgress,
  MergedAchievement,
  Override,
  PlayerAchievement,
} from './models';

/**
 * Storage abstraction. Two implementations exist:
 *  - DexieRepository  (web / IndexedDB)
 *  - SqliteRepository (native / @capacitor-community/sqlite)
 * The right one is chosen at runtime by platform. Everything above this layer is
 * platform-agnostic.
 */
export interface Repository {
  init(): Promise<void>;

  getGames(): Promise<Game[]>;
  saveGames(games: Game[]): Promise<void>;
  upsertGame(game: Game): Promise<void>;
  removeGame(appid: number): Promise<void>;

  getSchema(appid: number): Promise<AchievementSchema[]>;
  saveSchema(appid: number, schema: AchievementSchema[]): Promise<void>;

  getPlayerAchievements(appid: number): Promise<PlayerAchievement[]>;
  savePlayerAchievements(appid: number, list: PlayerAchievement[]): Promise<void>;

  getOverrides(appid: number): Promise<Override[]>;
  setOverride(o: Override): Promise<void>;
  clearOverride(appid: number, apiName: string): Promise<void>;

  clearAll(): Promise<void>;
}

let repoPromise: Promise<Repository> | null = null;

/** Lazily create + initialise the platform-appropriate repository (singleton). */
export function getRepository(): Promise<Repository> {
  if (!repoPromise) {
    repoPromise = (async () => {
      let repo: Repository;
      if (Capacitor.isNativePlatform()) {
        const { SqliteRepository } = await import('./sqlite');
        repo = new SqliteRepository();
      } else {
        const { DexieRepository } = await import('./dexie');
        repo = new DexieRepository();
      }
      await repo.init();
      return repo;
    })();
  }
  return repoPromise;
}

/**
 * The core design rule: effective status = override if one exists, otherwise the
 * fetched Steam value. Refresh only rewrites the fetched layer, so overrides always win
 * and are never lost.
 */
export function mergeAchievements(
  schema: AchievementSchema[],
  players: PlayerAchievement[],
  overrides: Override[],
): MergedAchievement[] {
  const playerMap = new Map(players.map((p) => [p.apiName, p]));
  const overrideMap = new Map(overrides.map((o) => [o.apiName, o]));

  return schema.map((s) => {
    const p = playerMap.get(s.apiName);
    const o = overrideMap.get(s.apiName);
    const steamAchieved = p?.achieved ?? false;
    const achieved = o ? o.achieved : steamAchieved;
    return {
      ...s,
      achieved,
      unlockTime: p?.unlockTime ?? 0,
      source: o ? 'override' : 'steam',
      conflictsWithSteam: o ? o.achieved !== steamAchieved : false,
    };
  });
}

/** Read the fully-merged achievement list for a game. */
export async function getMerged(repo: Repository, appid: number): Promise<MergedAchievement[]> {
  const [schema, players, overrides] = await Promise.all([
    repo.getSchema(appid),
    repo.getPlayerAchievements(appid),
    repo.getOverrides(appid),
  ]);
  return mergeAchievements(schema, players, overrides);
}

/** Compute cached progress for a game's library card (override-aware). */
export async function getProgress(repo: Repository, appid: number): Promise<GameProgress> {
  const merged = await getMerged(repo, appid);
  return {
    total: merged.length,
    unlocked: merged.filter((m) => m.achieved).length,
  };
}
