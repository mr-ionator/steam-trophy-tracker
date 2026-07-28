import { useState } from 'react';
import { Button, Field, inputClass } from '../../components/ui';
import { useSettings, type GuideSource } from '../../store/useSettings';
import { useAppStore } from '../../store/useAppStore';
import { openUrl } from '../../lib/platform';

export function Settings() {
  const { apiKey, steamId, guideSource, save, isConfigured } = useSettings();
  const { showToast, goHome, canGoBack, pop } = useAppStore();

  const [keyDraft, setKeyDraft] = useState(apiKey);
  const [idDraft, setIdDraft] = useState(steamId);
  const [guideDraft, setGuideDraft] = useState<GuideSource>(guideSource);
  const [saving, setSaving] = useState(false);

  const wasConfigured = isConfigured();

  async function onSave() {
    if (!keyDraft.trim() || !idDraft.trim()) {
      showToast('Both a Web API key and a SteamID64 are required.', 'error');
      return;
    }
    setSaving(true);
    await save({ apiKey: keyDraft.trim(), steamId: idDraft.trim(), guideSource: guideDraft });
    setSaving(false);
    showToast('Settings saved.');
    if (wasConfigured && canGoBack()) pop();
    else goHome();
  }

  return (
    <div className="mx-auto max-w-lg px-4 py-6">
      {!wasConfigured && (
        <div className="mb-6 rounded-xl bg-white/5 p-4 text-sm text-slate-300">
          <p className="mb-2 font-semibold text-slate-100">Welcome 👋</p>
          <p>
            This tracker stores everything on your device. To load your achievements it needs your
            own Steam Web API key and SteamID64, and your Steam profile (including game details) must
            be set to <span className="font-medium text-slate-100">Public</span>.
          </p>
        </div>
      )}

      <div className="space-y-5">
        <Field
          label="Steam Web API key"
          hint={
            <>
              Get one at{' '}
              <button
                className="text-steam-accent underline"
                onClick={() => openUrl('https://steamcommunity.com/dev/apikey')}
              >
                steamcommunity.com/dev/apikey
              </button>
              . Stored only on this device.
            </>
          }
        >
          <input
            className={inputClass}
            value={keyDraft}
            onChange={(e) => setKeyDraft(e.target.value)}
            placeholder="e.g. 1A2B3C4D5E6F..."
            autoComplete="off"
            spellCheck={false}
          />
        </Field>

        <Field
          label="SteamID64"
          hint={
            <>
              The 17-digit id. Find yours at{' '}
              <button
                className="text-steam-accent underline"
                onClick={() => openUrl('https://steamid.io/')}
              >
                steamid.io
              </button>
              .
            </>
          }
        >
          <input
            className={inputClass}
            value={idDraft}
            onChange={(e) => setIdDraft(e.target.value)}
            placeholder="e.g. 76561197960287930"
            inputMode="numeric"
            autoComplete="off"
            spellCheck={false}
          />
        </Field>

        <Field label="Guide search source">
          <div className="flex gap-2">
            {(['steam', 'google'] as GuideSource[]).map((src) => (
              <button
                key={src}
                onClick={() => setGuideDraft(src)}
                className={`flex-1 rounded-lg border px-3 py-2 text-sm capitalize transition-colors ${
                  guideDraft === src
                    ? 'border-steam-accent bg-steam-accent/15 text-slate-100'
                    : 'border-white/10 bg-black/20 text-slate-300 hover:bg-white/5'
                }`}
              >
                {src === 'steam' ? 'Steam Community' : 'Google'}
              </button>
            ))}
          </div>
        </Field>

        <div className="rounded-lg bg-white/5 p-3 text-xs text-slate-400">
          Profile not loading?{' '}
          <button
            className="text-steam-accent underline"
            onClick={() => openUrl('https://steamcommunity.com/my/edit/settings')}
          >
            Make your Steam profile public
          </button>{' '}
          (set “Game details” to Public).
        </div>

        <div className="flex justify-end gap-2 pt-2">
          {wasConfigured && canGoBack() && (
            <Button variant="ghost" onClick={pop}>
              Cancel
            </Button>
          )}
          <Button onClick={onSave} disabled={saving}>
            {saving ? 'Saving…' : 'Save'}
          </Button>
        </div>
      </div>
    </div>
  );
}
