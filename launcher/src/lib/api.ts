import { invoke } from '@tauri-apps/api/core';

export type Performance = 'lowEnd' | 'balanced' | 'performance';
export type Language = 'fr' | 'en';
export type Tone = 'black' | 'anthracite' | 'slate';

export interface Theme {
  id: string;
  name: string;
  accent: string;
  tone: Tone;
  opacity: number;
  blur: boolean;
  animations: boolean;
}

export interface Settings {
  schema: number;
  onboarded: boolean;
  language: Language;
  memoryMb: number;
  performance: Performance;
  selectedVersion: string | null;
  showSnapshots: boolean;
  lightMode: boolean;
  theme: Theme;
  customThemes: Theme[];
}

export interface SystemInfo {
  totalMemoryMb: number;
  cores: number;
  minMemoryMb: number;
  maxMemoryMb: number;
  recommendedMemoryMb: number;
  warnAboveMb: number;
  recommendedPerformance: Performance;
}

export interface Version {
  id: string;
  type: 'release' | 'snapshot' | 'old_beta' | 'old_alpha';
  releaseTime: string;
}

export interface VersionList {
  latest: { release: string; snapshot: string };
  versions: Version[];
  offline: boolean;
}

export interface AppError {
  code: string;
  message: string;
}

export const api = {
  bootstrap: () => invoke<{ settings: Settings; system: SystemInfo; version: string }>('bootstrap'),
  ready: () => invoke<void>('app_ready'),
  saveSettings: (settings: Settings) => invoke<Settings>('save_settings', { settings }),
  defaultSettings: () => invoke<Settings>('default_settings'),
  listVersions: (refresh: boolean) => invoke<VersionList>('list_versions', { refresh }),
  exportTheme: (theme: Theme) => invoke<boolean>('export_theme', { theme }),
  importTheme: () => invoke<Theme | null>('import_theme'),
  openLogs: () => invoke<void>('open_logs'),
  logError: (message: string) => invoke<void>('log_error', { message }),
};
