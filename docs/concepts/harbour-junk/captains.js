// Harbour Junk: four exploratory captains. Concept motion rig, not final art and not in the game.
// Units are game units (DU). Origin: boat centre at the waterline, y up is negative, facing right.
// Launcher pivot (0,-24), 35-unit muzzle and the 38-unit body limit are the game's real numbers.
const INK = '#2b1c22', ART = '../art/';
let uid = 0;
const pic = (n, x, y, w, h) => `<image href="${ART}${n}.png" x="${x}" y="${y}" width="${w}" height="${h}"/>`;
const T = (t, s) => `<g transform="${t}">${s}</g>`;
const fill = (d, c, o = 1) => `<path d="${d}" fill="${c}"${o < 1 ? ` opacity="${o}"` : ''}/>`;
const line = (d, c = INK, w = 1.6, o = 1) => `<path d="${d}" fill="none" stroke="${c}" stroke-width="${w}" stroke-linecap="round" stroke-linejoin="round"${o < 1 ? ` opacity="${o}"` : ''}/>`;
const oval = (x, y, a, b = a) => `M${x - a} ${y}a${a} ${b} 0 1 0 ${2 * a} 0a${a} ${b} 0 1 0 ${-2 * a} 0z`;
const mix = (a, b, t) => a + (b - a) * t, clamp = (v, a = 0, b = 1) => Math.max(a, Math.min(b, v));

/** One lit solid: light edge upper left, shadow plane lower right, marks clipped to the shape, ink outline. */
function solid(d, [light, base, shade], marks = '', o = {}) {
  const id = 'k' + uid++, { sx = 5, sy = 3.5, rim = 1.7, w = 2.4 } = o;
  return `<clipPath id="${id}"><path d="${d}"/></clipPath><clipPath id="${id}r"><path d="${d}" transform="translate(${rim} ${rim})"/></clipPath>`
    + `<g clip-path="url(#${id})">${fill(d, light)}<g clip-path="url(#${id}r)">${fill(d, shade)}${T(`translate(${-sx} ${-sy})`, fill(d, base))}</g>${marks}</g>` + line(d, INK, w);
}

