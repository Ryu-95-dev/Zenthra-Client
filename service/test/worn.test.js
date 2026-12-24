import assert from 'node:assert/strict';
import { test } from 'node:test';
import { fingerprint, isModel, modelsOf, worn } from '../src/worn.js';

const hash = 'ab'.repeat(32);

function model(triangles, picture = 40) {
	const data = new ArrayBuffer(36 + triangles * 39 + picture);
	const view = new DataView(data);
	view.setInt32(0, 0x5a4d310a);
	view.setInt32(32, triangles);
	view.setUint32(36 + triangles * 39, 0x89504e47);
	view.setUint32(40 + triangles * 39, 0x0d0a1a0a);
	return data;
}

test('only what is expected is kept', () => {
	assert.deepEqual(worn({ back: `net:${hash}`, hat: 'crown', cape: 'galaxy', name: 'x' }), { back: `net:${hash}`, hat: 'crown', cape: 'galaxy' });
	for (const sent of [undefined, null, 'x', 5, [], { back: 5, hat: '../secret', cape: 'net:ab' }, { back: 'x'.repeat(21), hat: `net:${hash}0`, cape: 'A' }]) assert.deepEqual(worn(sent), { back: 'none', hat: 'none', cape: 'none' });
});

test('the models worn, once each', () => {
	assert.deepEqual(modelsOf(worn({ back: `net:${hash}`, hat: `net:${hash}` })), [hash]);
	assert.deepEqual(modelsOf(worn({ back: 'demon' })), []);
	assert.deepEqual(modelsOf(worn({ cape: `net:${hash}` })), [hash]);
});

test('nothing but a model is accepted', async () => {
	assert.equal(isModel(model(1)), true);
	assert.equal(isModel(model(4000)), true);
	assert.equal(isModel(model(0)), false);
	assert.equal(isModel(model(4001)), false);
	assert.equal(isModel(model(2).slice(0, 80)), false);
	assert.equal(isModel(new TextEncoder().encode('<html>'.repeat(50)).buffer), false);
	const other = model(3);
	new DataView(other).setUint32(36 + 3 * 39, 0);
	assert.equal(isModel(other), false);
	assert.equal(await fingerprint(new ArrayBuffer(0)), 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855');
});
