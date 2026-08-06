import {
  CapacitorSQLite,
  SQLiteConnection,
  type SQLiteDBConnection,
} from '@capacitor-community/sqlite';
import type { Repository } from './repository';
import type { AchievementSchema, Game, Override, PlayerAchievement } from './models';

// Native (Android/iOS) storage. All data lives on-device in a local SQLite database.
// This module is only ever loaded on native platforms (see repository.ts).

const DB_NAME = 'steam_trophy_tracker';
const DB_VERSION = 1;

const SCHEMA_SQL = `
CREATE TABLE IF NOT EXISTS games (
  appid INTEGER PRIMARY KEY,
  name TEXT NOT NULL,
  imgIconUrl TEXT,
  playtimeForever INTEGER,
  hasAchievements INTEGER
);
CREATE TABLE IF NOT EXISTS schema (
  appid INTEGER NOT NULL,
  apiName TEXT NOT NULL,
  displayName TEXT,
  description TEXT,
  iconUrl TEXT,
  iconGrayUrl TEXT,
  hidden INTEGER,
  globalPct REAL,
  PRIMARY KEY (appid, apiName)
);
CREATE TABLE IF NOT EXISTS players (
  appid INTEGER NOT NULL,
  apiName TEXT NOT NULL,
  achieved INTEGER,
  unlockTime INTEGER,
  PRIMARY KEY (appid, apiName)
);
CREATE TABLE IF NOT EXISTS overrides (
  appid INTEGER NOT NULL,
  apiName TEXT NOT NULL,
  achieved INTEGER,
  editedAt INTEGER,
  PRIMARY KEY (appid, apiName)
);
CREATE INDEX IF NOT EXISTS idx_schema_appid ON schema(appid);
CREATE INDEX IF NOT EXISTS idx_players_appid ON players(appid);
CREATE INDEX IF NOT EXISTS idx_overrides_appid ON overrides(appid);
`;

export class SqliteRepository implements Repository {
  private sqlite = new SQLiteConnection(CapacitorSQLite);
  private db!: SQLiteDBConnection;

  async init(): Promise<void> {
    const consistent = (await this.sqlite.checkConnectionsConsistency()).result ?? false;
    const isConn = (await this.sqlite.isConnection(DB_NAME, false)).result ?? false;
    this.db =
      consistent && isConn
        ? await this.sqlite.retrieveConnection(DB_NAME, false)
        : await this.sqlite.createConnection(DB_NAME, false, 'no-encryption', DB_VERSION, false);
    await this.db.open();
    await this.db.execute(SCHEMA_SQL);
  }

  async getGames(): Promise<Game[]> {
    const res = await this.db.query('SELECT * FROM games ORDER BY name COLLATE NOCASE ASC;');
    return (res.values ?? []).map(rowToGame);
  }

  async saveGames(games: Game[]): Promise<void> {
    await this.db.execute('DELETE FROM games;');
    for (const g of games) {
      await this.db.run(
        'INSERT OR REPLACE INTO games (appid,name,imgIconUrl,playtimeForever,hasAchievements) VALUES (?,?,?,?,?);',
        [g.appid, g.name, g.imgIconUrl, g.playtimeForever, g.hasAchievements ? 1 : 0],
      );
    }
  }

  async upsertGame(game: Game): Promise<void> {
    await this.db.run(
      'INSERT OR REPLACE INTO games (appid,name,imgIconUrl,playtimeForever,hasAchievements) VALUES (?,?,?,?,?);',
      [game.appid, game.name, game.imgIconUrl, game.playtimeForever, game.hasAchievements ? 1 : 0],
    );
  }

  async removeGame(appid: number): Promise<void> {
    await this.db.run('DELETE FROM games WHERE appid = ?;', [appid]);
  }

  async getSchema(appid: number): Promise<AchievementSchema[]> {
    const res = await this.db.query('SELECT * FROM schema WHERE appid = ?;', [appid]);
    return (res.values ?? []).map(rowToSchema);
  }

  async saveSchema(appid: number, schema: AchievementSchema[]): Promise<void> {
    await this.db.run('DELETE FROM schema WHERE appid = ?;', [appid]);
    for (const s of schema) {
      await this.db.run(
        'INSERT OR REPLACE INTO schema (appid,apiName,displayName,description,iconUrl,iconGrayUrl,hidden,globalPct) VALUES (?,?,?,?,?,?,?,?);',
        [
          s.appid,
          s.apiName,
          s.displayName,
          s.description,
          s.iconUrl,
          s.iconGrayUrl,
          s.hidden ? 1 : 0,
          s.globalPct ?? null,
        ],
      );
    }
  }

  async getPlayerAchievements(appid: number): Promise<PlayerAchievement[]> {
    const res = await this.db.query('SELECT * FROM players WHERE appid = ?;', [appid]);
    return (res.values ?? []).map(rowToPlayer);
  }

  async savePlayerAchievements(appid: number, list: PlayerAchievement[]): Promise<void> {
    await this.db.run('DELETE FROM players WHERE appid = ?;', [appid]);
    for (const p of list) {
      await this.db.run(
        'INSERT OR REPLACE INTO players (appid,apiName,achieved,unlockTime) VALUES (?,?,?,?);',
        [p.appid, p.apiName, p.achieved ? 1 : 0, p.unlockTime],
      );
    }
  }

  async getOverrides(appid: number): Promise<Override[]> {
    const res = await this.db.query('SELECT * FROM overrides WHERE appid = ?;', [appid]);
    return (res.values ?? []).map(rowToOverride);
  }

  async setOverride(o: Override): Promise<void> {
    await this.db.run(
      'INSERT OR REPLACE INTO overrides (appid,apiName,achieved,editedAt) VALUES (?,?,?,?);',
      [o.appid, o.apiName, o.achieved ? 1 : 0, o.editedAt],
    );
  }

  async clearOverride(appid: number, apiName: string): Promise<void> {
    await this.db.run('DELETE FROM overrides WHERE appid = ? AND apiName = ?;', [appid, apiName]);
  }

  async clearAll(): Promise<void> {
    await this.db.execute(
      'DELETE FROM games; DELETE FROM schema; DELETE FROM players; DELETE FROM overrides;',
    );
  }
}

/* eslint-disable @typescript-eslint/no-explicit-any */
function rowToGame(r: any): Game {
  return {
    appid: Number(r.appid),
    name: String(r.name),
    imgIconUrl: String(r.imgIconUrl ?? ''),
    playtimeForever: Number(r.playtimeForever ?? 0),
    hasAchievements: !!r.hasAchievements,
  };
}

function rowToSchema(r: any): AchievementSchema {
  return {
    appid: Number(r.appid),
    apiName: String(r.apiName),
    displayName: String(r.displayName ?? ''),
    description: String(r.description ?? ''),
    iconUrl: String(r.iconUrl ?? ''),
    iconGrayUrl: String(r.iconGrayUrl ?? ''),
    hidden: !!r.hidden,
    globalPct: r.globalPct == null ? undefined : Number(r.globalPct),
  };
}

function rowToPlayer(r: any): PlayerAchievement {
  return {
    appid: Number(r.appid),
    apiName: String(r.apiName),
    achieved: !!r.achieved,
    unlockTime: Number(r.unlockTime ?? 0),
  };
}

function rowToOverride(r: any): Override {
  return {
    appid: Number(r.appid),
    apiName: String(r.apiName),
    achieved: !!r.achieved,
    editedAt: Number(r.editedAt ?? 0),
  };
}
