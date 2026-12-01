// Soundtrack for the demo, synthesized from scratch (no samples). 100 BPM, D major.
import fs from "fs";
import vm from "vm";
vm.runInThisContext(fs.readFileSync(new URL("./data9.js", import.meta.url), "utf8"));
vm.runInThisContext(fs.readFileSync(new URL("./keys8.js", import.meta.url), "utf8"));
const SR = 44100, BPM = 100, b = 60 / BPM, B = 4 * b, DUR = T_OUT + .5;
const N = Math.ceil(DUR * SR);
const L = new Float32Array(N), R = new Float32Array(N), sendL = new Float32Array(N), sendR = new Float32Array(N);
let seed = 12345; const rnd = () => (seed = (seed * 16807) % 2147483647) / 2147483647;
const mtof = m => 440 * Math.pow(2, (m - 69) / 12);
const SG = Object.fromEntries(SEGS.map(x => [x.id, x]));
const PC = Object.fromEntries(PLAN.filter(p => p.card).map(p => [p.card, p]));
const vt = (id, src) => SG[id].t0 + (src - SG[id].s0) / SG[id].rate;
// master gain automation for the music (ducks under time-up)
const musicGain = t => { return 1;
  if (t < T.up - 0.3) return 1;
  if (t < T.up + 0.6) return 1 - (t - (T.up - 0.3)) / 0.9;
  if (t < T.panel - 1.2) return 0;
  if (t < T.panel) return (t - (T.panel - 1.2)) / 1.2 * 0.8;
  return 1;
};
function put(i, l, r, send = 0.2, music = true) {
  if (i < 0 || i >= N) return;
  const g = music ? musicGain(i / SR) : 1;
  L[i] += l * g; R[i] += r * g; sendL[i] += l * send * g; sendR[i] += r * send * g;
}
const pan = (x, p) => [x * Math.cos((p + 1) * Math.PI / 4), x * Math.sin((p + 1) * Math.PI / 4)];

