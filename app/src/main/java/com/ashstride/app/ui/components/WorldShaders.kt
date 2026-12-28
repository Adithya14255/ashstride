package com.ashstride.app.ui.components

/**
 * The six sizes of your own world, each drawn by a program of its own. They share the tools of the stars (see [StarShaders]).
 * uHeat: how far the world has grown inside its size, 0 to 1. uFlaw: how brightly it takes up dust at this moment.
 */
internal object WorldShaders {
    private const val DUST = """
// A world inside a speck of dust: a slow whirl of light that gathers into a first small core.
float4 main(float2 xy) {
  float2 p = toUnit(xy); float t = uTime; float g = uHeat; float d = length(p);
  float2 q = rot(p, -.35); q.y /= .84; float r = length(q); float2 e = q / max(r, .001);
  float2 w = rot(e, 1.15 * log(r + .10) - t * .10); float f = fbm(float3(w * 1.5, r * 2.6 - t * .05)); float f2 = fbm3(float3(w * 3.6 + 4., r * 6. + t * .04));
  float arm = smoothstep(.36, .78, f * .72 + f2 * .34); float fall = exp(-sq(r / (.62 + .10 * g)) * 1.5);
  float3 violet = float3(.46, .32, .82); float3 rose = float3(.98, .52, .52); float3 gold = float3(1., .80, .48);
  float3 c = mix(violet, rose, smoothstep(.75, .20, r + .25 * (f2 - .5))) * arm * fall * 1.25; c += violet * .16 * exp(-d * 3.);
  c += gold * smoothstep(.55, .80, f2) * fall * exp(-r * 3.4) * 1.3;
  // The grains themselves, each on its own path
  for (int i = 0; i < 4; i++) { float k = float(i); float rr = .16 + .17 * k; float n = 9. + 6. * k; float an = atan(q.y, q.x) - t * (.30 - .055 * k) + k; float id = floor(fract(an / TAU) * n); float h = h11(id + k * 17.); float a0 = (id + .2 + .6 * h) / n * TAU + t * (.30 - .055 * k) - k; float rj = rr + .13 * (h11(id * 3.1 + k) - .5); float2 m = rj * float2(cos(a0), sin(a0)); float2 s = (q - m) * float2(1., .84); float tw = .55 + .45 * sin(t * (1. + h) + h * 40.); c += mix(gold, float3(1.), h) * (exp(-dot(s, s) * 9000.) * 1.6 + exp(-dot(s, s) * 700.) * .22) * tw * smoothstep(.98, .7, rr); }
  // The shell of the speck: everything happens inside this thin round skin of light
  float sh = .80; float z = sqrt(max(0., 1. - sq(d / sh))); float in_ = 1. - smoothstep(sh - px(), sh + px(), d); c *= in_; c += mix(violet, rose, .5 - .5 * p.y) * pow(1. - z, 3.) * in_ * .75 + gold * line(d - sh, .003) * .35 + violet * exp(-max(d - sh, 0.) * 16.) * (1. - in_) * .28;
  float core = .055 + .085 * g; c += mix(gold, float3(1., .96, .90), .5) * (exp(-sq(d / core)) * 1.5 + exp(-d / (core * 2.1)) * .55);
  c += gold * uFlaw * exp(-d * 4.) * .8;
  return finish(c, min(.92, arm * fall * .55 + exp(-sq(d / core))), p);
}
"""

