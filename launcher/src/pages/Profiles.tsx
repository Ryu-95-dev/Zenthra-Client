import { Copy, FolderOpen, Plus, Trash2, Wrench } from 'lucide-react';
import { useState } from 'react';
import { Dialog } from '../components/Dialog';
import { MemoryInput, Row, Segmented, Switch } from '../components/controls';
import { useVersionChange, useVersions } from '../components/VersionSelect';
import { api, type Loader, type Performance, type Profile } from '../lib/api';
import { useGame } from '../lib/game';
import { useStore } from '../lib/store';
import { currentVersion, visibleVersions } from '../lib/versions';

export function ProfilesPage() {
  const { t } = useStore();
  const { profiles, profile, selectProfile, profileAction } = useGame();
  return (
    <main className="settings">
      <aside>
        <button className="button with-icon" onClick={() => void profileAction(api.createProfile({ name: t('newProfile') }), true)}>
          <Plus size={16} />{t('newProfile')}
        </button>
        <nav>
          {profiles.map((p) => (
            <button key={p.id} aria-current={p.id === profile?.id ? 'page' : undefined} onClick={() => selectProfile(p.id)}>
              <span className="ellipsis">{p.name}</span>
            </button>
          ))}
        </nav>
      </aside>
      {profile && <Editor key={profile.id} profile={profile} />}
    </main>
  );
}

function Editor({ profile }: { profile: Profile }) {
  const { settings, t, notifyError } = useStore();
  const { profileAction, busy, repair, state } = useGame();
  const { list } = useVersions();
  const { change, dialog } = useVersionChange(profile);
  const [deleting, setDeleting] = useState(false);
  const [copying, setCopying] = useState(false);
  const [memory, setMemory] = useState(profile.memoryMb);
  const save = (patch: Partial<Profile>) => profileAction(api.saveProfile({ ...profile, ...patch }));
  const played = profile.lastPlayed && new Date(profile.lastPlayed).toLocaleString(settings.language, { dateStyle: 'long', timeStyle: 'short' });
  const locked = busy || copying;
  const repairing = state.status === 'preparing' && state.profileId === profile.id;

  return (
    <div className="settings-body panel">
      <h1 className="ellipsis">{profile.name}</h1>
      <p className="hint">{played ? t('lastPlayed', { date: played }) : t('neverPlayed')}</p>
      <fieldset disabled={locked}>
        <Row label={t('name')}>
          <input type="text" className="text" maxLength={40} aria-label={t('name')} defaultValue={profile.name} onBlur={(e) => {
            const name = e.target.value.trim();
            if (name && name !== profile.name) void save({ name });
            else e.target.value = profile.name;
          }} />
        </Row>
        <Row label={t('version')}>
          <select className="text" aria-label={t('version')} disabled={!list} value={list ? currentVersion(list, profile.version) : ''} onChange={(e) => change(e.target.value)}>
            {list && visibleVersions(list, settings.showSnapshots, profile.version).map((v) => <option key={v.id}>{v.id}</option>)}
          </select>
        </Row>
        <Row label={t('loader')} hint={profile.loader === 'fabric' && profile.loaderVersion ? `Fabric Loader ${profile.loaderVersion}` : t('loaderHint')}>
          <Segmented<Loader> label={t('loader')} value={profile.loader} options={[['fabric', 'Fabric'], ['vanilla', 'Vanilla']]} onChange={(loader) => void save({ loader })} />
        </Row>
        <Row label={t('ownMemory')} hint={t('ownMemoryHint')}>
          <Switch label={t('ownMemory')} checked={memory !== null} onChange={(own) => {
            const memoryMb = own ? settings.memoryMb : null;
            setMemory(memoryMb);
            void save({ memoryMb });
          }} />
        </Row>
        {memory !== null && (
          <Row label={t('memory')}><MemoryInput value={memory} onChange={setMemory} onCommit={(memoryMb) => void save({ memoryMb })} /></Row>
        )}
        <Row label={t('performance')} hint={t('perfHint')}>
          <select className="text" aria-label={t('performance')} value={profile.performance ?? ''} onChange={(e) => void save({ performance: (e.target.value || null) as Performance | null })}>
            <option value="">{t('likeSettings')}</option>
            <option value="lowEnd">{t('lowEnd')}</option>
            <option value="balanced">{t('balanced')}</option>
            <option value="performance">{t('performanceMode')}</option>
          </select>
        </Row>
        <Row label={t('jvmArgs')} hint={t('jvmArgsHint')}>
          <input type="text" className="text wide" spellCheck={false} aria-label={t('jvmArgs')} defaultValue={profile.jvmArgs} onBlur={(e) => {
            if (e.target.value.trim() !== profile.jvmArgs) void save({ jvmArgs: e.target.value });
          }} />
        </Row>
        <div className="inline actions">
          <button className="button with-icon" onClick={() => void api.openProfileFolder(profile.id).catch(notifyError)}><FolderOpen size={15} />{t('openFolder')}</button>
          <button className="button with-icon" onClick={() => {
            setCopying(true);
            void profileAction(api.duplicateProfile(profile.id, t('copyOf', { name: profile.name })), true).finally(() => setCopying(false));
          }}><Copy size={15} />{t(copying ? 'copying' : 'duplicate')}</button>
          <button className="button with-icon" title={t('repairHint')} onClick={repair}><Wrench size={15} />{t(repairing ? 'repairing' : 'repair')}</button>
          <button className="button with-icon danger" onClick={() => setDeleting(true)}><Trash2 size={15} />{t('delete')}</button>
        </div>
      </fieldset>
      {dialog}
      {deleting && (
        <Dialog danger title={t('deleteProfile', { name: profile.name })} confirm={t('delete')} onConfirm={() => void profileAction(api.deleteProfile(profile.id))} onClose={() => setDeleting(false)}>
          <p>{t('deleteProfileHint')}</p>
        </Dialog>
      )}
    </div>
  );
}
