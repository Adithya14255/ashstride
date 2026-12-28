package com.ashstride.app.ui.components

/**
 * The stars, the steps ring and its comet as AGSL programs (Android 13+). Kept as plain text so the same source can be drawn
 * on a desktop for a preview. Two rules learnt the hard way: a loop may not hold another loop with many steps ("program is too
 * large"), and `pow(x, 2.)` of a negative number is not a number, so squares go through `sq()`.
 */
internal object StarShaders {
    fun star(index: Int): String = COMMON + (if (index >= 9) HOLE else SURFACE) + STARS[index]
    fun world(tier: Int): String = COMMON + SURFACE + WorldShaders.SOURCES[tier]
    fun ring(): String = COMMON + RING
    fun comet(): String = COMMON + COMET

    private const val COMMON = """
uniform float2 uSize;
uniform float uTime;
uniform float uFlaw;
uniform float uHeat;
const float TAU = 6.2831853;
float sq(float x) { return x * x; }
float h11(float p) { p = fract(p * .1031); p *= p + 33.33; p *= p + p; return fract(p); }
float h31(float3 p) { p = fract(p * .1031); p += dot(p, p.zyx + 31.32); return fract((p.x + p.y) * p.z); }
float n3(float3 x) {
  float3 i = floor(x); float3 f = fract(x); f = f * f * (3. - 2. * f);
  return mix(mix(mix(h31(i), h31(i + float3(1,0,0)), f.x), mix(h31(i + float3(0,1,0)), h31(i + float3(1,1,0)), f.x), f.y),
             mix(mix(h31(i + float3(0,0,1)), h31(i + float3(1,0,1)), f.x), mix(h31(i + float3(0,1,1)), h31(i + float3(1,1,1)), f.x), f.y), f.z);
}
float fbm(float3 p) { float a = .5; float s = 0.; for (int i = 0; i < 5; i++) { s += a * n3(p); p = p * 2.03 + float3(17.1, 9.2, 3.7); a *= .5; } return s; }
float fbm3(float3 p) { float a = .5; float s = 0.; for (int i = 0; i < 3; i++) { s += a * n3(p); p = p * 2.03 + float3(17.1, 9.2, 3.7); a *= .5; } return s; }
float2 rot(float2 v, float a) { float c = cos(a); float s = sin(a); return float2(c * v.x - s * v.y, s * v.x + c * v.y); }
// A slim four-point star of size s, bright at its heart.
float glint(float2 p, float s) {
  float2 q = abs(p) / s;
  float k = max(0., 1. - pow(q.x, .55) - pow(q.y, .55) * .92);
  return smoothstep(0., .30, k) + .22 * exp(-dot(q, q) * 14.) ;
}
// Colours of a soap film: what makes a flawless star read as flawless.
float3 film(float x) { return .5 + .5 * cos(TAU * (x + float3(0., .33, .62))); }
float4 finish(float3 c, float a, float2 p) {
  c = 1. - exp(-c * 1.25);
  float m = 1. - smoothstep(.64, .99, length(p));
  c *= m; a = clamp(max(a * m, max(c.r, max(c.g, c.b))), 0., 1.);
  return float4(c, a);
}
float2 toUnit(float2 xy) { return (xy - .5 * uSize) / (.5 * min(uSize.x, uSize.y)); }
// Position on a ball of radius r seen from the front (y down on screen), turned by a; z is 0 off the ball.
float3 onBall(float2 p, float r, float a) { float2 q = p / r; float z = sqrt(max(0., 1. - dot(q, q))); float2 xz = rot(float2(q.x, z), a); return float3(xz.x, q.y, xz.y); }
// A flawless star is a clear gem: the body turns to deep glass, its rim takes the colours of a soap film, and one small
// The dust of a mended run: specks of gold that drift round the star and settle slowly towards it. They lie in a plane turned by
// [tilt] and flattened by [si] (1: seen from above); [R] is where they come to rest and [W] how far out they start. x: the
// specks, y: the light about them. A speck behind a hole of radius [hid] is left out.
float2 dust(float2 p, float R, float W, float tilt, float si, float hid, float t) {
  float e = 2. / min(uSize.x, uSize.y); float2 q = rot(p, tilt); float an = atan(q.y / si, q.x); float2 s = float2(0.);
  for (int i = 0; i < 4; i++) {
    float f = float(i); float n = floor(TAU * R / (.17 + .035 * f)) + 1.; float turn = t * (.085 - .013 * f) / (.45 + R) + f * 1.7;
    float k = floor(fract((an - turn) / TAU) * n); float h = h11(k * 7.31 + f * 41.7 + 3.); float j = h11(k * 3.17 + f * 19.3 + 11.);
    float life = fract(t * (.045 + .02 * j) + h); float a = (k + .5 + .56 * (j - .5)) / n * TAU + turn; float r = R + W * (1. - life) * (.35 + .65 * h11(k + f * 9.));
    float2 m = r * float2(cos(a), sin(a) * si); float d = length(q - m); float big = step(.80, j); float w = max(.0044 + .0042 * j * j, .55 * e);
    float lit = smoothstep(0., .18, life) * (1. - smoothstep(.82, 1., life)) * (.55 + .45 * sin(t * (.9 + j) + h * TAU)) * (m.y < 0. ? smoothstep(hid, hid + .02, length(m)) : 1.);
    s += lit * float2(1. - smoothstep(w - .5 * e, w + .8 * e, d) + big * .8 * glint(q - m, .034), exp(-d * 58.) * (.5 + .5 * big));
  }
  return s;
}
const float3 GOLD = float3(1., .80, .40);
"""