    private const val SMALL = """
// Land and sea: a small young planet. It grows greener with every layer.
float4 main(float2 xy) {
  float2 p = toUnit(xy); float t = uTime; float g = uHeat; float d = length(p); float R = .60; float4 b = float4(0.); float body = disc(d, R);
  float3 air = float3(.42, .72, 1.); b.rgb += air * exp(-max(d - R, 0.) * 9.) * .42 * (1. - body);
  float2 q = p / R; float z = sqrt(max(0., 1. - dot(q, q))); float3 nrm = float3(q, z); float lit = dot(nrm, float3(-.50, -.42, .76)); float day = smoothstep(-.18, .55, lit);
  float3 s = onBall(rot(p, .30), R, t * .055); float h = fbm(s * 1.75 + float3(3.1, 7.4, 1.2)) + .10 * (n3(s * 9.) - .5);
  float sea = .485 - .03 * g; float land = smoothstep(sea - .004, sea + .006, h); float high = smoothstep(sea + .08, sea + .17, h); float beach = land * (1. - smoothstep(sea + .006, sea + .022, h));
  float deepS = smoothstep(sea - .14, sea, h); float3 water = mix(float3(.03, .12, .30), float3(.08, .42, .58), deepS);
  float3 soil = mix(float3(.60, .46, .36), float3(.22, .52, .34), smoothstep(-.05, .8, g)); float3 c = mix(water, soil, land); c = mix(c, mix(float3(.46, .38, .32), float3(.36, .44, .30), g), high); c = mix(c, float3(.88, .80, .60), beach * .32);
  float pole = smoothstep(.80, .87, abs(s.y) + .07 * (n3(s * 7. + 3.) - .5)); c = mix(c, float3(.92, .96, 1.), pole);
  float3 cs = onBall(rot(p, .30), R, t * .085 + 1.); float cl = fbm(cs * float3(2.1, 3.6, 2.1) + float3(t * .02, 0., 5.)); float cloud = smoothstep(.53, .66, cl) * .82; 
  float3 h3 = normalize(float3(-.50, -.42, .76) + float3(0., 0., 1.)); float spec = pow(max(dot(nrm, h3), 0.), 42.) * (1. - land) * (1. - cloud);
  float3 lamp = float3(1., .76, .40) * land * (1. - pole) * smoothstep(.70, .80, n3(s * 34.)) * smoothstep(.42, .60, n3(s * 6. + 9.)) * (1. - day) * smoothstep(.35, .95, g) * 1.4;
  c = c * (.05 + 1.08 * day) + float3(1., .94, .80) * spec * .75 + lamp; c = mix(c, float3(.97, .98, 1.) * (.06 + 1.0 * day), cloud);
  c += air * (pow(1. - z, 2.6) * .75 * (.25 + .75 * day)); b = over(b, c, body);
  b.rgb += float3(1., .85, .5) * uFlaw * exp(-abs(d - R) * 9.) * .8; return shine(b, p);
}
"""

    private const val MIDDLE = """
// Rings, moons and floating islands round a jade world.
float2 orbit(float a, float r, float f, float lean) { return rot(float2(cos(a), sin(a) * f) * r, lean); }
float4 island(float4 b, float2 p, float s, float dim) {
  float2 q = p / s; if (abs(q.x) > 1.6 || abs(q.y) > 1.9) return b; float e = px() / s; float top = 1. - smoothstep(1. - e, 1. + e, length(q * float2(1., 3.3)));
  float hw = max(0., 1. - pow(max(q.y, 0.) / 1.15, .75)) * .96; float rock = step(0., q.y) * (1. - smoothstep(hw - e, hw + e, abs(q.x) + .07 * sin(q.y * 11.)));
  float3 rc = mix(float3(.44, .37, .46), float3(.17, .13, .24), clamp(q.y * .8 + q.x * .45, 0., 1.)); b = over(b, rc * dim, rock); b = over(b, mix(float3(.62, .86, .56), float3(.22, .52, .42), clamp(q.x * .5 + .5, 0., 1.)) * dim, top);
  float2 tr = q - float2(-.18, -.52); b = over(b, float3(.36, .70, .48) * dim, 1. - smoothstep(.36 - e, .36 + e, length(tr * float2(1., .82)))); b = over(b, float3(.98, .72, .80) * dim, 1. - smoothstep(.24 - e, .24 + e, length(q - float2(.40, -.40)))); return b;
}
float4 main(float2 xy) {
  float2 p = toUnit(xy); float t = uTime; float g = uHeat; float d = length(p); float R = .40; float4 b = float4(0.); float body = disc(d, R); float lean = -.30; float F = .28;
  float3 air = float3(.45, 1., .86); b.rgb += air * exp(-max(d - R, 0.) * 8.) * .32;
  float2 u = rot(p, -lean); float rr = length(float2(u.x, u.y / F)); float front = step(0., u.y);
  float ring = smoothstep(.505, .515, rr) * (1. - smoothstep(.80, .815, rr)); float gr = .42 + .40 * n3(float3(rr * 34., 1., 2.)) + .30 * n3(float3(rr * 90., 5., 1.)); gr *= 1. - .85 * (smoothstep(.655, .662, rr) * (1. - smoothstep(.684, .691, rr))); float an = atan(u.y / F, u.x); gr *= .88 + .12 * n3(float3(an * 9. - t * .4, rr * 20., 3.));
  float shade = 1. - .75 * smoothstep(.02, -.05, u.y) * (1. - smoothstep(R * .72, R * 1.02, abs(u.x + .10)));
  float3 rc = mix(float3(1., .84, .58), float3(.80, .62, .92), smoothstep(.52, .80, rr)) * gr * shade;
  float ra = ring * clamp(gr * 1.05, 0., .92) * smoothstep(.0, .3, g + .3);
  b = over(b, rc, ra * (1. - front));
  // Two moons and the islands, first those behind
  for (int pass = 0; pass < 2; pass++) {
    if (pass == 1) {
      float2 q = p / R; float z = sqrt(max(0., 1. - dot(q, q))); float3 nrm = float3(q, z); float day = smoothstep(-.20, .60, dot(nrm, float3(-.50, -.42, .76)));
      float3 s = onBall(rot(p, .30), R, t * .06); float h = fbm(s * 2.1 + float3(9.1, 2.4, 6.2)); float3 c = mix(float3(.03, .22, .30), float3(.10, .56, .56), smoothstep(.34, .50, h)); c = mix(c, float3(.34, .66, .44), smoothstep(.500, .512, h)); c = mix(c, float3(.80, .84, .62), smoothstep(.60, .64, h));
      float cl = fbm(onBall(rot(p, .30), R, t * .09) * float3(2., 4.6, 2.) + 4.); c = c * (.05 + 1.05 * day); c = mix(c, float3(.96, 1., .98) * (.05 + day), smoothstep(.54, .66, cl) * .75); c += air * pow(1. - z, 2.6) * .7 * (.25 + .75 * day);
      float sh = (1. - smoothstep(0., .05, abs(u.y + .13 - .02))) * .35; b = over(b, c * (1. - sh), body); b = over(b, rc, ra * front);
    }
    for (int i = 0; i < 7; i++) { float k = float(i); float on = smoothstep(k / 7. - .02, k / 7. + .10, g + .30); float a = t * (.20 - .012 * k) + k * 2.4; float side = step(0., sin(a)); if (side != float(pass) || on <= 0.) continue; float dim = .62 + .38 * side; 
      if (i == 0 || i == 3) { float2 m = orbit(a, i == 0 ? .90 : .70, .40, .42); float mr = (i == 0 ? .062 : .040) * (.86 + .14 * side); float2 l = p - m; b = over(b, mix(float3(.96, .93, .98), float3(.32, .28, .46), smoothstep(-.8, .9, dot(l, float2(.7, .7)) / mr)) * dim, disc(length(l), mr) * on); }
      else { float2 m = orbit(a, .60 + .045 * k, .30, .30 - .16 * k); m.y += .012 * sin(t * 1.1 + k * 2.); b = mix(b, island(b, p - m, (.060 + .012 * mod(k, 3.)) * (.80 + .20 * side), dim), on); } }
  }
  b.rgb += float3(1., .85, .5) * uFlaw * exp(-abs(d - R) * 8.) * .8; return shine(b, p);
}
"""

