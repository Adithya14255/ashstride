package com.ashstride.app.ui.components

/**
 * The stars, the steps ring and its comet as AGSL programs (Android 13+). Kept as plain text so the same source can be drawn
 * on a desktop for a preview. Two rules learnt the hard way: a loop may not hold another loop with many steps ("program is too
 * large"), and `pow(x, 2.)` of a negative number is not a number, so squares go through `sq()`.
 */
internal object StarShaders {
    fun star(index: Int): String = COMMON + (if (index >= 9) HOLE else if (index in 2..5) SURFACE else "") + STARS[index]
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
// white star burns at the very middle. [a] is how solid the body is here, [c] its colour so far.
float3 gem(float3 c, float2 p, float r, float a, float t) {
  float d = length(p) / r; float an = atan(p.y, p.x); float in_ = 1. - smoothstep(.985, 1.005, d);
  float3 f = mix(film(an / TAU * 2. + d * .9 - t * .06), float3(1.), .22);
  c *= mix(1., (.26 + .58 * pow(min(d, 1.), 2.4)), a); c = mix(c, c * c * 1.5, a * .35 * (1. - min(d, 1.)));                                  // the glass deepens inwards
  c += in_ * f * (.95 * pow(min(d, 1.), 13.) + .05 * pow(min(d, 1.), 4.));             // the film, gathered at the rim
  float2 hl = p / r - float2(-.30, -.62); hl = rot(hl, .46); c += in_ * float3(1.) * .50 * exp(-sq(hl.x / .30) - sq(hl.y / .075)); // light on the glass
  float br = .93 + .07 * sin(t * 1.7);
  c += float3(1., .98, .95) * (glint(p, r * .60 * br) * 2.2 + 1.2 * exp(-d * d * 60.) + .34 * exp(-d * d * 9.));
  return c;
}
"""

    private const val SURFACE = """
// A burning ball: boiling cells, dark spots, a ragged corona and arches of fire on its edge.
float ridges(float3 p) { float a = .5; float s = 0.; for (int i = 0; i < 4; i++) { s += a * (1. - abs(2. * n3(p) - 1.)); p = p * 2.1 + 7.3; a *= .5; } return s; }
float4 burn(float2 p, float t, float R, float cells, float spots, float corona, float3 dk, float3 md, float3 hi, float3 gl) {
  float d = length(p); float3 c = float3(0.); float a = 0.; float an = atan(p.y, p.x); float2 u = p / max(d, .001);
  float lump = 0.; float RR = R + lump;
  if (d < RR + .02) {
    float3 b = onBall(rot(p, .25), RR, t * .09); float z = sqrt(max(0., 1. - d * d / (RR * RR)));
    float3 w = b * cells; float f = fbm3(w * .5 + float3(0., t * .05, 0.)); float g = ridges(w + 1.5 * f + float3(0., 0., t * .12));
    float net = smoothstep(.52, .98, g); float big = fbm3(b * 1.7 + 4.);
    c = mix(dk, md, smoothstep(.18, .62, g)); c = mix(c, hi, net * .80 + .20 * big);
    float sp = smoothstep(.61, .70, fbm3(b * 2.3 + 11.)) * spots; float pen = smoothstep(.55, .63, fbm3(b * 2.3 + 11.)) * spots; c *= 1. - .45 * pen; c = mix(c, dk * .35, sp);
    float ac = smoothstep(.60, .78, fbm3(b * 2.8 + float3(2., 7., t * .04))); c += hi * ac * .85;
    c *= .26 + 1.55 * pow(z, .85); c += md * .22 * z * z; c += gl * pow(1. - z, 2.2) * .85; a = 1. - smoothstep(RR - .006, RR + .006, d); c *= a;
  }
  float o = max(d - R, 0.);
  float ray = fbm(float3(u * 2.6, o * 1.6 - t * .10)); float fine = fbm3(float3(u * 9., o * 3. - t * .22));
  float cor = exp(-o * (8.5 - 5.0 * ray)) * (.30 + 1.25 * ray * (.55 + .9 * fine)); c += gl * cor * corona * (1. - a) * sq(1. - smoothstep(R, .98, d));
  c += hi * exp(-o * 38.) * .75 * (1. - a);
  return float4(c, a);
}
// An arch of plasma standing on the edge at angle g.
float arch(float2 p, float R, float g, float w, float h, float t) {
  float2 q = rot(p, -g); q.x -= R * .985; float2 e = float2(q.x / h, q.y / w); float d = length(e); if (q.x < -.01) return 0.;
  float th = atan(e.x, e.y); float n = n3(float3(th * 5. - t * 1.3, d * 6., g * 9.));
  return (exp(-sq((d - 1.) / .13)) * (.35 + 1.1 * n) + .45 * exp(-sq((d - .68) / .09)) * n);
}
"""

    private const val HOLE = """
uniform float uInc;     // how far above the disk we look from
uniform float uTilt;
uniform float uShadow;  // radius of the shadow in half-box units
uniform float uOut;     // outer edge of the disk, in shadow radii of the hole itself
uniform float3 uHot; uniform float3 uMid; uniform float3 uDeep;
uniform float uBeam;
uniform float uSharp;
float streaks(float2 h, float r, float t) {
  float w = 2.6 * pow(r, -1.5);
  float P = 14.;
  float k = fract(t / P); float s = 0.;
  for (int i = 0; i < 2; i++) {
    float f = fract(k + .5 * float(i)); float2 q = rot(h, w * f * P + float(i) * 2.1) / r;
    float n = fbm3(float3(r * 3.4 + float(i) * 9., q * 2.6)); float fine = n3(float3(r * 15., q * 3.4 + 5.)); 
    s += (1. - abs(2. * f - 1.)) * (n * 1.15 + fine * .42);
  }
  return s;
}
float4 diskAt(float3 h, float3 v, float t) {
  float r0 = length(h.xz);
  float e = smoothstep(2.35, 2.9, r0) * (1. - smoothstep(uOut * .55, uOut, r0));
  float s = streaks(h.xz, r0, t);
  float T = pow(2.9 / r0, 1.35);
  float beta = .62 / sqrt(max(r0 - 1., .6));
  float dop = pow(1. / (1. + beta * dot(float3(-h.z, 0., h.x) / r0, normalize(v))), 3. * uBeam);
  float den = e * smoothstep(.30, .98, s + .34 * T);
  float br = T * dop * (.35 + 1.75 * pow(s, uSharp));
  float3 md = uFlaw > .5 ? mix(uMid, film(r0 * .16 - t * .03 + s * .25) * 1.05, .42) : uMid;
  float3 c = mix(uDeep, md, clamp(br * 1.25, 0., 1.)); c = mix(c, uHot, clamp((br - .85) * .55, 0., 1.));
  return float4(c * br / (1. + .22 * br) * den * 2.0, clamp(den * (.55 + .4 * T), 0., .96));
}
float4 hole(float2 p, float t) {
  float2 q = rot(p, uTilt); q *= 2.6 / uShadow;       // the shadow's edge sits at an impact of 2.6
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
  float b = length(q); cap = 1. - smoothstep(2.54, 2.62, b);
  float3 col = uMid * z1 * .055 * (1. - .7 * cap); float tr = 1.; float rt = 1.;
  if (hits > .5) { float4 d = diskAt(a1, v1, t); col += d.rgb; tr = 1. - d.a; if (a1.z < 0.) rt = tr; col += (1. - .7 * cap) * tr * uMid * z2 * .055; }
  if (hits > 1.5) { float4 d = diskAt(a2, v2, t); col += tr * d.rgb; tr *= 1. - d.a; }
  if (hits > 2.5 && b > 2.72) { float4 d = diskAt(a3, v3, t); col += tr * d.rgb; tr *= 1. - d.a; }
  // The photon ring: light that went round before it reached us.
  float side = .62 - .38 * q.x / max(b, .01) * uBeam;
  float ring = exp(-sq((b - 2.61) / .050)) + .10 * exp(-sq((b - 2.66) / .14));
  col += rt * mix(uHot, float3(1.), .4) * ring * side * 1.9;
  return float4(col, max(1. - tr, cap));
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
  if (lit > .01) {
    float2 round_ = float2(cos(th), sin(th)); float start = laps > .5 ? 1. : smoothstep(0., .055, turn);   // the first lap draws itself out of nothing
    float grow = smoothstep(0., .05, behind) * (.15 + .85 * start); float amp = (uTon > .5 ? 5.2 : 3.2) * zoom * (.35 + .65 * grow) * (.75 + .25 * sin(t * .5 + th * 2.));
    float n = uTon > .5 ? 5. : 3.; float s = 0.; float core = 0.; float3 sc = float3(0.);
    for (int i = 0; i < 6; i++) {
      float k = float(i); if (k < n + min(laps, 1.)) {
        float o = amp * (sin(th * (5. + k) + k * 2.4 - t * (.9 + .17 * k)) * .62 + sin(th * (11. + 2. * k) - t * 1.6 + k * 4.1) * .30);
        float d = abs(dist - o); float wd = (.42 + .16 * h11(k + 2.)) * zoom; float fl = .40 + 1.05 * sq(n3(float3(rot(round_, -t * (.27 + .045 * k)) * 9. + 20., k * 7.3)));
        float ln = exp(-sq(d / wd)) + .16 * exp(-d / (2.4 * zoom)); float3 tint = mix(uTint, hot, .25 + .65 * h11(k * 5.7)); sc += tint * ln * fl; } }
    float breath = exp(-abs(dist) / (9. * zoom)) * .20 + exp(-abs(dist) / (24. * zoom)) * .05;
    c += (sc * (.55 + 1.9 * tail) + uTint * breath * (.6 + 1.8 * tail) * smoothstep(0., .035, behind)) * lit * start * mix(.55, 1.15, depth);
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

    private const val S00 = """
float4 main(float2 xy) {
  float2 p = toUnit(xy) * .84; float t = uTime; float2 q = rot(p, .30); float d = length(p);
  // The cloud it is falling out of
  float2 sw = rot(p, 1.9 * exp(-d * 1.8) + t * .035); float3 w = float3(sw * 2.1, t * .035); float n = fbm(w + 1.6 * float3(fbm3(w + 3.), fbm3(w + 8.), 0.));
  float cloud = smoothstep(.36, .78, n) * (1. - smoothstep(.35, .98, d + (n - .5) * .5));
  float3 c = mix(float3(.12, .05, .16), float3(.95, .42, .16), smoothstep(.35, .75, n) * exp(-d * 1.3) * 1.5) * cloud * 1.15;
  float a = cloud * .55;
  // The turning disk of dust
  float2 g = float2(q.x, q.y / .30); float r = length(g); float ang = 2.6 * pow(max(r, .05), -1.) ; float2 u = rot(g / max(r, .01), ang * .35 + t * .35);
  float s = fbm(float3(u * 2.2, r * 9.)); float disk = smoothstep(.10, .16, r) * (1. - smoothstep(.45, .72, r)) * smoothstep(.22, .70, s);
  float3 dc = mix(float3(1., .86, .58), float3(.80, .26, .10), smoothstep(.12, .52, r)); c = mix(c, dc * (.35 + 1.5 * s) * mix(1.6, .55, smoothstep(.12, .6, r)), disk * .92); a = max(a, disk);
  // Jets from the poles
  float y = abs(q.y); float jw = .018 + .10 * y; float knots = .5 + .7 * n3(float3(y * 9. - t * .9, q.x * 12., 1.)); float jet = exp(-sq(q.x / jw)) * exp(-y * 2.1) * smoothstep(.05, .16, y) * knots;
  c += mix(float3(.55, .72, 1.), float3(1., .85, .7), exp(-y * 4.)) * jet * 1.35;
  // The core, not yet lit
  float3 b = onBall(p, .125, t * .12); if (b.z > 0. || d < .125) { float k = fbm(b * 5.); c = mix(c, mix(float3(1., .55, .22), float3(1., .95, .8), k * 1.1) * 1.9, 1. - smoothstep(.115, .128, d)); a = max(a, 1. - smoothstep(.115, .128, d)); }
  c += float3(1., .62, .28) * (.75 * exp(-d * 9.) + .16 * exp(-d * 3.));
  if (uFlaw > .5) { c = mix(c, c.ggg * float3(1.05, 1., 1.02) + film(d * 1.2 - t * .04 + n) * .16 * cloud, .45); c = gem(c, p, .19, 1. - smoothstep(.115, .20, d), t); }
  return finish(c, a, p / .84);
}
"""

    private const val S01 = """
float4 main(float2 xy) {
  float2 p = toUnit(xy); float t = uTime; const float R = .60; float d = length(p); float3 c = float3(0.); float a = 0.;
  float2 q = rot(p, .22); 
  if (d < R + .02) {
    float3 b = onBall(q, R, t * .10); float z = sqrt(max(0., 1. - d * d / (R * R)));
    // Bands of cloud sheared by the wind, with storms rolled up between them
    float wr = fbm3(b * 3. + float3(0., 0., t * .03)); float y = b.y + .10 * (wr - .5); float curl = fbm(float3(b.x * 2.4, y * 9., b.z * 2.4) + wr * 1.6);
    float bands = .5 + .5 * sin(y * 17. + 2.2 * curl); float lane = smoothstep(.25, .85, bands * .65 + curl * .55);
    float3 st = b - normalize(float3(.35, .30, .88)); float sd = length(st * float3(1., 1.9, 1.)); float storm = exp(-sd * sd * 22.); lane = mix(lane, .5 + .5 * sin(sd * 46. - 5. * atan(st.y, st.x)), storm * .85);
    c = mix(float3(.07, .008, .02), float3(.55, .13, .07), lane); c = mix(c, float3(.95, .46, .24), smoothstep(.62, 1., lane) * .75);
    // Heat glowing up through the gaps
    c += float3(1., .22, .06) * pow(1. - lane, 3.) * .55 * (.8 + .2 * sin(t + b.x * 5.));
    c *= .03 + 1.45 * pow(z, 1.25); c += float3(1., .45, .30) * pow(1. - z, 4.) * .55; a = 1. - smoothstep(R - .006, R + .006, d); c *= a;
  }
  c += float3(.78, .22, .20) * .50 * exp(-max(d - R, 0.) * 7.5) * (1. - a);
  if (uFlaw > .5) { c = gem(c, p, R, a, t); }
  return finish(c, a, p);
}
"""

    private const val S02 = """
float4 main(float2 xy) {
  float2 p = toUnit(xy); float t = uTime; const float R = .48;
  float4 s = burn(p, t, R, 5.5, 1., .85, float3(.30, .015, .01), float3(.92, .13, .04), float3(1.3, .52, .18), float3(1., .20, .07)); float3 c = s.rgb;
  for (int i = 0; i < 3; i++) { float k = float(i); float f = fract(t * .06 + k / 3.); float e = floor(t * .06 + k / 3.); float g = h11(e * 3.7 + k * 9.1) * TAU; float l = sin(f * 3.14159); c += float3(1., .42, .16) * arch(p, R, g, .07 + .05 * f, .05 + .22 * f, t) * l * 1.7; }
  if (uFlaw > .5) { c = gem(c, p, R, s.a, t); }
  return finish(c, s.a, p);
}
"""

    private const val S03 = """
float4 main(float2 xy) {
  float2 p = toUnit(xy); float t = uTime; const float R = .47;
  float4 s = burn(p, t, R, 8.5, .55, 1.05, float3(.90, .22, .0), float3(1., .50, .03), float3(1.4, 1.15, .50), float3(1., .58, .16)); float3 c = s.rgb;
  c += float3(1., .62, .20) * (arch(p, R, 2.55, .09, .10, t) + .8 * arch(p, R, -.75, .07, .13, t) + .6 * arch(p, R, .95, .05, .06, t)) * 1.1;
  // The small world that circles it
  float an = t * .45; float2 o = float2(cos(an) * .80, sin(an) * .235); o = rot(o, -.26); float back = step(sin(an), 0.); float2 w = p - o; float pr = .052 - .008 * back; float pd = length(w) / pr;
  float orb = 0.; float2 og = rot(p, .26); float ol = length(float2(og.x / .80, og.y / .235)); orb = exp(-sq((ol - 1.) / .012)) * .16; float hid = s.a * step(og.y, 0.); c += float3(1., .85, .6) * orb * (1. - hid);
  float vis = 1. - back * s.a; float pa = (1. - smoothstep(.93, 1.04, pd)) * vis;
  float3 nn = float3(w / pr, sqrt(max(0., 1. - pd * pd))); float3 ld = normalize(float3(-o, sin(an) * .7)); float li = max(dot(nn, ld), 0.); float lnd = smoothstep(.50, .58, fbm3(onBall(w, pr, t * .3) * 2.6)); float3 wc = mix(float3(.10, .34, .85), float3(.28, .55, .22), lnd); wc = mix(wc, float3(1.), smoothstep(.56, .68, fbm3(onBall(w, pr, t * .4) * 3.3 + 5.)) * .8);
  c = mix(c, wc * (.10 + 1.5 * li), pa); c += float3(.45, .70, 1.) * exp(-sq((pd - 1.05) / .13)) * .35 * vis;
  if (uFlaw > .5) { c = mix(gem(c, p, R, s.a, t), c, pa); }
  return finish(c, max(s.a, pa), p);
}
"""

    private const val S04 = """
float4 main(float2 xy) {
  float2 p = toUnit(xy); float t = uTime; const float R = .50; float d = length(p); float2 u = p / max(d, .001);
  float4 s = burn(p, t, R, 3.6, 0., 1.0, float3(.03, .16, .80), float3(.08, .36, 1.), float3(.95, 1.25, 1.6), float3(.16, .46, 1.)); float3 c = s.rgb;
  float o = max(d - R, 0.);
  // Wind: streamers torn off and thrown outwards
  float st = pow(n3(float3(u * 11., 3.)), 3.) * 1.6 + pow(n3(float3(u * 24., 8.)), 4.); float fl = .45 + .8 * n3(float3(u * 9., d * 9. - t * 1.7)); c += float3(.45, .74, 1.) * st * fl * .62 * exp(-o * 4.6) * (1. - s.a) * 1.1;
  for (int i = 0; i < 2; i++) { float f = fract(t * .11 + float(i) * .5); float r0 = R + f * .46; c += float3(.40, .72, 1.) * exp(-sq((d - r0) / (.008 + .02 * f))) * (1. - f) * (1. - f) * .55 * (.4 + n3(float3(u * 5., t * .2 + float(i)))); }
  c += float3(.7, .88, 1.) * .55 * exp(-d * d * 14.);
  float sp = exp(-abs(p.y) * 130.) * exp(-abs(p.x) * 3.0) + exp(-abs(p.x) * 130.) * exp(-abs(p.y) * 3.0); float2 g = rot(p, .7854); sp += .35 * (exp(-abs(g.y) * 150.) * exp(-abs(g.x) * 5.) + exp(-abs(g.x) * 150.) * exp(-abs(g.y) * 5.)); c += float3(.80, .92, 1.) * sp * .75 * (.85 + .15 * sin(t * 2.1));
  if (uFlaw > .5) { c = gem(c, p, R, s.a, t); }
  return finish(c, s.a, p);
}
"""

    private const val S05 = """
float4 main(float2 xy) {
  float2 p = toUnit(xy); float t = uTime; float d = length(p); float2 u = p / max(d, .001);
  // Swollen past roundness: the edge heaves
  float R = .62 * (1. + .10 * (fbm3(float3(u * 1.6, t * .05)) - .5) + .05 * (n3(float3(u * 2.1 + 3.4, t * .08)) - .5));
  float4 s = burn(p * (.62 / R), t * .8, .62, 2.4, .25, .0, float3(.30, .012, .005), float3(.90, .12, .02), float3(1.4, .56, .12), float3(1., .24, .06)); float3 c = s.rgb;
  // Gas it has shed, still lit from within
  float2 w = rot(u, t * .02); float n = fbm(float3(w * 1.9, d * 2.6 - t * .05) + .8 * fbm3(float3(p * 2.4, t * .04))); float sh = exp(-max(d - R, 0.) * 5.) * smoothstep(.34, .80, n); c += float3(1., .24, .07) * sh * 1.5 * (1. - s.a) + float3(.8, .14, .05) * .35 * exp(-max(d - R, 0.) * 6.) * (1. - s.a);
  c += float3(1., .42, .12) * (arch(p, R, 2.2, .13, .11, t) + arch(p, R, -.5, .10, .13, t) * .8) * .9;
  if (uFlaw > .5) { c = gem(c, p, R, s.a, t); }
  return finish(c, max(s.a, sh * .3), p);
}
"""

    private const val S06 = """
float4 main(float2 xy) {
  float2 p = toUnit(xy); float t = uTime; float d = length(p); float2 u = p / max(d, .001); float3 c = float3(0.); float puff = .97 + .03 * sin(t * .5); float e = d / puff;
  // Three shells of torn gas, seen through one another
  for (int i = 0; i < 3; i++) {
    float k = float(i); float R = (.42 + .19 * k) * (1. + .42 * (fbm3(float3(u * (1.7 + .6 * k), k * 5. + t * .02)) - .5)); float z = sqrt(max(0., 1. - sq(min(e / R, 1.)))); float3 dir = float3(p / (R * puff), z);
    float3 w = dir * (2.2 + .5 * k) + float3(k * 7., 0., t * .03); float wp = fbm3(w); float n = 1. - abs(2. * fbm(w * 1.3 + wp * 1.7) - 1.); float3 w2 = float3(dir.xy, -z) * (2.2 + .5 * k) + float3(k * 7. + 3., 0., t * .03); float nb = 1. - abs(2. * fbm(w2 * 1.3 + 2.) - 1.);
    float fil = sq(smoothstep(.62, 1., n)) + .45 * sq(smoothstep(.66, 1., nb)); float shell = (.60 + .75 * sq(1. - z)) * (1. - smoothstep(R * .74, R * 1.0, e));
    float3 col = i == 0 ? float3(1., .80, .52) : (i == 1 ? float3(1., .26, .68) : float3(.42, .34, 1.)); col = mix(col, float3(.25, .85, .95), smoothstep(.55, .8, wp) * .5); c += col * fil * shell * (2.0 - .3 * k); }
  float n = fbm(float3(p * 2.6, t * .04)); c += mix(float3(.55, .14, .85), float3(1., .35, .5), n) * .30 * exp(-e * 2.1) * smoothstep(.25, .75, n);
  // Ejecta rays and the blast at the centre
  float ray = pow(n3(float3(u * 8., 2.)), 4.) * 1.6 + pow(n3(float3(u * 19., 5.)), 5.); c += float3(1., .72, .82) * ray * exp(-d * 2.6) * .9;
  c += float3(1., .92, .80) * (1.5 * exp(-d * 13.) + .40 * exp(-d * 4.5)) * (.93 + .07 * sin(t * 3.1)); c += float3(1.) * glint(p, .42) * 1.1;
  for (int i = 0; i < 12; i++) { float k = float(i); float f = fract(h11(k) + t * .03); float an = h11(k + 40.) * TAU; float2 q = p - float2(cos(an), sin(an)) * (.30 + .60 * f); c += float3(1., .85, .95) * glint(q, .035 * (1. - f * .5)) * (1. - f); }
  if (uFlaw > .5) { c = mix(c, dot(c, float3(.4, .4, .2)) * (float3(.75) + film(e * 1.6 - t * .04) * .75), .55); c = gem(c, p, .24, .8 * (1. - smoothstep(.18, .25, d)), t); }
  return finish(c, 0., p);
}
"""

    private const val S07 = """
float4 main(float2 xy) {
  float2 p = toUnit(xy); float t = uTime; float d = length(p); float2 u = p / max(d, .001); float3 c = float3(0.); const float R = .20;
  // The layers it breathed out: a planetary nebula, blue inside, rose outside
  float2 q = rot(p, .5); float el = length(q * float2(1., 1.22)); float n = fbm(float3(rot(u, .3) * 2.6, el * 4. - t * .03)); float fil = fbm(float3(u * 8., el * 3.));
  float r1 = exp(-sq((el - .46) / .10)); float r2 = exp(-sq((el - .66) / .13)); float r3 = exp(-sq((el - .60 - .06 * n) / .03));
  c += float3(.16, .70, .85) * r1 * (.35 + 1.1 * n) * .75 + float3(.85, .26, .42) * r2 * smoothstep(.2, .8, fil) * .95 + float3(.95, .62, .70) * r3 * fil * .6; c += float3(.20, .45, .85) * .22 * smoothstep(.5, .1, el);
  c += float3(.6, .8, 1.) * pow(n3(float3(u * 13., 4.)), 4.) * exp(-abs(d - .45) * 5.) * .55;
  // The star: small, dense, set like a crystal
  float a = 1. - smoothstep(R - .005, R + .005, d); float3 b = onBall(p, R, t * .16); float z = sqrt(max(0., 1. - d * d / (R * R)));
  float fc = 1. - abs(2. * n3(b * 5. + 2.) - 1.); fc = pow(fc, 4.) + .6 * pow(1. - abs(2. * n3(b * 11.) - 1.), 6.); float3 st = mix(float3(.30, .52, 1.), float3(1.2), clamp(.25 + .75 * fc, 0., 1.)) * (.50 + .95 * z); st += float3(.7, .85, 1.) * sq(1. - z) * .8; c = mix(c, st * 1.25, a);
  c += float3(.72, .85, 1.) * (.85 * exp(-max(d - R, 0.) * 13.) + .18 * exp(-d * 3.)) * (1. - a);
  float sp = exp(-abs(p.y) * 150.) * exp(-abs(p.x) * 3.6) + exp(-abs(p.x) * 150.) * exp(-abs(p.y) * 3.6); c += float3(.9, .96, 1.) * sp * .85;
  if (uFlaw > .5) { c = mix(c, c * .6 + film(el * 1.7 - t * .04) * (r1 + r2) * .42 * (.4 + n), .8); c = gem(c, p, .26, a, t); }
  return finish(c, a, p);
}
"""

    private const val S08 = """
float4 main(float2 xy) {
  float2 p = toUnit(xy); float t = uTime; float d = length(p); float3 c = float3(0.); const float R = .145;
  float an = -.62 + .20 * sin(t * .9); float2 q = rot(p, an);   // q.y runs along the magnetic axis
  // Field lines: r = L sin^2(theta)
  float s2 = q.x * q.x / max(d * d, .0001); float L = d / max(s2, .0005); float fl = 0.; for (int i = 0; i < 4; i++) { float k = .30 + .19 * float(i); float w = .010 + .012 * d; fl += smoothstep(.0, .05, s2) * exp(-sq((L - k) * s2 / w)) * (1.05 - .18 * float(i)); }
  float th = atan(abs(q.x), q.y); float run = .45 + .75 * smoothstep(.55, 1., n3(float3(th * 6. - t * 1.6, L * 9., 1.))); c += float3(.22, .62, 1.) * fl * run * .75 * smoothstep(R * .9, R * 1.5, d) * exp(-d * .7);
  // The two beams
  float y = abs(q.y); float w = .022 + .135 * y; float pul = .80 + .20 * sin(t * 5.2); float core = exp(-sq(q.x / (w * .32))); float bm = exp(-sq(q.x / w)); float str = .65 + .6 * n3(float3(q.x / w * 4., y * 3. - t * 2.2, 5.)); float away = exp(-y * 1.05) * smoothstep(.06, .17, y);
  c += (float3(.35, .74, 1.) * bm * .95 * str + float3(1.) * core * 1.05) * away * pul;
  // Wind of particles in the equator, seen edge on
  float2 g = float2(q.x, q.y / .16); float gr = length(g); float to = 0.; for (int i = 0; i < 3; i++) { float k = .34 + .17 * float(i); to += exp(-sq((gr - k - .02 * sin(t * .8 + float(i))) / .035)) * (1. - .25 * float(i)); } c += float3(.62, .48, 1.) * to * .50 * (.55 + .7 * n3(float3(rot(g / max(gr, .01), t * .9) * 4., gr * 5.)));
  float a = 1. - smoothstep(R - .004, R + .004, d); float3 b = onBall(q, R, t * 1.4); float z = sqrt(max(0., 1. - d * d / (R * R))); float n = fbm3(b * 4.); float cap = smoothstep(.72, .95, abs(b.y)); float3 st = mix(float3(.30, .60, 1.), float3(.93, .98, 1.), n * .8 + cap) * (.55 + .75 * z) + float3(.5, .85, 1.) * sq(1. - z) ; c = mix(c, st * 1.5, a * .96);
  c += float3(.40, .76, 1.) * (1.0 * exp(-max(d - R, 0.) * 15.) + .17 * exp(-d * 2.8)) * (1. - a);
  if (uFlaw > .5) { c += film(L * 1.3 - t * .08) * fl * .35 * smoothstep(R, R * 1.6, d); c = gem(c, p, .20, a, t); }
  return finish(c, a, p);
}
"""

    private const val S09 = """
float4 main(float2 xy) {
  float2 p = toUnit(xy); float t = uTime; float4 h = hole(p, t); float3 c = h.rgb; float a = h.a;
  float2 q = rot(p, uTilt); float2 g = float2(q.x, q.y / .52); float r = length(g);
  // The star that fell in: its last light wound into arms
  float2 u = rot(g / max(r, .01), 3.6 * log(r + .04) + t * .32);
  float n = fbm(float3(u * 1.9, r * 4.5 + t * .22)); float arms = pow(.5 + .5 * cos(2. * atan(u.y, u.x) + n * 2.6), 2.2);
  float band = smoothstep(.30, .55, r) * (1. - smoothstep(.62, 1.02, r));
  float3 ember = mix(float3(1., .52, .22), uMid, smoothstep(.45, .85, r));
  c += ember * arms * band * smoothstep(.25, .8, n) * 1.5 * (1. - a);
  for (int i = 0; i < 9; i++) { float k = float(i); float f = fract(t * .07 + h11(k)); float rr = mix(1., .30, f * f); float2 w = rot(float2(rr, 0.), h11(k + 9.) * TAU - 3.6 * log(rr + .04) - t * .32); w.y *= .52; c += float3(1., .85, .7) * glint(q - w, .05 * (.4 + f)) * smoothstep(0., .15, f) * (1. - a); }
  c += uMid * .16 * exp(-length(p) * 3.);
  if (uFlaw > .5) { float b = length(p) / uShadow; c += film(atan(p.y, p.x) / TAU * 2. - t * .05 + b) * exp(-sq((b - 1.03) / .05)) * .85 + float3(1.) * (glint(p, uShadow * .62) * 2.2 + .5 * exp(-b * b * 9.)); }
  return finish(c, a, p);
}
"""

    private const val S10 = """
float4 main(float2 xy) {
  float2 p0 = toUnit(xy); float t = uTime; float2 p = p0 - float2(-.26, .06); float4 h = hole(p, t); float3 c = h.rgb; float a = h.a;
  // The companion: a swollen star pulled to a point towards the hole
  float2 s = p0 - float2(.60, -.32); float2 ax = normalize(float2(-.82, .36)); float al = dot(s, ax); float pr = dot(s, float2(-ax.y, ax.x));
  float R = .25; float w = al > 0. ? sqrt(max(0., 1. - pow(min(al / (R * 1.75), 1.), 1.25))) : sqrt(max(0., 1. - al * al / (R * R))); float edge = R * w; float k = abs(pr) / max(edge, .001);
  float inside = edge > .002 ? 1. - smoothstep(.93, 1., k) : 0.; float z = sqrt(max(0., 1. - k * k));
  float n = fbm(float3(s * 7., z * 1.5 + t * .10)); n = .55 * n + .45 * n3(float3(s * 22., t * .2)); float3 sun = mix(float3(.55, .05, .02), float3(1., .36, .10), smoothstep(.20, .78, n)); sun = mix(sun, float3(1., .80, .50), sq(clamp(al / (R * 1.75), 0., 1.)) * .9); sun *= .25 + .95 * pow(z, .7); sun += float3(1., .5, .2) * pow(1. - z, 3.) * .5;
  float sa = inside * step(-R, al) * step(al, R * 1.75);
  c = mix(c, sun * (.5 + 1.0 * z), sa * (1. - a)); c += float3(1., .42, .16) * .55 * exp(-max(length(s) - R * .9, 0.) * 9.) * (1. - sa) * (1. - a);
  // The stream of gas falling from it into the disk
  float2 A = float2(.24, -.15); float2 B = float2(-.02, .22); float2 M = float2(-.02, -.05); float best = 9.; float bu = 0.;
  float2 pv = A; for (int i = 1; i <= 14; i++) { float u = float(i) / 14.; float2 b = mix(mix(A, M, u), mix(M, B, u), u); float2 ab = b - pv; float h = clamp(dot(p0 - pv, ab) / dot(ab, ab), 0., 1.); float d = length(p0 - pv - ab * h); if (d < best) { best = d; bu = u; } pv = b; }
  float fl = .55 + .45 * n3(float3(bu * 9. - t * 1.6, p0 * 14.)); c += mix(float3(1., .72, .42), uHot, bu) * exp(-sq(best / (.034 - .012 * bu))) * fl * 1.5 * (1. - a * .8);
  c += uMid * .13 * exp(-length(p) * 3.2);
  if (uFlaw > .5) { float b = length(p) / uShadow; c += film(atan(p.y, p.x) / TAU * 2. - t * .05 + b) * exp(-sq((b - 1.03) / .05)) * .85 + float3(1.) * (glint(p, uShadow * .62) * 2.2 + .5 * exp(-b * b * 9.)); }
  return finish(c, max(a, sa), p0);
}
"""

    private const val S11 = """
float4 main(float2 xy) {
  float2 p = toUnit(xy); float t = uTime; float4 h = hole(p, t); float3 c = h.rgb; float a = h.a; float2 q = rot(p, uTilt);
  // Three hot knots riding the ring, as the telescope saw them, each throwing a flare
  for (int i = 0; i < 3; i++) { float k = float(i); float an = k * TAU / 3. + .5 + t * .42; float2 w = float2(cos(an), sin(an) * .86) * uShadow * 1.34; float pu = .65 + .35 * sin(t * 1.3 + k * 2.1); float2 d = q - w; c += (uHot * exp(-dot(d, d) / .0050) * 1.0 + uMid * exp(-dot(d, d) / .030) * .55) * pu; }
  float r = length(p); float wisps = fbm(float3(rot(p / max(r, .01), t * .1) * 2.4, r * 5. - t * .3)); c += uMid * .55 * smoothstep(.42, .85, wisps) * exp(-sq((r - .50) / .22)) * (1. - a);
  c += uMid * .20 * exp(-r * 2.8);
  if (uFlaw > .5) { float b = r / uShadow; c += film(atan(p.y, p.x) / TAU * 2. - t * .05 + b) * exp(-sq((b - 1.03) / .05)) * .85 + float3(1.) * (glint(p, uShadow * .62) * 2.2 + .5 * exp(-b * b * 9.)); }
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
  if (uFlaw > .5) { float b = length(p) / uShadow; c += film(atan(p.y, p.x) / TAU * 2. - t * .05 + b) * exp(-sq((b - 1.03) / .05)) * .85 + float3(1.) * (glint(p, uShadow * .62) * 2.2 + .5 * exp(-b * b * 9.)); }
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
  if (uFlaw > .5) {
    float s = uShadow; float b = d / s;
    float an = atan(p.y, p.x);
    c += film(an / TAU * 2. - t * .05 + b) * exp(-sq((b - 1.03) / .045)) * .85;
    c += float3(1.) * (glint(p, s * .62 * (.94 + .06 * sin(t * 1.9))) * 2.2 + .55 * exp(-b * b * 9.)) + uMid * .30 * exp(-b * b * 3.);
  }
  return finish(c, a, p);
}
"""

    private val STARS = listOf(S00, S01, S02, S03, S04, S05, S06, S07, S08, S09, S10, S11, S12, S13)
}
