// Draws Zenthra's own cosmetics: shapes, colours, capes and the small pictures of the wardrobe. node tools/cosmetics.mjs
// Everything is computed here: nobody else's drawing is used.
// Lengths are pixels of the player: 16 to a block. x to the right of the picture seen from behind, y up, z towards the back.
import { deflateSync } from "node:zlib";
import { mkdirSync, writeFileSync } from "node:fs";

const assets = new URL("../src/client/resources/assets/zenthra/", import.meta.url);
const noise = (x, y, seed = 0) => { const n = Math.sin(x * 127.1 + y * 311.7 + seed * 74.7) * 43758.5453; return n - Math.floor(n); };
const rgb = (hex) => [parseInt(hex.slice(1, 3), 16), parseInt(hex.slice(3, 5), 16), parseInt(hex.slice(5, 7), 16)];
const mix = (a, b, t) => a.map((v, i) => v + (b[i] - v) * Math.min(1, Math.max(0, t)));

// ---- Pictures

function png(width, height, pixels) {
	const crcOf = (data) => { let c = ~0; for (const b of data) { c ^= b; for (let k = 0; k < 8; k++) c = c & 1 ? (c >>> 1) ^ 0xedb88320 : c >>> 1; } return ~c >>> 0; };
	const chunk = (name, data) => {
		const body = Buffer.concat([Buffer.from(name), data]), all = Buffer.alloc(body.length + 8);
		all.writeUInt32BE(data.length, 0); body.copy(all, 4); all.writeUInt32BE(crcOf(body), body.length + 4);
		return all;
	};
	const head = Buffer.alloc(13);
	head.writeUInt32BE(width, 0); head.writeUInt32BE(height, 4); head[8] = 8; head[9] = 6;
	const rows = Buffer.alloc(height * (width * 4 + 1));
	for (let y = 0; y < height; y++) Buffer.from(pixels.buffer, y * width * 4, width * 4).copy(rows, y * (width * 4 + 1) + 1);
	return Buffer.concat([Buffer.from([137, 80, 78, 71, 13, 10, 26, 10]), chunk("IHDR", head), chunk("IDAT", deflateSync(rows, { level: 9 })), chunk("IEND", Buffer.alloc(0))]);
}

// ---- Shapes: every colour has a square of 8 pixels in the same picture

const TILE = 8, SIDE = 64, colours = [];
const tile = (hex) => { let i = colours.indexOf(hex); if (i < 0) i = colours.push(hex) - 1; if (i >= 64) throw Error("trop de couleurs"); return i; };