    private const val GREAT = """
// A sun with worlds of its own, each on its path.
float4 main(float2 xy) {
  float2 p = toUnit(xy); float t = uTime; float g = uHeat; float d = length(p); float R = .20; float4 b = float4(0.); float lean = -.26; float F = .40;
  float3 gold = float3(1., .74, .34); b.rgb += gold * (.62 * exp(-max(d - R, 0.) * 8.) + .20 * exp(-d * 2.6));
  float2 e = p / max(d, .001); float st = n3(float3(e * 3.2, t * .12 - d * 1.2)) * .6 + n3(float3(e * 7., t * .16 - d * 2.)) * .4; b.rgb += gold * exp(-max(d - R, 0.) / (.05 + .15 * st)) * .55;
  float2 u = rot(p, -lean); float n = 3. + floor(g * 5.01);
  for (int i = 0; i < 8; i++) { float k = float(i); if (k >= n) break; float r = .31 + .086 * k; float rr = length(float2(u.x, u.y / F)); float w = px() * 1.4 * (abs(u.y) / max(abs(u.y) + abs(u.x) * .4, .001) * 1.5 + 1.); b.rgb += float3(.80, .82, 1.) * (1. - smoothstep(.0, w, abs(rr - r))) * (.16 + .10 * step(0., u.y)) * (1. - .6 * exp(-sq(u.x / .2)) * step(u.y, 0.)); }
  for (int pass = 0; pass < 2; pass++) {
    if (pass == 1) { float3 s = onBall(p, R, t * .10); float h = n3(s * 5. + t * .05) * .6 + n3(s * 11. - t * .08) * .4; float z = sqrt(max(0., 1. - sq(d / R))); float3 c = mix(float3(1., .60, .20), float3(1., .95, .72), smoothstep(.15, .95, z)); c = mix(c, c * float3(1., .82, .62), smoothstep(.55, .64, h) * .6); c = mix(c, float3(1., .98, .86), (1. - smoothstep(.30, .40, h)) * .6); b = over(b, c, disc(d, R)); }
    for (int i = 0; i < 8; i++) { float k = float(i); if (k >= n) break; float r = .31 + .086 * k; float a = t * (.42 / (1. + k * .55)) + k * 2.39 + .6; float side = step(0., sin(a)); if (side != float(pass)) continue;
      float2 m = rot(float2(cos(a) * r, sin(a) * r * F), lean); float hue = h11(k * 5.7 + 1.); float pr = (.036 + .024 * h11(k * 2.3 + 4.)) * (.88 + .12 * sin(a)) * (i == 5 ? 1.45 : 1.); float2 l = (p - m); float dl = length(l); if (dl > .16) continue; float2 to = -m / max(length(m), .001);
      float3 base = i == 0 ? float3(.92, .62, .44) : i == 1 ? float3(.98, .84, .56) : i == 2 ? float3(.30, .66, .94) : i == 3 ? float3(.90, .42, .32) : i == 4 ? float3(.44, .86, .66) : i == 5 ? float3(.92, .74, .52) : i == 6 ? float3(.62, .62, 1.) : float3(.80, .56, .94);
      float2 q = l / pr; float z = sqrt(max(0., 1. - dot(q, q))); float li = clamp(dot(normalize(float3(q, z + .001)), normalize(float3(to, .55))), 0., 1.); float bands = i == 5 ? .82 + .18 * sin(q.y * 9. + 1.) : 1.; float3 c = base * bands * (.12 + 1.05 * li) + base * pow(1. - z, 3.) * .3;
      b.rgb += base * .22 * exp(-max(dl - pr, 0.) * 40.); if (i == 5) { float2 o = rot(l, .5); float ro = length(float2(o.x, o.y / .30)); float rg = smoothstep(pr * 1.35, pr * 1.42, ro) * (1. - smoothstep(pr * 2., pr * 2.1, ro)) * .75; b = over(b, float3(.96, .84, .66), rg * step(o.y, 0.)); b = over(b, c, disc(dl, pr)); b = over(b, float3(.96, .84, .66), rg * step(0., o.y)); } else b = over(b, c, disc(dl, pr)); }
  }
  b.rgb += gold * uFlaw * exp(-d * 4.) * .9; return shine(b, p);
}
"""

