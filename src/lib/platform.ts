import { Capacitor } from '@capacitor/core';
import { Browser } from '@capacitor/browser';

/** Open an external URL: in-app browser on native, new tab on web. */
export async function openUrl(url: string): Promise<void> {
  if (Capacitor.isNativePlatform()) {
    await Browser.open({ url });
  } else {
    window.open(url, '_blank', 'noopener,noreferrer');
  }
}

export function formatPlaytime(minutes: number): string {
  if (!minutes) return '0h';
  const hours = minutes / 60;
  if (hours < 1) return `${minutes}m`;
  return `${hours.toFixed(hours < 10 ? 1 : 0)}h`;
}
