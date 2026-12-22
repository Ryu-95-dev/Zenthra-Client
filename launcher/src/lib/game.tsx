import { listen } from '@tauri-apps/api/event';
import { createContext, use, useCallback, useEffect, useMemo, useState, type ReactNode } from 'react';
import { api, type Account, type AppError, type GameState, type Profile } from './api';
import { useStore } from './store';

interface Game {
  accounts: Account[];
  account: Account | undefined;
  signingIn: boolean;
  signIn: () => void;
  accountAction: (action: Promise<Account[]>) => void;
  profiles: Profile[];
  /** Nothing only while the list loads. */
  profile: Profile | undefined;
  selectProfile: (id: string) => void;
  /** Runs a change, then reads the profiles again; `select` picks the one returned. */
  profileAction: (action: Promise<Profile | void>, select?: boolean) => Promise<boolean>;
  state: GameState;
  busy: boolean;
  launch: (demo: boolean) => void;
  repair: () => void;
  dismissCrash: () => void;
}

const Context = createContext<Game | null>(null);

export function useGame(): Game {
  const game = use(Context);
  if (!game) throw new Error('useGame outside of GameProvider');
  return game;
}

export function GameProvider({ children }: { children: ReactNode }) {
  const { settings, update, notify, notifyError, t } = useStore();
  const [accounts, setAccounts] = useState<Account[]>([]);
  const [signingIn, setSigningIn] = useState(false);
  const [profiles, setProfiles] = useState<Profile[]>([]);
  const [state, setState] = useState<GameState>({ status: 'idle' });

  const reloadProfiles = useCallback(() => api.listProfiles().then(setProfiles, notifyError), [notifyError]);
  const reloadAccounts = useCallback(() => api.accounts().then(setAccounts, notifyError), [notifyError]);

  useEffect(() => {
    void reloadAccounts();
    void api.gameState().then(setState);
    const unlisten = listen<GameState>('game', (event) => setState(event.payload));
    return () => void unlisten.then((stop) => stop());
    // Once: the callbacks only change with the language.
  }, []);

  // A launch fixes the versions and the date of a profile.
  useEffect(() => void reloadProfiles(), [state.status, reloadProfiles]);

  const profile = profiles.find((p) => p.id === settings.selectedProfile) ?? profiles[0];
  const busy = state.status === 'preparing' || state.status === 'running';

  const value = useMemo<Game>(() => {
    const selectProfile = (id: string) => update({ selectedProfile: id });
    return {
      accounts,
      account: accounts.find((a) => a.active),
      signingIn,
      signIn: () => {
        setSigningIn(true);
        api.signIn().then(setAccounts, notifyError).finally(() => setSigningIn(false));
      },
      accountAction: (action) => void action.then(setAccounts, notifyError),
      profiles,
      profile,
      selectProfile,
      profileAction: async (action, select) => {
        try {
          const result = await action;
          await reloadProfiles();
          if (select && result) selectProfile(result.id);
          return true;
        } catch (error) {
          notifyError(error);
          return false;
        }
      },
      state,
      busy,
      launch: (demo) => {
        if (!profile) return;
        api.launch(profile.id, demo).catch((error: AppError) => {
          notifyError(error);
          void reloadAccounts();
        });
      },
      repair: () => {
        if (profile) api.repairProfile(profile.id).then(() => notify(t('repaired')), notifyError);
      },
      dismissCrash: () => setState({ status: 'idle' }),
    };
  }, [accounts, signingIn, profiles, profile, state, busy, update, notify, notifyError, reloadProfiles, reloadAccounts, t]);

  return <Context value={value}>{children}</Context>;
}
