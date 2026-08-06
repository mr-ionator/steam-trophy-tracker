# Steam Trophy Tracker

A **local-first** Steam achievement tracker that runs as **both a website and an Android app** from one codebase. Your tracked games, achievements, manual edits, and settings are stored **on your own device** — nothing is sent to any server we run.

- 🙋 **No API key needed** — just your Steam profile name (or URL/SteamID). Your profile's *Game details* must be **Public**.
- 🔄 **Refresh on demand** from Steam's public community data.
- ✍️ **Manually toggle any trophy** — click a trophy → *Mark as complete/incomplete*. Manual edits live in a separate layer and **survive refreshes**.
- 🔎 **Find a guide** for any achievement (Steam Community guides or a web search).
- 📴 **Fully local storage:** IndexedDB on web, SQLite on Android.

## How your library gets filled

| Mode | What you do | Key? |
| --- | --- | --- |
| **Search & add** (default) | Search a game by name, add it; its achievements load from your public profile | ❌ never |
| **Full import** (optional) | Paste your own [Steam Web API key](https://steamcommunity.com/dev/apikey) in Settings → an *Import my library* button appears | 🔑 optional, stored only on-device |

Steam login-walled the public games list, so a full automatic library import is the one thing that still requires a key. Everything else — profile lookup, achievement definitions, your unlock states + timestamps, rarity, game search — works keyless.

---

## How it reaches Steam (important)

No Steam host sends CORS headers, so a browser can't call Steam directly.

| Target | How it talks to Steam | Local? |
| --- | --- | --- |
| **Android app** | Directly, via Capacitor's native HTTP (no CORS in native) | ✅ fully local, no proxy |
| **Website (dev)** | Vite dev-server proxy/middleware → Steam (see `vite.config.ts`) | ✅ requests forwarded server-side |
| **Website (prod)** | A tiny **stateless** Cloudflare Worker (`/proxy`) that stores/logs nothing | ✅ data stays on device; only the live request transits the proxy |

The community achievements endpoint has a quirk: Steam 302-redirects `/stats/<appid>/achievements/?xml=1` to a friendly-name URL *without* the suffix. Both proxies (and the native client) follow the redirect manually and re-append the suffix.

---

## Web app

```bash
npm install
npm run dev        # http://localhost:5173  (dev proxy handles Steam automatically)
```

Production build:

```bash
npm run build      # type-checks, then outputs the static site to dist/
npm run preview    # serve the built site locally
```

Deploy `dist/` to any static host. For the **production** Steam proxy, deploy the Worker:

```bash
cd proxy
npx wrangler deploy
```

Then point the web build at it (e.g. in `.env`):

```
VITE_STEAM_PROXY_BASE=https://steam-trophy-proxy.<your-subdomain>.workers.dev/steam
VITE_COMMUNITY_PROXY_BASE=https://steam-trophy-proxy.<your-subdomain>.workers.dev/community
VITE_STORE_PROXY_BASE=https://steam-trophy-proxy.<your-subdomain>.workers.dev/store
```

(Leave them unset for local dev — they default to `/steam`, `/community`, `/store`, which Vite handles.)

---

## Android app

The Android project is generated under `android/` via Capacitor. To build/run it you need
the **Android SDK** (Android Studio) and JDK 17 installed locally.

```bash
npm run build          # produce the web assets in dist/
npx cap sync android   # copy assets + plugins into the Android project
npx cap open android   # open in Android Studio, then Run ▶ (or build an APK)
```

The Android app calls Steam directly and needs no proxy.

> Re-run `npm run build && npx cap sync android` whenever you change the web code.

---

## Project layout

```
src/
  steam/     Platform-aware HTTP (3 Steam hosts), community XML client (keyless), API client
  data/      Domain models, Repository interface, Dexie (web) + SQLite (native) impls, merge logic
  store/     Zustand stores (settings, navigation, toasts)
  features/  Onboarding/Settings, Library (+ add-game search), Achievements, Trophy menu, guides
  components/ Shared UI primitives
proxy/       Stateless Cloudflare Worker for the web build
android/     Generated Capacitor Android project
```

### The merge rule (why manual edits survive refresh)

Fetched Steam data and your manual edits are stored in **separate layers**. The effective
status of an achievement is your **override** if one exists, otherwise Steam's value.
**Refresh only rewrites the fetched layer**, so a manual mark is never wiped. When an
override disagrees with fresh Steam data the trophy shows an *edited* badge and offers
*Revert to Steam*.

---

## Notes

- Keyless data comes from the public Steam Community XML endpoints. They're undocumented,
  so they can change without notice; the official-API import path is unaffected.
- The community XML doesn't expose the "hidden achievement" flag, so hidden achievements
  simply show with an empty description until unlocked.
- `npm audit` reports advisories in transitive dev-only dependencies (build tooling); they
  don't ship in the app.
- No data leaves your device except the direct calls to Steam that you trigger.
