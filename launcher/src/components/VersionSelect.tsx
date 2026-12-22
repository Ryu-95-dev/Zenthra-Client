import { Check, RotateCw } from 'lucide-react';
import { useCallback, useEffect, useState } from 'react';
import { api, type Profile, type VersionList } from '../lib/api';
import { useGame } from '../lib/game';
import { useStore } from '../lib/store';
import { currentVersion, visibleVersions } from '../lib/versions';
import { Dialog } from './Dialog';
import { Menu } from './Menu';

export function useVersions() {
  const [list, setList] = useState<VersionList | null>(null);
  const [failed, setFailed] = useState(false);
  const load = useCallback((refresh: boolean) => {
    setFailed(false);
    api.listVersions(refresh).then(setList, () => setFailed(true));
  }, []);
  useEffect(() => load(false), [load]);
  return { list, failed, retry: () => load(true) };
}

/** Changes a profile's version, with a warning first when it may hold worlds. */
export function useVersionChange(profile: Profile) {
  const { t } = useStore();
  const { profileAction } = useGame();
  const [asking, setAsking] = useState<string | null>(null);
  const apply = (version: string) => void profileAction(api.saveProfile({ ...profile, version }));
  return {
    change: (version: string) => {
      if (version === profile.version) return;
      if (profile.lastPlayed) setAsking(version);
      else apply(version);
    },
    dialog: asking && (
      <Dialog title={t('versionChange', { v: asking })} confirm={t('change')} onConfirm={() => apply(asking)} onClose={() => setAsking(null)}>
        <p>{t('versionChangeHint', { name: profile.name })}</p>
      </Dialog>
    ),
  };
}

export function VersionSelect({ profile }: { profile: Profile }) {
  const { settings, t, clientVersions } = useStore();
  const { busy } = useGame();
  const { list, failed, retry } = useVersions();
  const { change, dialog } = useVersionChange(profile);

  if (!list)
    return (
      <div className="dock-cell">
        <span className="dock-label">{t('version')}</span>
        {failed ? (
          <button className="dock-value" title={t('versionsError')} onClick={retry}>{t('retry')}<RotateCw size={14} /></button>
        ) : (
          <span className="dock-value muted">{t('loadingVersions')}</span>
        )}
      </div>
    );

  const current = currentVersion(list, profile.version);
  return (
    <>
      <Menu label={t('version')} value={`Minecraft ${current}`} disabled={busy}>
        {list.offline && <p className="hint">{t('versionsOffline')}</p>}
        {visibleVersions(list, settings.showSnapshots, profile.version).map((v) => (
          <button key={v.id} role="menuitemradio" aria-checked={v.id === current} onClick={() => change(v.id)}>
            {v.id}
            {clientVersions.includes(v.id) && profile.loader === 'fabric' ? <em>Zenthra</em> : v.id === list.latest.release && <em>{t('latest')}</em>}
            {v.id === current && <Check size={14} />}
          </button>
        ))}
      </Menu>
      {dialog}
    </>
  );
}
