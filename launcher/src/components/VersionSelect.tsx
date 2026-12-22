import { Check, ChevronUp, RotateCw } from 'lucide-react';
import { useCallback, useEffect, useRef, useState } from 'react';
import { api, type VersionList } from '../lib/api';
import { useStore } from '../lib/store';
import { currentVersion, visibleVersions } from '../lib/versions';

export function VersionSelect() {
  const { settings, update, t } = useStore();
  const [list, setList] = useState<VersionList | null>(null);
  const [failed, setFailed] = useState(false);
  const [open, setOpen] = useState(false);
  const root = useRef<HTMLDivElement>(null);

  const load = useCallback((refresh: boolean) => {
    setFailed(false);
    api.listVersions(refresh).then(setList, () => setFailed(true));
  }, []);
  useEffect(() => load(false), [load]);

  useEffect(() => {
    if (!open) return;
    root.current?.querySelector<HTMLElement>('[aria-selected=true]')?.focus();
    const outside = (e: PointerEvent) => !root.current?.contains(e.target as Node) && setOpen(false);
    window.addEventListener('pointerdown', outside);
    return () => window.removeEventListener('pointerdown', outside);
  }, [open]);

  if (failed)
    return (
      <div className="dock-cell">
        <span className="dock-label">{t('version')}</span>
        <button className="dock-value" title={t('versionsError')} onClick={() => load(true)}>{t('retry')}<RotateCw size={14} /></button>
      </div>
    );
  if (!list)
    return (
      <div className="dock-cell">
        <span className="dock-label">{t('version')}</span>
        <span className="dock-value muted">{t('loadingVersions')}</span>
      </div>
    );

  const current = currentVersion(list, settings.selectedVersion);
  const close = () => {
    setOpen(false);
    root.current?.querySelector<HTMLElement>('.dock-value')?.focus();
  };
  const onKeyDown = (e: React.KeyboardEvent) => {
    if (!open) return;
    if (e.key === 'Escape') close();
    const step = { ArrowDown: 1, ArrowUp: -1 }[e.key];
    if (!step) return;
    e.preventDefault();
    const items = [...root.current!.querySelectorAll<HTMLElement>('[role=option]')];
    items[items.indexOf(document.activeElement as HTMLElement) + step]?.focus();
  };

  return (
    <div className="dock-cell" ref={root} onKeyDown={onKeyDown}>
      <span className="dock-label">{t('version')}</span>
      <button className="dock-value" aria-haspopup="listbox" aria-expanded={open} onClick={() => setOpen(!open)}>
        Minecraft {current}<ChevronUp size={14} />
      </button>
      {open && (
        <div className="menu" role="listbox" aria-label={t('version')}>
          {list.offline && <p className="hint">{t('versionsOffline')}</p>}
          {visibleVersions(list, settings.showSnapshots, settings.selectedVersion).map((v) => (
            <button
              key={v.id}
              role="option"
              aria-selected={v.id === current}
              onClick={() => {
                update({ selectedVersion: v.id });
                close();
              }}
            >
              {v.id}
              {v.id === list.latest.release && <em>{t('latest')}</em>}
              {v.id === current && <Check size={14} />}
            </button>
          ))}
        </div>
      )}
    </div>
  );
}
