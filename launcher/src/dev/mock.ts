// Browser preview only (`npm run dev` without Tauri): loaded by main.tsx in development, never shipped.
import { mockIPC, mockWindows } from '@tauri-apps/api/mocks';
import { emit } from '@tauri-apps/api/event';
import type { Account, GameState, Profile, Settings, SystemInfo } from '../lib/api';

const system: SystemInfo = {
  totalMemoryMb: 16300, cores: 12, minMemoryMb: 2048, maxMemoryMb: 14336,
  recommendedMemoryMb: 4096, warnAboveMb: 8192, recommendedPerformance: 'performance',
};
const params = new URLSearchParams(location.search);
const defaults: Settings = {
  schema: 1, onboarded: !params.has('onboarding'), language: params.get('lang') === 'en' ? 'en' : 'fr',
  memoryMb: 4096, performance: 'performance', selectedProfile: null, showSnapshots: false, lightMode: false,
  theme: { id: 'zenthra', name: 'Zenthra', accent: '#7c5cf0', tone: 'anthracite', opacity: 82, blur: true, animations: true },
  customThemes: [],
};

let accounts: Account[] = params.has('account')
  ? [{ uuid: 'a', name: 'Joueur_Test', skinUrl: null, active: true, needsSignIn: false }]
  : [];
const blank: Profile = { id: '', name: '', version: null, loader: 'fabric', loaderVersion: null, memoryMb: null, performance: null, jvmArgs: '', createdAt: 0, lastPlayed: null };
let profiles: Profile[] = [
  { ...blank, id: '1', name: 'Zenthra', version: '26.4.1', loaderVersion: '0.20.1', lastPlayed: Date.UTC(2026, 11, 20) },
  { ...blank, id: '2', name: 'PvP 1.8.9', version: '1.8.9', loader: 'vanilla' },
];
let state: GameState = params.has('crash') ? { status: 'crashed', profileId: '1', code: 1, hint: 'mods' } : { status: 'idle' };
const setState = (next: GameState) => void emit('game', (state = next));
let run = 0;
async function fakeLaunch(profileId: string, after: GameState) {
  const mine = ++run;
  for (let percent = 0; percent <= 100; percent += 4) {
    setState({ status: 'preparing', profileId, step: 'downloading', percent });
    await new Promise((r) => setTimeout(r, 60));
    if (mine !== run) throw { code: 'cancelled', message: '' };
  }
  setState(after);
}

mockWindows('main');
mockIPC((command, args) => {
  switch (command) {
    case 'bootstrap': return { settings: defaults, system, version: 'dev', clientVersions: ['26.4.1', '1.21.11'] };
    case 'default_settings': return defaults;
    case 'save_settings': return (args as { settings: Settings }).settings;
    case 'list_versions':
      if (params.has('offline')) throw { code: 'network', message: 'mock' };
      return {
        latest: { release: '26.4.1', snapshot: '26w51a' }, offline: false,
        versions: ['26w51a', '26.4.1', '26.4', '26.3', '26.2', '1.21.11', '1.21.1', '1.20.1', '1.8.9'].map((id) => ({
          id, type: id.includes('w') ? 'snapshot' : 'release', releaseTime: '2026-12-01T00:00:00Z',
        })),
      };
    case 'accounts': return accounts;
    case 'sign_in': return (accounts = [{ uuid: 'a', name: 'Joueur_Test', skinUrl: null, active: true, needsSignIn: false }]);
    case 'sign_out': return (accounts = []);
    case 'select_account': return accounts;
    case 'list_profiles': return profiles;
    case 'game_state': return state;
    case 'create_profile':
    case 'duplicate_profile': {
      const a = args as { profile?: Partial<Profile>; name?: string };
      const made = { ...blank, name: a.name ?? '', ...a.profile, id: crypto.randomUUID() };
      profiles = [...profiles, made];
      return made;
    }
    case 'save_profile': {
      const { profile } = args as { profile: Profile };
      profiles = profiles.map((p) => (p.id === profile.id ? profile : p));
      return profile;
    }
    case 'delete_profile': return void (profiles = profiles.filter((p) => p.id !== (args as { id: string }).id));
    case 'launch': return fakeLaunch((args as { id: string }).id, { status: 'running', profileId: (args as { id: string }).id, startedAt: Date.now() });
    case 'repair_profile': return fakeLaunch((args as { id: string }).id, { status: 'idle' });
    case 'stop_game': run++; return void setState({ status: 'idle' });
    case 'export_theme': return true;
    case 'import_theme': return { ...defaults.theme, name: 'Importé', accent: '#e8734a' };
    default: return null;
  }
}, { shouldMockEvents: true });
