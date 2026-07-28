import { useEffect, useMemo, useState } from 'react';
import type { Game, GameProgress } from '../../data/models';
import { getProgress, getRepository } from '../../data/repository';
import { syncAllAchievements, syncGamesList } from '../../lib/sync';
import { SteamHttpError } from '../../steam/http';
import { useAppStore } from '../../store/useAppStore';
import { gameHeaderUrl } from '../../lib/images';
import { formatPlaytime } from '../../lib/platform';
import { Button, EmptyState, ProgressBar, Spinner, inputClass } from '../../components/ui';

type Sort = 'name' | 'completion' | 'playtime';
type ProgressMap = Record<number, GameProgress>;

export function Library() {
  const { push, showToast } = useAppStore();
  const [games, setGames] = useState<Game[]>([]);
  const [progress, setProgress] = useState<ProgressMap>({});
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [syncState, setSyncState] = useState<{ done: number; total: number } | null>(null);
  const [query, setQuery] = useState('');
  const [sort, setSort] = useState<Sort>('name');

  useEffect(() => {
    void (async () => {
      const repo = await getRepository();
      const g = await repo.getGames();
      setGames(g);
      setLoading(false);
      void computeProgress(g, setProgress);
    })();
  }, []);

  async function refreshGames() {
    setRefreshing(true);
    try {
      const g = await syncGamesList();
      setGames(g);
      void computeProgress(g, setProgress);
      showToast(`Loaded ${g.length} games.`);
    } catch (err) {
      showToast(describeError(err), 'error');
    } finally {
      setRefreshing(false);
    }
  }

  async function syncAll() {
    if (games.length === 0) return;
    setSyncState({ done: 0, total: 0 });
    try {
      await syncAllAchievements(games, (done, total) => setSyncState({ done, total }));
      const repo = await getRepository();
      const map: ProgressMap = {};
      await Promise.all(
        games.map(async (g) => {
          map[g.appid] = await getProgress(repo, g.appid);
        }),
      );
      setProgress(map);
      showToast('Achievements synced.');
    } catch (err) {
      showToast(describeError(err), 'error');
    } finally {
      setSyncState(null);
    }
  }

  const visible = useMemo(() => {
    const q = query.trim().toLowerCase();
    const filtered = q ? games.filter((g) => g.name.toLowerCase().includes(q)) : games;
    const withPct = filtered.map((g) => {
      const p = progress[g.appid];
      const pct = p && p.total > 0 ? p.unlocked / p.total : -1;
      return { g, pct };
    });
    withPct.sort((a, b) => {
      if (sort === 'name') return a.g.name.localeCompare(b.g.name);
      if (sort === 'playtime') return b.g.playtimeForever - a.g.playtimeForever;
      return b.pct - a.pct; // completion
    });
    return withPct.map((x) => x.g);
  }, [games, progress, query, sort]);

  if (loading) {
    return (
      <div className="flex justify-center py-20 text-slate-400">
        <Spinner className="text-steam-accent" />
      </div>
    );
  }

  if (games.length === 0) {
    return (
      <EmptyState
        icon="🎮"
        title="No games loaded yet"
        subtitle="Pull your Steam library to get started. Everything is stored locally on this device."
        action={
          <Button onClick={refreshGames} disabled={refreshing}>
            {refreshing ? 'Loading…' : 'Load my library'}
          </Button>
        }
      />
    );
  }

  return (
    <div className="mx-auto max-w-6xl px-4 py-4">
      <div className="mb-4 flex flex-wrap items-center gap-2">
        <input
          className={`${inputClass} max-w-xs flex-1`}
          placeholder="Search games…"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
        />
        <select
          className={`${inputClass} w-auto`}
          value={sort}
          onChange={(e) => setSort(e.target.value as Sort)}
        >
          <option value="name">Name</option>
          <option value="completion">Completion</option>
          <option value="playtime">Playtime</option>
        </select>
        <div className="ml-auto flex gap-2">
          <Button variant="ghost" onClick={refreshGames} disabled={refreshing || !!syncState}>
            {refreshing ? <Spinner /> : '↻'} Games
          </Button>
          <Button onClick={syncAll} disabled={!!syncState || refreshing}>
            {syncState
              ? `Syncing ${syncState.done}/${syncState.total || '…'}`
              : 'Sync achievements'}
          </Button>
        </div>
      </div>

      {syncState && (
        <div className="mb-4">
          <ProgressBar value={syncState.done} max={syncState.total || 1} />
        </div>
      )}

      <div className="grid grid-cols-1 gap-3 sm:grid-cols-2 lg:grid-cols-3">
        {visible.map((g) => (
          <GameCard
            key={g.appid}
            game={g}
            progress={progress[g.appid]}
            onOpen={() => push({ name: 'achievements', appid: g.appid, gameName: g.name })}
          />
        ))}
      </div>
    </div>
  );
}

function GameCard({
  game,
  progress,
  onOpen,
}: {
  game: Game;
  progress?: GameProgress;
  onOpen: () => void;
}) {
  const [imgOk, setImgOk] = useState(true);
  const has = progress && progress.total > 0;
  const pct = has ? Math.round((progress.unlocked / progress.total) * 100) : 0;

  return (
    <button
      onClick={onOpen}
      className="group overflow-hidden rounded-xl bg-steam-card text-left ring-1 ring-white/5 transition-transform hover:-translate-y-0.5 hover:ring-white/20"
    >
      <div className="relative aspect-[460/215] w-full bg-black/40">
        {imgOk ? (
          <img
            src={gameHeaderUrl(game.appid)}
            alt=""
            loading="lazy"
            onError={() => setImgOk(false)}
            className="h-full w-full object-cover"
          />
        ) : (
          <div className="flex h-full w-full items-center justify-center text-3xl opacity-40">
            🎮
          </div>
        )}
        {has && (
          <span className="absolute right-2 top-2 rounded-md bg-black/70 px-2 py-0.5 text-xs font-semibold text-steam-accent">
            {pct}%
          </span>
        )}
      </div>
      <div className="p-3">
        <div className="truncate text-sm font-semibold text-slate-100" title={game.name}>
          {game.name}
        </div>
        <div className="mt-1 mb-2 text-xs text-slate-400">{formatPlaytime(game.playtimeForever)} played</div>
        {has ? (
          <>
            <ProgressBar value={progress.unlocked} max={progress.total} />
            <div className="mt-1 text-xs text-slate-400">
              {progress.unlocked} / {progress.total} achievements
            </div>
          </>
        ) : (
          <div className="text-xs text-slate-500">
            {game.hasAchievements ? 'Tap to load achievements' : 'No achievements'}
          </div>
        )}
      </div>
    </button>
  );
}

async function computeProgress(games: Game[], set: (m: ProgressMap) => void) {
  const repo = await getRepository();
  const map: ProgressMap = {};
  const chunk = 12;
  for (let i = 0; i < games.length; i += chunk) {
    const slice = games.slice(i, i + chunk);
    const results = await Promise.all(slice.map((g) => getProgress(repo, g.appid)));
    slice.forEach((g, idx) => {
      map[g.appid] = results[idx];
    });
    set({ ...map });
  }
}

function describeError(err: unknown): string {
  if (err instanceof SteamHttpError) {
    if (err.status === 401 || err.status === 403)
      return 'Steam rejected the request — check your API key.';
    if (err.status === 429) return 'Rate limited by Steam. Try again in a moment.';
    return `Steam error (HTTP ${err.status}). Is your profile public?`;
  }
  return 'Something went wrong reaching Steam. Check your connection and settings.';
}
