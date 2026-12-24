import { DurableObject } from 'cloudflare:workers';
import { Refused, whoAsks } from './proof.js';
import { fingerprint, isModel, modelsOf, worn } from './worn.js';

/** After this long without a sign, a player is no longer there. The client says it is there every ten minutes. */
const GONE = 25 * 60_000;
const MANY = 200;
const BIGGEST = 16 * 1024;
const BIGGEST_MODEL = 512 * 1024;
/** A model nobody has worn for this long is forgotten. */
const OLD = 30 * 24 * 3600_000;
const DAY = 24 * 3600_000;

/** Who is there: an id, a moment and what they wear, only while they play. And the 3D models they wear. */
export class Online extends DurableObject {
	constructor(state, env) {
		super(state, env);
		this.sql = state.storage.sql;
		this.sql.exec('CREATE TABLE IF NOT EXISTS online (id TEXT PRIMARY KEY, seen INTEGER NOT NULL, worn TEXT NOT NULL) WITHOUT ROWID');
		this.sql.exec('CREATE TABLE IF NOT EXISTS models (hash TEXT NOT NULL, owner TEXT NOT NULL, used INTEGER NOT NULL, data BLOB, PRIMARY KEY (hash, owner))');
		this.sql.exec('CREATE INDEX IF NOT EXISTS owners ON models (owner)');
	}

	/** The answer: the models worn that are not here yet. */
	async here(id, wears) {
		const now = Date.now();
		this.sql.exec('INSERT INTO online VALUES (?, ?, ?) ON CONFLICT DO UPDATE SET seen = excluded.seen, worn = excluded.worn', id, now, JSON.stringify(wears));
		// Three at most for each player: those no longer worn go.
		const wanted = modelsOf(wears);
		const kept = this.sql.exec('SELECT hash, used FROM models WHERE owner = ?', id).toArray();
		for (const it of kept) {
			if (!wanted.includes(it.hash)) this.sql.exec('DELETE FROM models WHERE hash = ? AND owner = ?', it.hash, id);
			else if (it.used < now - DAY) this.sql.exec('UPDATE models SET used = ? WHERE hash = ? AND owner = ?', now, it.hash, id);
		}
		if ((await this.ctx.storage.getAlarm()) === null) await this.ctx.storage.setAlarm(Date.now() + GONE);
		return wanted.filter((hash) => !kept.some((it) => it.hash === hash));
	}

	bye(id) {
		this.sql.exec('DELETE FROM online WHERE id = ?', id);
		this.sql.exec('DELETE FROM models WHERE owner = ?', id);
	}

	/** Only one that this player said they wear. */
	keep(id, hash, data) {
		const said = this.sql.exec('SELECT worn FROM online WHERE id = ?', id).toArray()[0];
		if (!said || !modelsOf(JSON.parse(said.worn)).includes(hash)) return false;
		this.sql.exec('INSERT INTO models VALUES (?, ?, ?, ?) ON CONFLICT DO UPDATE SET used = excluded.used', hash, id, Date.now(), data);
		return true;
	}

	model(hash) {
		return this.sql.exec('SELECT data FROM models WHERE hash = ? LIMIT 1', hash).toArray()[0]?.data ?? null;
	}

	who(ids) {
		const since = Date.now() - GONE;
		const found = {};
		for (const id of ids) {
			const one = this.sql.exec('SELECT worn FROM online WHERE id = ? AND seen > ?', id, since).toArray()[0];
			if (one) found[id] = JSON.parse(one.worn);
		}
		return found;
	}

	/** Those who left without a word are forgotten. */
	async alarm() {
		this.sql.exec('DELETE FROM online WHERE seen <= ?', Date.now() - GONE);
		this.sql.exec('DELETE FROM models WHERE used <= ?', Date.now() - OLD);
		if (this.sql.exec('SELECT 1 FROM online LIMIT 1').toArray().length > 0) await this.ctx.storage.setAlarm(Date.now() + GONE);
	}
}

const say = (status, body) => Response.json(body, { status, headers: { 'Cache-Control': 'no-store' } });

/** The clock's own difference helps the client whose computer is not on time. */
const refused = (e) => (e instanceof Refused ? say(403, { refused: e.message, now: Date.now() }) : say(503, {}));

/** The model is the whole body; who sends it is in a header. */
async function keep(request, online) {
	if (Number(request.headers.get('Content-Length') ?? Infinity) > BIGGEST_MODEL) return say(413, { refused: 'size' });
	let proof;
	try {
		proof = JSON.parse(atob(request.headers.get('X-Zenthra-Proof') ?? ''));
	} catch {
		return say(400, { refused: 'form' });
	}
	try {
		const id = await whoAsks('model', proof);
		const data = await request.arrayBuffer();
		if (data.byteLength > BIGGEST_MODEL || !isModel(data)) return say(400, { refused: 'form' });
		return (await online.keep(id, await fingerprint(data), data)) ? say(200, {}) : say(403, { refused: 'not worn' });
	} catch (e) {
		return refused(e);
	}
}

export default {
	async fetch(request, env) {
		const { pathname } = new URL(request.url);
		const online = env.ONLINE.get(env.ONLINE.idFromName('all'));
		const asked = /^\/model\/([0-9a-f]{64})$/.exec(pathname);
		if (request.method === 'GET' && asked) {
			const data = await online.model(asked[1]);
			// Never anything a browser would open.
			return data ? new Response(data, { headers: { 'Content-Type': 'application/octet-stream', 'Content-Disposition': 'attachment', 'X-Content-Type-Options': 'nosniff', 'Cache-Control': 'public, max-age=604800, immutable' } }) : say(404, {});
		}
		if (request.method === 'POST' && pathname === '/model') return keep(request, online);
		if (request.method !== 'POST') return say(pathname === '/' ? 200 : 404, { zenthra: 'badge' });
		if (Number(request.headers.get('Content-Length') ?? Infinity) > BIGGEST) return say(413, { refused: 'size' });
		let body;
		try {
			body = await request.json();
		} catch {
			return say(400, { refused: 'form' });
		}
		try {
			switch (pathname) {
				case '/here':
					return say(200, { missing: await online.here(await whoAsks('here', body), worn(body.worn)) });
				case '/bye':
					await online.bye(await whoAsks('bye', body));
					return say(200, {});
				case '/who': {
					const ids = body?.ids;
					if (!Array.isArray(ids) || ids.length > MANY || ids.some((it) => typeof it !== 'string' || !/^[0-9a-f]{32}$/.test(it))) return say(400, { refused: 'form' });
					const found = ids.length ? await online.who(ids) : {};
					return say(200, { ids: Object.keys(found), worn: found });
				}
				default:
					return say(404, {});
			}
		} catch (e) {
			return refused(e);
		}
	},
};
