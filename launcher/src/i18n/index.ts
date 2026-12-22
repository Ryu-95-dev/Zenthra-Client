import type { Language } from '../lib/api';
import { en } from './en';
import { fr, type Key } from './fr';

/** To add a language: one more file here, one more entry in `Language` (TypeScript and Rust). */
export const LANGUAGES: Record<Language, { name: string; texts: Record<Key, string> }> = {
  fr: { name: 'Français', texts: fr },
  en: { name: 'English', texts: en },
};

export type { Key };
export const hasText = (key: string): key is Key => key in fr;
export type Translate = (key: Key, values?: Record<string, string | number>) => string;

export function translator(language: Language): Translate {
  const { texts } = LANGUAGES[language];
  return (key, values) => texts[key].replace(/\{(\w+)\}/g, (all, name: string) => String(values?.[name] ?? all));
}