    private const val SURFACE = """
// The simple stars: flat layers with clean edges, one soft light from the upper left, a few fine lines. No surface noise.
float px() { return 2. / min(uSize.x, uSize.y); }
float disc(float d, float R) { return 1. - smoothstep(R - px(), R + px(), d); }
float line(float d, float w) { return 1. - smoothstep(w - .5 * px(), w + px(), abs(d)); }
float4 over(float4 b, float3 c, float a) { return float4(c * a + b.rgb * (1. - a), a + b.a * (1. - a)); }
float angle(float2 p) { return atan(p.y, p.x); }
float4 ball(float4 b, float2 p, float R, float3 light, float3 base, float3 deep) {
  float d = length(p); float2 q = p / R; float z = sqrt(max(0., 1. - dot(q, q))); float l = dot(float3(q, z), float3(-.42, -.55, .72));
  float3 c = mix(deep, base, smoothstep(-.45, .55, l)); c = mix(c, light, sq(smoothstep(.35, 1.02, l)) * .92); c += base * .55 * pow(1. - z, 4.) + light * .10 * pow(1. - z, 9.);
  return over(b, c, disc(d, R));
}
// A thin ray from r0 to r1, broad at its foot and gone at its tip.
float ray(float2 p, float an, float r0, float r1, float w) { float2 q = rot(p, -an); float u = clamp((q.x - r0) / (r1 - r0), 0., 1.); float h = w * (1. - u); return q.x < r0 - px() ? 0. : (1. - smoothstep(h - px(), h + px(), abs(q.y))) * (1. - u) * step(q.x, r1); }
// Part of a circle, round at both ends.
float arc(float2 p, float R, float mid, float half_, float w) { float2 q = rot(p, -mid); float a = abs(angle(q)); float d = a < half_ ? abs(length(p) - R) : length(float2(q.x, abs(q.y)) - R * float2(cos(half_), sin(half_))); return 1. - smoothstep(w - px() * .5, w + px(), d); }
float cross_(float2 p, float L, float w) { float2 q = abs(p); float a = (1. - smoothstep(0., L, q.x)) * (1. - smoothstep(w * .5, w * .5 + px(), q.y)); float b = (1. - smoothstep(0., L, q.y)) * (1. - smoothstep(w * .5, w * .5 + px(), q.x)); return max(a, b); }
float3 glow(float3 c, float d, float R, float k) { return c * exp(-max(d - R, 0.) * k); }
// A mended run: gold dust round the star, holding it steady.
float4 mended(float4 b, float2 p, float R, float t) {
  float2 s = dust(p, R + .035, .17, 0., 1., 0., t); float d = length(p);
  b.rgb += GOLD * (s.y * .34 + (1. - b.a) * .10 * exp(-max(d - R, 0.) * 9.)); return over(b, mix(GOLD, float3(1., .96, .84), .45), min(s.x, 1.) * .95);
}
// The flawless form: a fine rim of white-gold light round the star, with one slow glimmer going round it, and more light about it.
float4 flawless(float4 b, float2 p, float R, float t) {
  if (uFlaw < .5) return b;
  if (uFlaw > 1.5) return mended(b, p, R, t);
  float d = length(p); float3 g = float3(1., .90, .66); float go = .5 + .5 * cos(angle(p) - t * .7); go = pow(go, 5.);
  b = over(b, g, line(d - R - .006, .0048) * (.86 + .14 * go)); b.rgb += g * (exp(-abs(d - R - .006) * 34.) * (.16 + .55 * go) + (1. - b.a) * .17 * exp(-max(d - R, 0.) * 5.)); return b;
}
float4 shine(float4 b, float2 p) { float m = 1. - smoothstep(.80, .995, length(p)); b *= m; b.rgb = min(b.rgb, 1.); b.a = clamp(max(b.a, max(b.r, max(b.g, b.b))), 0., 1.); return b; }
"""

    private const val HOLE = """
uniform float uInc;     // how far above the disk we look from
uniform float uTilt;
uniform float uShadow;  // radius of the shadow in half-box units
uniform float uOut;     // outer edge of the disk, in shadow radii of the hole itself
uniform float3 uHot; uniform float3 uMid; uniform float3 uDeep;
uniform float uBeam;
uniform float uSharp;
uniform float uArcs;    // 1: the gas has gathered into separate arms instead of one sheet
// Seven arms, no two alike: each has its own place, width, reach and light, and all of them wind thin on the way in.
float arms(float2 h, float r, float t) {
  float an = atan(h.y, h.x) + 3.1 * log(r) - t * .22; float w = n3(float3(h * .8, t * .05)) - .5; float s = .04;
  for (int i = 0; i < 7; i++) { float k = float(i); float a = h11(k * 3.7 + 1.); float b = h11(k * 5.3 + 8.); float at = (k + .55 * (a - .5)) * TAU / 7.; float d = (fract((an - at) / TAU + .5) - .5) * TAU + w * .22;
    float wide = mix(.20, .66, b); float far = uOut * mix(.60, 1.04, h11(k * 2.9 + 4.)); float u = 1. - abs(d) / wide; float on = 1. - smoothstep(far * .62, far, r);
    s = max(s, on * mix(.55, 1., a) * (smoothstep(0., .60, u) * .58 + .62 * exp(-sq((d - wide * .42) / (wide * .20 + .02))))); }
  return s;
}
// Three octaves of noise along the radius, each left out where it is finer than a pixel ([fp] is what one pixel covers), so nothing flickers.
float thin(float f, float fp) { return 1. - smoothstep(.40, .95, f * fp); }
float lanes(float3 p, float fp) { return .5 + .5 * (n3(p) - .5) * thin(3.4, fp) + .25 * (n3(p * 2.03 + float3(17.1, 9.2, 3.7)) - .5) * thin(6.9, fp) + .125 * (n3(p * 4.12 + float3(51.8, 27.9, 11.2)) - .5) * thin(14., fp) - .0625; }
float streaks(float2 h, float r, float t, float fp) {
  float w = 2.6 * pow(r, -1.5);
  float P = 14.;
  float k = fract(t / P); float s = 0.;
  for (int i = 0; i < 2; i++) {
    float f = fract(k + .5 * float(i)); float2 q = rot(h, w * f * P + float(i) * 2.1) / r;
    float n = lanes(float3(r * 3.4 + float(i) * 9., q * 2.6), fp); float fine = mix(.5, n3(float3(r * 15., q * 3.4 + 5.)), thin(15., fp));
    s += (1. - abs(2. * f - 1.)) * (n * 1.15 + fine * .42);
  }
  return s;
}
float4 diskAt(float3 h, float3 v, float t, float fp) {
  float r0 = length(h.xz);
  float e = smoothstep(2.35, 2.9, r0) * (1. - smoothstep(uOut * .55, uOut, r0));
  float s = streaks(h.xz, r0, t, fp);
  float T = pow(2.9 / r0, 1.35);
  float beta = .62 / sqrt(max(r0 - 1., .6));
  float dop = pow(1. / (1. + beta * dot(float3(-h.z, 0., h.x) / r0, normalize(v))), 3. * uBeam);
  float den = e * smoothstep(.30, .98, s + .34 * T); if (uArcs > .5) { s = arms(h.xz, r0, t); den = e * clamp(max(s, .10), 0., 1.); }
  float br = T * dop * (.35 + 1.75 * pow(s, uSharp));
  float3 c = mix(uDeep, uMid, clamp(br * 1.25, 0., 1.)); c = mix(c, uHot, clamp((br - .85) * .55, 0., 1.));
  return float4(c * br / (1. + .22 * br) * den * 2.0, clamp(den * (.55 + .4 * T), 0., .96));
}
float4 hole(float2 p, float t) {
  float2 q = rot(p, uTilt); q *= 2.6 / uShadow;       // the shadow's edge sits at an impact of 2.6
  if (length(q) > uOut * 1.08 + .9) return float4(0.);   // light this far out never meets the disk
  float si = sin(uInc); float co = cos(uInc);
  float3 fw = float3(0., -si, co); float3 up = float3(0., co, si);
  float3 v = normalize(fw * 22. + float3(q.x, 0., 0.) - up * q.y);
  float3 pos = v * 11. - fw * 22.;
  float3 hh = cross(pos, v); float h2 = dot(hh, hh);
  float3 a1 = float3(0.); float3 a2 = float3(0.); float3 a3 = float3(0.); float3 v1 = v; float3 v2 = v; float3 v3 = v;
  float hits = 0.; float z1 = 0.; float z2 = 0.; float cap = 0.;
  for (int i = 0; i < 64; i++) {
    float r = length(pos);
    if (r < 1.02) { cap = 1.; break; }
    if (r > 12.5) break;
    float dt = clamp(.14 * r, .06, 1.) * (r < 4. ? .82 : 1.);
    v += -1.5 * h2 * pos / pow(r, 5.) * dt;
    float3 np = pos + v * dt;
    float rr = length(np.xz);
    // the thin haze above the disk
    float hz = exp(-abs(np.y) * 5.5) * smoothstep(2.2, 3.4, rr) * (1. - smoothstep(uOut * .55, uOut, rr)) * dt * 3.2 / rr;
    if (hits < .5) z1 += hz; else z2 += hz;
    if (pos.y * np.y < 0.) {
      float3 h = mix(pos, np, pos.y / (pos.y - np.y)); float r0 = length(h.xz);
      if (r0 > 2.35 && r0 < uOut) { hits += 1.; if (hits < 1.5) { a1 = h; v1 = v; } else if (hits < 2.5) { a2 = h; v2 = v; } else if (hits < 3.5) { a3 = h; v3 = v; } }
    }
    pos = np;
  }
  float b = length(q); float pq = 5.2 / (uShadow * min(uSize.x, uSize.y));   // one pixel, in the units of q
  cap = 1. - smoothstep(2.54, 2.62, b);
  float3 col = uMid * z1 * .055 * (1. - .7 * cap); float tr = 1.; float rt = 1.;
  // Rays that all but circle the hole land anywhere at all: the photon ring stands for them.
  float calm = smoothstep(2.64, 2.76, b);
  float far = uArcs > .5 ? 0. : 1.;   // arms seen the second time round are too fine to draw
  if (hits > .5) {
    // Seen straight: the near half below the middle and the far half above it. Anything else was bent round and is squeezed together.
    float ra = length(a1.xz); float seen = a1.z * q.y < 0. ? 1. : 0.;
    float fp = seen > .5 ? pq * (abs(a1.x) + abs(a1.z) / max(abs(normalize(v1).y), .08)) / ra : pq * (3. + 2.2 * max(ra - 2.6, 0.));
    float4 d = diskAt(a1, v1, t, fp) * (a1.z < 0. && q.y > 0. && ra < length(float2(q.x, q.y / si)) ? mix(calm, 1., smoothstep(0., .6, q.y)) : seen > .5 ? calm : calm * far); col += d.rgb; tr = 1. - d.a; if (a1.z < 0.) rt = tr; col += (1. - .7 * cap) * tr * uMid * z2 * .055; }
  if (hits > 1.5) { float4 d = diskAt(a2, v2, t, pq * (3. + 2.2 * max(length(a2.xz) - 2.6, 0.))) * far * calm; col += tr * d.rgb; tr *= 1. - d.a; }
  if (hits > 2.5 && b > 2.72 && uArcs < .5) { float4 d = diskAt(a3, v3, t, 1.) * calm; col += tr * d.rgb; tr *= 1. - d.a; }
  // The photon ring: light that went round before it reached us.
  float side = .62 - .38 * q.x / max(b, .01) * uBeam;
  float ring = exp(-sq((b - 2.61) / .050)) + .10 * exp(-sq((b - 2.66) / .14));
  col += rt * mix(uHot, float3(1.), .4) * ring * side * 1.9;
  return float4(col, max(1. - tr, cap));
}
// A mended run: gold dust round the disk, drifting in its plane; the hole hides what passes behind it.
float3 mendHole(float3 c, float2 p, float R, float t) {
  float2 s = dust(p, R - .10, .22, uTilt, sin(uInc), uShadow * 1.04, t);
  // Brighter than it looks here: finish() dims bright light, and everything near the edge of the box.
  return c + float3(1., .84, .48) * (min(s.x, 1.) * 2.4 + s.y * .42) / (1. - .9 * smoothstep(.64, .99, length(p)));
}
// The flawless form of a black hole. The disk keeps its own colour; the light that hugs the shadow splits into a fine, soft
// rainbow, and one small white star burns in the middle.
float3 flawHole(float3 c, float2 p, float t) {
  if (uFlaw < .5) return c; if (uFlaw > 1.5) return mendHole(c, p, max(uOut * uShadow / 2.6 * .95, .62), t); float b = length(p) / uShadow; float an = atan(p.y, p.x) / TAU;
  float3 f = film(an + b * 1.6 - t * .035); f = mix(f, float3(1.), .14); float glim = .80 + .20 * sin(an * TAU * 2. + t * .9);
  c = mix(c, f * 1.5, exp(-sq((b - 1.02) / .034)) * .85); c += f * (.42 * exp(-sq((b - 1.085) / .040)) + .16 * exp(-max(b - 1.02, 0.) * 7.) * step(1.02, b)) * glim;
  float s = .40 * (.95 + .05 * sin(t * 1.7)); return c + float3(1.) * (glint(p, uShadow * s) * 2.0 + .32 * exp(-b * b * 16.));
}
"""

