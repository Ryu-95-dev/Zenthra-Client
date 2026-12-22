import type { Settings, Theme } from './api';

const base = { tone: 'anthracite', opacity: 82, blur: true, animations: true } as const;

export const PRESETS: Theme[] = [
  { ...base, id: 'zenthra', name: 'Zenthra', accent: '#7c5cf0' },
  { ...base, id: 'graphite', name: 'Graphite', accent: '#d4d4d8', tone: 'black' },
  { ...base, id: 'glacier', name: 'Glacier', accent: '#5aa9e6', tone: 'slate' },
  { ...base, id: 'braise', name: 'Braise', accent: '#e8734a' },
  { ...base, id: 'mousse', name: 'Mousse', accent: '#7bbf6a', tone: 'black' },
];

/** Relative luminance (WCAG) of a #rrggbb colour. */
function luminance(hex: string): number {
  const [r, g, b] = [1, 3, 5].map((i) => {
    const c = parseInt(hex.slice(i, i + 2), 16) / 255;
    return c <= 0.04045 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
  });
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
}

/** Text colour that stays readable on the accent, whatever the user picks. */
export function onAccent(accent: string): string {
  const l = luminance(accent);
  return 1.05 / (l + 0.05) >= (l + 0.05) / 0.053 ? '#ffffff' : '#0b0b0d';
}

export function applyTheme({ theme, lightMode }: Pick<Settings, 'theme' | 'lightMode'>, root = document.documentElement): void {
  root.dataset.tone = theme.tone;
  root.dataset.blur = String(theme.blur && !lightMode);
  root.dataset.motion = String(theme.animations && !lightMode);
  root.style.setProperty('--accent', theme.accent);
  root.style.setProperty('--on-accent', onAccent(theme.accent));
  root.style.setProperty('--panel-opacity', `${theme.opacity}%`);
}