class Shape {
	faces = [];
	/** side: "l" or "r" for what beats like a wing. */
	constructor(side = "") { this.side = side; }
	quad(points, hex, w, h) {
		const t = tile(hex), u = (t % 8) * TILE, v = Math.floor(t / 8) * TILE;
		const [a, b, , d] = points, ab = b.map((n, i) => n - a[i]), ad = d.map((n, i) => n - a[i]);
		const n = [ab[1] * ad[2] - ab[2] * ad[1], ab[2] * ad[0] - ab[0] * ad[2], ab[0] * ad[1] - ab[1] * ad[0]], size = Math.hypot(...n);
		const W = Math.min(TILE, Math.max(1, w)) - 0.02, H = Math.min(TILE, Math.max(1, h)) - 0.02;
		this.faces.push({ points, normal: n.map((x) => x / size), uv: [[0, H], [W, H], [W, 0], [0, 0]].map(([x, y]) => [(u + x + 0.01) / SIDE, (v + y + 0.01) / SIDE]) });
	}
	/** turn: degrees around x, y, z; about: the point it turns around, the middle when left out. */
	box([x, y, z], [w, h, d], hex, turn = [0, 0, 0], about = [x + w / 2, y + h / 2, z + d / 2], hidden = "") {
		const p = (i, j, k) => rotate([x + i * w, y + j * h, z + k * d], turn, about);
		const add = (name, points, a, b) => { if (!hidden.includes(name)) this.quad(points, hex, a, b); };
		add("f", [p(1, 0, 0), p(0, 0, 0), p(0, 1, 0), p(1, 1, 0)], w, h);
		add("b", [p(0, 0, 1), p(1, 0, 1), p(1, 1, 1), p(0, 1, 1)], w, h);
		add("l", [p(0, 0, 0), p(0, 0, 1), p(0, 1, 1), p(0, 1, 0)], d, h);
		add("r", [p(1, 0, 1), p(1, 0, 0), p(1, 1, 0), p(1, 1, 1)], d, h);
		add("u", [p(0, 1, 1), p(1, 1, 1), p(1, 1, 0), p(0, 1, 0)], w, d);
		add("d", [p(0, 0, 0), p(1, 0, 0), p(1, 0, 1), p(0, 0, 1)], w, d);
		return this;
	}
	/** A drawing given some thickness, as the game does with items. at(column, row from the top) gives a colour or nothing. */
	drawing(origin, columns, rows, depth, at, { size = 1, mirror = false, turn = [0, 0, 0] } = {}) {
		for (let c = 0; c < columns; c++) for (let r = 0; r < rows; r++) {
			const hex = at(c, r);
			if (!hex) continue;
			const left = mirror ? c + 1 : c - 1, right = mirror ? c - 1 : c + 1;
			const hidden = (at(left, r) ? "l" : "") + (at(right, r) ? "r" : "") + (at(c, r - 1) ? "u" : "") + (at(c, r + 1) ? "d" : "");
			this.box([origin[0] + (mirror ? -c - 1 : c) * size, origin[1] - (r + 1) * size, origin[2]], [size, size, depth], hex, turn, origin, hidden);
		}
		return this;
	}
}

function rotate(point, turn, about) {
	let [x, y, z] = point.map((n, i) => n - about[i]);
	const [a, b, c] = turn.map((n) => (n * Math.PI) / 180);
	[y, z] = [y * Math.cos(a) - z * Math.sin(a), y * Math.sin(a) + z * Math.cos(a)];
	[x, z] = [x * Math.cos(b) + z * Math.sin(b), -x * Math.sin(b) + z * Math.cos(b)];
	[x, y] = [x * Math.cos(c) - y * Math.sin(c), x * Math.sin(c) + y * Math.cos(c)];
	return [x + about[0], y + about[1], z + about[2]];
}

// ---- On the back

/** Both wings from one drawing: its first column is against the back. */
const wings = (columns, rows, at, { top = 2, depth = 0.6, size = 1 } = {}) => ["r", "l"].map((side) => new Shape(side).drawing([side === "r" ? 0.6 : -0.6, top, 2.3], columns, rows, depth, (c, r) => (c < 0 || r < 0 || c >= columns || r >= rows ? null : at(c, r)), { mirror: side === "l", size }));

const demonTop = (c) => Math.round(6 - 6 * Math.sin((Math.min(c, 11) / 11) * Math.PI * 0.62) + Math.max(0, c - 9) * 0.9);
const demon = wings(17, 19, (c, r) => {
	const top = demonTop(c), rib = c === 0 || c === 6 || c === 11 || c === 16;
	const scallop = Math.sin(((c % 5.5) / 5.5) * Math.PI) * 2.6;
	const end = 15.5 - c * 0.42 - scallop;
	if (r < top || r > end) return null;
	if (r === top || r === top + 1) return "#2a2433";
	if (rib) return "#3a3148";
	return r > end - 1.6 ? "#4c1d95" : noise(c, r) > 0.5 ? "#6d28d9" : "#5b21b6";
});

const angel = wings(15, 21, (c, r) => {
	const top = Math.round(5 - 5 * Math.sin((c / 14) * Math.PI * 0.7));
	const end = 11 + 8 * Math.sin(((c + 2) / 17) * Math.PI * 0.8) - (c > 11 ? (c - 11) * 2.6 : 0) - (c % 3 === 2 ? 1.6 : 0);
	if (r < top || r > end) return null;
	if (r <= top + 1) return "#ffffff";
	const row = (r - top) / (end - top);
	return c % 3 === 2 && row > 0.35 ? "#cfd8ea" : row > 0.72 ? "#dfe6f4" : row > 0.4 ? "#eef2fb" : "#f8faff";
});