    private const val UNIVERSE = """
// A galaxy of your own: two great arms, knots of new stars, a golden heart.
float4 main(float2 xy) {
  float2 p = toUnit(xy); float t = uTime; float g = uHeat; float d = length(p); float2 q = rot(p, .42); q.y /= .56; float r = length(q); float an = atan(q.y, q.x); float2 e = q / max(r, .001);
  float turn = t * .085; float spin = 3.5 * log(r + .045); float ph = an - spin + turn; float arms = .5 + .5 * cos(2. * ph); arms = pow(arms, 1.7); float minor = pow(.5 + .5 * cos(4. * ph + 1.1), 3.) * .35;
  float2 w = rot(e, -spin + turn); float2 co = rot(q, turn * (1. - .0)); float n = fbm(float3(w * 2.4, r * 7.)); float n2 = fbm3(float3(w * 6.5 + 3., r * 17.));
  float disk = exp(-r * (2.75 - .35 * g)) * smoothstep(1.02, .72, r); float dust_ = smoothstep(.44, .62, n2 + .22 * n) * smoothstep(.10, .22, r);
  float L = disk * (.30 + 2.1 * (arms + minor) * (.35 + 1.05 * n)); L *= 1. - .62 * dust_ * smoothstep(.15, .75, .5 + .5 * cos(2. * ph + 1.0));
  float3 heart = float3(1., .84, .56); float3 blue = float3(.44, .58, 1.); float3 pink = float3(1., .42, .62);
  float3 c = mix(heart, blue, smoothstep(.08, .48, r)) * L * 1.75; c += pink * smoothstep(.70, .84, n2 + .14 * arms) * arms * exp(-r * 1.7) * smoothstep(.16, .3, r) * smoothstep(1., .75, r) * 1.6;
  c += heart * (1.7 * exp(-r * r * 90.) + .75 * exp(-length(p) * 9.)); c += float3(.42, .36, .85) * .13 * exp(-d * 2.4);
  for (int i = 0; i < 3; i++) { float k = float(i); float N = 26. + 18. * k; float2 gq = rot(p, .42); gq = rot(float2(gq.x, gq.y / .56), turn) * N * .5; float2 id = floor(gq); float2 f = fract(gq) - .5; float h = h31(float3(id, k)); float2 o = .32 * float2(h31(float3(id, k + 7.)) - .5, h31(float3(id, k + 9.)) - .5); float rr = length((id + .5) / (N * .5)); float star = step(.60 - .15 * g, h) * exp(-dot(f - o, f - o) * (100. - 14. * k)); c += mix(float3(.80, .88, 1.), heart, h31(float3(id, 3.))) * star * exp(-rr * 2.1) * (.6 + .5 * sin(t * 1.4 + h * 60.)) * .95 * smoothstep(1., .8, rr); }
  c += heart * uFlaw * exp(-d * 4.) * .9; return finish(c, min(.9, L * .8 + exp(-r * r * 60.)), p);
}
"""

