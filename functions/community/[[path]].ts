// Cloudflare Pages Function: proxies /community/* to Steam on the site's own origin,
// so the app works with its default paths and needs no env vars.
import { handleSteamProxy } from '../../proxy/steamProxy';

export const onRequest = (context: { request: Request }): Promise<Response> =>
  handleSteamProxy(context.request);
