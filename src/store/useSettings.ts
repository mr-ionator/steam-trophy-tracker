import { create } from 'zustand';
import { Preferences } from '@capacitor/preferences';

export type GuideSource = 'steam' | 'google';

const STORAGE_KEY = 'settings.v2';
const LEGACY_KEY = 'settings.v1';

interface Persisted {
  /** What the user typed (vanity name, id, or URL) — kept for display/re-editing. */
  profileInput: string;
  /** Resolved 17-digit SteamID64. */
  steamId: string;
  /** Community URL path: "id/<vanity>" or "profiles/<id64>". */
  profilePath: string;
  personaName: string;
  avatarUrl: string;
  /** OPTIONAL — only needed for full-library import. */
  apiKey: string;
  guideSource: GuideSource;
  /** LEGAL_VERSION the user last agreed to ('' = never accepted). */
  legalAcceptedVersion: string;
}

const DEFAULTS: Persisted = {
  profileInput: '',
  steamId: '',
  profilePath: '',
  personaName: '',
  avatarUrl: '',
  apiKey: '',
  guideSource: 'steam',
  legalAcceptedVersion: '',
};

interface SettingsState extends Persisted {
  loaded: boolean;
  load: () => Promise<void>;
  save: (patch: Partial<Persisted>) => Promise<void>;
  isConfigured: () => boolean;
}

export const useSettings = create<SettingsState>((set, get) => ({
  ...DEFAULTS,
  loaded: false,

  load: async () => {
    try {
      const { value } = await Preferences.get({ key: STORAGE_KEY });
      if (value) {
        set({ ...DEFAULTS, ...(JSON.parse(value) as Partial<Persisted>) });
      } else {
        // Migrate from the v1 shape (apiKey + raw steamId, no profile path).
        const legacy = await Preferences.get({ key: LEGACY_KEY });
        if (legacy.value) {
          const v1 = JSON.parse(legacy.value) as {
            apiKey?: string;
            steamId?: string;
            guideSource?: GuideSource;
          };
          if (v1.steamId && /^\d{17}$/.test(v1.steamId)) {
            set({
              ...DEFAULTS,
              profileInput: v1.steamId,
              steamId: v1.steamId,
              profilePath: `profiles/${v1.steamId}`,
              apiKey: v1.apiKey ?? '',
              guideSource: v1.guideSource ?? 'steam',
            });
            const s = get();
            await Preferences.set({
              key: STORAGE_KEY,
              value: JSON.stringify(pick(s)),
            });
          }
        }
      }
    } catch {
      // ignore corrupt settings
    }
    set({ loaded: true });
  },

  save: async (patch) => {
    set(patch);
    await Preferences.set({ key: STORAGE_KEY, value: JSON.stringify(pick(get())) });
  },

  isConfigured: () => !!get().steamId && !!get().profilePath,
}));

function pick(s: Persisted): Persisted {
  const {
    profileInput, steamId, profilePath, personaName, avatarUrl, apiKey, guideSource,
    legalAcceptedVersion,
  } = s;
  return {
    profileInput, steamId, profilePath, personaName, avatarUrl, apiKey, guideSource,
    legalAcceptedVersion,
  };
}
