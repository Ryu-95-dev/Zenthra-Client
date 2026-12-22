import { describe, expect, it } from 'vitest';
import { translator } from '../i18n';
import type { VersionList } from './api';
import { onAccent } from './theme';
import { currentVersion, visibleVersions } from './versions';

const list: VersionList = {
  latest: { release: '1.21.11', snapshot: '26w01a' },
  offline: false,
  versions: [
    { id: '26w01a', type: 'snapshot', releaseTime: '' },
    { id: '1.21.11', type: 'release', releaseTime: '' },
    { id: 'b1.7', type: 'old_beta', releaseTime: '' },
  ],
};
const ids = (snapshots: boolean, selected: string | null) => visibleVersions(list, snapshots, selected).map((v) => v.id);

describe('versions', () => {
  it('hides snapshots unless asked, but keeps the selected one visible', () => {
    expect(ids(false, null)).toEqual(['1.21.11']);
    expect(ids(true, null)).toEqual(['26w01a', '1.21.11']);
    expect(ids(false, '26w01a')).toContain('26w01a');
  });
  it('falls back to the latest release when the choice no longer exists', () => {
    expect(currentVersion(list, 'gone')).toBe('1.21.11');
    expect(currentVersion(list, 'b1.7')).toBe('b1.7');
  });
});

it('keeps text readable on any accent', () => {
  expect(onAccent('#ffffff')).toBe('#0b0b0d');
  expect(onAccent('#000000')).toBe('#ffffff');
  expect(onAccent('#d4d4d8')).toBe('#0b0b0d');
});

it('fills in translated values', () => {
  expect(translator('fr')('step', { n: 1, total: 3 })).toBe('Étape 1 sur 3');
});
