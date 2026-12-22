// Copies the Visual C++ files of Visual Studio to target/crt: the installer puts them beside
// zenthra.exe, so the launcher starts on a PC that never had them. Run before cargo packager.
import { cpSync, existsSync, globSync, mkdirSync, readdirSync, rmSync } from 'node:fs';
import { join } from 'node:path';

const found = ['C:/Program Files', 'C:/Program Files (x86)']
  .flatMap((root) => globSync(`${root}/Microsoft Visual Studio/*/*/VC/Redist/MSVC/*/x64/Microsoft.VC*.CRT`))
  .sort()
  .at(-1);
if (!found) throw new Error('Visual C++ redistributable files not found: install the C++ build tools');

const out = join(import.meta.dirname, '../target/crt');
if (existsSync(out)) rmSync(out, { recursive: true });
mkdirSync(out, { recursive: true });
for (const file of readdirSync(found).filter((name) => name.endsWith('.dll'))) cpSync(join(found, file), join(out, file));
console.log(readdirSync(out).join('\n'));
