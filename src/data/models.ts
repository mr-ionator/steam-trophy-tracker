// Core domain types shared by both storage backends (IndexedDB on web, SQLite on native).

/** A game in the user's Steam library. */
export interface Game {
  appid: number;
  name: string;
  /** Steam icon hash; combine with appid to build an image URL. */
  imgIconUrl: string;
  /** Minutes played, all time. */
  playtimeForever: number;
  /** Whether Steam reports community-visible stats/achievements for this game. */
  hasAchievements: boolean;
}

/** Definition of a single achievement (from GetSchemaForGame). Rarely changes. */
export interface AchievementSchema {
  appid: number;
  /** Stable internal id used to join with player data. */
  apiName: string;
  displayName: string;
  description: string;
  /** Full URL of the unlocked (color) icon. */
  iconUrl: string;
  /** Full URL of the locked (gray) icon. */
  iconGrayUrl: string;
  hidden: boolean;
  /** Global unlock percentage (rarity), if known. */
  globalPct?: number;
}

/** The FETCHED layer: the player's real unlock state pulled from Steam. */
export interface PlayerAchievement {
  appid: number;
  apiName: string;
  achieved: boolean;
  /** Epoch seconds; 0 if not unlocked / unknown. */
  unlockTime: number;
}

/**
 * The MANUAL layer: a user's hand-edit that sits ON TOP of the fetched layer.
 * A refresh never touches overrides, so manual marks always survive.
 */
export interface Override {
  appid: number;
  apiName: string;
  achieved: boolean;
  /** Epoch ms of the edit. */
  editedAt: number;
}

/** A fully-resolved achievement for display: schema + effective state after merge. */
export interface MergedAchievement extends AchievementSchema {
  /** Effective status = override if present, else Steam. */
  achieved: boolean;
  /** Unlock time from the fetched Steam layer (0 if locked/unknown). */
  unlockTime: number;
  source: 'steam' | 'override';
  /** True when a manual override disagrees with what Steam last reported. */
  conflictsWithSteam: boolean;
}

export interface GameProgress {
  total: number;
  unlocked: number;
}