// ---------- faces ----------
function eye(x, y, r, lid, tilt, m, skin, bag) {
  const id = 'e' + uid++, h = r * 1.13, d = oval(x, y, r, h), px = x + m.lx * r * .48, py = y + m.ly * r * .52, p = r * m.pupil;
  const cover = h * 1.62 * clamp(lid), top = y - h - 6;
  return `<clipPath id="${id}"><path d="${d}"/></clipPath>` + fill(d, '#fff3d6')
    + `<g clip-path="url(#${id})">${fill(oval(x + r * .25, y + h * .2, r * 1.02, h), '#e9cfa6', .55)}${fill(oval(x - r * .16, y - h * .06, r * .98, h * .98), '#fff3d6')}${fill(oval(px, py, p, p * 1.12), INK)}`
    + T(`rotate(${tilt} ${x} ${y})`, fill(`M${x - r * 2.4} ${top - 8}h${r * 4.8}V${top + 6 + cover}Q${x} ${top + 9 + cover} ${x - r * 2.4} ${top + 6 + cover}z`, skin[1]) + fill(oval(x - r * .3, y - h * .75, r * .62, h * .34), skin[0], .8) + (lid > .75 ? line(`M${x - r * .7} ${y - h * .1}Q${x} ${y + h * .12} ${x + r * .7} ${y - h * .1}`, skin[2], 1.4) : '') + line(`M${x - r * 2.4} ${top + 6 + cover}Q${x} ${top + 9 + cover} ${x + r * 2.4} ${top + 6 + cover}`, INK, 2))
    + `</g>` + line(d, INK, 2) + (bag ? line(`M${x - r * .75} ${y + h + 2}Q${x} ${y + h + 4.6} ${x + r * .8} ${y + h + 1.6}`, skin[2], 1.7) : '');
}
/** Mouth morphs between shapes: w width, o open, c curve (+ smile), k skew, t teeth, g tongue out, z wobble. */
function mouth(x, y, m, size, time) {
  const w = size * m.mw / 2, k = m.mk * size * .22, z = m.mz * Math.sin(time * 27) * 1.6, A = [x - w, y + k + z], B = [x + w, y - k - z];
  const cy = m.mc * size * .42, up = `${x} ${y + cy * 1.1 - m.mo * 1.5 + z}`, open = m.mo * size * .82;
  if (open < 1.5) return line(`M${A}Q${up} ${B}`, INK, 2.3) + line(`M${B[0] - 1.6} ${B[1] - 2.2}q2.6 .6 2.4 3.4`, INK, 1.6) + (m.mg > .1 ? tongue(x + w * .35, y + cy * .35, m.mg * size * .5) : '');
  const id = 'm' + uid++, d = `M${A}Q${up} ${B}C${B[0] + 1} ${B[1] + open * .75} ${x + w * .62} ${y + cy + open} ${x} ${y + cy * .8 + open}C${x - w * .62} ${y + cy + open} ${A[0] - 1} ${A[1] + open * .75} ${A}z`;
  const bite = m.mt > .5, n = 4;
  return `<clipPath id="${id}"><path d="${d}"/></clipPath>` + fill(d, '#4c1628') + `<g clip-path="url(#${id})">` + fill(oval(x + w * .1, y + cy + open * 1.02, w * .7, open * .42), '#e8697a')
    + fill(`M${A[0] - 2} ${A[1] - 6}Q${up} ${B[0] + 2} ${B[1] - 6}V${y + cy * .55 + 1.6 + open * mix(.16, 1.3, clamp(m.mt))}H${A[0] - 2}z`, '#fff3d6')
    + (bite ? [...Array(n)].map((_, i) => line(`M${mix(A[0], B[0], (i + 1) / (n + 1))} ${y - 9}v${open + 24}`, '#b99a78', 1.1)).join('') + line(`M${A[0]} ${A[1] + open * .45 + cy * .45}Q${x} ${y + cy + open * .5} ${B[0]} ${B[1] + open * .45 + cy * .45}`, '#b99a78', 1.1) : '')
    + '</g>' + line(d, INK, 2.2);
}
const tongue = (x, y, s) => solid(`M${x - s * .5} ${y}q${s * .02} ${s * 1.35} ${s * .72} ${s * 1.2}q${s * .62} ${-s * .2} ${s * .3} ${-s * 1.3}z`, ['#f7a0a4', '#e8697a', '#c04a62'], '', { sx: 1.4, sy: 1, rim: .8, w: 1.7 });
const brow = (x, y, w, tilt, c, h = 4) => T(`translate(${x} ${y}) rotate(${tilt})`, solid(`M${-w} ${h * .35}Q${-w * .2} ${-h} ${w} ${-h * .15}Q${w * .95} ${h * .8} ${w * .2} ${h * .55}Q${-w * .5} ${h * .5} ${-w} ${h * .35}z`, c, '', { sx: 1, sy: 1.2, rim: .7, w: 1.8 }));
function face(m, s, o, time) {
  const { y, r1, r2, gap, mx = 0, my = 14, size = 16, bags = 1, brows } = o, x = o.x + m.turn;
  return eye(x - gap, y, r1, m.l, m.tilt, m, s, bags) + eye(x + gap, y - 1.8, r2, m.r, -m.tilt * .7, m, s, bags)
    + (brows ? brow(x - gap, y - r1 - 4 - m.brow * 4, r1 * 1.15, m.tilt * 1.1 - 4, brows) + brow(x + gap, y - r2 - 5 - m.brow * 5.5, r2 * 1.2, -m.tilt * .9 + 6, brows) : '')
    + mouth(x + mx, y + my, m, size, time);
}

