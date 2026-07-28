// Raw response shapes from the Steam Web API endpoints we call.

export interface OwnedGamesResponse {
  response: {
    game_count?: number;
    games?: Array<{
      appid: number;
      name: string;
      img_icon_url: string;
      playtime_forever: number;
      has_community_visible_stats?: boolean;
    }>;
  };
}

export interface SchemaForGameResponse {
  game?: {
    gameName?: string;
    availableGameStats?: {
      achievements?: Array<{
        name: string; // internal api name
        displayName: string;
        description?: string;
        hidden: number; // 0 | 1
        icon: string; // unlocked icon URL
        icongray: string; // locked icon URL
      }>;
    };
  };
}

export interface PlayerAchievementsResponse {
  playerstats: {
    success: boolean;
    error?: string;
    achievements?: Array<{
      apiname: string;
      achieved: number; // 0 | 1
      unlocktime: number;
    }>;
  };
}

export interface GlobalPctResponse {
  achievementpercentages?: {
    // Steam sends percent as a numeric string, e.g. "49.9".
    achievements?: Array<{ name: string; percent: number | string }>;
  };
}
