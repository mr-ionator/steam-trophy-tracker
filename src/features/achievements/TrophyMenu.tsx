import type { MergedAchievement } from '../../data/models';
import { Button, Modal } from '../../components/ui';
import { useSettings } from '../../store/useSettings';
import { buildGuideUrl } from '../guide/guideUrl';
import { openUrl } from '../../lib/platform';

export function TrophyMenu({
  achievement,
  appid,
  gameName,
  onClose,
  onToggle,
  onRevert,
}: {
  achievement: MergedAchievement | null;
  appid: number;
  gameName: string;
  onClose: () => void;
  onToggle: (a: MergedAchievement) => void;
  onRevert: (a: MergedAchievement) => void;
}) {
  const guideSource = useSettings((s) => s.guideSource);
  const a = achievement;

  function findGuide() {
    if (!a) return;
    openUrl(
      buildGuideUrl({ source: guideSource, appid, gameName, achievement: a.displayName }),
    );
  }

  return (
    <Modal open={!!a} onClose={onClose} title={a?.displayName}>
      {a && (
        <div className="space-y-4">
          <div className="flex gap-3">
            <img
              src={a.achieved ? a.iconUrl : a.iconGrayUrl}
              alt=""
              className="h-16 w-16 shrink-0 rounded-lg bg-black/40"
            />
            <div className="min-w-0 text-sm">
              <p className="text-slate-300">
                {a.hidden && !a.achieved ? 'Hidden achievement — unlock to reveal.' : a.description || '—'}
              </p>
              <div className="mt-2 flex flex-wrap items-center gap-2 text-xs">
                <span
                  className={`rounded-full px-2 py-0.5 font-medium ${
                    a.achieved ? 'bg-emerald-500/20 text-emerald-300' : 'bg-white/10 text-slate-300'
                  }`}
                >
                  {a.achieved ? 'Unlocked' : 'Locked'}
                </span>
                {a.source === 'override' && (
                  <span className="rounded-full bg-amber-500/20 px-2 py-0.5 font-medium text-amber-300">
                    Manually edited
                  </span>
                )}
                {typeof a.globalPct === 'number' && (
                  <span className="text-slate-400">{a.globalPct.toFixed(1)}% of players</span>
                )}
              </div>
              {a.achieved && a.unlockTime > 0 && (
                <p className="mt-1 text-xs text-slate-500">
                  Unlocked {new Date(a.unlockTime * 1000).toLocaleDateString()}
                </p>
              )}
            </div>
          </div>

          <div className="flex flex-col gap-2">
            <Button onClick={() => onToggle(a)}>
              {a.achieved ? 'Mark as incomplete' : 'Mark as complete'}
            </Button>
            <Button variant="subtle" onClick={findGuide}>
              🔎 Find a guide
            </Button>
            {a.source === 'override' && (
              <Button variant="ghost" onClick={() => onRevert(a)}>
                Revert to Steam ({a.conflictsWithSteam ? (a.achieved ? 'locked' : 'unlocked') : 'same'})
              </Button>
            )}
          </div>
        </div>
      )}
    </Modal>
  );
}
