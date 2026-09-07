/**
 * Standalone Cloudflare Worker entry point.
 *
 * Only needed if you host the site somewhere that can't run the proxy on the same
 * origin. The default Cloudflare Pages deployment uses functions/ instead, which needs
 * no env vars at all. See proxy/steamProxy.ts for the actual implementation.
 *
 * Deploy:  npx wrangler deploy   (from the /proxy directory)
 */
import { handleSteamProxy } from './steamProxy';

export default {
  fetch(request: Request): Promise<Response> {
    return handleSteamProxy(request);
  },
};
