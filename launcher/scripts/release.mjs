// Builds the installer without this PC's paths in it: Rust writes the location of every
// source file into the program, and with it the name of the Windows account.
import { execSync } from 'node:child_process';
import { readdirSync, readFileSync } from 'node:fs';
import { homedir, userInfo } from 'node:os';
import { fileURLToPath } from 'node:url';

const root = fileURLToPath(new URL('..', import.meta.url));
// Rust uses the last rule that matches: the most precise one goes last.
const rules = [[homedir(), '~'], [root.replace(/[\\/]$/, ''), 'zenthra']];
const flags = rules.map(([from, to]) => `--remap-path-prefix=${from}=${to}`);
execSync('npx tauri build', { cwd: root, stdio: 'inherit', env: { ...process.env, CARGO_ENCODED_RUSTFLAGS: flags.join('\x1f') } });

const release = `${root}src-tauri/target/release/`;
const bundle = `${release}bundle/nsis/`;
const name = userInfo().username.toLowerCase();
for (const file of [`${release}zenthra-launcher.exe`, ...readdirSync(bundle).map((f) => bundle + f)]) {
  const bytes = readFileSync(file);
  if (['latin1', 'utf16le'].some((encoding) => bytes.toString(encoding).toLowerCase().includes(name))) {
    console.error(`${file} contient le nom du compte Windows : ne pas le diffuser.`);
    process.exit(1);
  }
}
console.log('Aucun nom de compte Windows dans les fichiers à diffuser.');
