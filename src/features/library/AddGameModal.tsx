import { useEffect, useRef, useState } from 'react';
import { searchStore } from '../../steam/client';
import { addGame } from '../../lib/sync';
import { Modal, Spinner, inputClass } from '../../components/ui';
import { useAppStore } from '../../store/useAppStore';

interface Result {
  appid: number;
  name: string;
  tinyImage: string;
}

export function AddGameModal({
  open,
  onClose,
  onAdded,
  trackedAppids,
}: {
  open: boolean;
  onClose: () => void;
  onAdded: () => void;
  trackedAppids: Set<number>;
}) {
  const { showToast } = useAppStore();
  const [term, setTerm] = useState('');
  const [results, setResults] = useState<Result[]>([]);
  const [searching, setSearching] = useState(false);
  const [adding, setAdding] = useState<number | null>(null);
  const debounce = useRef<ReturnType<typeof setTimeout>>();

  useEffect(() => {
    if (!open) {
      setTerm('');
      setResults([]);
    }
  }, [open]);

  useEffect(() => {
    clearTimeout(debounce.current);
    const q = term.trim();
    if (q.length < 2) {
      setResults([]);
      return;
    }
    debounce.current = setTimeout(() => {
      setSearching(true);
      searchStore(q)
        .then(setResults)
        .catch(() => showToast('Search failed — check your connection.', 'error'))
        .finally(() => setSearching(false));
    }, 350);
    return () => clearTimeout(debounce.current);
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [term]);

  async function add(r: Result) {
    setAdding(r.appid);
    try {
      await addGame(r.appid, r.name);
      onAdded();
      showToast(`Added ${r.name}.`);
    } catch {
      showToast('Could not add the game.', 'error');
    } finally {
      setAdding(null);
    }
  }

  return (
    <Modal open={open} onClose={onClose} title="Add a game">
      <input
        className={inputClass}
        placeholder="Search Steam games…"
        value={term}
        onChange={(e) => setTerm(e.target.value)}
        autoFocus
      />
      <div className="mt-3 max-h-80 space-y-1 overflow-y-auto">
        {searching && (
          <div className="flex justify-center py-6 text-slate-400">
            <Spinner className="text-steam-accent" />
          </div>
        )}
        {!searching && term.trim().length >= 2 && results.length === 0 && (
          <p className="py-6 text-center text-sm text-slate-400">No games found.</p>
        )}
        {results.map((r) => {
          const tracked = trackedAppids.has(r.appid);
          return (
            <button
              key={r.appid}
              disabled={tracked || adding !== null}
              onClick={() => add(r)}
              className="flex w-full items-center gap-3 rounded-lg p-2 text-left hover:bg-white/5 disabled:opacity-50"
            >
              {r.tinyImage ? (
                <img src={r.tinyImage} alt="" className="h-8 w-20 shrink-0 rounded object-cover" />
              ) : (
                <div className="flex h-8 w-20 shrink-0 items-center justify-center rounded bg-black/40">
                  🎮
                </div>
              )}
              <span className="min-w-0 flex-1 truncate text-sm text-slate-100">{r.name}</span>
              <span className="shrink-0 text-xs text-slate-400">
                {adding === r.appid ? <Spinner /> : tracked ? 'Tracked' : '+ Add'}
              </span>
            </button>
          );
        })}
      </div>
    </Modal>
  );
}
