#!/usr/bin/env node
// B-227: which GPU programs link inside a gesture. One visit of B-216's motion bench in a fresh Chrome without a window, on
// this Mac's GPU, with WebGL's `linkProgram` hooked before the page starts: every program is put down to the gesture whose
// window it linked in (from its first event to 1000 ms after its last), or to the opening of the page of gestures it stands
// on. A program links once a page, so it counts for the first gesture that needs it.
//
//   node scripts/gpu-programs.mjs [out dir]     about 80 s
//
// DIST=<dir> picks another production build, DPR=<n> the pixel ratio (2). COLD=1 gives every program a line no machine has
// compiled: macOS keeps what it compiled across Chrome's profiles, so a second run waits about 1 ms a program where a first
// visit waits about 80.
//
// Prints a line a gesture that linked any, then the load: programs, and ms from the page's start to its last program before
// the first gesture. With an out dir, keeps the frames and every program's sources there. Exits 1 if a gesture linked one.
// Needs `./gradlew :sample:wasmJsBrowserDistribution`.
import { spawn } from 'node:child_process';
import { createServer } from 'node:http';
import { createHash } from 'node:crypto';
import { existsSync, mkdirSync, readFileSync, statSync, writeFileSync } from 'node:fs';
import { extname, join, resolve, sep } from 'node:path';
import { tempChromeProfile } from './chrome-profile.mjs';

const out = process.argv[2];
const DIST = resolve(process.env.DIST ?? 'sample/build/dist/wasmJs/productionExecutable');
if (!existsSync(join(DIST, 'index.html'))) throw new Error(`no build at ${DIST}: run :sample:wasmJsBrowserDistribution`);
const CHROME = '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome';
const WINDOW_MS = 1000;
const types = { '.html': 'text/html', '.js': 'text/javascript', '.mjs': 'text/javascript', '.wasm': 'application/wasm',
  '.css': 'text/css', '.ttf': 'font/ttf', '.png': 'image/png', '.json': 'application/json' };

/** Runs in the page before anything of it: notes each program as it links, and how long the page waited for it. */
const hook = `(() => {
  const cold = ${process.env.COLD ? Date.now() % 1e6 : 0};
  const linked = window.__linked = [], sources = new WeakMap(), shaders = new WeakMap();
  for (const GL of [window.WebGLRenderingContext, window.WebGL2RenderingContext]) {
    const p = GL.prototype, wrap = (name, after) => {
      const was = p[name];
      p[name] = function (...a) { const t = performance.now(), r = was.apply(this, a); after(a, t, r); return r; };
    };
    const source = p.shaderSource;
    p.shaderSource = function (s, text) {
      sources.set(s, text);
      const end = text.lastIndexOf('}'), fragment = this.getShaderParameter(s, this.SHADER_TYPE) === this.FRAGMENT_SHADER;
      source.call(this, s, cold && fragment && text.includes('sk_FragColor') ? text.slice(0, end) + 'if (gl_FragCoord.x < -' + cold + '.0) sk_FragColor = vec4(0.0);' + text.slice(end) : text);
    };
    wrap('attachShader', ([p, s]) => shaders.set(p, [...(shaders.get(p) ?? []), s]));
    wrap('linkProgram', ([p], t) => linked.push({ t, program: p, sources: (shaders.get(p) ?? []).map(s => sources.get(s)) }));
    // The link is waited for where its status is asked for.
    wrap('getProgramParameter', ([p], t) => { const l = linked.find(l => l.program === p); if (l) l.waited = (l.waited ?? 0) + performance.now() - t; });
  }
})()`;

let arrived;
const frames = new Promise(r => { arrived = r; });
let programs = null;
const server = createServer((req, res) => {
  const path = decodeURIComponent(new URL(req.url, 'http://x').pathname);
  if (req.method === 'POST') {
    const parts = [];
    req.on('data', p => parts.push(p));
    req.on('end', async () => {
      // Asked for before the answer: the page leaves for a blank one on it.
      if (path === '/frames') { programs = await ask('JSON.stringify(window.__linked.map(({ t, waited, sources }) => ({ t, waited, sources })))'); arrived(Buffer.concat(parts).toString('utf8')); }
      res.writeHead(204).end();
    });
    return;
  }
  const file = join(DIST, path === '/' ? 'index.html' : path);
  if (!file.startsWith(DIST + sep) || !existsSync(file) || statSync(file).isDirectory()) { res.writeHead(404).end(); return; }
  res.writeHead(200, { 'content-type': types[extname(file)] ?? 'application/octet-stream', 'cache-control': 'no-store',
    'cross-origin-opener-policy': 'same-origin', 'cross-origin-embedder-policy': 'require-corp' });
  res.end(readFileSync(file));
});
await new Promise(r => server.listen(0, '127.0.0.1', r));

