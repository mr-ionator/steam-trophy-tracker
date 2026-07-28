import type { CapacitorConfig } from '@capacitor/cli';

const config: CapacitorConfig = {
  appId: 'com.steamtrophytracker.app',
  appName: 'Steam Trophy Tracker',
  webDir: 'dist',
  plugins: {
    CapacitorSQLite: {
      // Native local database; no encryption by default (all data stays on-device).
      androidIsEncryption: false,
    },
  },
};

export default config;
