import { Check, LogIn, LogOut, Play, Plus, Square, X } from 'lucide-react';
import { Head } from '../components/Head';
import { Menu } from '../components/Menu';
import { VersionSelect, useVersions } from '../components/VersionSelect';
import type { Key } from '../i18n';
import { api } from '../lib/api';
import { useGame } from '../lib/game';
import { useStore } from '../lib/store';
import { currentVersion } from '../lib/versions';

export function Home({ onOpenProfiles }: { onOpenProfiles: () => void }) {
  const { t } = useStore();
  const { profiles, profile, selectProfile, busy } = useGame();
  return (
    <main className="home">
      <div />
      <h1>{t('ready')}</h1>
      <Crash />
      <div className="dock panel">
        <Menu label={t('profile')} value={<span className="ellipsis">{profile?.name}</span>} disabled={busy || !profile}>
          {profiles.map((p) => (
            <button key={p.id} role="menuitemradio" aria-checked={p.id === profile?.id} onClick={() => selectProfile(p.id)}>
              <span className="ellipsis">{p.name}</span>
              {p.version && <span className="hint">{p.version}</span>}
              {p.id === profile?.id && <Check size={14} />}
            </button>
          ))}
          <hr />
          <button role="menuitem" onClick={onOpenProfiles}>{t('manageProfiles')}</button>
        </Menu>
        {profile && <VersionSelect key={profile.id} profile={profile} />}
        <AccountMenu />
        <PlayButton />
        <Progress />
      </div>
      <Note />
    </main>
  );
}

function AccountMenu() {
  const { t } = useStore();
  const { accounts, account, signIn, signingIn, accountAction } = useGame();
  if (!account)
    return (
      <div className="dock-cell">
        <span className="dock-label">{t('account')}</span>
        <span className="dock-value muted">{t(signingIn ? 'signingIn' : 'notSignedIn')}</span>
      </div>
    );
  return (
    <Menu label={t('account')} value={<><Head skin={account.skinUrl} /><span className="ellipsis">{account.name}</span></>}>
      {accounts.map((a) => (
        <button key={a.uuid} role="menuitemradio" aria-checked={a.active} onClick={() => accountAction(api.selectAccount(a.uuid))}>
          <Head skin={a.skinUrl} />
          <span className="ellipsis">{a.name}</span>
          {a.needsSignIn && <em>{t('needsSignIn')}</em>}
          {a.active && <Check size={14} />}
        </button>
      ))}
      <hr />
      <button role="menuitem" onClick={signIn}><Plus size={15} />{t('addAccount')}</button>
      <button role="menuitem" onClick={() => accountAction(api.signOut(account.uuid))}><LogOut size={15} />{t('signOut', { name: account.name })}</button>
    </Menu>
  );
}

function PlayButton() {
  const { t } = useStore();
  const { account, signingIn, signIn, state, launch, profile } = useGame();
  if (signingIn)
    return <button className="play quiet" onClick={() => void api.cancelSignIn()}><X size={18} />{t('cancel')}</button>;
  if (state.status === 'preparing')
    return <button className="play quiet" onClick={() => void api.stopGame()}><X size={18} />{t('cancel')}</button>;
  if (state.status === 'running')
    return <button className="play quiet" onClick={() => void api.stopGame()}><Square size={15} fill="currentColor" />{t('stopGame')}</button>;
  if (!account || account.needsSignIn)
    return <button className="play" onClick={signIn}><LogIn size={18} />{t('signIn')}</button>;
  return <button className="play" disabled={!profile} onClick={() => launch(false)}><Play size={18} fill="currentColor" />{t('play')}</button>;
}

const STEPS = { checking: 'stepChecking', downloading: 'stepDownloading', starting: 'stepStarting' } as const satisfies Record<string, Key>;

function Progress() {
  const { t } = useStore();
  const { state } = useGame();
  if (state.status !== 'preparing') return null;
  return <progress className="dock-progress" aria-label={t(STEPS[state.step])} max={100} value={state.percent ?? undefined} />;
}

function Note() {
  const { t, clientVersions } = useStore();
  const { account, signingIn, state, launch, profile } = useGame();
  const { list } = useVersions();
  let text = '';
  if (signingIn) text = t('signingInHint');
  else if (state.status === 'preparing') text = `${t(STEPS[state.step])}${state.percent === null ? '' : ` ${state.percent} %`}`;
  else if (state.status === 'running') text = t('running');
  else if (!account)
    return (
      <p className="hint">
        {t('signInHint')} <button className="link" onClick={() => launch(true)}>{t('demo')}</button>
      </p>
    );
  else if (profile && list) text = t(profile.loader === 'fabric' && clientVersions.includes(currentVersion(list, profile.version)) ? 'withClient' : 'withoutClient', { v: clientVersions.join(', ') });
  return <p className="hint" role="status">{text}</p>;
}

const HINTS = { memory: 'crashMemory', mods: 'crashMods', java: 'crashJava', graphics: 'crashGraphics', unknown: 'crashUnknown' } as const satisfies Record<string, Key>;

function Crash() {
  const { t, notifyError } = useStore();
  const { state, repair, dismissCrash } = useGame();
  if (state.status !== 'crashed') return <div />;
  return (
    <div className="crash panel" role="alert">
      <div>
        <strong>{t('crashed', { code: state.code ?? '?' })}</strong>
        <p className="hint">{t(HINTS[state.hint])}</p>
      </div>
      <button className="button" onClick={() => void api.openGameLog(state.profileId).catch(notifyError)}>{t('viewLog')}</button>
      <button className="button" onClick={repair}>{t('repair')}</button>
      <button className="icon-button" aria-label={t('close')} onClick={dismissCrash}><X size={16} /></button>
    </div>
  );
}