// ---------- limbs: hands really wrap the barrel ----------
const onBarrel = (along, off, aim) => { const r = -aim * Math.PI / 180; return [along * Math.cos(r) - off * Math.sin(r), -24 + along * Math.sin(r) + off * Math.cos(r)]; };
const arm = (a, e, b, c, w) => { const d = `M${a}Q${e} ${b}`; return line(d, INK, w + 4.4) + line(d, c[2], w) + T('translate(-.9 -.9)', line(d, c[1], w - 1.7)) + T('translate(-1.5 -1.5)', line(d, c[0], w * .2, .8)); };
const HAND = {
  claw: (c, o) => T(`rotate(${-o * 16})`, solid('M-5 4C-9-1-7-9 0-11C1-7-1-5 0-3C-1 1 1 5-5 4z', c, '', { sx: 1.8, sy: 1, rim: .9, w: 2 })) + T(`rotate(${o * 22})`, solid('M-5 5C-4-1 1-3 3-9C9-6 9 3 3 6C0 7.5-4 7-5 5z', c, fill(oval(0, 3, 1.1), c[2], .6), { sx: 2, sy: 1.4, rim: .9, w: 2 })),
  mitt: (c, o) => o > .5 ? solid('M-5 6C-8 0-9-6-6-7C-4-7.5-3-4-3-3C-3.5-9-2-11 0-11C2-11 1.6-6 1.6-4C2.5-9 5-9.5 5.6-8C6-6 4.4-2 4.4-1C6-4 8.6-4 8.4-2C8 2 5 7 1 8z', c, '', { sx: 1.8, sy: 1, rim: .9, w: 2 })
    : solid('M-6.5-3C-6-7-2-7.5 0-6.6C3-7.6 6.5-6 6.6-2.5C7.4 1 6 5 2 5.6C-2 6.6-6.6 4-6.5-3z', c, line('M-2.2-6.5Q-3.4-3-2.6-.6M1.8-6.6Q.8-3 1.6-.4', INK, 1.3, .8), { sx: 1.8, sy: 1.2, rim: .9, w: 2 }),
  fin: (c, o) => o > .5 ? solid('M-4 7C-10 0-10-9-5-12C-4-9-3-8-2-7C-1-12 2-14 4-13C4-10 4-8 5-6C7-9 9-9 10-7C10 0 5 8 0 9z', c, line('M-4-5L-1 2M3-7L2 1', c[2], 1.4), { sx: 2, sy: 1, rim: .9, w: 2 })
    : solid('M-7 3C-9-4-3-8 3-7C8-7 9-3 6.5-2C9-1 8.6 2 6 2.4C7 5 4 6.4 1 6C-3 7-6 6-7 3z', c, line('M6-2L1-1.4M6 2.3L1 2', INK, 1.3, .8), { sx: 2, sy: 1.2, rim: .9, w: 2 }),
  tentacle: (c, o) => o > .5 ? line('M0 8C-3 1 2-4 0-10C-1-14 5-15 5-11', INK, 9.6) + line('M0 8C-3 1 2-4 0-10C-1-14 5-15 5-11', c[1], 5.4) + [[-1, 2], [1, -3], [.6, -8]].map(([x, y]) => fill(oval(x + 1.6, y, 1.2), '#ffd9c9')).join('')
    : line('M-7 4C-8-6 6-8 7-1C7 4 0 5-1 1', INK, 9) + line('M-7 4C-8-6 6-8 7-1C7 4 0 5-1 1', c[1], 5) + [[-5, -1.6], [-.6, -4.6], [4.6, -3]].map(([x, y]) => fill(oval(x, y, 1.2), '#ffd9c9')).join('')
};
const hand = (k, c, [x, y], rot, open) => T(`translate(${x} ${y}) rotate(${rot})`, HAND[k](c, open));

