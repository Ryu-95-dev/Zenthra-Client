// Builds everything the launcher carries inside itself: the version list, the mod packs
// (addresses and fingerprints only, the mods are downloaded from Modrinth) and the
// Zenthra client jars. Run it after building the client:  node desktop/scripts/packs.mjs
import { createHash } from 'node:crypto';
import { cpSync, existsSync, mkdirSync, readdirSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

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

/** The newest build of a mod for one Minecraft version, a finished release first. */
async function newest(project, minecraft) {
  const query = new URLSearchParams({ loaders: '["fabric"]', game_versions: JSON.stringify([minecraft]) });
  const builds = await get(`/project/${project}/version?${query}`);
  return builds.find((build) => build.version_type === 'release') ?? builds[0];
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
  const name = readdirSync(folder).find((file) => /^zenthra-client-[\d.]+\+[\d.]+\.jar$/.test(file));
  if (!name) throw new Error(`client not built for ${minecraft}`);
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

async function pack(minecraft, { category, mods }) {
  const files = new Map([['zenthra-client', clientFile(minecraft)]]);
  const missing = [];

  const add = async (project, extra) => {
    const build = await newest(project, minecraft);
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
    await add(project, { enabled: state === 'on', hidden: false, type: 'normal' });
  }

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
    files: [...files.values()],
  };
  const bytes = zip('modrinth.index.json', Buffer.from(JSON.stringify(index, null, 1)));
  const path = `/oneclient/bundles/stable/${category.toLowerCase()}-${minecraft}-fabric.mrpack`;
  writeFileSync(join(out, path), bytes);
  console.log(`${category} ${minecraft}: ${files.size} files`, missing.length ? `— not available: ${missing.join(', ')}` : '');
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
    bundles[minecraft] = { fabric: await Promise.all(packs.packs.map((definition) => pack(minecraft, definition))) };
  }
}

const json = (path, value) => {
  mkdirSync(dirname(join(out, path)), { recursive: true });
  writeFileSync(join(out, path), JSON.stringify(value));
};
json('oneclient/bundles/stable/metadata.json', { versions: bundles });
json('oneclient/bundles/disable-warnings.json', { mods: {} });
json('oneclient/versions/metadata.json', versions);