    private const val RING = """
// The ring of today's steps: strands of light woven into a cord, streaming round the star towards a comet that marks how far
// you have walked. Drawn twice: the far half behind the star, the near half in front of it.
uniform float3 uRing;   // rx, ry (pixels), tilt (radians)
uniform float2 uWalk;   // how far round (0..1), laps already done
uniform float uFront;
uniform float uGoal;    // 0..1, a flash that runs once round when the goal is met
uniform float uTon;     // 1 around TON 618: more strands, wider weave, glints
uniform float3 uTint;
float4 main(float2 xy) {
  float t = uTime; float rx = uRing.x; float ry = uRing.y; float px = rx / 172.;     // one design pixel (dp)
  float2 q = rot(xy - .5 * uSize, -uRing.z); float2 e = float2(q.x / rx, q.y / ry); float rho = length(e); if (abs(rho - 1.) > .75) return float4(0.);
  float th = atan(e.y, e.x); float turn = fract((th + 3.14159265) / TAU);             // 0 at the left end, clockwise
  float side = smoothstep(-.22, .22, sin(th)); float half_ = uFront > .5 ? side : 1. - side; if (half_ <= 0.) return float4(0.);   // the halves melt into each other at the ends
  // Distance to the ring line in dp: the ellipse equation over its gradient.
  float2 gr = float2(e.x / rx, e.y / ry) / max(rho, .001); float dist = (rho - 1.) / length(gr) / px;
  float depth = .5 + .5 * sin(th);                                                     // near side is closer: wider, brighter
  float zoom = mix(.62, 1.18, depth); float w = uWalk.x; float laps = uWalk.y;
  float behind = w - turn; float lit = smoothstep(-.0015, .0015, behind) * step(.0001, w); if (laps > .5 && lit < .5) { lit = .80; behind += 1.; }
  float tail = exp(-max(behind, 0.) * 2.4);                                           // brightest just behind the head
  float3 hot = mix(uTint, float3(1.), .72); float3 c = float3(0.);
  // The road not walked yet: faint dust, each grain catching the light in turn
  float gi = floor(turn * 260.); float gf = fract(turn * 260.) - .5; float gh = h11(gi); float tw = pow(.5 + .5 * sin(t * (.6 + gh) + gh * 40.), 3.);
  float ga = (gi + .5) / 260. * TAU - 3.14159265; float2 gp = float2(rx * cos(ga), ry * sin(ga)); float2 gn = normalize(float2(cos(ga) / rx, sin(ga) / ry)); float gd = length((q - gp) / px - gn * (gh - .5) * 8. * zoom); c += uTint * exp(-sq(gd / (.55 + .5 * gh))) * (.30 + .75 * tw) * (1. - .8 * lit);
  c += uTint * exp(-sq(dist / .9)) * .13 * (1. - lit);
  // The soft light round the cord. It fades out ahead of the comet along the road, not at an angle, so it never ends in a line.
  if (w > .0001) {
    float ha = w * TAU - 3.14159265; float2 tn = normalize(float2(-rx * sin(ha), ry * cos(ha))); float k = -dot(q - float2(rx * cos(ha), ry * sin(ha)), tn) / px;
    float b0 = w - turn; float b1 = laps > .5 && b0 < -.1 ? b0 + 1. : b0; float at = mix(smoothstep(-6., 34., k) * smoothstep(-.10, -.03, b1), 1., smoothstep(.06, .16, b1)); float tl = exp(-max(b1, 0.) * 2.4) * (1. - smoothstep(.74, .90, b1)) * at;
    float breath = exp(-abs(dist) / (9. * zoom)) * .20 + exp(-abs(dist) / (24. * zoom)) * .05; float st = laps > .5 ? 1. : at * smoothstep(0., .055 + abs(dist) * .002, turn); breath *= sq(max(0., 1. - sq(dist / 28.)));   // the glow is gone before the edge of the picture
    c += uTint * breath * (.6 + 1.8 * tl) * st * mix(.55, 1.15, depth);
  }
  if (lit > .01) {
    float2 round_ = float2(cos(th), sin(th)); float start = laps > .5 ? 1. : smoothstep(0., .055, turn);   // the first lap draws itself out of nothing
    float grow = smoothstep(0., .05, behind) * (.15 + .85 * start); float amp = (uTon > .5 ? 5.2 : 3.2) * zoom * (.35 + .65 * grow) * (.75 + .25 * sin(t * .5 + th * 2.));
    float n = uTon > .5 ? 5. : 3.; float s = 0.; float core = 0.; float3 sc = float3(0.);
    for (int i = 0; i < 6; i++) {
      float k = float(i); if (k < n + min(laps, 1.)) {
        float o = amp * (sin(th * (5. + k) + k * 2.4 - t * (.9 + .17 * k)) * .62 + sin(th * (11. + 2. * k) - t * 1.6 + k * 4.1) * .30);
        float d = abs(dist - o); float wd = (.42 + .16 * h11(k + 2.)) * zoom; float fl = .40 + 1.05 * sq(n3(float3(rot(round_, -t * (.27 + .045 * k)) * 9. + 20., k * 7.3)));
        float ln = exp(-sq(d / wd)) + .16 * exp(-d / (2.4 * zoom)); float3 tint = mix(uTint, hot, .25 + .65 * h11(k * 5.7)); sc += tint * ln * fl; } }
    c += sc * (.55 + 1.9 * tail) * lit * start * mix(.55, 1.15, depth);
    // Light running along the cord to the head
    for (int i = 0; i < 3; i++) { float f = fract(t * .16 + float(i) / 3.); float at = w * f; float da = (turn - at) * TAU * rx / px * mix(.35, 1., abs(sin(th))) ; c += hot * exp(-sq(dist / (1.5 * zoom))) * (da < 0. ? exp(da / 26.) : exp(-da / 2.)) * 1.25 * sin(f * 3.14159); }
    if (uTon > .5) for (int i = 0; i < 9; i++) { float k = float(i); float f = fract(h11(k + 3.) + t * .012); float at = (f * w - .5) * TAU; float2 sp = float2(rx * cos(at), ry * sin(at)); float2 nn = normalize(float2(cos(at) / rx, sin(at) / ry)); float off = sin(at * 5. + k * 2.1 - t) * 4.; float tk = pow(.5 + .5 * sin(t * (.9 + h11(k)) + k * 3.), 4.); c += hot * glint((q - sp - nn * off * px) / px, 9. * tk + .5) * tk * 1.1; }
  }
  if (uGoal > 0. && uGoal < 1.) { float d = abs(fract(turn - uGoal + .5) - .5); c += float3(1.) * exp(-d * 26.) * exp(-abs(dist) / 5.) * 2.2 * (1. - uGoal * .5); }
  half_ *= (1. - smoothstep(.40, .74, abs(rho - 1.))) * smoothstep(0., 12. * px, min(xy.x, uSize.x - xy.x)) * smoothstep(0., 12. * px, min(xy.y, uSize.y - xy.y));   // no edge to be seen
  return float4((1. - exp(-c * 1.2)) * half_, clamp(max(c.r, max(c.g, c.b)), 0., 1.) * half_);
}
"""

