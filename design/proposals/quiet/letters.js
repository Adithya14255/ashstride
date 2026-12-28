// The moving lettering: every design draws one frame for a time t (seconds since it was started).
{
const TAU = Math.PI * 2, clamp = (v, a = 0, b = 1) => Math.min(b, Math.max(a, v)), ease = v => 1 - (1 - clamp(v)) ** 3, mix = (a, b, k) => a + (b - a) * k;
const still = matchMedia('(prefers-reduced-motion: reduce)').matches;
const paths = {}; for (const k in GLYPHS.g) paths[k] = new Path2D(GLYPHS.g[k][1]);
const rnd = i => { const v = Math.sin(i * 127.1 + 311.7) * 43758.5453; return v - Math.floor(v); };

// The letters of a word side by side, in the units of the font (2048 to the em, y upwards).
function lay(word) { let x = 0; const out = []; [...word].forEach((c, i) => { out.push({ c, x, w: GLYPHS.g[c][0] }); const n = word[i + 1]; x += GLYPHS.g[c][0] + (GLYPHS.k[(c === 'Λ' ? 'A' : c) + n] || 0); }); return { out, w: x }; }
function whole(l) { const p = new Path2D(); for (const g of l.out) p.addPath(paths[g.c], new DOMMatrix([1, 0, 0, 1, g.x, 0])); return p; }
// Puts the pen into the units of the font with the word in the middle (or at the left) of the box; returns the scale.
function place(c, W, H, l, size, left, dy = .34) { const s = size / 2048; c.translate(left == null ? (W - l.w * s) / 2 : left, H / 2 + size * dy); c.scale(s, -s); return s; }
function star(c, x, y, r, a = 1, col = '#fff') { c.save(); c.globalAlpha *= a; c.fillStyle = col; c.beginPath(); for (let i = 0; i < 8; i++) { const q = i % 2 ? r * .2 : r, an = i * TAU / 8; c[i ? 'lineTo' : 'moveTo'](x + Math.cos(an) * q, y + Math.sin(an) * q); } c.closePath(); c.fill(); c.restore(); }
function glow(c, x, y, r, col, a = 1) { const g = c.createRadialGradient(x, y, 0, x, y, r); g.addColorStop(0, col); g.addColorStop(1, 'transparent'); c.save(); c.globalAlpha *= a; c.fillStyle = g; c.beginPath(); c.arc(x, y, r, 0, TAU); c.fill(); c.restore(); }
function pearl(c, w, y0 = 0, y1 = 1450) { const g = c.createLinearGradient(0, y1, w * .12, y0); g.addColorStop(0, '#ffffff'); g.addColorStop(.45, '#e9dcff'); g.addColorStop(1, '#a77bff'); return g; }
// A tapering tail through the points of a curve f(u), u = 0 at the thin end.
function tail(c, f, from, to, width, stops) { const L = [], R = [], n = 36; for (let i = 0; i <= n; i++) { const u = mix(from, to, i / n), a = f(u), b = f(u + .01), dx = b[0] - a[0], dy = b[1] - a[1], m = Math.hypot(dx, dy) || 1, w = width * (i / n) ** 1.3; L.push([a[0] - dy / m * w, a[1] + dx / m * w]); R.unshift([a[0] + dy / m * w, a[1] - dx / m * w]); } const g = c.createLinearGradient(...f(from), ...f(to)); stops.forEach((s, i) => g.addColorStop(i / (stops.length - 1), s)); c.fillStyle = g; c.beginPath(); [...L, ...R].forEach((p, i) => c[i ? 'lineTo' : 'moveTo'](p[0], p[1])); c.closePath(); c.fill(); }
function nebula(c, w, t, cols, y0 = -100, y1 = 1500) { c.fillStyle = cols[0]; c.fillRect(-200, y0 - 500, w + 400, y1 - y0 + 900); c.globalCompositeOperation = 'lighter'; for (let i = 0; i < 9; i++) { const x = w * (.5 + .58 * Math.sin(t * (.10 + .023 * i) + i * 1.9)), y = mix(y0, y1, .5 + .5 * Math.cos(t * (.13 + .017 * i) + i * 2.6)); glow(c, x, y, w * .20 + 500, cols[1 + i % (cols.length - 1)], .62); } c.globalCompositeOperation = 'source-over'; for (let i = 0; i < 46; i++) { const a = .5 + .5 * Math.sin(t * (1 + rnd(i) * 1.6) + i); star(c, rnd(i + 40) * w, mix(y0, y1, rnd(i + 90)), 26 + 60 * rnd(i + 7), a * .9); } }

const D = {
  // A comet flies in and stays as the bar of the A.
  comet(c, W, H, t) {
    const l = lay('Λstride'), size = Math.min(W / 5.0, H * .62); place(c, W, H, l, size);
    const f = u => { const x = mix(-1500, 1165, u); return [x, 330 + 330 * u * u + 90 * Math.sin(u * 2.2)]; }, fly = ease(t / 1.25);
    l.out.forEach((g, i) => { const a = ease((t - .55 - i * .13) / .8); c.save(); c.translate(g.x, (1 - a) * -120); c.globalAlpha = .10 + .90 * a; c.fillStyle = pearl(c, 1300); c.fill(paths[g.c]); c.restore(); });
    const from = mix(0, .40, ease((t - 1.0) / 1.2)); if (fly > from + .02) { c.save(); c.shadowColor = '#b98aff'; c.shadowBlur = size * .10; tail(c, f, from, fly, 46, ['#8a5cff00', '#b98aff', '#ffe3c4', '#ffffff']); c.restore(); }
    const h = f(fly), pulse = 1 + .10 * Math.sin(t * 2.1); glow(c, h[0], h[1], 420, '#d9b8ff', .55 * pulse); star(c, h[0], h[1], 250 * pulse); glow(c, h[0], h[1], 120, '#ffffff');
    for (let i = 0; i < 16; i++) { const k = (t * .22 + rnd(i)) % 1; if (t < 1.4) break; const p = f(mix(fly, .42, k)); star(c, p[0], p[1] - 40 - k * 260 * rnd(i + 5) + 80 * rnd(i + 9), 46 * (1 - k), (1 - k) * .9, i % 3 ? '#e9d4ff' : '#ffe0b8'); }
  },
  // A small world goes round the A; its path is the bar.
  orbit(c, W, H, t) {
    const l = lay('Λstride'), size = Math.min(W / 5.0, H * .62); place(c, W, H, l, size); const cx = 655, cy = 520, rx = 760, ry = 170, tilt = .20, a0 = t * 1.05 - 2, grow = ease(t / 1.1);
    const P = a => { const x = rx * grow * Math.cos(a), y = ry * grow * Math.sin(a); return [cx + x * Math.cos(tilt) - y * Math.sin(tilt), cy + x * Math.sin(tilt) + y * Math.cos(tilt)]; };
    const half = front => { for (let i = 0; i < 90; i++) { const a = i / 90 * TAU, b = (i + 1.2) / 90 * TAU; if ((Math.sin(a) < 0) !== front) continue; const back = ((a0 - a) % TAU + TAU) % TAU, k = (1 - back / TAU) ** 2.2; c.strokeStyle = `rgba(${mix(190, 255, k)},${mix(150, 232, k)},255,${.30 + .70 * k})`; c.lineWidth = 22 + 34 * k; c.beginPath(); c.moveTo(...P(a)); c.lineTo(...P(b)); c.stroke(); } const s = Math.sin(a0) < 0; if (s === front) { const p = P(a0); glow(c, p[0], p[1], 300, '#c79bff', .8); const g = c.createRadialGradient(p[0] - 30, p[1] + 40, 8, p[0], p[1], 105); g.addColorStop(0, '#fff'); g.addColorStop(.5, '#ffd9a8'); g.addColorStop(1, '#ff8f6a'); c.fillStyle = g; c.beginPath(); c.arc(p[0], p[1], 98, 0, TAU); c.fill(); } };
    half(false); l.out.forEach((g, i) => { c.save(); c.translate(g.x, 0); c.globalAlpha = ease((t - i * .09) / .7); c.fillStyle = pearl(c, 1300); c.fill(paths[g.c]); c.restore(); }); half(true);
  },
  // Stars come out, lines join them, and the letters fill in behind.
  stars(c, W, H, t) {
    const l = lay('Astride'), size = Math.min(W / 5.0, H * .62); place(c, W, H, l, size);
    const S = { A: [[[60, 20], [370, 760], [655, 1420], [940, 760], [1290, 20]], [[430, 520], [890, 520]]], s: [[[620, 900], [380, 1010], [180, 800], [420, 540], [620, 280], [380, 30], [110, 170]]], t: [[[330, 1330], [330, 900], [340, 200], [610, 40]], [[80, 980], [600, 980]]], r: [[[260, 20], [260, 960], [440, 900], [640, 990]]], i: [[[246, 20], [246, 1000]], [[246, 1326]]], d: [[[990, 1440], [990, 500], [990, 60]], [[990, 900], [590, 1000], [180, 560], [560, 20], [990, 200]]], e: [[[190, 560], [890, 610], [560, 1000], [190, 560], [540, 20], [900, 190]]] };
    const fill = ease((t - 2.2) / 1.6); c.globalAlpha = fill; c.fillStyle = pearl(c, 1300); c.fill(whole(l)); c.globalAlpha = 1; let k = 0;
    for (const g of l.out) for (const line of S[g.c]) { for (let i = 0; i < line.length; i++) { const at = .10 * k++ * .72, a = ease((t - at) / .4), x = g.x + line[i][0], y = line[i][1]; if (i) { const q = ease((t - at + .1) / .5), px = g.x + line[i - 1][0], py = line[i - 1][1]; c.strokeStyle = `rgba(214,190,255,${mix(.85, .0, fill)})`; c.lineWidth = 16; c.beginPath(); c.moveTo(px, py); c.lineTo(mix(px, x, q), mix(py, y, q)); c.stroke(); } const tw = .72 + .28 * Math.sin(t * 2 + k); glow(c, x, y, 170, '#c79bff', a * .55 * tw * mix(1, .7, fill)); star(c, x, y, mix(120, 105, fill) * a * tw, a * mix(1, k % 3 ? .0 : 1, fill)); } }
  },
  // An eclipse in the bowl of the d lights the whole word.
  eclipse(c, W, H, t) {
    const l = lay('Astride'), size = Math.min(W / 5.0, H * .62); place(c, W, H, l, size); const d = l.out.find(g => g.c === 'd'), ex = d.x + 596, ey = 512, R = 318, on = ease(t / 1.8), slip = (1 - on) * 760, br = 1 + .05 * Math.sin(t * 1.4);
    glow(c, ex, ey, 1500 * br, '#8a4dff', .50 * on); const reach = mix(500, 5200, on), g = c.createRadialGradient(ex, ey, 200, ex, ey, reach); g.addColorStop(0, '#ffffff'); g.addColorStop(.28, '#f1e6ff'); g.addColorStop(.62, '#bb8dff'); g.addColorStop(1, '#5a3aa8'); c.fillStyle = g; c.fill(whole(l));
    c.save(); c.beginPath(); c.arc(ex, ey, R + 20, 0, TAU); c.clip(); glow(c, ex, ey, R * 1.35, '#ffe9d0', 1); c.fillStyle = '#fff4e4'; c.beginPath(); c.arc(ex, ey, R, 0, TAU); c.fill(); c.fillStyle = '#07050f'; c.beginPath(); c.arc(ex + 36 + slip, ey - 26 - slip * .3, R * .955, 0, TAU); c.fill(); c.restore();
    star(c, ex - R * .72, ey + R * .66, 210 * br * on); glow(c, ex - R * .72, ey + R * .66, 230, '#ffffff', .5 * on);
  },
  // A nebula drifts behind the letters.
  nebula(c, W, H, t) {
    const l = lay('Astride'), size = Math.min(W / 5.0, H * .62); place(c, W, H, l, size); const p = whole(l); c.globalAlpha = ease(t / 1.2); c.save(); c.shadowColor = '#8a4dff'; c.shadowBlur = size * .22; c.fillStyle = '#7a4be0'; c.fill(p); c.restore(); c.clip(p); nebula(c, l.w, t + 4, ['#6a3fe0', '#ff5fb0', '#4aa8ff', '#ffc08a', '#c07bff']);
  },
  // Today's steps as light that rises in the number.
  rise(c, W, H, t) {
    const l = lay('8,412'), size = Math.min(W / 3.0, H * .80); place(c, W, H, l, size, null, .30); const p = whole(l), top = 1434, lvl = .841 * ease((t - .2) / 2.2), y = lvl * top; c.fillStyle = '#ffffff30'; c.fill(p); c.save(); c.clip(p);
    c.beginPath(); c.moveTo(0, -400); for (let x = 0; x <= l.w; x += 60) c.lineTo(x, y + 16 * Math.sin(x * .0032 + t * 1.5) + 9 * Math.sin(x * .0071 - t)); c.lineTo(l.w, -400); c.closePath(); const g = c.createLinearGradient(0, -50, 0, Math.max(y, 60)); g.addColorStop(0, '#8f5bff'); g.addColorStop(.55, '#dcb8ff'); g.addColorStop(1, '#ffffff'); c.fillStyle = g; c.fill(); c.clip();
    for (let i = 0; i < 26; i++) { const k = (t * (.07 + .06 * rnd(i)) + rnd(i + 3)) % 1; star(c, rnd(i + 11) * l.w, k * y, 26 + 44 * rnd(i + 5), Math.sin(k * Math.PI) * .95); } c.restore();
  },
  // Stars and gas in the colours of the star you wear.
  gas(c, W, H, t) { const l = lay('8,412'), size = Math.min(W / 3.0, H * .80); place(c, W, H, l, size, null, .30); const p = whole(l); c.globalAlpha = ease(t / 1); c.clip(p); nebula(c, l.w, t * 1.2 + 9, ['#7a4be8', '#d8a8ff', '#ff86c8', '#ffffff', '#8fb4ff'], -100, 1450); },
  // Quiet: a pearl number, and now and then a light goes over it.
  gleam(c, W, H, t) { const l = lay('8,412'), size = Math.min(W / 3.0, H * .80); place(c, W, H, l, size, null, .30); const p = whole(l); c.fillStyle = pearl(c, 1300); c.fill(p); const k = (t % 5) / 1.5; if (k < 1) { c.clip(p); const x = mix(-900, l.w + 900, k), g = c.createLinearGradient(x - 620, 0, x + 620, 260); g.addColorStop(0, '#fff0'); g.addColorStop(.35, '#ffd9a8aa'); g.addColorStop(.5, '#fff'); g.addColorStop(.65, '#ff9fe0aa'); g.addColorStop(1, '#fff0'); c.fillStyle = g; c.fillRect(-100, -500, l.w + 200, 2300); } },
  // The number counts up while a comet runs along the day's line.
  count(c, W, H, t) {
    const k = ease(t / 2.4), v = Math.round(8412 * k), txt = v.toLocaleString('en-US'), l = lay(txt), size = Math.min(W / 3.0, H * .74), full = lay('8,412'); place(c, W, H, full, size, null, .22); c.save(); c.translate((full.w - l.w) / 2, 0); c.fillStyle = pearl(c, 1300); c.fill(whole(l)); c.restore();
    const y = -330, w = full.w, x = w * .841 * k; c.strokeStyle = '#ffffff30'; c.lineWidth = 14; c.beginPath(); c.moveTo(0, y); c.lineTo(w, y); c.stroke(); tail(c, u => [u * w, y], 0, Math.max(.841 * k, .02), 26, ['#8a5cff30', '#b98aff', '#fff']); glow(c, x, y, 330, '#d9b8ff', .7); star(c, x, y, 220 + 14 * Math.sin(t * 2)); star(c, w, y, 90, .5);
    for (let i = 0; i < 10; i++) { const q = (t * .4 + rnd(i)) % 1; star(c, x - q * 900, y + (rnd(i + 4) - .5) * 260 * q, 50 * (1 - q), 1 - q, '#e9d4ff'); }
  },
};
// Page titles. Each word carries one small motif of its page.
const T = {
  Streak(c, t) { const l = lay('Streak'), k = l.out[5]; c.fillStyle = pearl(c, 1200); c.fill(whole(l)); const a = ease(t / 1.1), f = u => [k.x + 330 + u * 1250, 560 + u * 980 + 120 * Math.sin(u * 2.4)]; tail(c, f, 0, a, 34, ['#b98aff00', '#d9b8ff', '#fff']); const h = f(a); glow(c, h[0], h[1], 300, '#d9b8ff', .7); star(c, h[0], h[1], 220 + 20 * Math.sin(t * 2)); },
  Observatory(c, t) { const l = lay('Observatory'); c.fillStyle = pearl(c, 1200); c.fill(whole(l)); const x = 826, y = 714; c.strokeStyle = '#ffffff50'; c.lineWidth = 12; for (let i = 0; i < 12; i++) { const a = i * TAU / 12, r = 420; c.beginPath(); c.moveTo(x + Math.cos(a) * r, y + Math.sin(a) * r); c.lineTo(x + Math.cos(a) * (r + 60), y + Math.sin(a) * (r + 60)); c.stroke(); } const p = [[-180, -90], [60, 210], [220, -40]]; c.strokeStyle = '#d9b8ffaa'; c.lineWidth = 14; c.beginPath(); p.forEach((q, i) => c[i ? 'lineTo' : 'moveTo'](x + q[0], y + q[1])); c.stroke(); p.forEach((q, i) => star(c, x + q[0], y + q[1], 130 + 26 * Math.sin(t * 2 + i * 2), ease((t - i * .3) / .5))); },
  Journey(c, t) { const l = lay('Journey'); c.fillStyle = pearl(c, 1200); c.fill(whole(l)); const f = u => [mix(-60, l.w + 380, u), -430 - 70 * Math.sin(u * 7.2) + 230 * u * u]; c.fillStyle = '#d9b8ffb0'; const n = 34; for (let i = 0; i <= n; i++) { const u = i / n, q = f(u); c.globalAlpha = ease((t - u * 1.2) / .3) * .9; c.beginPath(); c.arc(q[0], q[1], 24, 0, TAU); c.fill(); } c.globalAlpha = 1; const u = .5 - .5 * Math.cos(Math.min(t * .5, Math.PI * .82)), h = f(u); glow(c, h[0], h[1], 300, '#ffd9a8', .8); star(c, h[0], h[1], 200 + 20 * Math.sin(t * 2), 1, '#fff'); },
  Profile(c, t) { const l = lay('Profile'), o = l.out[2], x = o.x + o.w / 2, y = 512, tilt = .32, a0 = t * .9; const arc = (s, e) => { c.strokeStyle = '#d9b8ff'; c.lineWidth = 30; c.beginPath(); c.ellipse(x, y, 800, 170, tilt, s, e); c.stroke(); }; arc(0, Math.PI); c.fillStyle = pearl(c, 1200); c.fill(whole(l)); arc(Math.PI, TAU); const q = [800 * Math.cos(a0), 170 * Math.sin(a0)]; star(c, x + q[0] * Math.cos(tilt) - q[1] * Math.sin(tilt), y + q[0] * Math.sin(tilt) + q[1] * Math.cos(tilt), 190, 1); },
};
const Q = (w, c, t) => { const l = lay(w); c.fillStyle = pearl(c, 1200); c.fill(whole(l)); const a = ease(t / 1.2), y = -330; const g = c.createLinearGradient(0, 0, l.w, 0); g.addColorStop(0, '#d9b8ff'); g.addColorStop(1, '#d9b8ff00'); c.fillStyle = g; c.fillRect(0, y - 6, l.w * a, 12); star(c, 40 + l.w * a * .30, y, 150 + 14 * Math.sin(t * 2)); };
const P = (w, c, t) => { const l = lay(w), p = whole(l); c.fillStyle = '#f3f0fb'; c.fill(p); const k = t / 1.3; if (k < 1) { c.clip(p); const x = mix(-700, l.w + 700, k), g = c.createLinearGradient(x - 600, 0, x + 600, 200); g.addColorStop(0, '#b98aff00'); g.addColorStop(.5, '#b98aff'); g.addColorStop(1, '#b98aff00'); c.fillStyle = g; c.fillRect(-100, -500, l.w + 200, 2300); } };
const titles = one => (c, W, H, t) => { const ws = ['Streak', 'Observatory', 'Journey', 'Profile'], row = H / 4, size = Math.min(row * .52, W / 7.6); ws.forEach((w, i) => { c.save(); c.translate(0, i * row); place(c, W, row, lay(w), size, W * .08, .24); one(w, c, Math.max(0, t - i * .25)); c.restore(); }); };
D.motif = titles((w, c, t) => T[w](c, t)); D.line = titles(Q); D.plain = titles(P);

const cv = [...document.querySelectorAll('canvas[data-d]')].map(el => ({ el, c: el.getContext('2d'), t0: 0, on: false, d: D[el.dataset.d] }));
const seen = new IntersectionObserver(es => es.forEach(e => { const v = cv.find(v => v.el === e.target); if (e.isIntersecting && !v.on) v.t0 = performance.now(); v.on = e.isIntersecting; }), { threshold: .15 }); cv.forEach(v => { seen.observe(v.el); const again = document.querySelector(`[data-again="${v.el.dataset.d}"]`); if (again) again.addEventListener('click', e => { e.preventDefault(); v.t0 = performance.now(); }); });
function frame(now) { for (const v of cv) { if (!v.on) continue; const W = v.el.clientWidth, H = v.el.clientHeight, r = Math.min(devicePixelRatio || 1, 2.5); if (v.el.width !== Math.round(W * r)) { v.el.width = Math.round(W * r); v.el.height = Math.round(H * r); } v.c.setTransform(r, 0, 0, r, 0, 0); v.c.clearRect(0, 0, W, H); v.c.save(); v.d(v.c, W, H, window.FIX ?? (still ? 6 : (now - v.t0) / 1000)); v.c.restore(); } requestAnimationFrame(frame); }
requestAnimationFrame(frame);
}
