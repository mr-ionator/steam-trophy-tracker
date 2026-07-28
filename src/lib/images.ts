/** Small, stable Steam library icon (from the games list img hash). */
export function gameIconUrl(appid: number, hash: string): string {
  if (!hash) return '';
  return `https://media.steampowered.com/steamcommunity/public/images/apps/${appid}/${hash}.jpg`;
}

/** Wide header capsule used as a card background (may 404 for some apps — handle onError). */
export function gameHeaderUrl(appid: number): string {
  return `https://cdn.cloudflare.steamstatic.com/steam/apps/${appid}/header.jpg`;
}
