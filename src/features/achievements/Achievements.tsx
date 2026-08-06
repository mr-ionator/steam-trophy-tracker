import { useEffect, useMemo, useState } from 'react';
import type { MergedAchievement } from '../../data/models';
import { getMerged, getRepository } from '../../data/repository';
import { syncGame } from '../../lib/sync';
import { SteamHttpError } from '../../steam/http';
import { SteamProfileError } from '../../steam/community';
import { useAppStore } from '../../store/useAppStore';
import { Button, EmptyState, ProgressBar, Spinner, inputClass } from '../../components/ui';
import { TrophyMenu } from './TrophyMenu';

type Filter = 'all' | 'unlocked' | 'locked';
type Sort = 'default' | 'rarity' | 'name';

export function Achievements({ appid, gameName }: { appid: number; gameName: string }) {
  const { showToast } = useAppStore();
  const [items, setItems] = useState<MergedAchievement[]>([]);
  const [loading, setLoading] = useState(true);
  const [syncing, setSyncing] = useState(false);
  const [selected, setSelected] = useState<MergedAchievement | null>(null);
  const [filter, setFilter] = useState<Filter>('all');
  const [sort, setSort] = useState<Sort>('default');
  const [query, setQuery] = useState('');

  async function reload() {
    const repo = await getRepository();
    setItems(await getMerged(repo, appid));
  }

  useEffect(() => {
    void (async () => {
      setLoading(true);
      const repo = await getRepository();
      let merged = await getMerged(repo, appid);
      // Lazy first-load: if we've never synced this game, pull it now.
      if (merged.length === 0) {
        setSyncing(true);
        try {
          await syncGame(appid);
          merged = await getMerged(repo, appid);
        } catch (err) {
          showToast(describeError(err), 'error');
        } finally {
          setSyncing(false);
        }
      }
      setItems(merged);
      setLoading(false);
    })();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [appid]);

  async function refresh() {
    setSyncing(true);
    try {
      await syncGame(appid);
      await reload();
      showToast('Refreshed from Steam.');
    } catch (err) {
      showToast(describeError(err), 'error');
    } finally {
      setSyncing(false);
    }
  }

  async function toggle(a: MergedAchievement) {
    const repo = await getRepository();
    const steamValue = a.conflictsWithSteam ? !a.achieved : a.achieved;
    const desired = !a.achieved;
    if (desired === steamValue) {
      await repo.clearOverride(appid, a.apiName); // back in sync with Steam → drop override
    } else {
      await repo.setOverride({ appid, apiName: a.apiName, achieved: desired, editedAt: Date.now() });
    }
    const next = await getMerged(repo, appid);
    setItems(next);
    setSelected(next.find((x) => x.apiName === a.apiName) ?? null);
  }

  async function revert(a: MergedAchievement) {
    const repo = await getRepository();
    await repo.clearOverride(appid, a.apiName);
    const next = await getMerged(repo, appid);
    setItems(next);
    setSelected(next.find((x) => x.apiName === a.apiName) ?? null);
  }

  const unlocked = items.filter((i) => i.achieved).length;

  const visible = useMemo(() => {
    const q = query.trim().toLowerCase();
    let list = items;
    if (filter === 'unlocked') list = list.filter((i) => i.achieved);
    if (filter === 'locked') list = list.filter((i) => !i.achieved);
    if (q) list = list.filter((i) => i.displayName.toLowerCase().includes(q));
    const sorted = [...list];
    if (sort === 'name') sorted.sort((a, b) => a.displayName.localeCompare(b.displayName));
    else if (sort === 'rarity')
      sorted.sort((a, b) => (a.globalPct ?? 101) - (b.globalPct ?? 101)); // rarest first
    return sorted;
  }, [items, filter, sort, query]);

  if (loading) {
    return (
      <div className="flex flex-col items-center gap-3 py-20 text-slate-400">
        <Spinner className="text-steam-accent" />
        {syncing && <span className="text-sm">Fetching achievements from Steam…</span>}
      </div>
    );
  }

  if (items.length === 0) {
    return (
      <EmptyState
        icon="🏆"
        title="No achievements found"
        subtitle={`Steam didn't return any achievements for ${gameName}. It may not have any, or your profile's "Game details" may not be Public.`}
        action={
          <Button onClick={refresh} disabled={syncing}>
            {syncing ? 'Retrying…' : 'Try again'}
          </Button>
        }
      />
    );
  }

  return (
    <div className="mx-auto max-w-5xl px-4 py-4">
      <div className="mb-3">
        <div className="mb-1 flex items-center justify-between text-sm text-slate-300">
          <span>
            {unlocked} / {items.length} unlocked
          </span>
          <span className="text-slate-400">{Math.round((unlocked / items.length) * 100)}%</span>
        </div>
        <ProgressBar value={unlocked} max={items.length} />
      </div>

      <div className="mb-4 flex flex-wrap items-center gap-2">
        <input
          className={`${inputClass} max-w-xs flex-1`}
          placeholder="Search achievements…"
          value={query}
          onChange={(e) => setQuery(e.target.value)}
        />
        <select
          className={`${inputClass} w-auto`}
          value={filter}
          onChange={(e) => setFilter(e.target.value as Filter)}
        >
          <option value="all">All</option>
          <option value="unlocked">Unlocked</option>
          <option value="locked">Locked</option>
        </select>
        <select
          className={`${inputClass} w-auto`}
          value={sort}
          onChange={(e) => setSort(e.target.value as Sort)}
        >
          <option value="default">Default</option>
          <option value="rarity">Rarest</option>
          <option value="name">Name</option>
        </select>
        <Button variant="ghost" className="ml-auto" onClick={refresh} disabled={syncing}>
          {syncing ? <Spinner /> : '↻'} Refresh
        </Button>
      </div>

      <div className="grid grid-cols-1 gap-2 sm:grid-cols-2">
        {visible.map((a) => (
          <TrophyRow key={a.apiName} a={a} onClick={() => setSelected(a)} />
        ))}
      </div>

      <TrophyMenu
        achievement={selected}
        appid={appid}
        gameName={gameName}
        onClose={() => setSelected(null)}
        onToggle={toggle}
        onRevert={revert}
      />
    </div>
  );
}

function TrophyRow({ a, onClick }: { a: MergedAchievement; onClick: () => void }) {
  return (
    <button
      onClick={onClick}
      className={`flex items-center gap-3 rounded-lg p-2.5 text-left ring-1 transition-colors ${
        a.achieved
          ? 'bg-steam-card ring-white/5 hover:ring-white/20'
          : 'bg-black/20 ring-white/5 hover:bg-black/30'
      }`}
    >
      <img
        src={a.achieved ? a.iconUrl : a.iconGrayUrl}
        alt=""
        loading="lazy"
        className={`h-12 w-12 shrink-0 rounded-md bg-black/40 ${a.achieved ? '' : 'opacity-60'}`}
      />
      <div className="min-w-0 flex-1">
        <div className="flex items-center gap-2">
          <span className="truncate text-sm font-semibold text-slate-100">{a.displayName}</span>
          {a.source === 'override' && (
            <span className="shrink-0 rounded-full bg-amber-500/20 px-1.5 text-[10px] font-medium text-amber-300">
              edited
            </span>
          )}
        </div>
        <div className="truncate text-xs text-slate-400">
          {a.hidden && !a.achieved ? 'Hidden achievement' : a.description || '—'}
        </div>
      </div>
      <div className="shrink-0 text-right">
        <div className={`text-lg ${a.achieved ? 'text-emerald-400' : 'text-slate-600'}`}>
          {a.achieved ? '✓' : '🔒'}
        </div>
        {typeof a.globalPct === 'number' && (
          <div className="text-[10px] text-slate-500">{a.globalPct.toFixed(0)}%</div>
        )}
      </div>
    </button>
  );
}

function describeError(err: unknown): string {
  if (err instanceof SteamProfileError) return err.message;
  if (err instanceof SteamHttpError) {
    if (err.status === 429) return 'Rate limited by Steam. Try again shortly.';
    return `Steam error (HTTP ${err.status}).`;
  }
  return 'Could not reach Steam. Check your connection.';
}
