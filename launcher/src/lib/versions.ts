import type { Version, VersionList } from './api';

/** Versions offered in the selector: releases, plus snapshots when asked. */
export function visibleVersions(list: VersionList, showSnapshots: boolean, selected: string | null): Version[] {
  return list.versions.filter((v) => v.type === 'release' || (showSnapshots && v.type === 'snapshot') || v.id === selected);
}

/** The saved choice if it still exists, else the latest release. */
export function currentVersion(list: VersionList, selected: string | null): string {
  return selected && list.versions.some((v) => v.id === selected) ? selected : list.latest.release;
}
