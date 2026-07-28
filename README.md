# Steam Trophy Tracker

A **local-first** Steam achievement tracker that runs as **both a website and an Android app** from one codebase. Your library, achievements, manual edits, and settings are stored **on your own device** — nothing is sent to any server we run.

- 🔄 **Refresh on demand** from the official Steam Web API.
- ✍️ **Manually toggle any trophy** — click a trophy → *Mark as complete/incomplete*. Manual edits live in a separate layer and **survive refreshes**.
- 🔎 **Find a guide** for any achievement (Steam Community guides or a web search).
- 📴 **Fully local storage:** IndexedDB on web, SQLite on Android.

---

## How it reaches Steam (important)

Steam's Web API sends no CORS headers, so a browser can't call it directly.

| Target | How it talks to Steam | Local? |
| --- | --- | --- |
| **Android app** | Directly, via Capacitor's native HTTP (no CORS in native) | ✅ fully local, no proxy |
| **Website (dev)** | Vite dev-server proxy → Steam (see `vite.config.ts`) | ✅ requests forwarded server-side |
| **Website (prod)** | A tiny **stateless** Cloudflare Worker (`/proxy`) that stores/logs nothing | ✅ data stays on device; only the live request transits the proxy |

---

## Prerequisites

You provide **your own** credentials (stored only on your device):

1. **Steam Web API key** — get one at <https://steamcommunity.com/dev/apikey>.
2. **Your SteamID64** (17 digits) — find it at <https://steamid.io>.
3. Your **Steam profile must be Public**, including *Game details* — <https://steamcommunity.com/my/edit/settings>.

You enter the key + SteamID64 in the app's Settings screen on first run.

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

Then set the proxy base for the web build (e.g. in `.env`):

```
VITE_STEAM_PROXY_BASE=https://steam-trophy-proxy.<your-subdomain>.workers.dev/steam
```

(Leave it unset for local dev — it defaults to `/steam`, which Vite proxies.)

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
  steam/     Platform-aware HTTP (CapacitorHttp vs proxy fetch) + the 4 Steam endpoints
  data/      Domain models, Repository interface, Dexie (web) + SQLite (native) impls, merge logic
  store/     Zustand stores (settings, navigation, toasts)
  features/  Onboarding/Settings, Library, Achievements, Trophy menu, guide links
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

- `npm audit` reports advisories in transitive dev-only dependencies (build tooling); they
  don't ship in the app. Upgrade tooling as it releases fixes.
- No data leaves your device except the direct calls to Steam that you trigger.
