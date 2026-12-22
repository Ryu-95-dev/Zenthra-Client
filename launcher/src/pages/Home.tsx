import { Play } from 'lucide-react';
import { VersionSelect } from '../components/VersionSelect';
import { useStore } from '../lib/store';
import type { Category } from './Settings';

export function Home({ onOpenSettings }: { onOpenSettings: (to: Category) => void }) {
  const { settings, t } = useStore();
  const mode = settings.performance === 'performance' ? 'performanceMode' : settings.performance;
  return (
    <main className="home">
      <div className="hero" aria-hidden="true" />
      <h1>{t('ready')}</h1>
      <div className="dock panel">
        <VersionSelect />
        <div className="dock-cell">
          <span className="dock-label">{t('performance')}</span>
          <button className="dock-value" title={t('change')} onClick={() => onOpenSettings('game')}>
            {t(mode)}, {(settings.memoryMb / 1024).toLocaleString(settings.language)} {t('gb')}
          </button>
        </div>
        <div className="dock-cell">
          <span className="dock-label">{t('account')}</span>
          <span className="dock-value muted" title={t('accountSoon')}>{t('notSignedIn')}</span>
        </div>
        <button className="play" disabled aria-describedby="play-note">
          <Play size={18} fill="currentColor" />{t('play')}
        </button>
      </div>
      <p className="hint" id="play-note">{t('playSoon')}</p>
    </main>
  );
}
