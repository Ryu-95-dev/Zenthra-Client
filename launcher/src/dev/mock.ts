// Browser preview only (`npm run dev` without Tauri): loaded by main.tsx in development, never shipped.
import { mockIPC, mockWindows } from '@tauri-apps/api/mocks';
import type { Settings, SystemInfo } from '../lib/api';

const system: SystemInfo = {
  totalMemoryMb: 16300, cores: 12, minMemoryMb: 2048, maxMemoryMb: 14336,
  recommendedMemoryMb: 4096, warnAboveMb: 8192, recommendedPerformance: 'performance',
};
const params = new URLSearchParams(location.search);
const defaults: Settings = {
  schema: 1, onboarded: !params.has('onboarding'), language: params.get('lang') === 'en' ? 'en' : 'fr',
  memoryMb: 4096, performance: 'performance', selectedVersion: null, showSnapshots: false, lightMode: false,
  theme: { id: 'zenthra', name: 'Zenthra', accent: '#7c5cf0', tone: 'anthracite', opacity: 82, blur: true, animations: true },
  customThemes: [],
};

mockWindows('main');
mockIPC((command, args) => {
  switch (command) {
    case 'bootstrap': return { settings: defaults, system, version: 'dev' };
    case 'default_settings': return defaults;
    case 'save_settings': return (args as { settings: Settings }).settings;
    case 'list_versions':
      if (params.has('offline')) throw { code: 'network', message: 'mock' };
      return {
        latest: { release: '26.4', snapshot: '26w51a' }, offline: false,
        versions: ['26w51a', '26.4', '26.3', '26.2', '1.21.11', '1.21.1', '1.20.1', '1.8.9'].map((id) => ({
          id, type: id.includes('w') ? 'snapshot' : 'release', releaseTime: '2026-12-01T00:00:00Z',
        })),
      };
    case 'export_theme': return true;
    case 'import_theme': return { ...defaults.theme, name: 'Importé', accent: '#e8734a' };
    default: return null;
  }
}, { shouldMockEvents: true });
