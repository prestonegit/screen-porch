// v10: a card says it, then the footage shows it alone.
globalThis.PLAN = [
  { card: "c0", dur: 6.0 },
  { card: "c1", dur: 4.4 },
  { seg: "solo",  clip: "r8_solo", s0: 1.0,  s1: 6.9,  rate: 1,   remote: true },
  { card: "c2", dur: 3.6 },
  { seg: "fold",  clip: "r8_jo",   s0: 3.3,  s1: 11.6, rate: 1.2, remote: true },
  { card: "c2b", dur: 5.0 },
  { seg: "groups", clip: "r10_folders", s0: 1.1, s1: 16.0, rate: 1.25, remote: true },
  { card: "c3", dur: 6.4 },
  { seg: "prof",  clip: "r8_jo",   s0: 0.6,  s1: 3.6,  rate: 1,   remote: true },
  { card: "c4", dur: 3.8 },
  { seg: "apps",  clip: "r8_apps", s0: 1.9,  s1: 4.3,  rate: 1,   remote: true },
  { card: "c5", dur: 6.6 },
  { seg: "leo1",  clip: "r8_leo",  s0: 0.8,  s1: 14.0, rate: 1.1, remote: true },
  { seg: "leo2",  clip: "r8_leo",  s0: 16.4, s1: 19.2, rate: .9,  remote: true, join: true },
  { card: "c6", dur: 7.2 },
  { seg: "five",  clip: "r8_leo",  s0: 33.4, s1: 37.8, rate: 1,   blur: true, badge: ["5 minutes left", 33.9] },
  { seg: "one",   clip: "r8_leo",  s0: 43.4, s1: 46.8, rate: 1,   blur: true, badge: ["1 minute left", 43.85], join: true },
  { card: "c7", dur: 3.8 },
  { seg: "draw_a", clip: "r8_leo", s0: 55.1, s1: 58.4, rate: 2.5, full: true },
  { seg: "draw_b", clip: "r8_leo", s0: 58.4, s1: 71.2, rate: 1,   full: true, join: true },
  { card: "stats", dur: 17.4 },
  { card: "values", dur: 7.0 },
  { card: "end", dur: 6.0 },
];
(() => { let t = 0; for (const p of PLAN) {
  if (p.seg) { if (!p.join) t += .15; p.t0 = +t.toFixed(3); p.t1 = +(t + (p.s1 - p.s0) / p.rate).toFixed(3); t = p.t1; }
  else { t += .15; p.t0 = +t.toFixed(3); p.t1 = +(t + p.dur).toFixed(3); t = p.t1; }
} globalThis.T_OUT = +(t + .2).toFixed(3); })();
globalThis.SEGS = PLAN.filter(p => p.seg).map(p => ({ ...p, id: p.seg }));