    private const val COMET = """
// The head of the ring and the little stars won by extra laps, in their own pass so no half of the ring can cut them.
uniform float3 uRing; uniform float2 uWalk; uniform float uFront; uniform float uGoal; uniform float uTon; uniform float3 uTint;
float2 at_(float turn) { float a = turn * TAU - 3.14159265; return float2(uRing.x * cos(a), uRing.y * sin(a)); }
float4 main(float2 xy) {
  float t = uTime; float px = uRing.x / 172.; float2 q = rot(xy - .5 * uSize, -uRing.z) / px; float w = uWalk.x; float3 hot = mix(uTint, float3(1.), .72); float3 c = float3(0.);
  if (uWalk.y + w <= 0.) return float4(0.);
  float2 h = at_(w) / px; bool near_ = sin(w * TAU - 3.14159265) > 0.; float2 d = q - h; float z = mix(.72, 1.15, .5 + .5 * sin(w * TAU - 3.14159265));
  if ((uFront > .5) == near_) { float2 g = rot(d, t * .25); float pu = .94 + .06 * sin(t * 2.7); c += float3(1.) * glint(d, 15. * z * pu) * 2.0 + hot * glint(g, 9. * z) * .7; float r = length(d) / z; c += float3(1.) * exp(-sq(r / 2.6)) * 1.6 + uTint * (.75 * exp(-r / 5.) + .20 * exp(-r / 16.)); }
  float2 e = float2(q.x / uRing.x, q.y / uRing.y) * px; if (abs(length(e) - 1.) > .5) return float4(c = 1. - exp(-c * 1.2), max(c.r, max(c.g, c.b)));
  // One small star for every lap, each weaving round the cord with a trail of its own
  for (int i = 0; i < 5; i++) { float k = float(i); if (k < uWalk.y) { float dir = mod(k, 2.) < .5 ? 1. : -1.; float best = 1e3; float ag = 0.; float2 pv = float2(0.);
    for (int j = 0; j < 16; j++) { float a = float(j) / 15.; float tn = fract(w - .035 * (k + 1.) - .20 * a); float an = tn * TAU - 3.14159265; float2 b = at_(tn) / px; float2 nn = normalize(float2(cos(an) / uRing.x, sin(an) / uRing.y)); b += nn * (7. + 2. * k) * sin(dir * (t * 1.1 - a * 5.) + k * 2.3) * z;
      if (j > 0 && (uFront > .5) == (sin(an) > 0.)) { float2 ab = b - pv; float u = clamp(dot(q - pv, ab) / max(dot(ab, ab), .001), 0., 1.); float dd = length(q - pv - ab * u); if (dd < best) { best = dd; ag = a; } }
      if (j == 0 && (uFront > .5) == (sin(an) > 0.)) c += float3(1.) * (glint(q - b, 7.5) * 1.6 + exp(-dot(q - b, q - b) / 3.)) + uTint * .5 * exp(-length(q - b) / 4.);
      pv = b; }
    c += (hot * exp(-sq(best / (.35 + .9 * (1. - ag)))) + uTint * .4 * exp(-best / 2.6)) * sq(1. - ag) * 1.1; } }
  c = 1. - exp(-c * 1.2); return float4(c, max(c.r, max(c.g, c.b)));
}
"""

