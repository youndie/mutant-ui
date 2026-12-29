#!/usr/bin/env node
// B-293: a page whose scale changes is the same page. The Components page in a fresh Chrome without a window, as an iPhone shows it. It is
// told of other scales, as two fingers tell it, while the browser itself scales nothing, and every element Compose tells a screen reader of
// is asked where it lies and how large it is, in CSS pixels: a page laid out at another density may differ by its rounding alone. A label that
// is 3 px narrower is another body, and its drips are drawn in and out; a scroll kept in pixels is another place.
//
//   node scripts/page-scaled.mjs     about 20 s
//
// DIST=<dir> picks another production build. Prints, a scale, the elements on the screen, the most any is wider or narrower than at rest and
// the farthest any has moved, then how many times a pinch of twenty steps made the canvas anew. Exits 1 past SIZE, PLACE or one canvas.
// Needs `./gradlew :sample:wasmJsBrowserDistribution`.
import { spawn } from 'node:child_process';
import { createServer } from 'node:http';
import { existsSync, readFileSync, statSync } from 'node:fs';
import { extname, join, resolve, sep } from 'node:path';
import { tempChromeProfile } from './chrome-profile.mjs';

const DIST = resolve(process.env.DIST ?? 'sample/build/dist/wasmJs/productionExecutable');
if (!existsSync(join(DIST, 'index.html'))) throw new Error(`no build at ${DIST}: run :sample:wasmJsBrowserDistribution`);
const CHROME = '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome';
// CSS px: a size is one or two roundings of a third of a pixel; a place is all those above it.
const SIZE = 1, PLACE = 4;
const WIDE = 402, TALL = 679;
const SCALES = [1.13, 1.37, 1.8, 2, 1.29, 1];
const types = { '.html': 'text/html', '.js': 'text/javascript', '.wasm': 'application/wasm', '.ttf': 'font/ttf' };
const server = createServer((request, response) => {
  const path = new URL(request.url, 'http://x').pathname;
  const file = resolve(DIST, `.${path === '/' ? '/index.html' : path}`);
  if (!file.startsWith(DIST + sep) || !existsSync(file) || statSync(file).isDirectory()) return response.writeHead(404).end();
  response.writeHead(200, { 'content-type': types[extname(file)] ?? 'application/octet-stream' }).end(readFileSync(file));
});
await new Promise((done) => server.listen(0, '127.0.0.1', done));
const sleep = (ms) => new Promise((done) => setTimeout(done, ms));
const port = 9361;
const profile = tempChromeProfile('page-scaled');
profile.own(spawn(CHROME, ['--headless=new', '--use-angle=metal', `--remote-debugging-port=${port}`,
  `--user-data-dir=${profile.dir}`, '--no-first-run', 'about:blank'], { stdio: 'ignore' }));

let failed = false;
try {
  let page;
  for (let i = 0; i < 40 && !page; i++) {
    await sleep(250);
    page = (await fetch(`http://127.0.0.1:${port}/json/list`).then((r) => r.json()).catch(() => [])).find((t) => t.type === 'page');
  }
  const socket = new WebSocket(page.webSocketDebuggerUrl);
  await new Promise((done) => { socket.onopen = done; });
  let id = 0;
  const waits = new Map();
  socket.onmessage = (event) => {
    const message = JSON.parse(event.data);
    waits.get(message.id)?.(message.result ?? message);
    waits.delete(message.id);
  };
  const send = (method, params = {}) => new Promise((done) => {
    waits.set(++id, done);
    socket.send(JSON.stringify({ id, method, params }));
  });
  const ask = async (expression) => {
    const answer = await send('Runtime.evaluate', { expression, returnByValue: true, awaitPromise: true });
    if (answer.exceptionDetails) throw new Error(answer.exceptionDetails.exception?.description ?? 'the page threw');
    return answer.result?.value;
  };
  await send('Emulation.setDeviceMetricsOverride', { width: WIDE, height: TALL, deviceScaleFactor: 3, mobile: true });
  await send('Emulation.setTouchEmulationEnabled', { enabled: true, maxTouchPoints: 5 });
  await send('Page.enable');
  await send('Page.addScriptToEvaluateOnNewDocument', { source: `
    window.__scale = 1;
    Object.defineProperty(VisualViewport.prototype, 'scale', { get: () => window.__scale });
    window.__made = 0;
    const own = Object.getOwnPropertyDescriptor(HTMLCanvasElement.prototype, 'width');
    Object.defineProperty(HTMLCanvasElement.prototype, 'width', { ...own, set(v) { window.__made++; own.set.call(this, v); } });
    window.__to = (scale) => { window.__scale = scale; visualViewport.dispatchEvent(new Event('resize')); };` });
  await send('Page.navigate', { url: `http://127.0.0.1:${server.address().port}/` });
  await sleep(6000);
  await send('Input.synthesizeScrollGesture', { x: 200, y: 500, yDistance: -200, gestureSourceType: 'touch' });
  await sleep(1500);
  await ask(`(() => {
    const find = (root) => {
      for (const e of root.querySelectorAll('*')) {
        const found = e.getAttribute('role') === 'checkbox' ? e.parentElement : e.shadowRoot && find(e.shadowRoot);
        if (found) return found;
      }
    };
    let page = find(document);
    while (page.parentElement) page = page.parentElement;
    window.__boxes = () => [...page.querySelectorAll('*')]
      .filter((e) => e.children.length === 0 || e.getAttribute('role'))
      .map((e) => [e.getAttribute('aria-label') || e.textContent, e.getBoundingClientRect()])
      .filter(([label, b]) => label && b.width > 0 && b.height > 0)
      .map(([label, b]) => [label.slice(0, 30), b.left, b.top, b.width, b.height]);
  })()`);
  const rest = await ask('__boxes()');
  if (rest.length < 20) throw new Error(`only ${rest.length} elements told of`);
  for (const scale of SCALES) {
    await ask(`__to(${scale})`);
    await sleep(1200);
    const now = await ask('__boxes()');
    if (now.length !== rest.length) throw new Error(`${now.length} elements at ${scale}, ${rest.length} at rest`);
    const seen = rest.map((was, i) => [was, now[i]]).filter(([was]) => was[2] < TALL && was[2] + was[4] > 0);
    const most = (of) => seen.map(([was, is]) => [Math.max(...of.map((k) => Math.abs(was[k] - is[k]))), was[0]]).reduce((a, b) => (b[0] > a[0] ? b : a));
    const [size, sized] = most([3, 4]), [place, placed] = most([1, 2]);
    const bad = size > SIZE || place > PLACE;
    failed ||= bad;
    console.log(`scale ${scale}: ${seen.length} elements, ${size.toFixed(2)} px wider or narrower (${sized}), ${place.toFixed(2)} moved (${placed})${bad ? '  <-- another page' : ''}`);
  }
  const made = await ask(`(async () => { __made = 0; for (let i = 1; i <= 20; i++) { __to(1 + i / 25); await new Promise((d) => setTimeout(d, 16)); }
    await new Promise((d) => setTimeout(d, 600)); return __made; })()`);
  failed ||= made > 1;
  console.log(`a pinch of 20 steps: the canvas made ${made} time(s)${made > 1 ? '  <-- once is enough' : ''}`);
} finally {
  await profile.close();
  server.close();
}
process.exit(failed ? 1 : 0);