    private const val ETERNAL = """
// The Eternal Universe: a clear sphere, and inside it galaxies, one and another.
float3 gal(float2 p, float s, float a, float f, float3 col, float t) { float2 q = rot(p, a); q.y /= f; float r = length(q) / s; if (r > 1.) return float3(0.); float an = atan(q.y, q.x); float ar = .5 + .5 * cos(2. * (an - 2.6 * log(r + .06)) + t); return (mix(float3(1., .90, .70), col, smoothstep(.05, .45, r)) * (exp(-r * 3.6) * (.30 + 1.3 * ar * ar)) + float3(1., .94, .82) * exp(-r * r * 60.) * 1.2) * smoothstep(1., .7, r); }
float4 main(float2 xy) {
  float2 p = toUnit(xy); float t = uTime; float g = uHeat; float d = length(p); float R = .74; float2 q = p / R; float z = sqrt(max(0., 1. - dot(q, q))); float body = disc(d, R); float3 c = float3(0.);
  // Seen through the sphere, everything near the edge is bent outwards
  float2 v = q * (1. + .55 * (1. - z)); float2 fl = rot(v, t * .02);
  float3 w = float3(fl * 1.9, t * .018); float neb = fbm(w * 1.5 + 6.);
  c += mix(float3(.16, .10, .46), float3(.06, .36, .52), smoothstep(.38, .62, neb)) * (.20 + .75 * smoothstep(.40, .74, neb));
  float n = 5. + floor(g * 4.01);
  for (int i = 0; i < 9; i++) { float k = float(i); if (k >= n) break; float an = k * 2.4 + t * (.05 - .003 * k); float r = i == 0 ? .0 : .44 + .055 * k - .14 * mod(k, 2.); float2 m = r * float2(cos(an), sin(an)); float s = i == 0 ? .52 : .24 + .14 * h11(k * 3.3); float3 col = mod(k, 3.) < .5 ? float3(.52, .62, 1.) : mod(k, 3.) < 1.5 ? float3(1., .56, .76) : float3(.40, .90, .92); c += gal(fl - m, s, k * 1.7, .42 + .4 * h11(k * 1.9 + 2.), col, t * .35 + k) * (i == 0 ? 1.9 : 1.6); }
  for (int i = 0; i < 2; i++) { float N = 17. + 15. * float(i); float2 gq = fl * N; float2 id = floor(gq); float2 f = fract(gq) - .5; float h = h31(float3(id, 5. + float(i))); float2 o = .5 * float2(h31(float3(id, 1.)) - .5, h31(float3(id, 2.)) - .5); c += float3(.92, .94, 1.) * step(.62, h) * exp(-dot(f - o, f - o) * 130.) * (.55 + .45 * sin(t * 1.6 + h * 70.)); }
  c *= .55 + .45 * z; float fr = pow(1. - z, 3.2); c += mix(float3(.55, .60, 1.), float3(1., .86, .62), .5 - .5 * q.y) * fr * 1.0; float2 hl = q - float2(-.40, -.62); c += float3(.95, .96, 1.) * .34 * exp(-dot(hl * float2(1., 2.1), hl * float2(1., 2.1)) * 16.);
  c = (1. - exp(-c * 1.35)); float4 o = float4(c * body, body * .96); float3 au = mix(float3(.52, .50, 1.), float3(1., .84, .58), .5 - .5 * p.y); o.rgb += au * (1. - body) * exp(-(d - R) * 9.) * .55;
  o = over(o, float3(1., .92, .74), line(d - R - .004, .004) * .65); float2 rg = rot(p, .3); float ro = length(float2(rg.x, rg.y / .20)); float hid = body * step(rg.y, 0.); o.rgb += float3(1., .86, .60) * exp(-abs(ro - .90) * 130.) * .55 * (1. - hid) * (.5 + .5 * n3(float3(atan(rg.y / .2, rg.x) * 6. - t * .7, 1., 1.)));
  o.rgb += float3(1., .85, .5) * uFlaw * exp(-abs(d - R) * 8.) * .8; return shine(o, p);
}
"""

    val SOURCES = listOf(DUST, SMALL, MIDDLE, GREAT, UNIVERSE, ETERNAL)
}