const butterfly = wings(14, 20, (c, r) => {
	const inside = (cx, cy, rx, ry) => ((c - cx) / rx) ** 2 + ((r - cy) / ry) ** 2;
	const upper = inside(6.4, 5.6, 7.4, 5.9), lower = inside(4.4, 14, 5.2, 5.2), at = Math.min(upper, lower);
	if (at > 1) return null;
	if (at > 0.72) return "#17131f";
	if (inside(8.6, 4.6, 2, 1.8) <= 1 || inside(5, 14.6, 1.5, 1.6) <= 1) return "#fde68a";
	return upper < lower ? (at > 0.4 ? "#7c3aed" : "#a78bfa") : at > 0.4 ? "#db2777" : "#f472b6";
}, { top: 3 });

const pack = new Shape()
	.box([-3.5, -10, 2.1], [7, 9, 3.4], "#4b3a78").box([-3.9, -3.6, 1.9], [7.8, 3, 4], "#5f4a96").box([-3, -9.4, 5.5], [6, 4, 1.3], "#3d2f63")
	.box([-0.6, -4.4, 5.8], [1.2, 1.6, 0.5], "#facc15").box([-0.5, -6.6, 6.7], [1, 1, 0.3], "#facc15")
	.box([-4.6, -9.6, 2.5], [1.1, 4.4, 2.4], "#3d2f63").box([3.5, -9.6, 2.5], [1.1, 4.4, 2.4], "#3d2f63")
	.box([-4, -0.7, 2.4], [8, 2.2, 2.2], "#b9c2d0").box([-2.6, -0.8, 2.3], [0.8, 2.4, 2.4], "#6b4a2b").box([1.8, -0.8, 2.3], [0.8, 2.4, 2.4], "#6b4a2b")
	.box([-3.2, -9.5, -2.35], [1.1, 9.6, 0.3], "#3d2f63").box([2.1, -9.5, -2.35], [1.1, 9.6, 0.3], "#3d2f63")
	.box([-3.2, 0.02, -2.35], [1.1, 0.3, 4.8], "#3d2f63").box([2.1, 0.02, -2.35], [1.1, 0.3, 4.8], "#3d2f63");

// ---- On the head: from y 0, the neck, to y 8, the top. The face looks towards -z.

const crown = new Shape();
{
	const gold = "#f5b921", light = "#ffd95a", R = 4.6;
	for (const [at, size] of [[[-R - 0.6, 6.6, -R - 0.6], [2 * R + 1.2, 1.8, 0.7]], [[-R - 0.6, 6.6, R - 0.1], [2 * R + 1.2, 1.8, 0.7]], [[-R - 0.6, 6.6, -R + 0.1], [0.7, 1.8, 2 * R - 0.2]], [[R - 0.1, 6.6, -R + 0.1], [0.7, 1.8, 2 * R - 0.2]]]) crown.box(at, size, gold);
	for (const i of [-1, 0, 1]) {
		const tall = i === 0 ? 2.8 : 2, p = i * (R - 0.45) - 0.8;
		for (const z of [-R - 0.6, R - 0.1]) crown.box([p, 8.4, z], [1.6, tall, 0.7], light);
		if (i === 0) for (const x of [-R - 0.6, R - 0.1]) crown.box([x, 8.4, p], [0.7, tall, 1.6], light);
		crown.box([p + 0.2, 6.95, -R - 0.8], [1.2, 1.1, 0.3], i === 0 ? "#8b5cf6" : "#ef4444");
	}
}

const halo = new Shape();
for (let i = 0; i < 12; i++) halo.box([-1.25, 10.4, 3.4], [2.5, 0.8, 1], i % 2 ? "#ffe88a" : "#fff3b8", [0, i * 30, 0], [0, 10.8, 0]);