    /** What the red, the yellow and the blue star have in common: a skin of hot gas and a soft light round it, never points. */
    private const val GAS = """
// Flat pools of hot gas with darker lanes between them. [k]: how many, [m]: how strong.
float3 cells(float3 c, float2 p, float R, float t, float k, float m, float3 cold, float3 warm) {
  float3 s = onBall(p, R, t * .06); float3 w = s * k + float3(4.2, 1.7 + t * .02, 2.4); w += .5 * float3(n3(w * 1.3 + 7.), n3(w * 1.3 + 19.), n3(w * 1.3 + 31.)); float h = n3(w * 1.25) * .72 + n3(w * 2.7 + 5.) * .28;
  c = mix(c, c * cold, (1. - smoothstep(.37, .43, h)) * m); c = mix(c, c * 1.03 + warm, smoothstep(.52, .58, h) * m); return mix(c, c * 1.02 + warm * .8, smoothstep(.62, .67, h) * m);
}
// The corona as it is seen in a total eclipse: soft streamers of light, never points. [reach]: how far they go at this angle.
// x: how bright, y: how far out along the streamer.
float2 corona(float2 p, float d, float R, float reach, float k, float t, float out_) {
  float2 e = p / max(d, .001); float s = n3(float3(e * k, t * .10 - d * out_)) * .62 + n3(float3(e * k * 2.4, t * .14 + 4. - d * out_ * 1.6)) * .38; float x = max(d - R, 0.) / (reach * (.45 + 1.1 * s)); return float2(exp(-x * 1.35) * (.30 + .85 * s), x);
}
"""

    private const val S00 = """
float4 main(float2 xy) {
  float2 p = toUnit(xy); float t = uTime; float d = length(p); float4 b = float4(0.); b.rgb += glow(float3(.95, .52, .22), d, .10, 3.6) * .42;
  float2 q = rot(p, .30); float2 g = float2(q.x, q.y / .34); float r = length(g);
  // Two soft beams from the poles
  for (int i = 0; i < 2; i++) { float s = i == 0 ? 1. : -1.; float2 u = float2(q.x, -q.y * s); float k = u.y / .92; float w = .018 + .11 * k; b.rgb += float3(1., .80, .56) * (k > 0. ? (1. - smoothstep(w * .35, w, abs(u.x))) * (1. - smoothstep(.2, 1., k)) * .34 : 0.); }
  // The disk: flat rings of dust, the far half behind the young star and the near half in front of it
  for (int side = 0; side < 2; side++) {
    float hf = side == 0 ? step(q.y, 0.) : step(0., q.y);
    for (int i = 0; i < 4; i++) { float k = float(i); float R = .74 - .145 * k; float a = (disc(r, R) - disc(r, R - .105)) * hf; b = over(b, mix(float3(.50, .25, .13), float3(1., .74, .42), k / 3.) * (.90 + .16 * cos(angle(g) + .9 - t * (.10 + .05 * k))), a * (.74 + .06 * k)); b = over(b, float3(1., .84, .58), line(r - R + .008, .0055) * hf * .55); }
    for (int i = 0; i < 4; i++) { float k = float(i); float an = t * (.55 - .09 * k) + k * 1.9; float R = .69 - .145 * k; float2 m = float2(cos(an), sin(an) * .34) * R; b = over(b, float3(1., .93, .74), disc(length(q - m), .026 - .003 * k) * hf); }
    if (side == 0) { b = ball(b, p, .165, float3(1., .96, .82), float3(1., .66, .28), float3(.78, .30, .10)); b.rgb += float3(1., .85, .6) * exp(-d * d * 90.) * .7; b = flawless(b, p, .165, t); }
  }
  b.rgb += glow(float3(1., .66, .32), d, .16, 11.) * .22 * (1. - disc(d, .165));
  return shine(b, p);
}
"""

    private const val S01 = """
float4 main(float2 xy) {
  float2 p = toUnit(xy); float t = uTime; float d = length(p); float R = .58; float4 b = float4(0.); b.rgb += glow(float3(.62, .20, .24), d, R, 7.) * .50;
  b = ball(b, p, R, float3(1., .74, .60), float3(.76, .37, .33), float3(.26, .08, .14)); float body = disc(d, R);
  // Clean bands of cloud, bent round the ball and drifting at their own speeds
  float2 q = rot(p, .16) / R; float z = sqrt(max(0., 1. - dot(q, q))); float lon = atan(q.x, z + .001);
  for (int i = 0; i < 5; i++) { float k = float(i); float y0 = -.66 + .33 * k; float dir = mod(k, 2.) < .5 ? 1. : -1.; float y = q.y - y0 - .038 * sin(lon * 2.6 + t * .22 * dir + k * 2.1) - .015 * sin(lon * 6. - t * .3 * dir + k); float h = .070 + .030 * h11(k + 3.); float a = 1. - smoothstep(h - .012, h + .012, abs(y));
    float3 tone = mod(k, 2.) < .5 ? float3(.40, .13, .17) : float3(1., .66, .50); b = over(b, tone * (.35 + .75 * z), a * body * (mod(k, 2.) < .5 ? .62 : .42)); b = over(b, float3(1., .80, .64) * (.3 + .7 * z), (1. - smoothstep(.004, .016, abs(y + h))) * body * .35); }
  // One long-lived storm
  float sx = lon - (mod(t * .16 + 2.2, 4.4) - 2.2); float2 st = float2(sx / .26, (q.y - .335) / .095); float sd = length(st); b = over(b, float3(.92, .46, .34) * (.4 + .7 * z), (1. - smoothstep(.92, 1.04, sd)) * body * .85); b = over(b, float3(1., .80, .62) * (.3 + .7 * z), line((sd - .66) * .1, .006) * body * .7);
  float2 hl = q - float2(-.36, -.50); b.rgb += float3(1., .86, .76) * .20 * exp(-dot(hl, hl) * 7.) * body;
  b = over(b, float3(1., .66, .55), arc(p, R + .055, -2.15 + .10 * sin(t * .3), .52, .0065) * .60); b = over(b, float3(1., .66, .55), arc(p, R + .055, 1.05, .20, .0065) * .35);
  b = flawless(b, p, R, t); return shine(b, p);
}
"""

