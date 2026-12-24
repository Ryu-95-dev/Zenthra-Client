// What a player wears: something Zenthra lends, by its name, or a 3D model or a cape of their own, by its fingerprint.

const NAME = /^([a-z_]{1,20}|net:[0-9a-f]{64})$/;
const PLACES = ['back', 'hat', 'cape'];

/** Only what is expected, whatever was sent. */
export const worn = (sent) => Object.fromEntries(PLACES.map((place) => [place, typeof sent?.[place] === 'string' && NAME.test(sent[place]) ? sent[place] : 'none']));

/** The fingerprints of the models among it. */
export const modelsOf = (it) => [...new Set([it.back, it.hat, it.cape].filter((id) => id.startsWith('net:')).map((id) => id.slice(4)))];

/** Written by the client's Model: its first word, how many triangles, and exactly the room they take before a PNG picture. */
export function isModel(data) {
	if (data.byteLength < 70) return false;
	const view = new DataView(data);
	const triangles = view.getInt32(32);
	if (view.getInt32(0) !== 0x5a4d310a || triangles < 1 || triangles > 4000) return false;
	const picture = 36 + triangles * 39;
	return data.byteLength > picture + 24 && view.getUint32(picture) === 0x89504e47 && view.getUint32(picture + 4) === 0x0d0a1a0a;
}

export const fingerprint = async (data) => [...new Uint8Array(await crypto.subtle.digest('SHA-256', data))].map((it) => it.toString(16).padStart(2, '0')).join('');
