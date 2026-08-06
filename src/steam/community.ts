import { communityGetText } from './http';
import type { AchievementSchema, PlayerAchievement } from '../data/models';

// Keyless data source: the public Steam Community pages (XML). Requires the profile's
// "Game details" to be Public. Scraping is inherently more fragile than the official
// API, so parse defensively and fail with actionable messages.

export class SteamProfileError extends Error {
  constructor(
    message: string,
    public reason: 'not-found' | 'private' | 'parse',
  ) {
    super(message);
    this.name = 'SteamProfileError';
  }
}

export interface ResolvedProfile {
  steamId64: string;
  /** Community URL path segment: "id/<vanity>" or "profiles/<steamid64>". */
  path: string;
  personaName: string;
  avatarUrl: string;
  privacy: string;
}

/**
 * Accepts anything a user might paste: a vanity name, a 17-digit SteamID64, or a full
 * profile URL in either form.
 */
export function parseProfileInput(raw: string): { kind: 'id64' | 'vanity'; value: string } {
  const s = raw.trim();
  let m = s.match(/steamcommunity\.com\/profiles\/(\d{17})/i);
  if (m) return { kind: 'id64', value: m[1] };
  m = s.match(/steamcommunity\.com\/id\/([A-Za-z0-9_-]+)/i);
  if (m) return { kind: 'vanity', value: m[1] };
  if (/^\d{17}$/.test(s)) return { kind: 'id64', value: s };
  if (/^[A-Za-z0-9_-]{2,32}$/.test(s)) return { kind: 'vanity', value: s };
  throw new SteamProfileError(
    'Enter a Steam profile name, a 17-digit SteamID64, or a profile URL.',
    'parse',
  );
}

function xmlDoc(text: string): Document {
  return new DOMParser().parseFromString(text, 'text/xml');
}

function textOf(doc: Document | Element, tag: string): string {
  return doc.getElementsByTagName(tag)[0]?.textContent ?? '';
}

/** Resolve a username / id / URL to a full profile via the keyless profile XML. */
export async function resolveProfile(input: string): Promise<ResolvedProfile> {
  const parsed = parseProfileInput(input);
  const path = parsed.kind === 'id64' ? `profiles/${parsed.value}` : `id/${parsed.value}`;

  const text = await communityGetText(`${path}/?xml=1`);
  if (!text.includes('<profile>')) {
    if (text.includes('<error>')) {
      throw new SteamProfileError(
        'No Steam profile found with that name or ID.',
        'not-found',
      );
    }
    throw new SteamProfileError('Steam returned an unexpected profile response.', 'parse');
  }

  const doc = xmlDoc(text);
  const steamId64 = textOf(doc, 'steamID64');
  if (!/^\d{17}$/.test(steamId64)) {
    throw new SteamProfileError('Could not read the SteamID from that profile.', 'parse');
  }
  return {
    steamId64,
    path,
    personaName: textOf(doc, 'steamID'),
    avatarUrl: textOf(doc, 'avatarMedium') || textOf(doc, 'avatarIcon'),
    privacy: textOf(doc, 'privacyState'),
  };
}

/**
 * One keyless call returns BOTH the achievement definitions and the player's unlock
 * state (with timestamps) for a game.
 */
export async function fetchCommunityAchievements(
  profilePath: string,
  appid: number,
): Promise<{ schema: AchievementSchema[]; player: PlayerAchievement[] }> {
  const text = await communityGetText(`${profilePath}/stats/${appid}/achievements/?xml=1`);

  if (!text.includes('<playerstats>')) {
    // Steam serves an HTML error page when stats are private or the game has none.
    throw new SteamProfileError(
      'Steam did not return stats for this game. The game may have no achievements, or the profile’s "Game details" are not Public.',
      'private',
    );
  }

  const doc = xmlDoc(text);
  if (textOf(doc, 'privacyState') === 'private') {
    throw new SteamProfileError('This profile’s game stats are private.', 'private');
  }

  const schema: AchievementSchema[] = [];
  const player: PlayerAchievement[] = [];

  const nodes = Array.from(doc.getElementsByTagName('achievement'));
  for (const node of nodes) {
    const apiName = textOf(node, 'apiname') || textOf(node, 'name');
    if (!apiName) continue;
    const achieved = node.getAttribute('closed') === '1';
    const unlockTime = Number(textOf(node, 'unlockTimestamp')) || 0;

    schema.push({
      appid,
      apiName,
      displayName: textOf(node, 'name') || apiName,
      description: textOf(node, 'description'),
      // Community XML naming is inverted vs. intuition: iconClosed = unlocked art.
      iconUrl: textOf(node, 'iconClosed'),
      iconGrayUrl: textOf(node, 'iconOpen'),
      hidden: false, // the community XML doesn't expose the hidden flag
    });
    player.push({ appid, apiName, achieved, unlockTime });
  }

  return { schema, player };
}
