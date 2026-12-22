import { getCurrentWindow } from '@tauri-apps/api/window';
import { Minus, Square, X } from 'lucide-react';
import { useStore } from '../lib/store';

export type Page = 'home' | 'profiles' | 'settings';
const PAGES: Page[] = ['home', 'profiles', 'settings'];

/** `page` is null during the first-launch setup: no navigation yet. */
export function TitleBar({ page, onNavigate }: { page: Page | null; onNavigate: (page: Page) => void }) {
  const { t } = useStore();
  const win = getCurrentWindow();
  return (
    <header className="titlebar" data-tauri-drag-region>
      <div className="brand" data-tauri-drag-region>
        <span className="mark" />
        Zenthra
      </div>
      <nav>
        {page &&
          PAGES.map((p) => (
            <button key={p} className="tab" aria-current={p === page ? 'page' : undefined} onClick={() => onNavigate(p)}>
              {t(p)}
            </button>
          ))}
      </nav>
      <div className="window-buttons">
        <button aria-label={t('minimize')} onClick={() => void win.minimize()}><Minus size={15} /></button>
        <button aria-label={t('maximize')} onClick={() => void win.toggleMaximize()}><Square size={12} /></button>
        <button aria-label={t('close')} className="close" onClick={() => void win.close()}><X size={16} /></button>
      </div>
    </header>
  );
}
