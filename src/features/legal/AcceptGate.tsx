import { useState } from 'react';
import { Button } from '../../components/ui';
import { LEGAL_CONFIG, LEGAL_DOCS, LEGAL_VERSION } from './content';
import { LegalBody } from './Legal';

/**
 * First-run gate. Blocks the app until the user accepts the current LEGAL_VERSION.
 * Acceptance is stored on-device; bumping LEGAL_VERSION re-prompts everyone.
 */
export function AcceptGate({ onAccept }: { onAccept: () => void }) {
  const [checked, setChecked] = useState(false);
  const [reading, setReading] = useState<string | null>(null);

  if (reading) {
    return (
      <div className="mx-auto max-w-3xl px-4 py-4">
        <Button variant="ghost" className="mb-4" onClick={() => setReading(null)}>
          ← Back
        </Button>
        <LegalBody docId={reading} />
      </div>
    );
  }

  return (
    <div className="mx-auto max-w-lg px-4 py-8">
      <h2 className="mb-2 text-lg font-semibold text-slate-100">Before you start</h2>
      <p className="mb-4 text-sm text-slate-400">
        {LEGAL_CONFIG.appName} is an unofficial fan project. It is not affiliated with,
        endorsed by, or connected to Valve Corporation. “Steam” is a trademark of Valve
        Corporation.
      </p>

      <ul className="mb-5 space-y-2 rounded-xl bg-white/5 p-4 text-sm text-slate-300">
        <li>• Your data stays on this device — we have no accounts and no database.</li>
        <li>• Achievement data is best-effort and may be wrong or out of date.</li>
        <li>• The Service is provided “as is”, with no warranty.</li>
      </ul>

      <div className="mb-5 flex flex-wrap gap-2">
        {LEGAL_DOCS.map((d) => (
          <button
            key={d.id}
            onClick={() => setReading(d.id)}
            className="rounded-lg border border-white/10 bg-black/20 px-3 py-1.5 text-sm text-steam-accent hover:bg-white/5"
          >
            Read {d.title}
          </button>
        ))}
      </div>

      <label className="mb-5 flex cursor-pointer items-start gap-3 text-sm text-slate-200">
        <input
          type="checkbox"
          checked={checked}
          onChange={(e) => setChecked(e.target.checked)}
          className="mt-0.5 h-4 w-4 shrink-0 accent-sky-400"
        />
        <span>
          I have read and agree to the Terms of Use, Privacy Policy, Disclaimer, and
          Copyright Policy.
        </span>
      </label>

      <Button className="w-full" disabled={!checked} onClick={onAccept}>
        Agree and continue
      </Button>
      <p className="mt-3 text-center text-xs text-slate-500">Version {LEGAL_VERSION}</p>
    </div>
  );
}