    private const val S02 = GAS + """
float4 main(float2 xy) {
  float2 p = toUnit(xy); float t = uTime; float d = length(p); float R = .46; float4 b = float4(0.); b.rgb += glow(float3(1., .20, .10), d, R, 4.6) * .40;
  float2 k = corona(p, d, R, .13, 2.6, t, 0.); b.rgb += mix(float3(1., .46, .24), float3(.86, .10, .07), clamp(k.y * .5, 0., 1.)) * k.x * .85;
  // A small star with a temper: now and then an arch of gas rises from its edge and sinks again
  for (int i = 0; i < 2; i++) { float f = float(i); float at = t * .05 + f * .5 + .3; float u = fract(at); float a = f * 2.9 - .62 + floor(at) * 2.4; float v = smoothstep(0., .2, u) * (1. - smoothstep(.75, 1., u)); float2 q = rot(p, -a) - float2(R - .02, 0.); float hi = .05 + .17 * sin(u * 3.1416); float r = length(float2(q.x / hi, q.y / .105)); float w = abs(r - 1.) * min(hi, .105);
    b.rgb += (float3(1., .62, .38) * exp(-sq(w / .0085)) + float3(1., .26, .12) * exp(-w / .030) * .45) * v * step(0., q.x) * (.65 + .35 * sin(q.y * 40. - t * 1.6)); }
  b = ball(b, p, R, float3(1., .74, .52), float3(.96, .27, .13), float3(.44, .04, .05)); float body = disc(d, R - .004);
  b.rgb = mix(b.rgb, cells(b.rgb, p, R, t, 4.4, .26, float3(.80, .52, .54), float3(.07, .04, .02)), body);
  for (int i = 0; i < 2; i++) { float f = float(i); float lo = mod(t * .10 + f * 1.7 + 1.4, 3.8) - 1.9; float la = f < .5 ? .34 : -.30; float2 c = float2(sin(lo) * cos(la), sin(la)) * R; float g = max(cos(lo), 0.); float2 e = p - c; e.x /= max(g, .12); float q = length(e); float r = .046 - .014 * f; float on = body * smoothstep(.05, .4, g); b = over(b, float3(.62, .10, .07), (1. - smoothstep(r * .9, r * 1.7, q)) * on * .60); b = over(b, float3(.30, .02, .03), (1. - smoothstep(r * .45, r, q)) * on * .75); }
  b = flawless(b, p, R, t); return shine(b, p);
}
"""

    private const val S03 = GAS + """
float4 main(float2 xy) {
  float2 p = toUnit(xy); float t = uTime; float d = length(p); float R = .47; float4 b = float4(0.); b.rgb += glow(float3(1., .62, .14), d, R, 4.2) * .44;
  float2 e = rot(p / max(d, .001), .25); float2 k = corona(p, d, R, mix(.10, .25, sq(e.x)), 3.2, t, 0.); b.rgb += mix(float3(1., .84, .46), float3(1., .52, .10), clamp(k.y * .6, 0., 1.)) * k.x * .95;
  // A small world going round it
  float o = t * .5; float2 m = rot(float2(cos(o) * .83, sin(o) * .25), -.20); float hide = sin(o) < 0. ? 1. - disc(d, R + .01) : 1.; float2 oq = rot(p, .20); float od = (length(oq / float2(.83, .25)) - 1.) * .25;
  b = ball(b, p, R, float3(1., .98, .82), float3(1., .77, .22), float3(.88, .42, .05)); float body = disc(d, R - .004);
  b.rgb = mix(b.rgb, cells(b.rgb, p, R, t, 4.2, .34, float3(.98, .86, .64), float3(.02, .06, .11)), body);
  b = over(b, float3(1., .97, .80), arc(p, R - .045, -2.20, .42, .009) * .55);
  b = over(b, float3(1., .90, .64), line(od, .0035) * (oq.y < 0. ? 1. - disc(d, R) : 1.) * .30); float md = length(p - m); b = over(b, mix(float3(.30, .55, .95), float3(.80, .93, 1.), smoothstep(.02, -.03, dot(p - m, float2(.6, .7)))), disc(md, .036) * hide);
  b = flawless(b, p, R, t); return shine(b, p);
}
"""

    private const val S04 = GAS + """
float4 main(float2 xy) {
  float2 p = toUnit(xy); float t = uTime; float d = length(p); float R = .46; float4 b = float4(0.); b.rgb += glow(float3(.14, .42, 1.), d, R, 3.6) * .52;
  // A wind so strong that the star blows its own skin away: long streamers that run outwards
  float2 k = corona(p, d, R, .24, 4.6, t * 2., -t * .0 + 1.6); float run = n3(float3(p / max(d, .001) * 6., d * 7. - t * .8)); b.rgb += mix(float3(.80, .94, 1.), float3(.18, .48, 1.), clamp(k.y * .7, 0., 1.)) * k.x * (.55 + .75 * run) * 1.05;
  for (int i = 0; i < 9; i++) { float f = float(i); float u = fract(h11(f + 2.) + t * (.05 + .03 * h11(f + 6.))); float a = f * 2.4; b.rgb += float3(.80, .93, 1.) * disc(length(p - (R + .02 + .42 * u) * float2(cos(a), sin(a))), .0045 + .005 * h11(f + 9.)) * sin(3.1416 * u); }
  b = ball(b, p, R, float3(.97, .99, 1.), float3(.26, .60, 1.), float3(.06, .18, .74)); float body = disc(d, R - .004);
  b.rgb = mix(b.rgb, cells(b.rgb, p, R, t * 1.6, 3.4, .30, float3(.70, .84, .98), float3(.08, .07, .02)), body);
  float2 h = p - float2(-.16, -.19); b = over(b, float3(1.), cross_(h, .30 + .03 * sin(t * 1.3), .010) * .85); b.rgb += float3(.8, .92, 1.) * .35 * exp(-dot(h, h) * 90.);
  b = flawless(b, p, R, t); return shine(b, p);
}
"""

    private const val S05 = """
float4 main(float2 xy) {
  float2 p = toUnit(xy); float t = uTime; float d = length(p); float an = angle(p); float R = .57; float4 b = float4(0.); b.rgb += glow(float3(1., .14, .05), d, R, 4.6) * .36;
  // Air so thin and wide that it trails off in veils, one inside the other
  for (int i = 0; i < 3; i++) { float k = float(i); float r = R + .270 - .090 * k + .010 * sin(t * (.35 + .08 * k) + k * 2.1); float2 q = p - .018 * float2(cos(t * .13 + k * 2.), sin(t * .17 + k * 2.));
    float e = length(q); b = over(b, mix(float3(.42, .03, .06), float3(.95, .16, .06), k * .5), disc(e, r) * (.10 + .16 * smoothstep(R * .9, r, e)) * (1. + .35 * k)); }
  b = ball(b, p, R, float3(1., .58, .36), float3(.90, .17, .08), float3(.36, .02, .07)); float body = disc(d, R - .004);
  // A handful of enormous cells: hot gas welling up in broad flat pools with dark lanes between them
  float3 s = onBall(p, R, t * .045); float3 w = s * 1.25 + float3(4.2, 1.7 + t * .018, 2.4); w += .55 * float3(n3(w * 1.3 + 7.), n3(w * 1.3 + 19.), n3(w * 1.3 + 31.)); float h = n3(w * 1.25) * .72 + n3(w * 2.7 + 5.) * .28;
  float3 c = b.rgb; c = mix(c, c * float3(.72, .42, .55) + float3(.02, 0., .02), (1. - smoothstep(.37, .43, h)) * .75); c = mix(c, c * 1.04 + float3(.10, .060, .015), smoothstep(.50, .56, h) * .85); c = mix(c, c * 1.02 + float3(.06, .080, .030), smoothstep(.60, .66, h) * .80); b.rgb = mix(b.rgb, c, body);
  b = over(b, float3(1., .62, .42), arc(p, R - .035, -2.2, .50, .009) * .55);
  // Dust drifting away from it
  for (int i = 0; i < 9; i++) { float k = float(i); float u = fract(h11(k + 2.) + t * .012); float a = k * 2.4 + t * .02; b.rgb += float3(1., .46, .24) * disc(length(p - (R + .05 + .33 * u) * float2(cos(a), sin(a))), .0055 + .006 * h11(k + 9.)) * sin(3.1416 * u) * .9; }
  b = flawless(b, p, R, t); return shine(b, p);
}
"""

