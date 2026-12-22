import { useState } from 'react';
import { TitleBar, type Page } from './components/TitleBar';
import { useStore } from './lib/store';
import { Home } from './pages/Home';
import { Onboarding } from './pages/Onboarding';
import { SettingsPage, type Category } from './pages/Settings';

export function App() {
  const { settings } = useStore();
  const [page, setPage] = useState<Page>('home');
  const [category, setCategory] = useState<Category>('appearance');
  const openSettings = (to: Category) => {
    setCategory(to);
    setPage('settings');
  };

  return (
    <div className="app">
      <div className="backdrop" aria-hidden="true" data-quiet={settings.onboarded && page !== 'home'} />
      <TitleBar page={settings.onboarded ? page : null} onNavigate={setPage} />
      {!settings.onboarded ? (
        <Onboarding />
      ) : page === 'home' ? (
        <Home onOpenSettings={openSettings} />
      ) : (
        <SettingsPage category={category} onCategory={setCategory} />
      )}
    </div>
  );
}
