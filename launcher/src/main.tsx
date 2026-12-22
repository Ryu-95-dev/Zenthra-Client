import '@fontsource-variable/onest';
import { createRoot } from 'react-dom/client';
import { App } from './App';
import { api } from './lib/api';
import { StoreProvider } from './lib/store';
import { applyTheme } from './lib/theme';
import './styles/app.css';

async function start(): Promise<void> {
  if (import.meta.env.DEV && !('__TAURI_INTERNALS__' in window)) await import('./dev/mock');
  window.addEventListener('error', (e) => void api.logError(e.message).catch(() => undefined));
  window.addEventListener('unhandledrejection', (e) => void api.logError(String(e.reason)).catch(() => undefined));

  const boot = await api.bootstrap();
  applyTheme(boot.settings);
  createRoot(document.getElementById('root')!).render(
    <StoreProvider boot={boot}>
      <App />
    </StoreProvider>,
  );
  // The window is still hidden, so requestAnimationFrame would not run: a task is enough.
  setTimeout(() => void api.ready(), 0);
}

void start();
