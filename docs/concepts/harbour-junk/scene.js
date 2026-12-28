// Mock match scene over the game's real arena, blocks, boats and water. A concept composition, not a screenshot.
(function (root) {
  const im = (f, x, y, w, h) => `<image href="../art/${f}" x="${x}" y="${y}" width="${w}" height="${h}"/>`;
  const COL = ['red', 'violet', 'gold', 'blue', 'green'], MAP = ['0011  2233', '001 2 2 33', ' 01 2   34', '  1     4 '];
  const blocks = [0, 500].map(o => MAP.map((r, y) => [...r].map((c, x) => c == ' ' ? '' : im(COL[c] + '.png', o + 33 + x * 38 + (y % 2) * 19, 35 + y * 33, 58, 58)).join('')).join('')).join('');
  const BACK = im('arena.jpg', 0, 0, 1000, 560) + blocks + [43, 71, 99, 127, 155, 306, 334, 362, 390, 418].map(y => im('pillar.png', 489.5, y, 20.5, 28.5)).join('') + [0, 1, 2, 3].map(i => im('body.png', i * 256, 452, 256, 256)).join('');
  const CREST = im('crest.png', 0, 438, 512, 32) + im('crest.png', 512, 438, 512, 32);
  const TAG = '<rect x="8" y="531" width="232" height="22" rx="6" fill="#1b1216cc"/><text x="17" y="547" font-family="sans-serif" font-size="13" font-weight="700" fill="#fff">Concept mock-up, not a screenshot</text>';
  const boats = (a, b, aimA, aimB, t = 0) => `<g transform="translate(262 ${452 + Math.sin(t * 2) * 1.6})">${a.draw(aimA, 0)}</g><g transform="translate(738 ${452 - Math.sin(t * 2) * 1.6}) scale(-1 1)">${b.draw(aimB, 1)}</g>`;
  // One rally: seconds, left act, right act.
  const RALLY = [[0, 'idle', 'idle'], [.9, 'aim', 'idle'], [2.1, 'windup', 'idle'], [2.4, 'fire', 'rising'], [2.95, 'idle', 'rising'], [3.3, 'idle', 'hurt'], [4.1, 'item', 'idle'], [5.1, 'idle', 'aim'], [6.1, 'idle', 'windup'], [6.4, 'idle', 'fire'], [6.95, 'rising', 'idle'], [7.3, 'hurt', 'idle'], [8.1, 'defeat', 'victory'], [9.6, 'sinking', 'victory']];
  const LENGTH = 11.4;
  const at = t => RALLY.filter(r => r[0] <= t).pop();
  function shot(t) { // a drawn ball, only so the reactions have a cause
    for (const [s, x0, x1, c] of [[2.42, 283, 738, '#ed626a'], [6.42, 717, 262, '#4eacd7']]) { const u = (t - s) / .86; if (u > 0 && u < 1) return `<circle cx="${x0 + (x1 - x0) * u}" cy="${400 + 20 * u - Math.sin(u * Math.PI) * 178}" r="9" fill="${c}" stroke="#2b1c22" stroke-width="2.2"/>`; }
    return '';
  }
  root.Scene = { BACK, CREST, TAG, boats, RALLY, LENGTH, at, shot };
})(typeof module != 'undefined' ? module.exports : window);