    private const val S06 = """
// A supernova: a nebula bursting out of a white heart, warm inside and cold at its edge.
// Gas thrown out of the middle. The noise is read along the direction and the logarithm of the distance, so it streams outwards for ever and keeps its shape.
float2 burst(float2 p, float d, float t) {
  float2 u = p / max(d, .001); float z = log(max(d, .02)) * 1.35 - t * .050; float w = fbm3(float3(u * 1.9, z * 1.5 + 3.)) - .45;
  float2 v = rot(u, w * 1.5); float a = fbm(float3(v * 1.65, z * 1.9 + w * 1.7)); float b = n3(float3(v * 4.6, z * 4.6 + a * 2.6 + 9.));
  return float2(a, 1. - abs(2. * b - 1.));
}
float4 main(float2 xy) {
  float2 p = toUnit(xy); float t = uTime; float d = length(p); float an = angle(p); float4 b = float4(0.);
  float2 g = burst(p, d, t); float n = smoothstep(.26, .70, g.x); float R = .46 + .44 * n;
  float den = 1. - smoothstep(R * .70, R * 1.06, d); float k = d / .86;
  float3 c = mix(float3(1., .84, .56), float3(1., .42, .46), smoothstep(.12, .34, k)); c = mix(c, float3(.88, .20, .72), smoothstep(.30, .52, k)); c = mix(c, float3(.42, .16, .88), smoothstep(.48, .74, k)); c = mix(c, float3(.12, .48, .98), smoothstep(.72, 1., k));
  c *= mix(.92, .40, smoothstep(.12, .55, k)) + .80 * smoothstep(.10, .95, n); float rim = smoothstep(R * .60, R * .92, d) * den; c += c * rim * 1.1 + float3(1., .78, .90) * pow(g.y, 5.) * .24 * smoothstep(.16, .36, d) * (1. - k * .7);
  b.rgb += glow(float3(.46, .16, .84), d, .46, 4.2) * .30; b = over(b, c, den * (.72 + .28 * n));
  b = over(b, float3(1., .93, .84), exp(-d * d * 60.) * .96); b.rgb += float3(1., .66, .56) * .42 * exp(-d * d * 15.); b = over(b, float3(1.), disc(d, .070)); b = over(b, float3(1., .97, .95), cross_(p, .58, .010) * .9);
  { float q0 = mod(floor(an * 13. / TAU), 13.); float f = fract(t * .06 + h11(q0 + 2.)); float a = (q0 + .5) * TAU / 13. + .12 * sin(q0 * 9.); float2 q = p - mix(.44, .97, f) * float2(cos(a), sin(a)); b = over(b, float3(1., .92, .98), glint(q, .040 - .018 * f) * smoothstep(0., .12, f) * (1. - smoothstep(.7, 1., f))); }
  b = flawless(b, p, .84, t); return shine(b, p);
}
"""

    private const val S07 = """
float4 main(float2 xy) {
  float2 p = toUnit(xy); float t = uTime; float d = length(p); float R = .20; float4 b = float4(0.); b.rgb += glow(float3(.56, .70, 1.), d, R, 3.8) * .46;
  // The shell it once wore, now two pale hoops drifting away
  float2 q = rot(p, .52); 
  for (int side = 0; side < 2; side++) {
    float hf = side == 0 ? step(q.y, 0.) : step(0., q.y);
    float e1 = length(q / float2(.80, .50)); float e2 = length(q / float2(.66, .40)); float sh = .75 + .25 * cos(angle(q) - t * .4);
    if (side == 0) b = over(b, float3(.36, .48, .78), (disc(e1, 1.) - disc(e1, .86)) * .20);
    b = over(b, float3(.80, .88, 1.), line((e1 - 1.) * .5, .0060) * hf * sh * .85); b = over(b, float3(.70, .82, 1.), line((e2 - 1.) * .4, .0040) * hf * sh * .55);
    if (side == 0) { for (int i = 0; i < 4; i++) { float k = float(i); b.rgb += float3(.84, .92, 1.) * ray(p, k * TAU / 4. + .20, R - .02, (mod(k, 2.) < .5 ? .66 : .56) + .03 * sin(t + k), .040) * .95; b.rgb += float3(.7, .82, 1.) * ray(p, k * TAU / 4. + .98, R - .02, .40, .026) * .6; }
      b = ball(b, p, R, float3(1.), float3(.86, .92, 1.), float3(.46, .58, .92)); b.rgb += .5 * exp(-d * d * 70.); b = flawless(b, p, R, t); }
  }
  for (int i = 0; i < 3; i++) { float k = float(i); float a = t * .3 + k * 2.1; float2 m = float2(cos(a) * .80, sin(a) * .50); b = over(b, float3(1.), disc(length(q - m), .016)); }
  return shine(b, p);
}
"""

    private const val S08 = """
float4 main(float2 xy) {
  float2 p = toUnit(xy); float t = uTime; float d = length(p); float R = .215; float4 b = float4(0.); b.rgb += glow(float3(.10, .50, .92), d, R, 3.4) * .46; float2 q = rot(p, -.42);
  // Its field: three clean loops on each side of the axis
  for (int i = 0; i < 3; i++) { float k = float(i); float w = .20 + .13 * k; float h = .24 + .17 * k; float e = length(float2(abs(q.x) - w, q.y) / float2(w, h)); float wave = .55 + .45 * sin(t * 1.6 - k * 1.3); b = over(b, float3(.30, .78, 1.), line((e - 1.) * w, .0055) * (.40 + .45 * wave) * (1. - disc(d, R))); }
  // The two beams, sweeping with each turn; a pulse of light runs out along them
  float sw = .10 * sin(t * 1.4); float2 v = rot(q, sw);
  for (int i = 0; i < 2; i++) { float s = i == 0 ? 1. : -1.; float k = -v.y * s; float w = .014 + .085 * k; float a = k > 0. ? (1. - smoothstep(w - px(), w + px(), abs(v.x))) * (1. - smoothstep(.25, .97, k)) : 0.; b = over(b, float3(.62, .90, 1.), a * .62); b = over(b, float3(1.), (k > 0. ? (1. - smoothstep(w * .30, w * .30 + px(), abs(v.x))) * (1. - smoothstep(.2, .95, k)) : 0.) * .85);
    float f = fract(t * .8); b.rgb += float3(.8, .95, 1.) * exp(-sq((k - f) / .05)) * a * 1.2; }
  b = ball(b, p, R, float3(1.), float3(.40, .76, 1.), float3(.06, .28, .82)); b = over(b, float3(1.), disc(d, .095)); b.rgb += float3(.8, .94, 1.) * .55 * exp(-d * d * 60.);
  b = flawless(b, p, R, t); return shine(b, p);
}
"""