// ---------- the four ----------
const puff = (x, y, r, o) => o < .03 ? '' : `<g opacity="${clamp(o)}">${fill(oval(x, y, r) + oval(x + r * .9, y - r * .35, r * .72) + oval(x - r * .7, y - r * .5, r * .62), '#fffaf0')}${fill(oval(x + r * .35, y + r * .35, r * .6), '#c9d8dc', .7)}</g>`;
const COPPER = ['#f7c987', '#cf8647', '#94502f'], TIN = ['#e98a68', '#b9493a', '#7b2b2f'], BRASS = ['#ffe6a0', '#d9a441', '#96652a'], RUBBER = ['#7cc4a4', '#34806c', '#1c5250'];
const CAPTAINS = {
  pip: { name: 'Pip', item: 'Dented kettle', temper: 'Boils over at everything. Apologises to nobody.', gag: 'Blows his lid when he fires, and steams for a while afterwards.', skin: ['#ffb070', '#ef6f35', '#b53f2a'], hand: 'claw', armW: 6.4, sh: [[-19, -31], [18, -27]], lean: 1, ball: '#ed626a',
    back: (m) => line('M-20-39C-37-45-39-13-21-12', INK, 9.6) + line('M-20-39C-37-45-39-13-21-12', '#5d3a35', 5.4) + line('M-22-39.6C-34-42-36.6-26-32-18', '#a56f56', 1.7)
      + solid('M16-32C27-33 27-46 31-53L38.5-49.5C36-43 36-20 17-13z', COPPER, line('M29-50L36-46', INK, 1.4, .6)),
    creature(m, t) { const s = this.skin; return solid('M-19-34C-23-66-13-76 1-76C16-76 22-62 18-34z', s, fill(oval(-10, -44, 1.6) + oval(-6, -46, 1.1) + oval(11, -45, 1.5), s[2], .5))
      + face(m, s, { x: -3, y: -61, r1: 8.6, r2: 6.7, gap: 8.2, mx: -2, my: 13, size: 18 }, t); },
    shell(m) { return solid('M-22-42C-32-26-29-6-21 2H21C29-6 31-26 21-42C10-37.5-11-37.5-22-42z', COPPER, fill('M-18-35C-25-24-23-10-19-4C-20-16-18-26-12-34z', '#fff2cf', .75) + line('M-26-13C-10-8 12-8 27-13', '#7d4129', 1.5, .8) + line('M8-31l6 4l-1 6M-15-22l4 5', '#7d4129', 1.5, .8) + solid('M-9-20l9-2l2 8l-9 2z', ['#dce3df', '#9fb0b0', '#64777d'], '', { sx: 1, sy: 1, rim: .8, w: 1.5 }), { sx: 7 })
      + solid('M-24-43C-11-38 12-38 24-43C24.6-46 23-47 22-47.4C10-42.6-11-42.6-22-47.4C-24-46.6-24.6-45-24-43z', COPPER, '', { sx: 1, sy: 1.4, rim: 1, w: 2 }); },
    top(m, t) { const r = m.rattle * Math.sin(t * 46) * 2.2; return T(`translate(${m.pop * .22} ${-m.pop}) rotate(${m.pop * 1.5 + r} 0 -70)`, solid('M-22-68C-21-81-8-85 1-85C12-85 21-79 21.5-68C10-63-11-63-22-68z', COPPER, fill('M-15-72C-12-80-5-82-2-82C-8-78-10-74-10-69z', '#fff2cf', .75) + line('M8-80l4 3', '#7d4129', 1.5), { sx: 6 }) + solid(oval(0, -88, 4.6, 4.2), ['#a56f56', '#6b423a', '#452a2c'], '', { sx: 1.6, sy: 1.2, w: 2 })); },
    fx(m, t) { const p = u => { const q = (t * 1.5 + u) % 1; return puff(36 + q * 9, -55 - q * 20, 2 + q * 4.6, m.gag * (1 - q)); }; return p(0) + p(.33) + p(.66) + (m.pop > 9 ? puff(-7, -78, 3.4, m.pop / 22) + puff(9, -80, 4.2, m.pop / 22) : ''); } },

  boo: { name: 'Boo', item: 'Storm lantern', temper: 'Dramatic. Afraid of the dark, which is awkward.', gag: 'His flame is his mood: it flares when he fires and nearly dies when he is hit.', skin: ['#fbf4ff', '#dcc8ee', '#9a7dbd'], hand: 'mitt', armW: 5.6, sh: [[-19, -30], [19, -28]], lean: 1, ball: '#4eacd7',
    back: () => line('M-12-79C-14-98 14-98 12-79', INK, 6.6) + line('M-12-79C-14-98 14-98 12-79', '#8b97a0', 2.9),
    behind: m => fill('M-21-66H21V-8H-21z', '#2b3350') + fill('M-21-66H21V-8H-21z', '#ffd977', .1 + m.gag * .3) + fill(oval(0, -44, 17, 21), '#ffe9a8', .15 + m.gag * .4),
    creature(m, t) { const s = this.skin, f = m.gag, w = Math.sin(t * 9) * 1.4 + Math.sin(t * 15) * .7, h = 10 + f * 9; return solid(`M-15-6C-20-26-19-42-14-54C-11-${61} -6-60 -5-${58 + h * .55}C-1-${60} ${1 + w}-${62 + h * .5} ${3 + w}-${60 + h}C7-${62 + h * .3} 5-60 8-59C15-54 20-36 15-6z`, s, fill(oval(-9, -24, 2.4, 3.4), s[0], .8) + fill('M-12-6C-6-12 8-12 13-6z', '#ffd977', .5))
      + face(m, s, { x: -3, y: -50, r1: 8, r2: 6.4, gap: 7.6, mx: -1.5, my: 13, size: 16 }, t); },
    shell() { return fill('M-20-64H-13L-17-10H-20zM7-64H11L4-10H1z', '#ffffff', .3) + line('M-21-66V-8M21-66V-8', INK, 7) + line('M-21-66V-8M21-66V-8', TIN[1], 3.2) + line('M-21.8-64V-12M20.2-64V-12', TIN[0], 1.1)
      + solid('M-25-10H25L22 2H-22z', TIN, fill('M-20-7H-6V-5H-20z', TIN[0]) + fill(oval(14, -4, 1.5), INK, .5)); },
    top(m, t) { const r = m.rattle * Math.sin(t * 40) * 1.6; return T(`translate(0 ${-m.pop * .55}) rotate(${m.pop * .7 + r} 18 -66)`, solid('M-26-65L-15-79H15L26-65Q0-60-26-65z', TIN, fill('M-19-67L-11-77H-6L-12-66z', '#ffc2a0', .8) + line('M2-72l5 3', TIN[2], 1.5), { sx: 6 }) + solid('M-11-79L-8-85H8L11-79z', TIN, '', { sx: 3, sy: 1, w: 2 })); },
    fx: (m, t) => m.gag < .12 ? puff(2 + Math.sin(t * 3) * 3, -92 - (t * 9 % 10), 3.4, .8 - (t * 9 % 10) / 14) : m.gag > .85 ? line('M-33-52l-6-2M-31-66l-5-5M33-52l6-2M31-66l5-5', '#ffd977', 2.4, clamp(m.gag * 1.4 - .9)) : '' },

  puddle: { name: 'Puddle', item: 'Leaky wellington', temper: 'Loud, wrong and completely sure of it.', gag: 'The loose sole shouts along, and the hole in the toe squirts.', skin: ['#ffeb8a', '#f2ba2c', '#c17a1f'], hand: 'fin', armW: 6, sh: [[-17, -32], [10, -30]], lean: .9, ball: '#7ac74f',
    back: () => '',
    creature(m, t) { const s = this.skin; return solid('M-20-36C-25-72-18-82-5-82C10-82 17-72 12-36z', s, fill(oval(8, -52, 3, 2), '#f58a4b', .6))
      + line('M-6-81C-9-88-5-92-1-92M-3-81C-1-88 5-89 7-86', INK, 4.4) + line('M-6-81C-9-88-5-92-1-92M-3-81C-1-88 5-89 7-86', s[1], 1.9)
      + face(m, s, { x: -5, y: -69, r1: 8.4, r2: 6.8, gap: 8, mx: 0, my: 13, size: 17, brows: ['#c98a4b', '#8a4a2c', '#5e2f25'] }, t); },
    shell(m) { const j = m.mo * 13; return T(`rotate(${j} -18 0)`, solid('M-24-3H37C39 0 38 4 35 4H-22C-25 3-25 0-24-3z', ['#5c6b66', '#2c4543', '#16292c'], '', { sx: 1, sy: 1.6, w: 2.2 })) + (j > 3 ? fill(`M-16-3L36-3L35 ${j * .6}z`, '#4c1628') : '')
      + solid('M-23-50H13V-29C27-29 37-21 37-4H-23z', RUBBER, fill('M-18-43C-20-30-20-20-18-10L-13-11C-15-22-15-32-13-43z', '#d6f7e0', .75) + fill('M18-24C26-23 31-18 32-13L28-13C26-18 22-20 17-20z', '#d6f7e0', .6) + line('M13-29C9-26 4-26 0-28M12-21C8-18 4-18 1-19', RUBBER[2], 1.7) + T('rotate(12 -8 -20)', solid('M-13-25h9v9h-9z', ['#f7a187', '#d6543f', '#97303a'], line('M-11-23l5 5M-6-23l-5 5', '#fff3d6', 1.2, .8), { sx: 1, sy: 1, rim: .8, w: 1.5 })), { sx: 7 })
      + solid('M-26-53H16V-45H-26z', RUBBER, '', { sx: 1, sy: 2, w: 2.1 }) + fill(oval(31, -14, 2.4, 3), INK); },
    top: () => '',
    fx(m, t) { const n = [...Array(5)].map((_, i) => { const q = (t * 2.1 + i / 5) % 1, x = 33 + q * (8 + m.gag * 12), y = -14 - Math.sin(q * 2.6) * (3 + m.gag * 15) + q * 11; return `<g opacity="${clamp(m.gag * 2) * (1 - q * .6)}">${fill(oval(x, y, 2.5 - q, 3.1 - q), '#8fe0ee')}${line(oval(x, y, 2.5 - q, 3.1 - q), '#2f7f98', .8)}</g>`; }); return n.join(''); } },

  tenta: { name: 'Tenta', item: 'Beach umbrella', temper: 'Has opinions about the weather, and about you.', gag: 'Her umbrella acts for her: it snaps open, hides her, or blows inside out.', skin: ['#f3a3b4', '#c25a83', '#7d3264'], hand: 'tentacle', armW: 6.6, sh: [[-16, -28], [15, -26]], lean: 1, ball: '#a86cd0',
    back: (m, t) => [[-15, -1], [15, 1]].map(([x, d]) => { const p = `M${x}-14C${x + d * 9}-16 ${x + d * 14}-8 ${x + d * (17 + Math.sin(t * 2.6 + d) * 1.5)}-2`; return line(p, INK, 10) + line(p, '#7d3264', 5.8) + line(p, '#c25a83', 3.4); }).join('')
      + T(`rotate(${m.pop * .5} 0 -40)`, line('M7-86V-20', INK, 6) + line('M7-86V-20', '#e8c88c', 2.8)),
    creature(m, t) { const s = this.skin; return solid('M-18 2C-27-16-25-32-20-42C-17-60-7-66 1-65C13-65 21-54 20-40C25-28 26-14 17 2C12 7 8 3 6-1C2 5-3 5-6-1C-9 4-14 6-18 2z', s, fill(oval(-13, -50, 2.4, 1.7) + oval(-9, -56, 1.5, 1.2) + oval(15, -45, 1.8, 1.4), s[2], .55) + fill('M-19-34C-19-46-13-56-7-60C-11-52-14-42-14-32z', s[0], .8) + [[-10, -13], [-7, -7], [9, -12]].map(([x, y]) => fill(oval(x, y, 2), '#ffd9c9', .9)).join(''), { sx: 6 })
      + face(m, s, { x: -5, y: -50, r1: 8.6, r2: 6.8, gap: 8.2, mx: -2, my: 13.4, size: 17 }, t); },
    shell: () => '',
    top(m, t) { // gag: 1 open, 0 closed over the eyes, -1 inside out
      const o = m.gag, inv = clamp(-o), open = clamp(o, 0, 1.2), W = o >= 0 ? mix(14, 36, open) : mix(14, 33, inv), hub = mix(-88, -72, inv), rib = o >= 0 ? mix(-42, -58, open) : mix(-42, -100, inv), H = [6, hub];
      const E = [-1, -.42, .42, 1].map(k => [3 + k * W, rib + (Math.abs(k) < .9 ? mix(2, -3, inv) : 0)]), dip = mix(-5.5, 5, inv);
      const q = p => { const near = Math.abs(p[0] - 3) < W * .6; return `${mix(H[0], p[0], near ? .75 : .8)} ${o >= 0 ? mix(-72, -91, open) + (near ? 2 : 4) : mix(-60, hub + 1, inv)}`; };
      const seg = (a, b) => `M${H}Q${q(a)} ${a}Q${(a[0] + b[0]) / 2} ${(a[1] + b[1]) / 2 + dip} ${b}Q${q(b)} ${H}z`;
      const RED = ['#ff9a7a', '#dc4b3e', '#9a2c3c'], CREAM = ['#fffaf0', '#f3dfb8', '#c9a27a'], DARK = ['#c9534a', '#9a2c3c', '#6d1f35'];
      return T(`rotate(${-6 + m.pop * .6 + Math.sin(t * 2.1) * 1.2 + m.rattle * Math.sin(t * 38) * 2} 6 -46)`, (inv > .3 ? line(`M6 ${hub}V-103`, INK, 5.4) + line(`M6 ${hub}V-103`, '#e8c88c', 2.4) : '') + solid(seg(E[0], E[1]), inv > .3 ? DARK : RED, '', { sx: 2 }) + solid(seg(E[2], E[3]), inv > .3 ? DARK : RED, '', { sx: 6 }) + solid(seg(E[1], E[2]), CREAM, '', { sx: 4 })
        + solid(oval(6, inv > .3 ? -105 : hub - 2, 3, 3), BRASS, '', { sx: 1, sy: 1, rim: .7, w: 1.8 })); },
    fx: (m, t) => m.gag < -.4 ? line('M-30-88q-6-3-4-9M42-90q7-2 6-9', '#fffaf0', 2.2, .9) : '' }
};