/* ---------------- instruments ---------------- */
function pluck(t, f, vel = .3, dur = 1.2, p = 0, send = .25) {
  const n = Math.round(SR / f), buf = new Float32Array(n);
  let prev = 0; for (let i = 0; i < n; i++) { const x = rnd() * 2 - 1; buf[i] = (x + prev) * .5; prev = x; }
  const s0 = Math.round(t * SR), len = Math.round(dur * SR); let idx = 0;
  for (let i = 0; i < len; i++) {
    const a = buf[idx], nb = buf[(idx + 1) % n]; buf[idx] = (a + nb) * .5 * .996; idx = (idx + 1) % n;
    const env = Math.min(1, i / 40) * (i > len - 2000 ? (len - i) / 2000 : 1);
    const [l, r] = pan(a * vel * env, p); put(s0 + i, l, r, send);
  }
}
function pad(t0, t1, notes, vel = .045) {
  const s0 = Math.round(t0 * SR), s1 = Math.round((t1 + 1.2) * SR);
  notes.forEach((m, k) => [-7, 0, 7].forEach((cents, j) => {
    const f = mtof(m) * Math.pow(2, cents / 1200); let ph = rnd(), lp = 0;
    for (let i = s0; i < s1; i++) {
      const t = i / SR; ph += f / SR; ph -= Math.floor(ph);
      const saw = ph * 2 - 1; const cut = 0.035 + 0.02 * Math.sin(t * 0.7 + k); lp += cut * (saw - lp);
      const env = Math.min(1, (t - t0) / 0.6) * (t > t1 ? Math.max(0, 1 - (t - t1) / 1.2) : 1);
      const [l, r] = pan(lp * vel * env / 3, (j - 1) * .6); put(i, l, r, .5);
    }
  }));
}
function bass(t, m, dur, vel = .22) {
  const f = mtof(m), s0 = Math.round(t * SR), len = Math.round(dur * SR);
  for (let i = 0; i < len; i++) {
    const tt = i / SR, env = Math.min(1, i / 300) * Math.exp(-tt * 2.2) * (i > len - 600 ? (len - i) / 600 : 1);
    const x = (Math.sin(2 * Math.PI * f * tt) + .25 * Math.sin(4 * Math.PI * f * tt)) * vel * env; put(s0 + i, x, x, .02);
  }
}
function kick(t, vel = .55) {
  const s0 = Math.round(t * SR); let ph = 0;
  for (let i = 0; i < SR * .45; i++) {
    const tt = i / SR, f = 45 + 85 * Math.exp(-tt * 28); ph += f / SR;
    const x = Math.sin(2 * Math.PI * ph) * Math.exp(-tt * 7) * vel + (i < 60 ? (rnd() - .5) * .2 : 0); put(s0 + i, x, x, .03);
  }
}
function clap(t, vel = .16) {
  const s0 = Math.round(t * SR); let hp = 0, prev = 0;
  for (let i = 0; i < SR * .25; i++) {
    const tt = i / SR, burst = tt < .03 ? (Math.floor(tt / .01) % 2 ? .6 : 1) : 1;
    const nz = rnd() * 2 - 1; hp = .7 * (hp + nz - prev); prev = nz;
    const x = hp * Math.exp(-tt * 22) * burst * vel; const [l, r] = pan(x, .1); put(s0 + i, l, r, .35);
  }
}
function shaker(t, vel = .05, p = .3) {
  const s0 = Math.round(t * SR); let hp = 0, prev = 0;
  for (let i = 0; i < SR * .07; i++) {
    const tt = i / SR, nz = rnd() * 2 - 1; hp = .5 * (hp + nz - prev); prev = nz;
    const env = Math.min(1, tt / .008) * Math.exp(-tt * 55); const [l, r] = pan(hp * env * vel, p); put(s0 + i, l, r, .1);
  }
}
function svfNoise(t, dur, f0, f1, vel, q = .35, music = false, panSweep = true) { // swept band-pass noise: whooshes, risers
  const s0 = Math.round(t * SR), len = Math.round(dur * SR); let lo = 0, bp = 0;
  for (let i = 0; i < len; i++) {
    const u = i / len, f = f0 * Math.pow(f1 / f0, u), F = 2 * Math.sin(Math.PI * Math.min(f, 8000) / SR);
    const nz = rnd() * 2 - 1, hi = nz - lo - q * bp; bp += F * hi; lo += F * bp;
    const env = Math.sin(Math.PI * Math.pow(u, .7)) ** 2;
    const [l, r] = pan(bp * env * vel, panSweep ? -0.8 + 1.6 * u : 0); put(s0 + i, l, r, .3, music);
  }
}
const whoosh = (t, vel = .22) => svfNoise(t - .35, .75, 300, 4000, vel);
function bell(t, m, vel = .12, p = 0) {
  const f = mtof(m), s0 = Math.round(t * SR);
  for (let i = 0; i < SR * 2.2; i++) {
    const tt = i / SR; let x = 0;
    [[1, 1, 2.2], [2.76, .45, 3.5], [5.4, .25, 5], [8.9, .1, 7]].forEach(([h, a, d]) => { x += a * Math.sin(2 * Math.PI * f * h * tt) * Math.exp(-tt * d); });
    const [l, r] = pan(x * vel * Math.min(1, i / 80), p); put(s0 + i, l, r, .45, false);
  }
}
function impact(t) {
  kick(t, .8); svfNoise(t, 1.2, 4000, 400, .18, .5, false, false);
  pad(t, t + .1, [38, 50], .05);
}
function bird(t, vel = .06) {
  const s0 = Math.round(t * SR), notes = 2 + Math.floor(rnd() * 4), base = 2600 + rnd() * 1800, p = rnd() * 1.4 - .7;
  let off = 0;
  for (let k = 0; k < notes; k++) {
    const len = Math.round(SR * (.04 + rnd() * .07)), up = rnd() > .5; let ph = 0;
    for (let i = 0; i < len; i++) {
      const u = i / len, f = base * (up ? 1 + .35 * u : 1.35 - .35 * u) * (1 + .03 * Math.sin(2 * Math.PI * 70 * i / SR));
      ph += f / SR; const env = Math.sin(Math.PI * u) ** 1.5;
      const [l, r] = pan(Math.sin(2 * Math.PI * ph) * env * vel, p); put(s0 + off + i, l, r, .5, false);
    }
    off += len + Math.round(SR * (.02 + rnd() * .05));
  }
}
function breeze(t0, t1, vel = .035) {
  let lo = 0, lo2 = 0; const s0 = Math.round(t0 * SR), s1 = Math.round(t1 * SR);
  for (let i = s0; i < s1; i++) {
    const t = i / SR, u = (t - t0) / (t1 - t0), env = Math.min(1, u * 5) * Math.min(1, (1 - u) * 5);
    const nz = rnd() * 2 - 1; lo += .02 * (nz - lo); lo2 += .02 * (lo - lo2);
    const sw = .6 + .4 * Math.sin(t * .9); put(i, lo2 * vel * 6 * env * sw, lo2 * vel * 6 * env * (1.2 - sw * .4), .2, false);
  }
}