const headphones = new Shape()
	.box([-5.2, 4.6, -0.8], [0.7, 4.3, 1.6], "#23202b").box([4.5, 4.6, -0.8], [0.7, 4.3, 1.6], "#23202b").box([-5.2, 8.5, -0.9], [10.4, 0.8, 1.8], "#2f2b3a")
	.box([-5.5, 1.8, -1.9], [1.2, 3.8, 3.8], "#16141c").box([4.3, 1.8, -1.9], [1.2, 3.8, 3.8], "#16141c")
	.box([-6, 2.4, -1.3], [0.6, 2.6, 2.6], "#8b5cf6").box([5.4, 2.4, -1.3], [0.6, 2.6, 2.6], "#8b5cf6")
	.box([-5.4, 2.2, -4.4], [0.4, 0.4, 2.8], "#23202b").box([-5.4, 1.6, -5.2], [1.8, 0.8, 0.8], "#8b5cf6");

const ears = new Shape();
for (const side of [-1, 1]) {
	const half = [0, 1, 1, 2], ear = (c, r) => (r < 0 || r > 3 || Math.abs(c - 2) > half[r] ? null : r > 0 && Math.abs(c - 2) < half[r] ? "#f9a8d4" : "#2b2733");
	ears.drawing([side * 2.7 - 2.25, 11.5, -0.5], 5, 4, 1, ear, { size: 0.9 });
}

const horns = new Shape();
for (const side of [-1, 1]) {
	let at = [side * 3.4, 7, -1.6];
	for (const [i, hex] of ["#3b0a14", "#5f0f1f", "#8f1d2f", "#c43b4a", "#f0a3a3"].entries()) {
		const thick = 2.1 - i * 0.36;
		horns.box([at[0] - thick / 2, at[1], at[2] - thick / 2], [thick, 1.5, thick], hex, [i * 7, 0, side * (-28 + i * 13)]);
		at = [at[0] + side * (0.95 - i * 0.33), at[1] + 1.12, at[2] + i * 0.12];
	}
}

const topHat = new Shape().box([-6, 7.6, -6], [12, 0.9, 12], "#1c1a22").box([-4.2, 8.5, -4.2], [8.4, 7, 8.4], "#24212c").box([-4.4, 8.5, -4.4], [8.8, 1.7, 8.8], "#7c3aed").box([-0.9, 8.6, -4.7], [1.8, 1.5, 0.4], "#facc15");

const wizard = new Shape().box([-6.4, 7.5, -6.4], [12.8, 0.8, 12.8], "#2e1f5e");
{
	let x = 0, z = 0, y = 8.3;
	for (const [i, wide] of [8.8, 7.4, 5.9, 4.4, 2.9, 1.6].entries()) {
		wizard.box([x - wide / 2, y, z - wide / 2], [wide, 2.1, wide], i % 2 ? "#4327a0" : "#3a228a");
		y += 2.1; x += i * 0.18; z += i * 0.24;
	}
	wizard.box([-4.6, 8.3, -4.6], [9.2, 1.2, 9.2], "#facc15");
	for (const [sx, sy] of [[-2.4, 10.9], [1.5, 12.6], [0, 10.2]]) wizard.box([sx, sy, sy > 12 ? -3.1 : sy > 10.4 ? -3.9 : -4.55], [0.9, 0.9, 0.3], "#ffe88a");
}

const santa = new Shape().box([-4.8, 6.4, -4.8], [9.6, 2.2, 9.6], "#f7f7fb");
{
	let x = 0, y = 8.6;
	for (const [i, wide] of [8.4, 7, 5.4, 3.8].entries()) {
		santa.box([x - wide / 2, y, -wide / 2], [wide, 1.7, wide], i % 2 ? "#c81e2e" : "#d92638");
		x += 0.5 + i * 0.6; y += 1.5;
	}
	santa.box([4, 11.2, -1.2], [2.6, 1.9, 2.4], "#c81e2e", [0, 0, -38]).box([5.2, 8.7, -1.4], [2.8, 2.8, 2.8], "#ffffff");
}

