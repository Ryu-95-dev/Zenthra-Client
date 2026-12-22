import { Check, TriangleAlert, X } from 'lucide-react';
import type { ReactNode } from 'react';
import type { Performance, Theme, Tone } from '../lib/api';
import { useStore } from '../lib/store';
import { PRESETS } from '../lib/theme';

export function Row({ label, hint, children }: { label: string; hint?: string; children: ReactNode }) {
  return (
    <div className="row">
      <div>
        <div className="row-label">{label}</div>
        {hint && <div className="hint">{hint}</div>}
      </div>
      {children}
    </div>
  );
}

export function Switch({ label, checked, disabled, onChange }: { label: string; checked: boolean; disabled?: boolean; onChange: (v: boolean) => void }) {
  return (
    <button className="switch" role="switch" aria-label={label} aria-checked={checked} disabled={disabled} onClick={() => onChange(!checked)}>
      <span />
    </button>
  );
}

export function Segmented<T extends string>({ label, value, options, onChange }: { label: string; value: T; options: [T, string][]; onChange: (v: T) => void }) {
  return (
    <div className="segmented" role="group" aria-label={label}>
      {options.map(([id, text]) => (
        <button key={id} aria-pressed={id === value} onClick={() => onChange(id)}>
          {text}
        </button>
      ))}
    </div>
  );
}

export function ThemePicker({ custom = false }: { custom?: boolean }) {
  const { settings, update, t } = useStore();
  const { theme, customThemes } = settings;
  const themes = custom ? customThemes : PRESETS;
  return (
    <div className="themes">
      {themes.map((item) => (
        <div key={item.id} className="theme" data-tone={item.tone}>
          <button className="theme-pick" aria-pressed={same(item, theme)} onClick={() => update({ theme: item })}>
            <span className="theme-mark" style={{ background: item.accent }} />
            <span className="theme-name">{item.name}</span>
            {same(item, theme) && <Check size={14} />}
          </button>
          {custom && (
            <button
              className="theme-delete"
              aria-label={t('deleteTheme', { name: item.name })}
              onClick={() => update({ customThemes: customThemes.filter((x) => x.id !== item.id) })}
            >
              <X size={13} />
            </button>
          )}
        </div>
      ))}
    </div>
  );
}

function same(a: Theme, b: Theme): boolean {
  return a.id === b.id && a.accent === b.accent && a.tone === b.tone && a.opacity === b.opacity && a.blur === b.blur && a.animations === b.animations;
}

export function AccentInput() {
  const { settings, update, t } = useStore();
  return (
    <label className="accent-input">
      <input type="color" aria-label={t('accent')} value={settings.theme.accent} onChange={(e) => update({ theme: { ...settings.theme, accent: e.target.value } })} />
      <span>{settings.theme.accent}</span>
    </label>
  );
}

export function ToneInput() {
  const { settings, update, t } = useStore();
  return (
    <Segmented<Tone>
      label={t('tone')}
      value={settings.theme.tone}
      options={[['black', t('toneBlack')], ['anthracite', t('toneAnthracite')], ['slate', t('toneSlate')]]}
      onChange={(tone) => update({ theme: { ...settings.theme, tone } })}
    />
  );
}

/** `onCommit` is called when the slider is released. */
export function MemoryInput({ value: memoryMb, onChange, onCommit }: { value: number; onChange: (mb: number) => void; onCommit?: (mb: number) => void }) {
  const { settings, system, t } = useStore();
  const commit = (e: { currentTarget: HTMLInputElement }) => onCommit?.(Number(e.currentTarget.value));
  const gb = (mb: number) => (mb / 1024).toLocaleString(settings.language);
  const warning = memoryMb > system.warnAboveMb ? 'memoryHigh' : memoryMb < system.recommendedMemoryMb && memoryMb < 3072 ? 'memoryLow' : null;
  return (
    <div className="memory">
      <div className="memory-line">
        <input
          type="range"
          aria-label={t('memory')}
          aria-valuetext={`${gb(memoryMb)} ${t('gb')}`}
          min={system.minMemoryMb}
          max={system.maxMemoryMb}
          step={512}
          value={memoryMb}
          onChange={(e) => onChange(Number(e.target.value))}
          onPointerUp={commit}
          onKeyUp={commit}
        />
        <output>{gb(memoryMb)} {t('gb')}</output>
      </div>
      {warning ? (
        <p className="warning"><TriangleAlert size={14} />{t(warning)}</p>
      ) : (
        <p className="hint">{t('memoryHint', { n: gb(system.recommendedMemoryMb), total: Math.round(system.totalMemoryMb / 1024) })}</p>
      )}
    </div>
  );
}

const MODES = [
  ['lowEnd', 'lowEnd', 'lowEndHint'],
  ['balanced', 'balanced', 'balancedHint'],
  ['performance', 'performanceMode', 'performanceModeHint'],
] as const satisfies readonly (readonly [Performance, string, string])[];

export function PerformanceInput() {
  const { settings, system, update, t } = useStore();
  return (
    <div className="modes" role="group" aria-label={t('performance')}>
      {MODES.map(([id, name, hint]) => (
        <button key={id} className="mode" aria-pressed={settings.performance === id} onClick={() => update({ performance: id })}>
          <strong>{t(name)}{system.recommendedPerformance === id && <em>{t('recommended')}</em>}</strong>
          <span>{t(hint)}</span>
        </button>
      ))}
    </div>
  );
}
