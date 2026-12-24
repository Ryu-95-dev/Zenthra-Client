// Writes src/keys.js: Mojang's public keys. To run again, then deploy, on the day they change.
import { writeFileSync } from 'node:fs';

const reply = await fetch('https://api.minecraftservices.com/publickeys', { headers: { 'User-Agent': 'Zenthra' } });
if (!reply.ok) throw new Error(`Mojang : ${reply.status}`);
const keys = (await reply.json()).playerCertificateKeys.map((it) => it.publicKey);
if (!keys.length) throw new Error('Mojang : aucune clé');
writeFileSync(new URL('../src/keys.js', import.meta.url), `// Mojang's public keys, by tools/keys.mjs: Mojang does not answer Cloudflare's servers.\nexport const MOJANG_KEYS = [\n${keys.map((it) => `\t'${it}',\n`).join('')}];\n`);
console.log(`${keys.length} clé(s)`);