const back = { demon, angel, butterfly, pack: [pack] };
const head = { crown: [crown], halo: [halo], headphones: [headphones], ears: [ears], horns: [horns], top_hat: [topHat], wizard: [wizard], santa: [santa] };

// ---- Written the way the game's side reads it, see Cosmetics.java

const lines = ["# Made by client/tools/cosmetics.mjs"];
let count = 1;
const short = (n) => String(+n.toFixed(5));
for (const [name, shapes] of Object.entries({ ...back, ...head })) for (const shape of shapes) {
	lines.push(`usemtl ${name}${shape.side ? `.${shape.side}` : ""}`);
	for (const face of shape.faces) {
		for (const p of face.points) lines.push(`v ${p.map((n) => short(n / 16)).join(" ")}`);
		for (const [u, v] of face.uv) lines.push(`vt ${short(u)} ${short(1 - v)}`);
		lines.push(`vn ${face.normal.map(short).join(" ")}`);
		const at = (i) => `${(count - 1) * 4 + i}/${(count - 1) * 4 + i}/${count}`;
		lines.push(`f ${at(1)} ${at(2)} ${at(3)} ${at(4)}`);
		count++;
	}
}
mkdirSync(new URL("textures/cosmetics/capes/", assets), { recursive: true });
writeFileSync(new URL("cosmetics/items.obj", assets), lines.join("\n") + "\n");
const atlas = new Uint8ClampedArray(SIDE * SIDE * 4);
colours.forEach((hex, t) => {
	for (let y = 0; y < TILE; y++) for (let x = 0; x < TILE; x++) {
		const shade = 0.95 + noise(x, y, t) * 0.1, i = ((Math.floor(t / 8) * TILE + y) * SIDE + (t % 8) * TILE + x) * 4;
		atlas.set([...rgb(hex).map((v) => v * shade), 255], i);
	}
});
writeFileSync(new URL("textures/cosmetics/items.png", assets), png(SIDE, SIDE, atlas));

// ---- The pictures of the wardrobe

function picture(shapes, yaw, pitch) {
	const SIZE = 128, OVER = 3, S = SIZE * OVER, depth = new Float32Array(S * S).fill(1e9), out = new Float32Array(S * S * 4);
	const faces = shapes.flatMap((shape) => shape.faces.map((f) => ({ ...f, points: f.points.map((p) => (shape.side ? rotate(p, [0, shape.side === "r" ? -24 : 24, 0], [0, 0, 2.3]) : p)) })));
	const see = (p) => { const [x, y, z] = rotate(rotate(p, [0, yaw, 0], [0, 0, 0]), [pitch, 0, 0], [0, 0, 0]); return [x, -y, -z]; };
	const seen = faces.map((f) => f.points.map(see)), all = seen.flat();
	const low = [0, 1].map((i) => Math.min(...all.map((p) => p[i]))), high = [0, 1].map((i) => Math.max(...all.map((p) => p[i])));
	const zoom = (S * 0.9) / Math.max(high[0] - low[0], high[1] - low[1]);
	seen.forEach((points, n) => {
		const q = points.map((p) => [(p[0] - (low[0] + high[0]) / 2) * zoom + S / 2, (p[1] - (low[1] + high[1]) / 2) * zoom + S / 2, p[2]]);
		const e1 = q[1].map((v, i) => v - q[0][i]), e2 = q[3].map((v, i) => v - q[0][i]), det = e1[0] * e2[1] - e1[1] * e2[0];
		if (Math.abs(det) < 1e-6) return;
		const a = see(faces[n].normal), light = 0.62 + 0.38 * Math.max(0, (a[0] * -0.35 + a[1] * -0.75 + a[2] * -0.55));
		const xs = q.map((p) => p[0]), ys = q.map((p) => p[1]);
		for (let y = Math.max(0, Math.floor(Math.min(...ys))); y <= Math.min(S - 1, Math.max(...ys)); y++) for (let x = Math.max(0, Math.floor(Math.min(...xs))); x <= Math.min(S - 1, Math.max(...xs)); x++) {
			const dx = x + 0.5 - q[0][0], dy = y + 0.5 - q[0][1], s = (dx * e2[1] - dy * e2[0]) / det, t = (e1[0] * dy - e1[1] * dx) / det;
			if (s < 0 || t < 0 || s > 1 || t > 1) continue;
			const z = q[0][2] + s * e1[2] + t * e2[2], i = y * S + x;
			if (z >= depth[i]) continue;
			depth[i] = z;
			const uv = faces[n].uv, u = Math.floor((uv[0][0] + (uv[1][0] - uv[0][0]) * s) * SIDE), v = Math.floor((uv[0][1] + (uv[3][1] - uv[0][1]) * t) * SIDE), k = (v * SIDE + u) * 4;
			out.set([atlas[k] * light, atlas[k + 1] * light, atlas[k + 2] * light, 255], i * 4);
		}
	});
	const small = new Uint8ClampedArray(SIZE * SIZE * 4);
	for (let y = 0; y < SIZE; y++) for (let x = 0; x < SIZE; x++) {
		const sum = [0, 0, 0, 0];
		for (let j = 0; j < OVER; j++) for (let i = 0; i < OVER; i++) for (let c = 0; c < 4; c++) sum[c] += out[((y * OVER + j) * S + x * OVER + i) * 4 + c];
		const full = sum[3] / 255;
		if (full) small.set([sum[0] / full, sum[1] / full, sum[2] / full, sum[3] / OVER / OVER], (y * SIZE + x) * 4);
	}
	return png(SIZE, SIZE, small);
}
for (const [name, shapes] of Object.entries(back)) writeFileSync(new URL(`cosmetics/${name}.png`, assets), picture(shapes, name === "pack" ? 30 : 0, 8));
for (const [name, shapes] of Object.entries(head)) writeFileSync(new URL(`cosmetics/${name}.png`, assets), picture(shapes, 205, 16));