const profile = tempChromeProfile('b227');
profile.own(spawn(CHROME, ['--headless=new', `--force-device-scale-factor=${process.env.DPR ?? 2}`, '--window-size=1280,814', '--remote-debugging-port=0',
  `--user-data-dir=${profile.dir}`, '--no-first-run', '--no-default-browser-check', '--disable-background-timer-throttling',
  '--disable-renderer-backgrounding', 'about:blank'], { stdio: 'ignore' }));
const portFile = join(profile.dir, 'DevToolsActivePort');
for (let i = 0; !existsSync(portFile) || !readFileSync(portFile, 'utf8').includes('\n'); i++) {
  if (i > 200) throw new Error('Chrome did not start');
  await new Promise(r => setTimeout(r, 100));
}
const [devtools] = readFileSync(portFile, 'utf8').split('\n');
const tab = (await (await fetch(`http://127.0.0.1:${devtools}/json`)).json()).find(t => t.type === 'page');
const socket = new WebSocket(tab.webSocketDebuggerUrl);
await new Promise(r => { socket.onopen = r; });
const waiting = new Map();
let id = 0;
socket.onmessage = ({ data }) => { const m = JSON.parse(data); waiting.get(m.id)?.(m); waiting.delete(m.id); };
const send = (method, params = {}) => new Promise(r => { waiting.set(++id, r); socket.send(JSON.stringify({ id, method, params })); });
const ask = async expression => JSON.parse((await send('Runtime.evaluate', { expression })).result.result.value);
await send('Page.enable');
await send('Page.addScriptToEvaluateOnNewDocument', { source: hook });
await send('Page.navigate', { url: `http://127.0.0.1:${server.address().port}/?scene=Motion&visits=1` });

const text = await Promise.race([frames, new Promise(r => setTimeout(r, 240_000, null))]);
socket.close();
await profile.close();
server.closeAllConnections();
server.close();
if (!text) { console.error('no frames within 240 s'); process.exit(1); }

const gestures = text.split('\n').filter(l => /^g,\d/.test(l)).map(l => {
  const [, , kind, part, , start, last] = l.split(',');
  return { name: `${kind}: ${part}`, from: +start / 1e6, to: +last / 1e6 + WINDOW_MS, linked: [] };
});
const hash = p => createHash('sha256').update(p.sources.join('\0')).digest('hex').slice(0, 8);
const between = [];
for (const p of programs) {
  p.id = hash(p);
  const g = gestures.find(g => p.t >= g.from && p.t < g.to);
  if (g) g.linked.push(p);
  else between.push(p);
}
console.log(text.split('\n').filter(l => /^# (gpu|page)/.test(l)).join('\n'));
const tell = ps => `${String(ps.length).padStart(3)}  ${ps.map(p => `${p.id} (${(p.waited ?? 0).toFixed(1)} ms)`).join(', ')}`;
let inGestures = 0;
for (const g of gestures) if (g.linked.length) { inGestures += g.linked.length; console.log(`${g.name.padEnd(32)} ${tell(g.linked)}`); }
for (const g of gestures) {
  const before = between.filter(p => p.t < g.from && !p.told);
  for (const p of before) p.told = true;
  if (before.length) console.log(`${`(opening, before ${g.name})`.padEnd(32)} ${before.length} programs, the last at ${Math.round(before.at(-1).t)} ms, ${before.reduce((s, p) => s + (p.waited ?? 0), 0).toFixed(1)} ms waited for`);
}
console.log(`${inGestures} of ${programs.length} programs linked inside a gesture`);
if (out) {
  mkdirSync(out, { recursive: true });
  writeFileSync(join(out, 'frames.csv'), text);
  for (const p of programs) writeFileSync(join(out, `${p.id}.glsl`), `// at ${p.t.toFixed(1)} ms\n${p.sources.join('\n// ----\n')}`);
}
process.exit(inGestures ? 1 : 0);
