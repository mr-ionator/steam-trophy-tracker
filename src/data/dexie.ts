import Dexie, { type Table } from 'dexie';
import type { Repository } from './repository';
import type { AchievementSchema, Game, Override, PlayerAchievement } from './models';

/** IndexedDB-backed store for the web build. */
class TrackerDB extends Dexie {
  games!: Table<Game, number>;
  schema!: Table<AchievementSchema, [number, string]>;
  players!: Table<PlayerAchievement, [number, string]>;
  overrides!: Table<Override, [number, string]>;

  constructor() {
    super('steam-trophy-tracker');
    this.version(1).stores({
      games: 'appid',
      schema: '[appid+apiName], appid',
      players: '[appid+apiName], appid',
      overrides: '[appid+apiName], appid',
    });
  }
}

export class DexieRepository implements Repository {
  private db = new TrackerDB();

  async init(): Promise<void> {
    await this.db.open();
  }

  async getGames(): Promise<Game[]> {
    return this.db.games.toArray();
  }

  async saveGames(games: Game[]): Promise<void> {
    await this.db.transaction('rw', this.db.games, async () => {
      await this.db.games.clear();
      await this.db.games.bulkPut(games);
    });
  }

  async upsertGame(game: Game): Promise<void> {
    await this.db.games.put(game);
  }

  async removeGame(appid: number): Promise<void> {
    await this.db.games.delete(appid);
  }

  async getSchema(appid: number): Promise<AchievementSchema[]> {
    return this.db.schema.where('appid').equals(appid).toArray();
  }

  async saveSchema(appid: number, schema: AchievementSchema[]): Promise<void> {
    await this.db.transaction('rw', this.db.schema, async () => {
      await this.db.schema.where('appid').equals(appid).delete();
      await this.db.schema.bulkPut(schema);
    });
  }

  async getPlayerAchievements(appid: number): Promise<PlayerAchievement[]> {
    return this.db.players.where('appid').equals(appid).toArray();
  }

  async savePlayerAchievements(appid: number, list: PlayerAchievement[]): Promise<void> {
    await this.db.transaction('rw', this.db.players, async () => {
      await this.db.players.where('appid').equals(appid).delete();
      await this.db.players.bulkPut(list);
    });
  }

  async getOverrides(appid: number): Promise<Override[]> {
    return this.db.overrides.where('appid').equals(appid).toArray();
  }

  async setOverride(o: Override): Promise<void> {
    await this.db.overrides.put(o);
  }

  async clearOverride(appid: number, apiName: string): Promise<void> {
    await this.db.overrides.delete([appid, apiName]);
  }

  async clearAll(): Promise<void> {
    await this.db.transaction(
      'rw',
      [this.db.games, this.db.schema, this.db.players, this.db.overrides],
      async () => {
        await Promise.all([
          this.db.games.clear(),
          this.db.schema.clear(),
          this.db.players.clear(),
          this.db.overrides.clear(),
        ]);
      },
    );
  }
}
