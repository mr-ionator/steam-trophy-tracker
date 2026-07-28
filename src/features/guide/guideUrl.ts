import type { GuideSource } from '../../store/useSettings';

/**
 * There is no official achievement-guide API, so we deep-link a search instead.
 *  - steam:  the game's Steam Community guides, filtered by the achievement text
 *  - google: a plain web search scoped to the game + achievement
 */
export function buildGuideUrl(opts: {
  source: GuideSource;
  appid: number;
  gameName: string;
  achievement: string;
}): string {
  const { source, appid, gameName, achievement } = opts;
  if (source === 'steam') {
    const text = encodeURIComponent(achievement);
    return `https://steamcommunity.com/app/${appid}/guides/?searchText=${text}&browsefilter=trend`;
  }
  const q = encodeURIComponent(`"${gameName}" "${achievement}" achievement guide`);
  return `https://www.google.com/search?q=${q}`;
}
