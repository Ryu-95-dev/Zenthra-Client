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
  selectedProfile: string | null;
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

export interface Account {
  uuid: string;
  name: string;
  skinUrl: string | null;
  active: boolean;
  needsSignIn: boolean;
}

export type Loader = 'fabric' | 'vanilla';

export interface Profile {
  id: string;
  name: string;
  /** null: latest release, fixed at the first launch. */
  version: string | null;
  loader: Loader;
  loaderVersion: string | null;
  /** null: same as the launcher settings. */
  memoryMb: number | null;
  performance: Performance | null;
  jvmArgs: string;
  createdAt: number;
  lastPlayed: number | null;
}

export type GameState =
  | { status: 'idle' }
  | { status: 'preparing'; profileId: string; step: 'checking' | 'downloading' | 'starting'; percent: number | null }
  | { status: 'running'; profileId: string; startedAt: number }
  | { status: 'crashed'; profileId: string; code: number | null; hint: 'memory' | 'mods' | 'java' | 'graphics' | 'unknown' };

export interface AppError {
  code: string;
  message: string;
}

export const api = {
  bootstrap: () => invoke<{ settings: Settings; system: SystemInfo; version: string; clientVersions: string[] }>('bootstrap'),
  ready: () => invoke<void>('app_ready'),
  saveSettings: (settings: Settings) => invoke<Settings>('save_settings', { settings }),
  defaultSettings: () => invoke<Settings>('default_settings'),
  listVersions: (refresh: boolean) => invoke<VersionList>('list_versions', { refresh }),
  exportTheme: (theme: Theme) => invoke<boolean>('export_theme', { theme }),
  importTheme: () => invoke<Theme | null>('import_theme'),
  openLogs: () => invoke<void>('open_logs'),
  accounts: () => invoke<Account[]>('accounts'),
  signIn: () => invoke<Account[]>('sign_in'),
  cancelSignIn: () => invoke<void>('cancel_sign_in'),
  selectAccount: (uuid: string) => invoke<Account[]>('select_account', { uuid }),
  signOut: (uuid: string) => invoke<Account[]>('sign_out', { uuid }),
  listProfiles: () => invoke<Profile[]>('list_profiles'),
  createProfile: (profile: Partial<Profile>) => invoke<Profile>('create_profile', { profile }),
  saveProfile: (profile: Profile) => invoke<Profile>('save_profile', { profile }),
  duplicateProfile: (id: string, name: string) => invoke<Profile>('duplicate_profile', { id, name }),
  deleteProfile: (id: string) => invoke<void>('delete_profile', { id }),
  openProfileFolder: (id: string) => invoke<void>('open_profile_folder', { id }),
  openGameLog: (id: string) => invoke<void>('open_game_log', { id }),
  gameState: () => invoke<GameState>('game_state'),
  launch: (id: string, demo: boolean) => invoke<void>('launch', { id, demo }),
  repairProfile: (id: string) => invoke<void>('repair_profile', { id }),
  stopGame: () => invoke<void>('stop_game'),
  logError: (message: string) => invoke<void>('log_error', { message }),
};
