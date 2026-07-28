import { create } from 'zustand';
import { Preferences } from '@capacitor/preferences';

export type GuideSource = 'steam' | 'google';

const STORAGE_KEY = 'settings.v1';

interface Persisted {
  apiKey: string;
  steamId: string;
  guideSource: GuideSource;
}

interface SettingsState extends Persisted {
  loaded: boolean;
  load: () => Promise<void>;
  save: (patch: Partial<Persisted>) => Promise<void>;
  isConfigured: () => boolean;
}

export const useSettings = create<SettingsState>((set, get) => ({
  apiKey: '',
  steamId: '',
  guideSource: 'steam',
  loaded: false,

  load: async () => {
    try {
      const { value } = await Preferences.get({ key: STORAGE_KEY });
      if (value) {
        const p = JSON.parse(value) as Partial<Persisted>;
        set({
          apiKey: p.apiKey ?? '',
          steamId: p.steamId ?? '',
          guideSource: p.guideSource ?? 'steam',
        });
      }
    } catch {
      // ignore corrupt settings
    }
    set({ loaded: true });
  },

  save: async (patch) => {
    set(patch);
    const { apiKey, steamId, guideSource } = get();
    await Preferences.set({
      key: STORAGE_KEY,
      value: JSON.stringify({ apiKey, steamId, guideSource } satisfies Persisted),
    });
  },

  isConfigured: () => !!get().apiKey.trim() && !!get().steamId.trim(),
}));