    private const val S09 = """
// The moment of collapse: no disk yet. What is left of the star winds inwards in four bright arms, seen well from above.
float4 main(float2 xy) {
  float2 p = toUnit(xy); float t = uTime; float d = length(p); float sh = uShadow; float2 q = rot(p, uTilt); float2 g = float2(q.x, q.y / sin(uInc)); float r = length(g); float an = atan(g.y, g.x);
  float3 pink = float3(1., .34, .72); float3 rose = float3(1., .72, .86); float3 c = float3(0.); float a = 0.;
  float u = clamp((r - .20) / .72, 0., 1.); float wind = 3.1 * log(max(r, .05)); float fade = smoothstep(.17, .27, r) * (1. - smoothstep(.70, .97, r));
  // Broad soft arms, and a fine bright thread along the crest of each one
  float ph = (an - wind + t * .55) / TAU * 4.; float w = abs(fract(ph) - .5) * 2.; float arm = pow(1. - w, 2.4); float3 tone = mix(rose, mix(pink, uMid, smoothstep(.35, .95, u)), smoothstep(0., .45, u));
  c += tone * arm * fade * (.75 + .55 * (1. - u)); float th = exp(-sq(w * r / .040)); c += mix(float3(1.), rose, u) * th * fade * (1.2 - .6 * u);
  float ph2 = (an - wind * 1.05 + t * .40) / TAU * 4. + .5; float w2 = abs(fract(ph2) - .5) * 2.; c += uMid * exp(-sq(w2 * r / .022)) * fade * .45;
  // Pieces of the star running down the arms, faster as they fall
  for (int i = 0; i < 16; i++) { float k = float(i); float f = fract(t * .10 + h11(k + 1.)); float rr = mix(.94, .20, pow(f, 1.5)); float an0 = 3.1 * log(rr) - t * .55 + floor(mod(k, 4.)) * TAU / 4. + .5 * TAU / 4.; float2 m = float2(cos(an0), sin(an0) * sin(uInc)) * rr; float s = (.010 + .016 * h11(k + 5.)); float dd = length(q - m); c += float3(1., .92, .96) * (1. - smoothstep(s * .6, s, dd)) * smoothstep(0., .12, f) * 1.4 + pink * .5 * exp(-dd / s * .8) * smoothstep(0., .12, f); }
  c += mix(pink, uMid, .4) * .32 * exp(-max(d - sh, 0.) * 4.6);
  float cap = 1. - smoothstep(sh * .985, sh * 1.015, d); c *= 1. - cap; a = cap;
  float b = d / sh; c += float3(1., .90, .97) * (exp(-sq((b - 1.03) / .045)) * 1.8 + .45 * exp(-max(b - 1.03, 0.) * 7.) * step(1.03, b));
  c = uFlaw > 1.5 ? mendHole(c, p, uShadow * 1.62 + .10, t) : flawHole(c, p, t); return finish(c, a, p);
}
"""

    private const val S10 = """
// V723 Mon: small, quiet and close by. Seven arms of cool gas, no two alike, wind into it.
float4 main(float2 xy) {
  float2 p = toUnit(xy); float t = uTime; float4 h = hole(p, t); float3 c = h.rgb; float a = h.a; float d = length(p);
  c += uMid * .20 * exp(-max(d - uShadow, 0.) * 4.2) * (1. - a);
  c = flawHole(c, p, t); return finish(c, a, p);
}
"""

    private const val S11 = """
float4 main(float2 xy) {
  float2 p = toUnit(xy); float t = uTime; float4 h = hole(p, t); float3 c = h.rgb; float a = h.a; float2 q = rot(p, uTilt);
  // Three hot knots riding the ring, as the telescope saw them, each throwing a flare
  for (int i = 0; i < 3; i++) { float k = float(i); float an = k * TAU / 3. + .5 + t * .42; float2 w = float2(cos(an), sin(an) * .86) * uShadow * 1.34; float pu = .65 + .35 * sin(t * 1.3 + k * 2.1); float2 d = q - w; c += (uHot * exp(-dot(d, d) / .0050) * 1.0 + uMid * exp(-dot(d, d) / .030) * .55) * pu; }
  float r = length(p); float wisps = fbm(float3(rot(p / max(r, .01), t * .1) * 2.4, r * 5. - t * .3)); c += uMid * .55 * smoothstep(.42, .85, wisps) * exp(-sq((r - .50) / .22)) * (1. - a);
  c += uMid * .20 * exp(-r * 2.8);
  c = flawHole(c, p, t);
  return finish(c, a, p);
}
"""

    private const val S12 = """
float4 main(float2 xy) {
  float2 p = toUnit(xy); float t = uTime; float4 h = hole(p, t); float3 c = h.rgb; float a = h.a; float2 q = rot(p, uTilt);
  // The jet: a braided beam of plasma from each pole, the near one far brighter
  for (int i = 0; i < 2; i++) {
    float s = i == 0 ? -1. : 1.; float y = q.y * s; float amp = i == 0 ? 1. : .22; if (y > .02) {
      float w = .020 + .085 * y; float br = 0.; for (int j = 0; j < 3; j++) { float o = w * .45 * sin(y * 7. - t * 2.0 + float(j) * 2.09); br += exp(-sq((q.x - o) / (.014 + .040 * y))); }
      float body = exp(-sq(q.x / (w * 1.25))); float kn = .55 + .75 * n3(float3(y * 11. - t * 1.7, q.x * 9., 2.)); float cov = smoothstep(uShadow * .75, uShadow * 1.15, y);
      c += (mix(uMid, uHot, .55) * br * .45 + uMid * body * .95) * kn * amp * exp(-y * 1.35) * cov; } }
  c += uMid * .15 * exp(-length(p) * 3.);
  c = flawHole(c, p, t);
  return finish(c, a, p);
}
"""

    private const val S13 = """
float4 main(float2 xy) {
  float2 p = toUnit(xy); float t = uTime;
  float4 h = hole(p, t);
  float3 c = h.rgb; float a = h.a; float2 q = rot(p, uTilt); float d = length(p);
  // Wide bloom, stretched along the disk
  c += uMid * (.10 * exp(-d * 3.2) + .15 * exp(-abs(q.y) * 15.) * exp(-abs(q.x) * 2.6)) * (1. - h.a * .7);
  // Dust being drawn in along a spiral, outside the disk
  float2 g = float2(q.x, q.y / max(sin(uInc), .2)); float gr = length(g); float sp = fbm3(float3(rot(g / max(gr, .01), 3.2 * log(gr + .05) + t * .12) * 2.2, gr * 7. + t * .25));
  c += uMid * .20 * smoothstep(.52, .86, sp) * smoothstep(.55, .80, gr) * smoothstep(1.5, .9, gr) * (1. - h.a);
  c = flawHole(c, p, t);
  return finish(c, a, p);
}
"""

    private val STARS = listOf(S00, S01, S02, S03, S04, S05, S06, S07, S08, S09, S10, S11, S12, S13)
}
