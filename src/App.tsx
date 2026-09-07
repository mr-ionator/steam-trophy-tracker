import { useEffect } from 'react';
import { Capacitor } from '@capacitor/core';
import { App as CapApp } from '@capacitor/app';
import type { PluginListenerHandle } from '@capacitor/core';
import { useAppStore } from './store/useAppStore';
import { useSettings } from './store/useSettings';
import { Library } from './features/library/Library';
import { Achievements } from './features/achievements/Achievements';
import { Settings } from './features/onboarding/Settings';
import { Legal } from './features/legal/Legal';
import { AcceptGate } from './features/legal/AcceptGate';
import { LEGAL_VERSION } from './features/legal/content';
import { Spinner } from './components/ui';

export default function App() {
  const loaded = useSettings((s) => s.loaded);
  const isConfigured = useSettings((s) => s.isConfigured());
  const load = useSettings((s) => s.load);
  const save = useSettings((s) => s.save);
  const legalAccepted = useSettings((s) => s.legalAcceptedVersion === LEGAL_VERSION);

  const stack = useAppStore((s) => s.stack);
  const view = stack[stack.length - 1];
  const canGoBack = stack.length > 1;
  const pop = useAppStore((s) => s.pop);
  const push = useAppStore((s) => s.push);

  useEffect(() => {
    void load();
  }, [load]);

  // Android hardware back button: pop the view stack, or exit at the root.
  useEffect(() => {
    if (!Capacitor.isNativePlatform()) return;
    let handle: PluginListenerHandle | undefined;
    void CapApp.addListener('backButton', () => {
      const s = useAppStore.getState();
      if (s.stack.length > 1) s.pop();
      else void CapApp.exitApp();
    }).then((h) => {
      handle = h;
    });
    return () => {
      void handle?.remove();
    };
  }, []);

  const title = !loaded
    ? 'Steam Trophy Tracker'
    : !legalAccepted
      ? 'Terms'
      : !isConfigured
        ? 'Setup'
        : view.name === 'legal'
          ? 'Legal'
          : view.name === 'achievements'
            ? view.gameName
            : view.name === 'settings'
              ? 'Settings'
              : 'Steam Trophy Tracker';

  return (
    <div className="min-h-full bg-steam-bg text-slate-200">
      <header className="sticky top-0 z-40 flex items-center gap-2 border-b border-white/10 bg-steam-panel/95 px-4 py-3 backdrop-blur">
        {loaded && legalAccepted && isConfigured && canGoBack ? (
          <button
            onClick={pop}
            className="rounded-lg px-2 py-1 text-lg text-slate-300 hover:bg-white/10"
            aria-label="Back"
          >
            ←
          </button>
        ) : (
          <span className="text-xl">🏆</span>
        )}
        <h1 className="min-w-0 flex-1 truncate text-base font-semibold text-slate-100">{title}</h1>
        {loaded && legalAccepted && isConfigured && view.name !== 'settings' && (
          <button
            onClick={() => push({ name: 'settings' })}
            className="rounded-lg px-2 py-1 text-lg text-slate-300 hover:bg-white/10"
            aria-label="Settings"
          >
            ⚙
          </button>
        )}
      </header>

      <main>
        {!loaded ? (
          <div className="flex justify-center py-20 text-slate-400">
            <Spinner className="text-steam-accent" />
          </div>
        ) : !legalAccepted ? (
          <AcceptGate
            onAccept={() => void save({ legalAcceptedVersion: LEGAL_VERSION })}
          />
        ) : !isConfigured ? (
          <Settings />
        ) : view.name === 'legal' ? (
          <Legal />
        ) : view.name === 'library' ? (
          <Library />
        ) : view.name === 'achievements' ? (
          <Achievements appid={view.appid} gameName={view.gameName} />
        ) : (
          <Settings />
        )}
      </main>

      <Toaster />
    </div>
  );
}

function Toaster() {
  const toast = useAppStore((s) => s.toast);
  const dismiss = useAppStore((s) => s.dismissToast);
  useEffect(() => {
    if (!toast) return;
    const t = setTimeout(dismiss, 3200);
    return () => clearTimeout(t);
  }, [toast, dismiss]);
  if (!toast) return null;
  return (
    <div className="pointer-events-none fixed inset-x-0 bottom-4 z-50 flex justify-center px-4">
      <div
        className={`pointer-events-auto rounded-lg px-4 py-2.5 text-sm shadow-lg ring-1 ${
          toast.kind === 'error'
            ? 'bg-red-950 text-red-200 ring-red-500/30'
            : 'bg-steam-card text-slate-100 ring-white/10'
        }`}
      >
        {toast.message}
      </div>
    </div>
  );
}
