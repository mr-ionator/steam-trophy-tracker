// Raw response shapes from the Steam endpoints we call.

/** api.steampowered.com — only used for the OPTIONAL key-based library import. */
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

/** api.steampowered.com — keyless global rarity. */
export interface GlobalPctResponse {
  achievementpercentages?: {
    // Steam sends percent as a numeric string, e.g. "49.9".
    achievements?: Array<{ name: string; percent: number | string }>;
  };
}

/** store.steampowered.com — keyless game search. */
export interface StoreSearchResponse {
  total?: number;
  items?: Array<{
    type: string;
    id: number;
    name: string;
    tiny_image?: string;
  }>;
}
