import { Search } from 'lucide-react';
import { useEffect, useState, type ReactNode } from 'react';
import { AccentInput, MemoryInput, PerformanceInput, Row, Segmented, Switch, ThemePicker, ToneInput } from '../components/controls';
import { LANGUAGES } from '../i18n';
import { api, type Language, type Settings } from '../lib/api';
import { useStore } from '../lib/store';

export type Category = 'appearance' | 'game' | 'general';
const CATEGORIES: Category[] = ['appearance', 'game', 'general'];

/** What "reset" puts back to its default value in each category. */
const RESET: Record<Category, (keyof Settings)[]> = {
  appearance: ['theme', 'lightMode'],
  game: ['memoryMb', 'performance', 'showSnapshots'],
  general: ['language'],
};

const plain = (s: string) => s.normalize('NFD').replace(/\p{M}/gu, '').toLowerCase();

export function SettingsPage({ category, onCategory }: { category: Category; onCategory: (c: Category) => void }) {
  const { settings, version, update, notify, notifyError, t } = useStore();
  const [query, setQuery] = useState('');
  const [name, setName] = useState('');
  const [confirming, setConfirming] = useState(false);
  const { theme } = settings;

  useEffect(() => setConfirming(false), [category]);

  const run = (action: () => Promise<void>) => void action().catch(notifyError);
  const saveTheme = () => {
    const saved = { ...theme, id: crypto.randomUUID(), name: name.trim() };
    update({ theme: saved, customThemes: [...settings.customThemes, saved] });
    setName('');
  };
  const importTheme = async () => {
    const imported = await api.importTheme();
    if (!imported) return;
    const saved = { ...imported, id: crypto.randomUUID() };
    update({ theme: saved, customThemes: [...settings.customThemes, saved] });
    notify(t('themeImported', { name: saved.name }));
  };
  const reset = async () => {
    const defaults = await api.defaultSettings();
    update(Object.fromEntries(RESET[category].map((key) => [key, defaults[key]])));
    setConfirming(false);
  };

  // [category, words used by the search, content]
  const items: [Category, string, ReactNode][] = [
    ['appearance', t('themes'), <section key="themes" className="block"><h2>{t('themes')}</h2><p className="hint">{t('themesHint')}</p><ThemePicker /></section>],
    ['appearance', t('accent'), <Row key="accent" label={t('accent')}><AccentInput /></Row>],
    ['appearance', t('tone'), <Row key="tone" label={t('tone')}><ToneInput /></Row>],
    ['appearance', t('opacity'), (
      <Row key="opacity" label={t('opacity')}>
        <div className="memory-line">
          <input type="range" aria-label={t('opacity')} min={40} max={100} value={theme.opacity} onChange={(e) => update({ theme: { ...theme, opacity: Number(e.target.value) } })} />
          <output>{theme.opacity} %</output>
        </div>
      </Row>
    )],
    ['appearance', `${t('lightMode')} ${t('lightModeHint')}`, (
      <Row key="light" label={t('lightMode')} hint={t('lightModeHint')}>
        <Switch label={t('lightMode')} checked={settings.lightMode} onChange={(lightMode) => update({ lightMode })} />
      </Row>
    )],
    ['appearance', t('blur'), (
      <Row key="blur" label={t('blur')}>
        <Switch label={t('blur')} disabled={settings.lightMode} checked={theme.blur && !settings.lightMode} onChange={(blur) => update({ theme: { ...theme, blur } })} />
      </Row>
    )],
    ['appearance', t('animations'), (
      <Row key="animations" label={t('animations')}>
        <Switch label={t('animations')} disabled={settings.lightMode} checked={theme.animations && !settings.lightMode} onChange={(animations) => update({ theme: { ...theme, animations } })} />
      </Row>
    )],
    ['appearance', `${t('myThemes')} ${t('importTheme')} ${t('exportTheme')}`, (
      <section key="mine" className="block">
        <h2>{t('myThemes')}</h2>
        <ThemePicker custom />
        <form className="inline" onSubmit={(e) => { e.preventDefault(); if (name.trim()) saveTheme(); }}>
          <input type="text" maxLength={40} placeholder={t('themeName')} aria-label={t('themeName')} value={name} onChange={(e) => setName(e.target.value)} />
          <button className="button" disabled={!name.trim()}>{t('saveTheme')}</button>
          <button type="button" className="button" onClick={() => run(importTheme)}>{t('importTheme')}</button>
          <button type="button" className="button" onClick={() => run(async () => { if (await api.exportTheme(theme)) notify(t('themeExported')); })}>{t('exportTheme')}</button>
        </form>
      </section>
    )],
    ['game', `${t('performance')} FPS`, <section key="perf" className="block"><h2>{t('performance')}</h2><p className="hint">{t('perfHint')}</p><PerformanceInput /></section>],
    ['game', `${t('memory')} RAM`, <Row key="memory" label={t('memory')}><MemoryInput value={settings.memoryMb} onChange={(memoryMb) => update({ memoryMb })} /></Row>],
    ['game', t('snapshots'), (
      <Row key="snapshots" label={t('snapshots')} hint={t('snapshotsHint')}>
        <Switch label={t('snapshots')} checked={settings.showSnapshots} onChange={(showSnapshots) => update({ showSnapshots })} />
      </Row>
    )],
    ['general', `${t('language')} Language Langue`, (
      <Row key="language" label={t('language')}>
        <Segmented<Language>
          label={t('language')}
          value={settings.language}
          options={Object.entries(LANGUAGES).map(([id, l]) => [id as Language, l.name])}
          onChange={(language) => update({ language })}
        />
      </Row>
    )],
    ['general', `${t('logs')} logs`, (
      <Row key="logs" label={t('logs')} hint={t('logsHint')}>
        <button className="button" onClick={() => run(api.openLogs)}>{t('open')}</button>
      </Row>
    )],
  ];

  const q = plain(query.trim());
  const shown = items.filter(([c, words]) => (q ? plain(words).includes(q) : c === category));

  return (
    <main className="settings">
      <aside>
        <label className="search">
          <Search size={15} />
          <input type="search" placeholder={t('search')} aria-label={t('search')} value={query} onChange={(e) => setQuery(e.target.value)} />
        </label>
        <nav>
          {CATEGORIES.map((c) => (
            <button key={c} aria-current={!q && c === category ? 'page' : undefined} onClick={() => { setQuery(''); onCategory(c); }}>
              {t(c)}
            </button>
          ))}
        </nav>
        <p className="hint">{t('about', { v: version })}</p>
      </aside>
      <div className="settings-body panel">
        <h1>{q ? t('search') : t(category)}</h1>
        {shown.map(([, , node]) => node)}
        {q && shown.length === 0 && <p className="hint">{t('noResult', { q: query.trim() })}</p>}
        {!q && (
          <button className="button reset" onClick={() => (confirming ? run(reset) : setConfirming(true))}>
            {t(confirming ? 'resetConfirm' : 'reset')}
          </button>
        )}
      </div>
    </main>
  );
}
