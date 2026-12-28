// node export.js <headless-chromium> [parts]   (Node 22+, ffmpeg on PATH)   Rebuilds previews/. Takes about 5 minutes.
// parts: comma list of sheets, acting, pip-boo, puddle-tenta, size, or a captain's name. Default: all. Runs can go side by side.
const fs = require('fs'), os = require('os'), path = require('path'), { spawn, execFileSync } = require('child_process');
process.chdir(__dirname);
const { CAPTAINS, Actor, still } = require('./captains.js'), { Scene } = require('./scene.js');
const OUT = 'previews', FPS = 25, ids = Object.keys(CAPTAINS), wait = ms => new Promise(r => setTimeout(r, ms));
const LABEL = { idle: 'Idle', blink: 'Blink', aim: 'Aim, 80 degrees', windup: 'Wind up', fire: 'Fire', hurt: 'Hit', rising: 'Water rising', item: 'Item used', victory: 'Victory', defeat: 'Defeat', sinking: 'Sinking' };
const parts = process.argv[3]?.split(','), want = (...k) => !parts || k.some(x => parts.includes(x)), PORT = 9300 + process.pid % 600, STAGE = `.stage-${process.pid}.html`;
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'wb-junk-'));
(async () => {
  fs.mkdirSync(OUT, { recursive: true });
  const chrome = spawn(process.argv[2], ['--no-sandbox', '--disable-gpu', '--hide-scrollbars', '--allow-file-access-from-files', '--remote-debugging-port=' + PORT, `--user-data-dir=${tmp}/p`, 'about:blank'], { stdio: 'ignore' });
  let tab; for (let i = 0; i < 50 && !tab; i++) { await wait(200); try { tab = (await (await fetch(`http://127.0.0.1:${PORT}/json`)).json()).find(t => t.type == 'page'); } catch { } }
  const ws = new WebSocket(tab.webSocketDebuggerUrl), waiting = {}; let n = 0;
  await new Promise(r => ws.onopen = r); ws.onmessage = e => { const m = JSON.parse(e.data); waiting[m.id]?.(m.result); };
  const send = (method, params = {}) => new Promise(r => { waiting[++n] = r; ws.send(JSON.stringify({ id: n, method, params })); });
  // The stage page keeps the art decoded; only the moving layer changes between frames.
  async function stage(w, h, box, back, front = '', bg = '#a9d9ec') {
    fs.writeFileSync(STAGE, `<meta charset=utf-8><body style="margin:0;background:${bg}"><svg id=s width=${w} height=${h} viewBox="${box}" style="display:block">${back}<g id=m></g>${front}</svg>`);
    await send('Emulation.setDeviceMetricsOverride', { width: w, height: h, deviceScaleFactor: 1, mobile: false });
    await send('Page.navigate', { url: 'file://' + path.resolve(STAGE) }); await wait(700);
  }
  const frame = async (svg, file) => { await send('Runtime.evaluate', { expression: `document.getElementById('m').innerHTML=${JSON.stringify(svg)};Promise.all([...document.images].map(i=>i.decode?.())).then(()=>new Promise(r=>requestAnimationFrame(()=>requestAnimationFrame(r))))`, awaitPromise: true }); fs.writeFileSync(file, Buffer.from((await send('Page.captureScreenshot', { format: 'png' })).data, 'base64')); };
  const ff = (...a) => execFileSync('ffmpeg', ['-y', '-loglevel', 'error', '-threads', '2', ...a]);

  for (const id of ids) if (want('sheets', id)) { // reaction sheet
    await stage(1800, 1560, '0 0 900 780', ''); let s = '';
    Object.keys(LABEL).forEach((a, i) => s += `<g transform="translate(${(i % 4) * 225 + 112} ${(i / 4 | 0) * 255 + 182}) scale(1.35)">${still(id, a, a == 'aim' ? 80 : a == 'fire' ? 38 : 52)}<text y="${a == 'sinking' ? 57 : 45}" text-anchor="middle" font-family="sans-serif" font-size="9.5" font-weight="700" fill="#17303a">${LABEL[a]}</text></g>`);
    s += `<filter id="k"><feColorMatrix values="0 0 0 0 .12 0 0 0 0 .08 0 0 0 0 .1 0 0 0 1 0"/></filter><g transform="translate(787 692) scale(1.35)"><g filter="url(#k)">${still(id, 'idle', 52, 0, 1, { noBoat: 1, noGun: 1 })}</g><text y="45" text-anchor="middle" font-family="sans-serif" font-size="9.5" font-weight="700" fill="#17303a">Outline</text></g>`;
    await frame(s, `${OUT}/${id}-reactions.png`);
  }
  for (const id of ids) if (want('acting', 'acting-' + id)) { // acting loop
    await stage(480, 420, '-80 -122 160 140', ''); const a = new Actor(id), L = [[0, 'idle'], [1.2, 'aim'], [2.4, 'windup'], [2.7, 'fire'], [3.25, 'idle'], [4, 'hurt'], [4.8, 'idle'], [5.4, 'rising'], [6.6, 'item'], [7.6, 'victory'], [9, 'defeat'], [10.2, 'idle']], D = `${tmp}/${id}`; fs.mkdirSync(D); let aim = 52;
    for (let i = 0; i < 11 * FPS; i++) { const t = i / FPS, act = L.filter(x => x[0] <= t).pop()[1]; a.play(act); a.step(1 / FPS); aim += ((act == 'aim' || act == 'windup' || act == 'fire' ? 72 : 48) - aim) * .16; await frame(a.draw(aim), `${D}/${String(i).padStart(4, '0')}.png`); }
    ff('-framerate', FPS, '-i', `${D}/%04d.png`, '-vf', 'fps=20,scale=360:-1:flags=lanczos,split[a][b];[a]palettegen=max_colors=96[p];[b][p]paletteuse=dither=none', `${OUT}/${id}-acting.gif`);
  }
  for (const [l, r] of [['pip', 'boo'], ['puddle', 'tenta']]) if (want(l + '-' + r)) { // rally at 1280 x 720, the game's usual size
    await stage(1280, 720, '0 -1.25 1000 562.5', Scene.BACK, Scene.CREST + Scene.TAG, '#0b2733'); const a = new Actor(l), b = new Actor(r), D = `${tmp}/${l}-${r}`; fs.mkdirSync(D); let x = 52, y = 52; b.blinkAt = 2.7;
    for (let i = 0; i < Scene.LENGTH * FPS; i++) { const t = i / FPS, [, p, q] = Scene.at(t); a.play(p); b.play(q); a.step(1 / FPS); b.step(1 / FPS); x += ((['aim', 'windup', 'fire'].includes(p) ? 62 : 48) - x) * .16; y += ((['aim', 'windup', 'fire'].includes(q) ? 62 : 48) - y) * .16; await frame(Scene.shot(t) + Scene.boats(a, b, x, y, t), `${D}/${String(i).padStart(4, '0')}.png`); }
    ff('-framerate', FPS, '-i', `${D}/%04d.png`, '-c:v', 'libx264', '-crf', '21', '-pix_fmt', 'yuv420p', '-movflags', '+faststart', `${OUT}/match-${l}-${r}.mp4`);
    for (const [name, t] of [['fire', 2.52], ['hit', 7.5], ['result', 9]]) fs.copyFileSync(`${D}/${String(Math.round(t * FPS)).padStart(4, '0')}.png`, `${OUT}/match-${l}-${r}-${name}.png`);
  }
  if (want('size')) { // 1:1 pixels at 1280 x 720: today's captains, then the four
    await stage(1140, 190, '0 0 890.6 148.4', '', '', '#8fc9e0'); const old = ['pip', 'boo'].map((c, i) => `<g transform="translate(${75 + i * 148} 122)"><image href="../art/bb${i}.png" x="-64" y="-48" width="128" height="80"/><image href="../art/${c}.png" x="-42.1" y="-92.8" width="84.2" height="84.2"/><image href="../art/bf${i}.png" x="-64" y="-48" width="128" height="80"/><g transform="translate(0 -24) rotate(-50)"><image href="../art/gun.png" x="-24" y="-20" width="64" height="40"/></g></g>`).join('');
    await frame(old + ids.map((c, i) => `<g transform="translate(${371 + i * 148} 122)">${still(c, 'idle', 50, i % 2)}</g>`).join(''), `${OUT}/playing-size.png`);
  }
  ws.close(); chrome.kill(); await wait(400); fs.rmSync(STAGE); fs.rmSync(tmp, { recursive: true, force: true });
})().catch(e => { console.error(e); process.exit(1); });
