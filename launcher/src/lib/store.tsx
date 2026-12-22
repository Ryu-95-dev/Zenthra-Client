import { getCurrentWindow } from '@tauri-apps/api/window';
import { createContext, use, useCallback, useEffect, useMemo, useRef, useState, type ReactNode } from 'react';
import { hasText, translator, type Translate } from '../i18n';
import { api, type AppError, type Settings, type SystemInfo } from './api';
import { applyTheme } from './theme';

interface Store {
  settings: Settings;
  system: SystemInfo;
  version: string;
  /** Minecraft version of the Zenthra client. */
  clientMinecraft: string;
  t: Translate;
  update: (patch: Partial<Settings>) => void;
  notify: (message: string) => void;
  notifyError: (error: unknown) => void;
}

const Context = createContext<Store | null>(null);
const SAVE_DELAY = 250;

export function useStore(): Store {
  const store = use(Context);
  if (!store) throw new Error('useStore outside of StoreProvider');
  return store;
}

export function StoreProvider({ boot, children }: { boot: Pick<Store, 'settings' | 'system' | 'version' | 'clientMinecraft'>; children: ReactNode }) {
  const [settings, setSettings] = useState(boot.settings);
  const [message, setMessage] = useState<string | null>(null);
  const latest = useRef(settings);
  const timer = useRef<number>(undefined);
  const dirty = useRef(false);

  const t = useMemo(() => translator(settings.language), [settings.language]);

  const notifyError = useCallback(
    (error: unknown) => {
      const code = (error as AppError | null)?.code ?? 'internal';
      if (code === 'cancelled') return; // The player's own choice.
      const key = `err${code}`;
      setMessage(t(hasText(key) ? key : 'errinternal'));
      if (!(error as AppError | null)?.code) void api.logError(String(error)).catch(() => undefined);
    },
    [t],
  );

  const flush = useCallback(async () => {
    window.clearTimeout(timer.current);
    if (!dirty.current) return;
    dirty.current = false;
    try {
      await api.saveSettings(latest.current);
    } catch (error) {
      dirty.current = true;
      notifyError(error);
    }
  }, [notifyError]);

  // Changes show at once; the file is written when the user stops moving the slider.
  const update = useCallback(
    (patch: Partial<Settings>) => {
      latest.current = { ...latest.current, ...patch };
      dirty.current = true;
      setSettings(latest.current);
      window.clearTimeout(timer.current);
      timer.current = window.setTimeout(() => void flush(), SAVE_DELAY);
    },
    [flush],
  );

  useEffect(() => applyTheme(settings), [settings.theme, settings.lightMode]);
  useEffect(() => {
    document.documentElement.lang = settings.language;
  }, [settings.language]);

  // Do not lose the last change when the window closes.
  useEffect(() => {
    const unlisten = getCurrentWindow().onCloseRequested(flush);
    return () => void unlisten.then((stop) => stop());
  }, [flush]);

  useEffect(() => {
    if (!message) return;
    const id = window.setTimeout(() => setMessage(null), 4000);
    return () => window.clearTimeout(id);
  }, [message]);

  const store = useMemo(
    () => ({ settings, system: boot.system, version: boot.version, clientMinecraft: boot.clientMinecraft, t, update, notify: setMessage, notifyError }),
    [settings, boot, t, update, notifyError],
  );

  return (
    <Context value={store}>
      {children}
      <div className="toast" role="status" data-open={message !== null}>
        {message}
      </div>
    </Context>
  );
}
