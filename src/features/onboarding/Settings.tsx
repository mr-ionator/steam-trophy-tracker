import { useState } from 'react';
import { Button, Field, Spinner, inputClass } from '../../components/ui';
import { useSettings, type GuideSource } from '../../store/useSettings';
import { useAppStore } from '../../store/useAppStore';
import { openUrl } from '../../lib/platform';
import { resolveProfile, SteamProfileError, type ResolvedProfile } from '../../steam/community';

export function Settings() {
  const s = useSettings();
  const { showToast, goHome, canGoBack, pop, push } = useAppStore();

  const [profileDraft, setProfileDraft] = useState(s.profileInput);
  const [keyDraft, setKeyDraft] = useState(s.apiKey);
  const [guideDraft, setGuideDraft] = useState<GuideSource>(s.guideSource);
  const [resolved, setResolved] = useState<ResolvedProfile | null>(
    s.steamId
      ? {
          steamId64: s.steamId,
          path: s.profilePath,
          personaName: s.personaName,
          avatarUrl: s.avatarUrl,
          privacy: '',
        }
      : null,
  );
  const [busy, setBusy] = useState<'verify' | 'save' | null>(null);

  const wasConfigured = s.isConfigured();
  const profileChanged = profileDraft.trim() !== s.profileInput.trim();

  async function verify(): Promise<ResolvedProfile | null> {
    setBusy('verify');
    try {
      const r = await resolveProfile(profileDraft);
      setResolved(r);
      if (r.privacy && r.privacy !== 'public') {
        showToast(
          'Profile found, but it is not public — achievements may not load until Game details are Public.',
          'error',
        );
      }
      return r;
    } catch (err) {
      setResolved(null);
      showToast(err instanceof SteamProfileError ? err.message : 'Could not reach Steam.', 'error');
      return null;
    } finally {
      setBusy(null);
    }
  }

  async function onSave() {
    if (!profileDraft.trim()) {
      showToast('Enter your Steam profile name, ID, or URL.', 'error');
      return;
    }
    // Re-resolve when the profile field changed (or was never verified).
    let r = resolved;
    if (!r || profileChanged) {
      r = await verify();
      if (!r) return;
    }
    setBusy('save');
    await s.save({
      profileInput: profileDraft.trim(),
      steamId: r.steamId64,
      profilePath: r.path,
      personaName: r.personaName,
      avatarUrl: r.avatarUrl,
      apiKey: keyDraft.trim(),
      guideSource: guideDraft,
    });
    setBusy(null);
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
            This tracker stores everything on your device and needs no API key — just your Steam
            profile. Your profile&apos;s{' '}
            <span className="font-medium text-slate-100">Game details</span> must be set to{' '}
            <span className="font-medium text-slate-100">Public</span> for achievements to load.
          </p>
        </div>
      )}

      <div className="space-y-5">
        <Field
          label="Steam profile"
          hint="Your profile name (the steamcommunity.com/id/... part), SteamID64, or full profile URL."
        >
          <div className="flex gap-2">
            <input
              className={inputClass}
              value={profileDraft}
              onChange={(e) => setProfileDraft(e.target.value)}
              placeholder="e.g. st4ck — or a profile URL"
              autoComplete="off"
              spellCheck={false}
            />
            <Button
              variant="subtle"
              onClick={verify}
              disabled={busy !== null || !profileDraft.trim()}
            >
              {busy === 'verify' ? <Spinner /> : 'Verify'}
            </Button>
          </div>
        </Field>

        {resolved && !profileChanged && (
          <div className="flex items-center gap-3 rounded-lg bg-emerald-500/10 p-3 ring-1 ring-emerald-500/30">
            {resolved.avatarUrl && (
              <img src={resolved.avatarUrl} alt="" className="h-10 w-10 rounded-md" />
            )}
            <div className="min-w-0 text-sm">
              <div className="truncate font-semibold text-slate-100">
                {resolved.personaName || 'Steam user'}
              </div>
              <div className="text-xs text-slate-400">SteamID64: {resolved.steamId64}</div>
            </div>
            <span className="ml-auto text-emerald-400">✓</span>
          </div>
        )}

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

        <details className="rounded-lg bg-white/5 p-3" open={!!keyDraft}>
          <summary className="cursor-pointer text-sm font-medium text-slate-200">
            Optional: Steam Web API key (full library import)
          </summary>
          <div className="mt-3 space-y-2">
            <input
              className={inputClass}
              value={keyDraft}
              onChange={(e) => setKeyDraft(e.target.value)}
              placeholder="Leave empty to stay key-free"
              autoComplete="off"
              spellCheck={false}
            />
            <p className="text-xs text-slate-400">
              Without a key you add games by search (everything else works key-free). With a key,
              the Library gets an “Import my library” button that pulls every game you own. Get a
              key at{' '}
              <button
                className="text-steam-accent underline"
                onClick={() => openUrl('https://steamcommunity.com/dev/apikey')}
              >
                steamcommunity.com/dev/apikey
              </button>
              . Stored only on this device.
            </p>
          </div>
        </details>

        <div className="rounded-lg bg-white/5 p-3 text-xs text-slate-400">
          Achievements not loading?{' '}
          <button
            className="text-steam-accent underline"
            onClick={() => openUrl('https://steamcommunity.com/my/edit/settings')}
          >
            Open your privacy settings
          </button>{' '}
          and set “Game details” to Public.
        </div>

        <div className="rounded-lg bg-white/5 p-3 text-xs text-slate-400">
          Unofficial fan project, not affiliated with Valve Corporation.{' '}
          <button
            className="text-steam-accent underline"
            onClick={() => push({ name: 'legal' })}
          >
            Terms, Privacy &amp; Legal
          </button>
        </div>

        <div className="flex justify-end gap-2 pt-2">
          {wasConfigured && canGoBack() && (
            <Button variant="ghost" onClick={pop}>
              Cancel
            </Button>
          )}
          <Button onClick={onSave} disabled={busy !== null}>
            {busy === 'save' ? 'Saving…' : 'Save'}
          </Button>
        </div>
      </div>
    </div>
  );
}
