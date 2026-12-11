# Trophy Tracker

An Android app that tracks your Steam achievements, tells you soon after you earn a new one,
and finds the best YouTube guide for any achievement.

Written in Kotlin with Jetpack Compose. This is the first version; it is meant to grow.

## What it does

- **Sign in** through Steam's own sign-in page, or by typing a profile link, custom URL name or SteamID64.
- **Library**: every played game that has achievements, with progress, search, sorting and a "recently earned" strip.
- **Game view**: achievements with global rarity, unlock dates and a spoiler guard for hidden ones.
- **Automatic sync** in the background, with a notification for each new achievement.
- **Video guide**: on each achievement, the best-matching YouTube guide, or a YouTube search when no key is set.

## Build and run

Requirements: Android Studio (recent stable) or JDK 17+ with the Android SDK (compileSdk 37).

```bash
cp local.properties.example local.properties   # then fill in keys (optional, see below)
./gradlew :app:installDebug                    # build and install on a connected device
./gradlew :core:test :app:testDebugUnitTest    # unit tests
```

Every pull request also builds a debug APK in CI. Download it from the run's **Artifacts**
(`trophy-tracker-debug-apk`) and install it on a phone.

### API keys

Keys never go in the repo. `local.properties` is git-ignored; CI reads repository secrets of the same names.

| Key | Needed? | Where to get it |
| --- | --- | --- |
| `STEAM_API_KEY` | Optional at build time. Without it, the app asks each user for their own key on first launch. | https://steamcommunity.com/dev/apikey |
| `YOUTUBE_API_KEY` | Optional. Without it, "More guides on YouTube" opens a normal YouTube search. | Google Cloud console, enable *YouTube Data API v3* |

A YouTube key can be restricted to this Android app (package `io.github.mrionator.trophytracker`
plus your signing certificate's SHA-1); the app sends the matching headers.

Keys a user types in the app are stored in app-private storage and excluded from backups.

## Project layout

```
core/   Pure Kotlin/JVM. Steam Web API client, Steam OpenID, sync engine, YouTube search and ranking.
        No Android code, so it is fast to test and easy to reuse (for example in a future backend).
app/    Android app. Compose UI, Room database, DataStore settings, WorkManager sync, notifications.
```

## How sync works

Steam has no push notifications or webhooks for achievements, so "automatic" means polling:

1. **First sign-in** imports the whole played library (one call per game, four in parallel).
2. **Background check** every 15 minutes by default (WorkManager's minimum; adjustable up to 6 hours).
   It asks Steam for games played in the last two weeks and fetches progress only for those,
   so a typical run is 2 to 6 small requests.
3. **While you are in a game** (Steam reports the current game), each check books one more
   three minutes later, so unlocks arrive within a few minutes during play and polling drops back afterwards.
4. **Opening the app** checks again if the last check is more than two minutes old.

New unlocks are found by comparing with the stored state. The first import never notifies.

Android can delay background work in Doze or battery saver, so alerts during heavy power saving can be late.

## How the "best" video is chosen

Looked up only when you open an achievement, then cached for 30 days (7 days for "nothing found"),
because a YouTube search costs 100 of the default 10,000 daily quota units (about 100 searches a day per key).

Query: `<game> "<achievement>" achievement guide`. The top 10 results are re-scored on:
title naming the achievement (strongest) and the game, guide words, YouTube's relevance order,
views (log scale), like ratio, a penalty for 45+ minute videos (full playthroughs) and for trailers or reviews,
and a small bonus for videos from the last three years. Unrelated results are dropped.
See `core/.../youtube/WalkthroughRanker.kt`.

## Requirements on the Steam side

The profile and its **Game details** must be public
(Steam > Edit Profile > Privacy Settings), otherwise Steam's API returns nothing.
