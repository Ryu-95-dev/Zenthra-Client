// Builds everything the launcher carries inside itself: the version list, the mod packs
// (addresses and fingerprints only, the mods are downloaded from Modrinth) and the
// Zenthra client jars. Run it after building the client:  node desktop/scripts/packs.mjs
import { createHash } from 'node:crypto';
import { cpSync, existsSync, mkdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { conflicts } from './compatible.mjs';

const here = dirname(fileURLToPath(import.meta.url));
const out = join(here, '..', 'embedded');
const client = join(here, '..', '..', 'client', 'versions');
const api = 'https://api.modrinth.com/v2';
const embedded = 'https://embedded.zenthra';
const loader = '0.20.1';

const versions = JSON.parse(readFileSync(join(here, 'versions.json'), 'utf8'));
const packs = JSON.parse(readFileSync(join(here, 'packs.json'), 'utf8'));

const hash = (kind, bytes) => createHash(kind).update(bytes).digest('hex');

async function get(path) {
  for (let attempt = 0; ; attempt++) {
    const reply = await fetch(api + path);
    if (reply.ok) return reply.json();
    if (reply.status === 404) return [];
    if (attempt === 4 || (reply.status !== 429 && reply.status < 500)) throw new Error(`${reply.status} ${path}`);
    await new Promise((wake) => setTimeout(wake, 5000 * (attempt + 1)));
  }
}

const asked = new Map();

/** The newest build of a mod for one Minecraft version, a finished release first. {@code older}: how many to pass over, by project. */
async function newest(project, minecraft, older) {
  const query = new URLSearchParams({ loaders: '["fabric"]', game_versions: JSON.stringify([minecraft]) });
  const path = `/project/${project}/version?${query}`;
  if (!asked.has(path)) asked.set(path, get(path));
  const builds = await asked.get(path);
  const releases = builds.filter((build) => build.version_type === 'release');
  return (releases.length ? releases : builds)[older.get(builds[0]?.project_id) ?? 0];
}

function modrinthFile(build, extra) {
  const file = build.files.find((candidate) => candidate.primary) ?? build.files[0];
  return {
    path: `mods/${file.filename}`,
    hashes: { sha1: file.hashes.sha1, sha512: file.hashes.sha512 },
    env: { client: 'required', server: 'unsupported' },
    id: build.project_id,
    downloads: [file.url],
    fileSize: file.size,
    ...extra,
  };
}

function clientFile(minecraft) {
  const folder = join(client, minecraft, 'build', 'libs');
  // An older one may still be there: only this version's.
  const version = readFileSync(join(client, '..', 'gradle.properties'), 'utf8').match(/^mod_version=(.+?)\r?$/m)[1];
  const name = `zenthra-client-${version}+${minecraft}.jar`;
  if (!existsSync(join(folder, name))) throw new Error(`client not built for ${minecraft}`);
  const bytes = readFileSync(join(folder, name));
  mkdirSync(join(out, 'client'), { recursive: true });
  cpSync(join(folder, name), join(out, 'client', name));
  return {
    path: `mods/${name}`,
    hashes: { sha1: hash('sha1', bytes), sha512: hash('sha512', bytes) },
    env: { client: 'required', server: 'unsupported' },
    id: 'zenthra-client',
    enabled: true,
    hidden: false,
    type: 'normal',
    downloads: [`${embedded}/client/${encodeURIComponent(name)}`],
    fileSize: bytes.length,
    overrides: {
      name: 'Zenthra Client',
      description: 'Menus, HUD et modules Zenthra',
      authors: ['Zenthra'],
      icon: `${embedded}/icon.png`,
    },
  };
}

/** A zip of one uncompressed file: a pack is only its index. */
function zip(name, bytes) {
  const table = Array.from({ length: 256 }, (_, n) => {
    for (let bit = 0; bit < 8; bit++) n = n & 1 ? 0xedb88320 ^ (n >>> 1) : n >>> 1;
    return n >>> 0;
  });
  const crc = (bytes.reduce((sum, byte) => table[(sum ^ byte) & 255] ^ (sum >>> 8), 0xffffffff) ^ 0xffffffff) >>> 0;
  const label = Buffer.from(name);
  const fields = Buffer.alloc(26);
  fields.writeUInt16LE(20, 0);
  fields.writeUInt16LE(0x21, 8); // 1 January 1980, so the same content gives the same file
  fields.writeUInt32LE(crc, 10);
  fields.writeUInt32LE(bytes.length, 14);
  fields.writeUInt32LE(bytes.length, 18);
  fields.writeUInt16LE(label.length, 22);
  const local = Buffer.concat([Buffer.from('PK\x03\x04', 'latin1'), fields, label, bytes]);
  const central = Buffer.concat([Buffer.from('PK\x01\x02\x14\x00', 'latin1'), fields, Buffer.alloc(14), label]);
  const end = Buffer.alloc(22);
  end.write('PK\x05\x06', 0, 'latin1');
  end.writeUInt16LE(1, 8);
  end.writeUInt16LE(1, 10);
  end.writeUInt32LE(central.length, 12);
  end.writeUInt32LE(local.length, 16);
  return Buffer.concat([local, central, end]);
}

async function choose(minecraft, { category, mods }, older) {
  const files = new Map([['zenthra-client', clientFile(minecraft)]]);
  const missing = [];

  const add = async (project, extra) => {
    const build = await newest(project, minecraft, older);
    if (!build) return missing.push(project);
    const known = files.get(build.project_id);
    // A library someone asks for by name stops being hidden
    if (known) return known.hidden && !extra.hidden && Object.assign(known, extra);
    files.set(build.project_id, modrinthFile(build, extra));
    for (const need of build.dependencies.filter((link) => link.dependency_type === 'required' && link.project_id)) {
      await add(need.project_id, { enabled: true, hidden: true, type: 'advanced' });
    }
  };

  for (const library of packs.libraries) await add(library, { enabled: true, hidden: true, type: 'advanced' });
  for (const [project, state] of Object.entries(mods)) {
    // "hidden": off, and switched on by the launcher itself (VulkanMod)
    await add(project, { enabled: state === 'on', hidden: state === 'hidden', type: state === 'hidden' ? 'advanced' : 'normal' });
  }

  return { category, missing, files: [...files.values()] };
}

function write(minecraft, { category, missing, files }) {
  console.log(`${category} ${minecraft}: ${files.length} files`, missing.length ? `— not available: ${missing.join(', ')}` : '');
  const index = {
    formatVersion: 1,
    game: 'minecraft',
    versionId: '1.0.0',
    name: `Zenthra ${minecraft} Fabric [${category}]`,
    enabled: true,
    category,
    polyFormat: '1',
    javaVersionOverride: 25,
    dependencies: { 'fabric-loader': loader, minecraft },
    files,
  };
  const bytes = zip('modrinth.index.json', Buffer.from(JSON.stringify(index, null, 1)));
  const path = `/oneclient/bundles/stable/${category.toLowerCase()}-${minecraft}-fabric.mrpack`;
  writeFileSync(join(out, path), bytes);
  return { path, sha1: hash('sha1', bytes) };
}

mkdirSync(join(out, 'oneclient', 'bundles', 'stable'), { recursive: true });
if (existsSync(join(out, 'client'))) rmSync(join(out, 'client'), { recursive: true });

const bundles = {};
for (const cluster of versions.clusters) {
  for (const entry of cluster.entries) {
    const minecraft = [cluster.major_version === 26 ? 26 : `1.${cluster.major_version}`, entry.minor_version, entry.patch_version]
      .filter((part) => part !== undefined)
      .join('.');
    const older = new Map();
    const refusals = (files) => conflicts(files, { minecraft, loader, java: 25 }, (file) => file.id === 'zenthra-client' && readFileSync(join(out, 'client', file.path.slice('mods/'.length))));
    let made, all, on;
    // A mod that does not accept another one: its build before that one may.
    for (let attempt = 0; ; attempt++) {
      made = await Promise.all(packs.packs.map((definition) => choose(minecraft, definition, older)));
      all = [...new Map(made.flatMap(({ files }) => files).map((file) => [file.id, file])).values()];
      on = all.filter((file) => file.enabled);
      const wrong = await refusals(on);
      if (!wrong.length) break;
      const reasons = wrong.map(({ why }) => why).join('\n');
      if (attempt === 6) throw new Error(`Minecraft ${minecraft} would not start:\n${reasons}`);
      console.log(`Minecraft ${minecraft}, older builds because:\n${reasons}`);
      for (const id of new Set(wrong.map(({ file }) => file.id))) older.set(id, (older.get(id) ?? 0) + 1);
    }
    // A mod that is off and would stop the game once switched on is not offered. The hidden ones (VulkanMod) replace others.
    for (const file of all.filter((it) => !it.enabled && !it.hidden)) {
      const reasons = await refusals([...on, file]);
      if (!reasons.length) continue;
      console.log(`Not offered in ${minecraft}: ${reasons.map(({ why }) => why).join(' ; ')}`);
      for (const it of made) it.files = it.files.filter(({ id }) => id !== file.id);
    }
    bundles[minecraft] = { fabric: made.map((it) => write(minecraft, it)) };
  }
}

const json = (path, value) => {
  mkdirSync(dirname(join(out, path)), { recursive: true });
  writeFileSync(join(out, path), JSON.stringify(value));
};
json('oneclient/bundles/stable/metadata.json', { versions: bundles });
json('oneclient/bundles/disable-warnings.json', { mods: {} });
json('oneclient/versions/metadata.json', versions);

// One official picture per Minecraft version. Only the addresses are ours to ship: the
// launcher loads the pictures from Mojang, like Mojang's own launcher does.
const notes = await (await fetch('https://launchercontent.mojang.com/v2/javaPatchNotes.json')).json();
const arts = {};
for (const { type, version, image } of notes.entries) {
  if (type === 'release' && image?.url) arts[version] = encodeURI(`https://launchercontent.mojang.com${image.url}`);
}
if (!Object.keys(arts).length) throw new Error('no version pictures from Mojang');
// The pictures of the home page: one that does not answer leaves it empty.
for (const cluster of versions.clusters) {
  for (const { art } of [cluster, ...cluster.entries]) {
    const reply = await fetch(art, { headers: { "User-Agent": "Zenthra" } });
    if (!reply.ok || !reply.headers.get("content-type")?.startsWith("image/")) throw new Error(`picture not available: ${art}`);
    if (!art.startsWith("https://launchercontent.mojang.com/")) throw new Error(`only this server answers the launcher: ${art}`);
  }
}
json('oneclient/versions/arts.json', arts);
console.log(`Version pictures: ${Object.keys(arts).length}`);
