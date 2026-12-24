// A player proves who they are with the key Mojang gives each of them for the chat: Mojang signed it together with
// their id, and they alone have its private half. No password nor token is ever sent, and Mojang is not asked.

import { MOJANG_KEYS } from './keys.js';

const MOJANG = 'https://api.minecraftservices.com/publickeys';
/** How far a computer's clock may be, and for how long a proof may be used again. */
export const PATIENCE = 5 * 60_000;
const DAY = 24 * 3600_000;

const text = new TextEncoder();
const bytes = (base64) => Uint8Array.from(atob(base64), (it) => it.charCodeAt(0));

export class Refused extends Error {}

let known = null;
let knownAt = 0;

/** Mojang's own public keys. They hardly ever change: the last ones known are used if Mojang does not answer. */
async function mojangKeys(now) {
	if (known && now - knownAt < DAY) return known;
	try {
		const reply = await fetch(MOJANG, { headers: { 'User-Agent': 'Zenthra' } });
		if (!reply.ok) throw new Error(`${reply.status}`);
		const found = await reply.json();
		known = await read(found.playerCertificateKeys.map((it) => it.publicKey));
	} catch {
		known ??= await read(MOJANG_KEYS);
	}
	knownAt = now;
	return known;
}

const read = (keys) => Promise.all(keys.map((it) => rsa(bytes(it), 'SHA-1')));
const rsa = (key, hash) => crypto.subtle.importKey('spki', key, { name: 'RSASSA-PKCS1-v1_5', hash }, false, ['verify']);
const verify = (key, signature, data) => crypto.subtle.verify('RSASSA-PKCS1-v1_5', key, signature, data);

/** What Mojang signed: the player's id, the end of the key's life, then the key. */
function certificate(id, expires, key) {
	const data = new Uint8Array(24 + key.length);
	const view = new DataView(data.buffer);
	view.setBigUint64(0, BigInt(`0x${id.slice(0, 16)}`));
	view.setBigUint64(8, BigInt(`0x${id.slice(16)}`));
	view.setBigInt64(16, BigInt(expires));
	data.set(key, 24);
	return data;
}

/** The id of the player who asks for {@code action}, or Refused. {@code keys}: only for the tests. */
export async function whoAsks(action, body, now = Date.now(), keys = null) {
	const { id, expires, key, certificate: signed, time, proof } = body ?? {};
	if (typeof id !== 'string' || !/^[0-9a-f]{32}$/.test(id) || !Number.isSafeInteger(expires) || !Number.isSafeInteger(time)) throw new Refused('form');
	if ([key, signed, proof].some((it) => typeof it !== 'string' || it.length > 1500)) throw new Refused('form');
	if (Math.abs(now - time) > PATIENCE) throw new Refused('time');
	if (expires < now) throw new Refused('expired');
	let publicKey, own, data, given;
	try {
		publicKey = bytes(key);
		data = bytes(signed);
		given = bytes(proof);
		own = await rsa(publicKey, 'SHA-256');
	} catch {
		throw new Refused('form');
	}
	const message = certificate(id, expires, publicKey);
	const mojang = keys ?? (await mojangKeys(now));
	const real = await Promise.all(mojang.map((it) => verify(it, data, message)));
	if (!real.includes(true)) throw new Refused('certificate');
	if (!(await verify(own, given, text.encode(`zenthra ${action} ${id} ${time}`)))) throw new Refused('proof');
	return id;
}
