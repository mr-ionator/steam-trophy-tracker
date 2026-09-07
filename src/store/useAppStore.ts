import { create } from 'zustand';

export type View =
  | { name: 'library' }
  | { name: 'achievements'; appid: number; gameName: string }
  | { name: 'settings' }
  | { name: 'legal' };

interface Toast {
  id: number;
  message: string;
  kind: 'info' | 'error';
}

interface AppState {
  stack: View[];
  toast: Toast | null;

  current: () => View;
  canGoBack: () => boolean;
  push: (v: View) => void;
  pop: () => void;
  replace: (v: View) => void;
  goHome: () => void;

  showToast: (message: string, kind?: 'info' | 'error') => void;
  dismissToast: () => void;
}

export const useAppStore = create<AppState>((set, get) => ({
  stack: [{ name: 'library' }],
  toast: null,

  current: () => {
    const s = get().stack;
    return s[s.length - 1];
  },
  canGoBack: () => get().stack.length > 1,
  push: (v) => set((s) => ({ stack: [...s.stack, v] })),
  pop: () => set((s) => (s.stack.length > 1 ? { stack: s.stack.slice(0, -1) } : s)),
  replace: (v) => set((s) => ({ stack: [...s.stack.slice(0, -1), v] })),
  goHome: () => set({ stack: [{ name: 'library' }] }),

  showToast: (message, kind = 'info') => set({ toast: { id: Date.now(), message, kind } }),
  dismissToast: () => set({ toast: null }),
}));
