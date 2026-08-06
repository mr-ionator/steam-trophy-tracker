import { useEffect, useMemo, useState } from 'react';
import type { Game, GameProgress } from '../../data/models';
import { getProgress, getRepository } from '../../data/repository';
import { importLibrary, syncAllAchievements } from '../../lib/sync';
import { SteamHttpError } from '../../steam/http';
import { SteamProfileError } from '../../steam/community';
import { useAppStore } from '../../store/useAppStore';
import { useSettings } from '../../store/useSettings';
import { gameHeaderUrl } from '../../lib/images';
import { formatPlaytime } from '../../lib/platform';
import { Button, EmptyState, ProgressBar, Spinner, inputClass } from '../../components/ui';
import { AddGameModal } from './AddGameModal';

type Sort = 'name' | 'completion' | 'playtime';
type ProgressMap = Record<number, GameProgress>;

export function Library() {
  const { push, showToast } = useAppStore();
  const hasKey = useSettings((s) => !!s.apiKey.trim());
  const [games, setGames] = useState<Game[]>([]);
  const [progress, setProgress] = useState<ProgressMap>({});
  const [loading, setLoading] = useState(true);
  const [importing, setImporting] = useState(false);
  const [syncState, setSyncState] = useState<{ done: number; total: number } | null>(null);
  const [adding, setAdding] = useState(false);
  const [query, setQuery] = useState('');
  const [sort, setSort] = useState<Sort>('name');

  async function reloadGames() {
    const repo = await getRepository();
    const g = await repo.getGames();
    setGames(g);
    void computeProgress(g, setProgress);
  }

  useEffect(() => {
    void (async () => {
      await reloadGames();
      setLoading(false);
    })();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  async function onImport() {
    setImporting(true);
    try {
      const g = await importLibrary();
      setGames(g);
      void computeProgress(g, setProgress);
      showToast(`Imported ${g.length} games.`);
    } catch (err) {
      showToast(describeError(err), 'error');
    } finally {
      setImporting(false);
    }
  }

  async function syncAll() {
    if (games.length === 0) return;
    setSyncState({ done: 0, total: 0 });
    try {
      await syncAllAchievements(games, (done, total) => setSyncState({ done, total }));
      await reloadGames();
      showToast('Achievements synced.');
    } catch (err) {
      showToast(describeError(err), 'error');
    } finally {
      setSyncState(null);
    }
  }

  async function removeGame(g: Game) {
    const repo = await getRepository();
    await repo.removeGame(g.appid);
    await reloadGames();
    showToast(`Removed ${g.name}.`);
  }

  const trackedAppids = useMemo(() => new Set(games.map((g) => g.appid)), [games]);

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
      <>
        <EmptyState
          icon="🎮"
          title="No games tracked yet"
          subtitle={
            hasKey
              ? 'Add games one by one, or import your whole Steam library. Everything stays on this device.'
              : 'Search for a game to start tracking its achievements — no API key needed. Everything stays on this device.'
          }
          action={
            <div className="flex gap-2">
              <Button onClick={() => setAdding(true)}>+ Add a game</Button>
              {hasKey && (
                <Button variant="subtle" onClick={onImport} disabled={importing}>
                  {importing ? 'Importing…' : 'Import my library'}
                </Button>
              )}
            </div>
          }
        />
        <AddGameModal
          open={adding}
          onClose={() => setAdding(false)}
          onAdded={reloadGames}
          trackedAppids={trackedAppids}
        />
      </>
    );
  }

  return (
    <div className="mx-auto max-w-6xl px-4 py-4">
      <div className="mb-4 flex flex-wrap items-center gap-2">
        <input
          className={`${inputClass} max-w-xs flex-1`}
          placeholder="Search tracked games…"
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
          <Button variant="ghost" onClick={() => setAdding(true)} disabled={!!syncState}>
            + Add
          </Button>
          {hasKey && (
            <Button variant="ghost" onClick={onImport} disabled={importing || !!syncState}>
              {importing ? <Spinner /> : '⤓'} Import
            </Button>
          )}
          <Button onClick={syncAll} disabled={!!syncState || importing}>
            {syncState ? `Syncing ${syncState.done}/${syncState.total || '…'}` : 'Sync'}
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
            onRemove={() => removeGame(g)}
          />
        ))}
      </div>

      <AddGameModal
        open={adding}
        onClose={() => setAdding(false)}
        onAdded={reloadGames}
        trackedAppids={trackedAppids}
      />
    </div>
  );
}

function GameCard({
  game,
  progress,
  onOpen,
  onRemove,
}: {
  game: Game;
  progress?: GameProgress;
  onOpen: () => void;
  onRemove: () => void;
}) {
  const [imgOk, setImgOk] = useState(true);
  const has = progress && progress.total > 0;
  const pct = has ? Math.round((progress.unlocked / progress.total) * 100) : 0;

  return (
    <div className="group relative">
      <button
        onClick={onOpen}
        className="w-full overflow-hidden rounded-xl bg-steam-card text-left ring-1 ring-white/5 transition-transform hover:-translate-y-0.5 hover:ring-white/20"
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
          {game.playtimeForever > 0 && (
            <div className="mt-1 text-xs text-slate-400">
              {formatPlaytime(game.playtimeForever)} played
            </div>
          )}
          {has ? (
            <div className="mt-2">
              <ProgressBar value={progress.unlocked} max={progress.total} />
              <div className="mt-1 text-xs text-slate-400">
                {progress.unlocked} / {progress.total} achievements
              </div>
            </div>
          ) : (
            <div className="mt-1 text-xs text-slate-500">Tap to load achievements</div>
          )}
        </div>
      </button>
      <button
        onClick={onRemove}
        aria-label={`Remove ${game.name}`}
        className="absolute left-2 top-2 hidden rounded-md bg-black/70 px-2 py-0.5 text-xs text-slate-300 hover:bg-red-500/80 hover:text-white group-hover:block"
      >
        ✕
      </button>
    </div>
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
  if (err instanceof SteamProfileError) return err.message;
  if (err instanceof SteamHttpError) {
    if (err.status === 401 || err.status === 403)
      return 'Steam rejected the request — check your API key.';
    if (err.status === 429) return 'Rate limited by Steam. Try again in a moment.';
    return `Steam error (HTTP ${err.status}).`;
  }
  return 'Something went wrong reaching Steam. Check your connection.';
}
