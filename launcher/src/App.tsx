import { useState } from 'react';
import { TitleBar, type Page } from './components/TitleBar';
import { GameProvider } from './lib/game';
import { useStore } from './lib/store';
import { Home } from './pages/Home';
import { Onboarding } from './pages/Onboarding';
import { ProfilesPage } from './pages/Profiles';
import { SettingsPage, type Category } from './pages/Settings';

export function App() {
  const { settings } = useStore();
  const [page, setPage] = useState<Page>('home');
  const [category, setCategory] = useState<Category>('appearance');

  return (
    <div className="app">
      <div className="backdrop" aria-hidden="true" data-quiet={settings.onboarded && page !== 'home'} />
      <TitleBar page={settings.onboarded ? page : null} onNavigate={setPage} />
      {!settings.onboarded ? (
        <Onboarding />
      ) : (
        <GameProvider>
          {page === 'home' && <Home onOpenProfiles={() => setPage('profiles')} />}
          {page === 'profiles' && <ProfilesPage />}
          {page === 'settings' && <SettingsPage category={category} onCategory={setCategory} />}
        </GameProvider>
      )}
    </div>
  );
}
