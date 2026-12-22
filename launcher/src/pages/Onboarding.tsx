import { useEffect, useRef, useState } from 'react';
import { AccentInput, MemoryInput, PerformanceInput, Row, Segmented, Switch, ThemePicker, ToneInput } from '../components/controls';
import { LANGUAGES } from '../i18n';
import type { Language } from '../lib/api';
import { useStore } from '../lib/store';

const STEPS = 3;

export function Onboarding() {
  const { settings, system, update, t } = useStore();
  const [step, setStep] = useState(1);
  const title = useRef<HTMLHeadingElement>(null);
  useEffect(() => title.current?.focus(), [step]);

  return (
    <main className="onboarding">
      <section className="setup panel">
        <p className="hint">{t('step', { n: step, total: STEPS })}</p>
        {step === 1 && (
          <>
            <h1 ref={title} tabIndex={-1}>{t('welcome')}</h1>
            <p className="lead">{t('welcomeHint')}</p>
            <Row label={t('language')}>
              <Segmented<Language>
                label={t('language')}
                value={settings.language}
                options={Object.entries(LANGUAGES).map(([id, l]) => [id as Language, l.name])}
                onChange={(language) => update({ language })}
              />
            </Row>
          </>
        )}
        {step === 2 && (
          <>
            <h1 ref={title} tabIndex={-1}>{t('look')}</h1>
            <p className="lead">{t('lookHint')}</p>
            <ThemePicker />
            <Row label={t('accent')}><AccentInput /></Row>
            <Row label={t('tone')}><ToneInput /></Row>
          </>
        )}
        {step === 3 && (
          <>
            <h1 ref={title} tabIndex={-1}>{t('power')}</h1>
            <p className="lead">{t('powerHint', { total: Math.round(system.totalMemoryMb / 1024), cores: system.cores })}</p>
            <PerformanceInput />
            <Row label={t('memory')}><MemoryInput value={settings.memoryMb} onChange={(memoryMb) => update({ memoryMb })} /></Row>
            <Row label={t('lightMode')} hint={t('lightModeHint')}>
              <Switch label={t('lightMode')} checked={settings.lightMode} onChange={(lightMode) => update({ lightMode })} />
            </Row>
          </>
        )}
        <footer>
          {step > 1 && <button className="button" onClick={() => setStep(step - 1)}>{t('back')}</button>}
          <button className="button primary" onClick={() => (step < STEPS ? setStep(step + 1) : update({ onboarded: true }))}>
            {t(step < STEPS ? 'next' : 'finish')}
          </button>
        </footer>
      </section>
    </main>
  );
}