// ---------- acting ----------
const REST = { l: .4, r: .24, tilt: 9, lx: .5, ly: .05, pupil: .4, brow: 0, mw: .95, mo: 0, mc: .16, mk: .55, mt: 0, mg: 0, mz: 0, sq: 1, lift: 0, lean: 0, pop: 0, gag: .35, rattle: 0, up: 0, free: 0, rise: 0, turn: 0, kick: 0, dip: 0, shake: 0 };
const ACT = {
  idle: {}, blink: { l: 1, r: 1 },
  aim: { rise: 3, l: .97, r: .3, tilt: 13, lx: .75, ly: -.5, pupil: .33, mg: 1, mw: .7, mk: .2, mc: .05, sq: .97, lean: -3, brow: -.3 },
  windup: { rise: -7, l: .62, r: .55, tilt: 20, lx: .7, ly: -.35, pupil: .3, mw: 1.1, mo: .42, mt: 1, mk: 0, mc: 0, sq: .83, lean: -9, rattle: 1, gag: .12, brow: -.6, pop: -1 },
  fire: { rise: 9, l: 0, r: 0, tilt: 0, lx: .3, ly: -.5, pupil: .25, mw: 1.2, mo: 1, mk: .1, mc: .1, sq: 1.13, lift: 3, lean: -13, pop: 17, gag: 1, brow: 1 },
  hurt: { rise: -2, l: .05, r: .8, tilt: -16, lx: -.6, ly: .5, pupil: .18, mw: .7, mo: .6, mk: -.6, mc: -.3, sq: .84, lean: -13, pop: 15, gag: .05, shake: .6, brow: .8 },
  rising: { rise: 5, l: 0, r: 0, tilt: -18, lx: 0, ly: .8, pupil: .19, mw: 1.15, mo: .4, mt: 1, mz: 1, mk: 0, mc: -.35, sq: 1.1, lift: 4, lean: 3, pop: 3, gag: .15, rattle: .7, up: .5, shake: 1, brow: 1 },
  item: { rise: 4, l: .3, r: .1, tilt: -6, lx: -.6, ly: -.7, pupil: .42, mw: 1.1, mo: .5, mt: .3, mc: .6, mk: .3, sq: 1.05, lift: 2, lean: -4, pop: 4, gag: .7, free: 1, brow: .5 },
  victory: { rise: 8, l: .5, r: .5, tilt: -19, lx: .4, ly: -.2, pupil: .42, mw: 1.35, mo: .85, mt: .6, mc: .75, mk: .1, sq: 1.08, lift: 6, lean: 5, pop: 10, gag: 1, up: 1, brow: .7 },
  defeat: { rise: -6, l: .62, r: .58, tilt: -17, lx: -.1, ly: .7, pupil: .36, mw: .75, mc: -.45, mk: -.1, sq: .88, lean: 6, gag: .1, brow: .4 },
  sinking: { rise: 1, l: .55, r: .5, tilt: 2, lx: .95, ly: .05, pupil: .38, mw: .6, mc: -.05, mk: 0, lean: 9, dip: 1, gag: .1, up: .22 }
};
// Tenta's umbrella uses gag as open/closed/inverted instead of strength.
const OWN = { tenta: { idle: .92, blink: .92, aim: .8, windup: .5, fire: 1.12, hurt: -1, rising: .12, item: 1, victory: 1.1, defeat: .22, sinking: -.7 }, puddle: { idle: .12, blink: .12, aim: .1, defeat: .4, sinking: .9, rising: .8, hurt: .7, victory: .8 } };
const target = (id, act) => { const m = { ...REST, ...ACT[act] }; if (OWN[id]?.[act] != null) m.gag = OWN[id][act]; if (id == 'tenta') { m.pop *= .7; m.rise *= .35; } if (id == 'boo') m.rise *= .6; return m; };
// stiffness, damping: eyes snap, bodies bounce, loose parts overshoot and settle.
const SPRING = { l: [900, 52], r: [900, 52], lx: [500, 38], ly: [500, 38], pupil: [600, 40], mg: [500, 34], mt: [700, 50], pop: [190, 9], gag: [130, 11], sq: [420, 17], lean: [260, 15], lift: [300, 14], rise: [340, 17], turn: [200, 24], kick: [520, 26], up: [240, 17], free: [240, 16], dip: [14, 7], rattle: [300, 30], shake: [300, 30] };
class Actor {
  constructor(id, act = 'idle') { this.id = id; this.t = 0; this.act = act; this.m = target(id, act); this.v = {}; for (const k in this.m) this.v[k] = 0; this.blinkAt = 1.4; }
  play(act) { if (act == this.act) return; this.act = act; if (act == 'fire') { this.v.kick += 150; this.v.pop += 190; } if (act == 'hurt') { this.v.lean -= 170; this.v.pop += 120; } if (act == 'victory') this.v.lift += 60; }
  step(dt) {
    for (let n = Math.ceil(dt / .008), h = dt / n; n--;) {
      this.t += h; if (this.t > this.blinkAt + .13) this.blinkAt = this.t + 2.1 + (Math.sin(this.t * 7) + 1) * 1.3;
      const g = target(this.id, this.act), b = this.t > this.blinkAt && !['fire', 'hurt', 'rising'].includes(this.act); if (b) g.l = g.r = 1.02;
      if (this.act == 'victory') g.lift += Math.abs(Math.sin(this.t * 6.2)) * 5;
      if (this.id == 'boo' && this.act == 'windup') g.gag = .5;
      for (const k in g) { const [s, d] = SPRING[k] || [420, 30]; this.v[k] += (s * (g[k] - this.m[k]) - d * this.v[k]) * h; this.m[k] += this.v[k] * h; }
    }
    return this;
  }
  /** aim in degrees: 0 toward the rival, 90 up. */
  draw(aim = 52, boat = 0, o = {}) {
    const C = CAPTAINS[this.id], m = this.m, t = this.t, c = C.skin, Z = .93, breath = Math.sin(t * 2.5) * .013, sway = (aim > 48 ? -(aim - 48) * .11 : 0) * C.lean, sh = Math.sin(t * 55) * m.shake * .9, sq = m.sq + breath;
    const k = -m.kick, g1 = onBarrel(-10 + k, 1, aim), g2 = onBarrel(20 + k, 7.5, aim), u = clamp(m.up), fr = clamp(m.free);
    const S = ([x, y]) => { const r = m.lean * Math.PI / 180 * .8, X = x * (2 - sq) * Z, Y = (y + 6) * sq * Z; return [sway + X * Math.cos(r) - Y * Math.sin(r), -6 - m.lift + X * Math.sin(r) + Y * Math.cos(r)]; };
    const s1 = S(C.sh[0]), s2 = S(C.sh[1]), raise = Math.sin(t * 11) * 3 * u;
    const lerp = (a, b, q) => [mix(a[0], b[0], q), mix(a[1], b[1], q)], hBack = lerp(g2, [34 + sway * .3, -70 - raise], u), hFront = lerp(lerp(g1, [-33 + sway * .4, -68 + raise], u), [-32 + sway * .4, -66], fr);
    const eB = [(s2[0] + hBack[0]) / 2 + mix(8, 9, u), Math.max(s2[1], hBack[1]) + mix(5, -4, u)], eF = [(s1[0] + hFront[0]) / 2 - 7 - 6 * Math.max(u, fr), Math.max(s1[1], hFront[1]) + mix(9, -2, Math.max(u, fr))];
    m.turn += (-Math.max(0, aim - 45) * .19 - m.turn) * .5; const up = s => T(`translate(0 ${(-m.rise).toFixed(2)})`, s), pose = s => T(`translate(${(sway + sh).toFixed(2)} ${(-m.lift).toFixed(2)}) rotate(${(m.lean * .8).toFixed(2)} 0 -6) translate(0 -6) scale(${((2 - sq) * Z).toFixed(3)} ${(sq * Z).toFixed(3)}) translate(0 6)`, s);
    const rotF = Math.max(u, fr) > .5 ? -16 : -aim + 60, flash = this.act == 'fire' && m.kick > 1.2;
    const gun = T(`translate(0 -24) rotate(${-aim})`, pic('gun', (-24 + k).toFixed(2), -20, 64, 40) + (o.noBall ? '' : fill(oval(6.5 + k, 1.5, 4.8), C.ball) + fill(oval(5.2 + k, 0, 1.6), '#fff', .7) + line(oval(6.5 + k, 1.5, 4.8), INK, 1.4)) + (flash ? fill('M37-9L52-15L49-5L64 0L49 5L53 14L37 8z', '#ffb43c') + fill('M37-5L47-7L46-2L55 0L46 2L48 7L37 5z', '#fff6d0') : ''));
    const tin = fr > .3 ? T(`translate(${hFront[0] - 1} ${hFront[1] - 19}) rotate(-8) scale(${fr})`, solid('M-10-8H10V7H-10z', ['#fffaf0', '#f0e2c4', '#bfa27c'], fill('M-2.4-6h4.8v3.6h3.6v4.4h-3.6v3.6h-4.8v-3.6h-3.6v-4.4h3.6z', '#d9483b'), { sx: 2, sy: 2, w: 2 })) : '';
    const im = n => pic(n + boat, -64, -48, 128, 80), dip = m.dip * 20;
    const hands = hand(C.hand, c, hFront, rotF, Math.max(u, fr));
    return T(`translate(0 ${dip.toFixed(1)}) rotate(${(-m.dip * 9).toFixed(1)})`, (o.noBoat ? '' : im('bb')) + pose(C.back(m, t)) 
      + pose((C.behind?.(m, t) || '') + (this.id == 'boo' ? C.creature(m, t) : up(C.creature(m, t))) + C.shell(m, t) + up(C.top(m, t)) + C.fx(m, t)) + (o.noBoat ? '' : im('bf')) + arm(s2, eB, hBack, c, C.armW) + (o.noGun ? '' : gun) + hand(C.hand, c, hBack, u > .5 ? 14 : -aim + 8, u) + arm(s1, eF, hFront, c, C.armW) + tin + hands);
  }
}
/** A settled still of one act; `at` seconds after the act starts from idle. */
const still = (id, act, aim = 52, boat = 0, at = act == 'fire' ? .09 : act == "hurt" ? .3 : 1.1, o) => { const a = new Actor(id).step(.5); a.blinkAt = 1e9; if (act == 'blink') { a.act = 'blink'; } else a.play(act); return a.step(at).draw(aim, boat, o); };
if (typeof module != 'undefined') module.exports = { CAPTAINS, ACT, Actor, still };
