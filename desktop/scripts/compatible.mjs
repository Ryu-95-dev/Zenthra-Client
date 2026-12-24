// Do the mods of a pack accept each other? Reads the "depends" and "breaks" of each fabric.mod.json, as Fabric does
// when the game starts. The libraries that a mod carries inside itself are not looked at.
import { existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { inflateRawSync } from 'node:zlib';

const cache = join(dirname(fileURLToPath(import.meta.url)), '..', 'target', 'mod-info');

/** One file of a zip, or null. */
function unzip(zip, name) {
  const end = zip.lastIndexOf(Buffer.from('PK\x05\x06', 'latin1'));
  let at = zip.readUInt32LE(end + 16);
  for (let left = zip.readUInt16LE(end + 10); left > 0; left--) {
    const [packed, label, extra, comment] = [zip.readUInt32LE(at + 20), zip.readUInt16LE(at + 28), zip.readUInt16LE(at + 30), zip.readUInt16LE(at + 32)];
    if (zip.toString('utf8', at + 46, at + 46 + label) === name) {
      const local = zip.readUInt32LE(at + 42);
      const start = local + 30 + zip.readUInt16LE(local + 26) + zip.readUInt16LE(local + 28);
      const bytes = zip.subarray(start, start + packed);
      return zip.readUInt16LE(at + 10) === 0 ? bytes : inflateRawSync(bytes);
    }
    at += 46 + label + extra + comment;
  }
  return null;
}

/** What a mod says of itself; asked only once for each file. */
async function about(file, local) {
  const kept = join(cache, `${file.hashes.sha1}.json`);
  if (existsSync(kept)) return JSON.parse(readFileSync(kept, 'utf8'));
  let bytes = local(file);
  if (!bytes) {
    const reply = await fetch(file.downloads[0]);
    if (!reply.ok) throw new Error(`${reply.status} ${file.downloads[0]}`);
    bytes = Buffer.from(await reply.arrayBuffer());
  }
  // Some write line breaks inside their texts, which JSON does not allow.
  const found = JSON.parse(unzip(bytes, 'fabric.mod.json').toString('utf8').replace(/^\uFEFF/, '').replace(/[\r\n\t]+/g, ' '));
  const info = { id: found.id, version: found.version, provides: found.provides ?? [], depends: found.depends ?? {}, breaks: found.breaks ?? {} };
  mkdirSync(cache, { recursive: true });
  writeFileSync(kept, JSON.stringify(info));
  return info;
}

/** [numbers, what follows a "-"], or null for a version that is not made of numbers. */
function read(version) {
  const match = /^v?(\d+(?:\.(?:\d+|[xX*]))*)(?:-([^+]*))?(?:\+.*)?$/.exec(version);
  return match && [match[1].split('.').map((it) => (/\d/.test(it) ? Number(it) : null)), match[2]];
}

function compare([a, before], [b, after]) {
  for (let at = 0; at < Math.max(a.length, b.length); at++) {
    const difference = (a[at] ?? 0) - (b[at] ?? 0);
    if (difference) return difference;
  }
  if (before === after) return 0;
  // 1.0-beta comes before 1.0, and "1.0-" before everything of 1.0.
  if (before === undefined) return 1;
  if (after === undefined) return -1;
  return before.localeCompare(after, 'en', { numeric: true });
}

/** Whether a version is one of those a mod speaks of; null when it cannot be known. */
export function matches(version, wanted) {
  const real = read(version);
  const answers = [wanted].flat().map((text) => {
    let sure = true;
    for (const term of text.trim().split(/\s+/)) {
      if (term === '*' || term === '') continue;
      const [, sign, rest] = /^(>=|<=|>|<|=|~|\^)?(.*)$/.exec(term);
      const asked = read(rest);
      if (!asked || !real) {
        if ((!sign || sign === '=') && rest === version) continue;
        sure = null;
        continue;
      }
      const joker = asked[0].indexOf(null);
      const same = (count) => asked[0].slice(0, count).every((it, at) => it === (real[0][at] ?? 0));
      const order = compare(real, asked);
      const ok = joker >= 0 ? same(joker) : { '>=': order >= 0, '<=': order <= 0, '>': order > 0, '<': order < 0, '~': order >= 0 && same(2), '^': order >= 0 && same(1) }[sign] ?? order === 0;
      if (!ok) return false;
    }
    return sure;
  });
  return answers.includes(true) ? true : answers.includes(null) ? null : false;
}

/** Why Fabric would refuse to start with these files, and the file of the mod that says so. {@code local}: the bytes of a file that is not online. */
export async function conflicts(files, { minecraft, loader, java }, local) {
  const mods = await Promise.all(files.map((file) => about(file, local)));
  const there = new Map([['minecraft', minecraft], ['fabricloader', loader], ['java', `${java}`]]);
  for (const mod of mods) for (const id of [mod.id, ...mod.provides]) there.set(id, mod.version);
  const found = [];
  for (const [at, mod] of mods.entries()) {
    const no = (why) => found.push({ file: files[at], why: `${mod.id} ${mod.version} ${why}` });
    for (const [id, wanted] of Object.entries(mod.depends)) if (there.has(id) && matches(there.get(id), wanted) === false) no(`needs ${id} ${wanted}, not ${there.get(id)}`);
    for (const [id, refused] of Object.entries(mod.breaks)) if (there.has(id) && matches(there.get(id), refused)) no(`refuses ${id} ${there.get(id)}`);
  }
  return found;
}
