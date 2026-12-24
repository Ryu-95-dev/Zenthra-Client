// Builds the optimised launcher and its installer: node scripts/release.mjs [jobs]
// Needs cargo-packager (cargo install cargo-packager --version 0.11.8 --locked), or its path in CARGO_PACKAGER.
import { execFileSync } from 'node:child_process';
import { existsSync, readFileSync, writeFileSync } from 'node:fs';
import { homedir, userInfo } from 'node:os';
import { join } from 'node:path';

const root = join(import.meta.dirname, '..');
const run = (command, args, env = {}) => execFileSync(command, args, { cwd: root, stdio: 'inherit', env: { ...process.env, ...env } });

run(process.execPath, ['scripts/crt.mjs']);

// The compiler writes the folders of this PC in the program, with the name of its user.
const flags = [
  '-Clink-arg=/STACK:8388608', // as in .cargo/config.toml, which this variable replaces
  `--remap-path-prefix=${homedir()}=home`,
  `--remap-path-prefix=${root}=zenthra`,
];
run('cargo', ['build', '--release', '-p', 'oneclient_app', '-j', process.argv[2] ?? '8'], {
  CARGO_ENCODED_RUSTFLAGS: flags.join('\x1f'),
  RUSTUP_TOOLCHAIN: 'stable-x86_64-pc-windows-msvc',
  SQLX_OFFLINE: 'true',
  // Nearly as fast as "fat", in a fraction of the time and memory
  CARGO_PROFILE_RELEASE_LTO: 'thin',
  CARGO_PROFILE_RELEASE_CODEGEN_UNITS: '16',
});

const program = readFileSync(join(root, 'target/release/zenthra.exe'));
const user = userInfo().username;
for (const encoding of ['latin1', 'utf16le']) {
  for (const path of [`Users\\${user}`, `Users/${user}`]) {
    const at = program.indexOf(Buffer.from(path, encoding));
    if (at >= 0) throw new Error(`The program contains a personal folder: ${program.subarray(at - 20, at + 160).toString(encoding).replace(/[^\x20-\x7e]/g, '.')}`);
  }
}

run(process.env.CARGO_PACKAGER ?? 'cargo-packager', ['--release', '--formats', 'nsis', '-p', 'oneclient_app']);

// Signed, for the launchers already installed: they refuse what this key has not signed.
// To publish: a GitHub release named v<version>, with the installer and latest.json in it.
const key = process.env.ZENTHRA_UPDATE_KEY ?? join(homedir(), '.zenthra', 'mises-a-jour.key');
if (existsSync(key)) {
  const version = /^version = "(.+)"/m.exec(readFileSync(join(root, 'Cargo.toml'), 'utf8'))[1];
  const installer = `zenthra_${version}_x64-setup.exe`;
  const path = join(root, 'target/release', installer);
  run(process.env.CARGO_PACKAGER ?? 'cargo-packager', ['signer', 'sign', '--private-key', key, '--password', '', path]);
  writeFileSync(join(root, 'target/release/latest.json'), JSON.stringify({
    version,
    pub_date: new Date().toISOString(),
    platforms: { 'windows-x86_64': {
      url: `https://github.com/Ryu-95-dev/Zenthra-Client/releases/download/v${version}/${installer}`,
      signature: readFileSync(`${path}.sig`, 'utf8').trim(),
      format: 'nsis',
    } },
  }, null, 2));
} else console.warn('No signing key: this installer cannot be offered as an update.');
