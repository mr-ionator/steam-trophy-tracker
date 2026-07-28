/// <reference types="vite/client" />

interface ImportMetaEnv {
  readonly VITE_STEAM_PROXY_BASE?: string;
}

interface ImportMeta {
  readonly env: ImportMetaEnv;
}