// ---- Capes: twice as fine as the game's. x and y go from 0 to 1, the elytra takes the same drawing.

const wave = (x, y, seed) => { const i = Math.floor(x), j = Math.floor(y), f = x - i, g = y - j, s = (t) => t * t * (3 - 2 * t); const n = (a, b) => noise(a, b, seed); return (n(i, j) * (1 - s(f)) + n(i + 1, j) * s(f)) * (1 - s(g)) + (n(i, j + 1) * (1 - s(f)) + n(i + 1, j + 1) * s(f)) * s(g); };
const cloud = (x, y, seed) => wave(x, y, seed) * 0.6 + wave(x * 2, y * 2, seed + 1) * 0.3 + wave(x * 4, y * 4, seed + 2) * 0.1;
const c = Object.fromEntries(Object.entries({ night: "#0b0a16", deep: "#1e1240", violet: "#8b5cf6", dark: "#3b1d86", white: "#ffffff", pink: "#f472b6", blue: "#2563eb", cyan: "#67e8f9", black: "#111015", red: "#b3142b", orange: "#f97316", yellow: "#fde047", gold: "#f2bd32", rose: "#fbcfe8", bark: "#4a2c3a", green: "#34d399", grey: "#2b2933" }).map(([k, v]) => [k, rgb(v)]));
const Z = ["#########", "#########", ".....###.", "....###..", "...###...", "..###....", ".###.....", "#########", "#########"];
const capes = {
	zenthra: (x, y, px, py) => {
		const col = px - 5, row = Math.floor(py - 9);
		if (row >= 0 && row < 9 && Z[row][col - 0] === "#" && col >= 0 && col < 9) return c.white;
		const edge = px < 1 || px > 18 || py < 1 || py > 30;
		return edge ? c.violet : mix(c.dark, c.night, y + (noise(px, py) - 0.5) * 0.12);
	},
	galaxy: (x, y, px, py) => {
		const star = noise(px, py, 5), dust = cloud(x * 4 + y * 2, y * 5 - x, 3);
		if (star > 0.965) return star > 0.985 ? c.white : c.cyan;
		return mix(mix(c.night, c.blue, dust * 0.5), c.pink, Math.max(0, dust - 0.52) * 2.6);
	},
	flame: (x, y, px, py) => {
		const heat = y * 1.35 - cloud(x * 6, y * 5 + 2, 8) * 0.95;
		return heat < 0 ? c.black : heat < 0.25 ? mix(c.black, c.red, heat * 4) : heat < 0.5 ? mix(c.red, c.orange, (heat - 0.25) * 4) : mix(c.orange, c.yellow, (heat - 0.5) * 3);
	},
	ocean: (x, y, px, py) => {
		const crest = (y * 5 + Math.sin(x * 9 + Math.floor(y * 5) * 2) * 0.22) % 1;
		return crest < 0.14 ? c.white : mix(mix(c.cyan, c.blue, y * 1.2), c.night, crest * 0.35 + y * 0.25);
	},
	cherry: (x, y, px, py) => {
		const branch = Math.abs(y - 0.24 - x * 0.35 - Math.sin(x * 8) * 0.04) < 0.035;
		const bloom = cloud(x * 5 + 3, y * 7, 11), petal = noise(px, py, 21) > 0.93;
		return bloom > 0.5 + y * 0.22 ? mix(c.pink, c.white, (bloom - 0.5) * 3) : branch ? c.bark : petal ? c.pink : mix(c.white, c.rose, 0.35 + y * 0.6);
	},
	aurora: (x, y, px, py) => {
		const band = Math.exp(-(((y - 0.42 - Math.sin(x * 5) * 0.13) / 0.17) ** 2)), second = Math.exp(-(((y - 0.66 - Math.sin(x * 4 + 2) * 0.1) / 0.12) ** 2));
		if (y > 0.86 - Math.abs(Math.sin(px * 0.8)) * 0.1) return c.black;
		return noise(px, py, 2) > 0.975 ? c.white : mix(mix(c.night, c.green, band * 0.9), c.violet, second * 0.8);
	},
	royal: (x, y, px, py) => {
		const edge = Math.min(px, 19 - px, py, 31 - py);
		if (edge === 1 || edge === 2) return c.gold;
		const dx = Math.abs(((px + 0.5) % 7) - 3.5), dy = Math.abs(((py + 1.5) % 8) - 4);
		return edge > 3 && dx + dy < 1.7 ? c.gold : mix(c.red, c.black, y * 0.45);
	},
	checker: (x, y, px, py) => ((Math.floor(px / 4) + Math.floor(py / 4)) % 2 ? c.violet : c.grey),
};
for (const [name, draw] of Object.entries(capes)) {
	const pixels = new Uint8ClampedArray(128 * 64 * 4);
	const paint = (u, v, w, h, wide = 10, tall = 16, mirror = false) => {
		for (let y = 0; y < h * 2; y++) for (let x = 0; x < w * 2; x++) {
			// The drawing is 20 by 32: stretched over what is larger, as over the wings of an elytra.
			const px = Math.floor(((mirror ? w * 2 - 1 - x : x) * 20) / (wide * 2)), py = Math.floor((y * 32) / (tall * 2));
			pixels.set([...draw(px / 20, py / 32, px, py), 255], ((v * 2 + y) * 128 + u * 2 + x) * 4);
		}
	};
	paint(1, 1, 10, 16); paint(12, 1, 10, 16, 10, 16, true); paint(0, 1, 1, 16); paint(11, 1, 1, 16); paint(1, 0, 10, 1); paint(11, 0, 10, 1);
	paint(24, 2, 10, 20, 10, 20); paint(36, 2, 10, 20, 10, 20, true); paint(22, 2, 2, 20, 10, 20); paint(34, 2, 2, 20, 10, 20); paint(24, 0, 10, 2, 10, 20); paint(34, 0, 10, 2, 10, 20);
	writeFileSync(new URL(`textures/cosmetics/capes/${name}.png`, assets), png(128, 64, pixels));
}
console.log(`${count - 1} faces, ${colours.length} couleurs, ${Object.keys(back).length + Object.keys(head).length} objets, ${Object.keys(capes).length} capes`);