/* ---------------- arrangement ---------------- */
const prog = [[50, 54, 57, 62, 38], [47, 50, 54, 59, 35], [43, 47, 50, 55, 31], [45, 49, 52, 57, 33]];
function groove(t0, t1, opts = {}) {
  for (let bar = 0; t0 + bar * B < t1 - 1e-6; bar++) {
    const tb = t0 + bar * B, ch = prog[bar % 4], len = Math.min(B, t1 - tb);
    pad(tb, tb + len, ch.slice(0, 4), opts.pad ?? .035);
    for (let q = 0; q < 4 && q * b < len; q++) {
      const t = tb + q * b, fade = Math.min(1, (t1 - t) / 2);
      if (opts.drums !== false) { if (q % 2 === 0) kick(t, .38 * fade); else clap(t, .1 * fade); shaker(t + b / 2, .035 * fade, .3); }
      bass(t, ch[4], b * .9, .12 * fade);
      const arp = [ch[0] + 12, ch[1] + 12, ch[2] + 12, ch[3] + 12, ch[2] + 12, ch[1] + 12, ch[3] + 12, ch[2] + 24];
      for (let e = 0; e < 2; e++) pluck(t + e * b / 2, mtof(arp[(q * 2 + e) % 8]), (.1 + (e ? 0 : .03)) * fade, .9, e ? .5 : -.5, .3);
    }
  }
}
// gentle open, then the bed through the product tour
groove(0, PC.c1.t0, { drums: false });
groove(PC.c1.t0, PC.c7.t0 + 1.2);
// soft clicks on remote presses (no whooshes anywhere)
function click(t) { const s0 = Math.round(t * SR); for (let i = 0; i < SR * .03; i++) { const tt = i / SR, x = Math.sin(2 * Math.PI * 2400 * tt) * Math.exp(-tt * 260) * .12; put(s0 + i, x, x * .9, .05, false); } }
SEGS.filter(s => s.remote).forEach(s => KEYS[s.clip].filter(k => !k.key.startsWith("event") && k.t >= s.s0 && k.t < s.s1).forEach(k => click(vt(s.id, k.t))));
bell(vt("five", 33.9), 81, .07, .4); bell(vt("one", 43.85), 78, .07, .4);
// the calm: music has faded during the card; only a breeze and birds while it draws
breeze(SG.draw_a.t0, SG.draw_b.t1 + .3, .045);
for (let t = SG.draw_a.t0 + .6; t < SG.draw_b.t1 - .3; t += .35 + rnd() * .9) bird(t, .055 + rnd() * .05);
pad(SG.draw_a.t0 + 1, SG.draw_b.t1 - .5, [62, 66, 69], .015);
// back for screen time, values, end
groove(PC.stats.t0, PC.end.t0);
[0, 1].forEach(k => bell(PC.stats.t0 + 3.5 + k * 6.9, [79, 83][k], .04));
pad(PC.end.t0, T_OUT - .6, [50, 54, 57, 62, 66], .045); bass(PC.end.t0, 38, 3, .15);
for (let k = 0; k < 4; k++) pluck(PC.end.t0 + .1 + k * b, mtof([74, 78, 81, 86][k]), .18, 2.5, (k - 1.5) * .4, .6);

/* ---------------- reverb + master ---------------- */
function reverb(inp, off) {
  const out = new Float32Array(N), combs = [1116, 1188, 1277, 1356, 1422, 1491].map(d => ({ d: d + off, buf: new Float32Array(d + off), i: 0, lp: 0 }));
  const aps = [556, 441, 341].map(d => ({ d: d + off, buf: new Float32Array(d + off), i: 0 }));
  for (let n = 0; n < N; n++) {
    let s = 0;
    for (const c of combs) { const y = c.buf[c.i]; c.lp = y * .75 + c.lp * .25; c.buf[c.i] = inp[n] + c.lp * .84; c.i = (c.i + 1) % c.d; s += y; }
    for (const a of aps) { const y = a.buf[a.i]; a.buf[a.i] = s + y * .5; s = y - s; a.i = (a.i + 1) % a.d; }
    out[n] = s * .12;
  }
  return out;
}
const rl = reverb(sendL, 0), rr = reverb(sendR, 23);
let peak = 0;
for (let n = 0; n < N; n++) { L[n] = Math.tanh((L[n] + rl[n]) * 1.1); R[n] = Math.tanh((R[n] + rr[n]) * 1.1); peak = Math.max(peak, Math.abs(L[n]), Math.abs(R[n])); }
const g = 0.89 / peak, fadeStart = (T_OUT - .9) * SR;
const buf = Buffer.alloc(44 + N * 4);
buf.write("RIFF", 0); buf.writeUInt32LE(36 + N * 4, 4); buf.write("WAVEfmt ", 8); buf.writeUInt32LE(16, 16); buf.writeUInt16LE(1, 20); buf.writeUInt16LE(2, 22);
buf.writeUInt32LE(SR, 24); buf.writeUInt32LE(SR * 4, 28); buf.writeUInt16LE(4, 32); buf.writeUInt16LE(16, 34); buf.write("data", 36); buf.writeUInt32LE(N * 4, 40);
for (let n = 0; n < N; n++) {
  const f = n > fadeStart ? Math.max(0, 1 - (n - fadeStart) / (.9 * SR)) : 1;
  buf.writeInt16LE(Math.round(L[n] * g * f * 32767), 44 + n * 4); buf.writeInt16LE(Math.round(R[n] * g * f * 32767), 46 + n * 4);
}
fs.writeFileSync(process.argv[2] || "soundtrack.wav", buf);
console.log("wrote", (N / SR).toFixed(1), "s, peak", peak.toFixed(2));
