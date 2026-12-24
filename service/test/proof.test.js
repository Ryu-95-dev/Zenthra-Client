import assert from 'node:assert/strict';
import { createSign, generateKeyPairSync, webcrypto } from 'node:crypto';
import { test } from 'node:test';
import { PATIENCE, Refused, whoAsks } from '../src/proof.js';

const mojang = generateKeyPairSync('rsa', { modulusLength: 2048 });
const player = generateKeyPairSync('rsa', { modulusLength: 2048 });
const spki = (pair) => pair.publicKey.export({ type: 'spki', format: 'der' });
const keys = [await webcrypto.subtle.importKey('spki', spki(mojang), { name: 'RSASSA-PKCS1-v1_5', hash: 'SHA-1' }, false, ['verify'])];
const id = 'f0e1d2c3b4a5968778695a4b3c2d1e0f';
const now = 1_800_000_000_000;

/** As the game and Mojang do. */
function request({ action = 'here', who = id, time = now, expires = now + 3600_000, by = player, authority = mojang } = {}) {
	const head = Buffer.alloc(24);
	Buffer.from(id, 'hex').copy(head);
	head.writeBigInt64BE(BigInt(expires), 16);
	const certificate = createSign('SHA1').update(head).update(spki(player)).sign(authority.privateKey, 'base64');
	const proof = createSign('SHA256').update(`zenthra ${action} ${who} ${time}`).sign(by.privateKey, 'base64');
	return { id: who, expires, key: spki(player).toString('base64'), certificate, time, proof };
}

const refused = (body, why, action = 'here') => assert.rejects(whoAsks(action, body, now, keys), (e) => e instanceof Refused && e.message === why);

test('a real player', async () => assert.equal(await whoAsks('here', request(), now, keys), id));
test('someone else’s id', () => refused(request({ who: '0'.repeat(32) }), 'certificate'));
test('a key Mojang did not sign', () => refused(request({ authority: player }), 'certificate'));
test('someone else’s key', () => refused(request({ by: mojang }), 'proof'));
test('a proof made for something else', () => refused(request({ action: 'bye' }), 'proof'));
test('an old proof', () => refused(request({ time: now - PATIENCE - 1 }), 'time'));
test('an old key', () => refused(request({ expires: now - 1 }), 'expired'));
for (const body of [null, {}, { ...request(), id: 'x' }, { ...request(), key: '!' }, { ...request(), proof: 7 }]) test(`nonsense: ${JSON.stringify(body)?.slice(0, 40)}`, () => refused(body, 'form'));
test('Mojang does not answer: the keys kept here serve', async (t) => {
	t.mock.method(globalThis, 'fetch', async () => new Response('', { status: 403 }));
	await assert.rejects(whoAsks('here', request(), now), (e) => e instanceof Refused && e.message === 'certificate');
});
