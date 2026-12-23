#!/usr/bin/env node
// B-216: the motion bench in a browser. The page plays the gestures by itself and posts its frames back, so this only
// serves the production build, opens it, and writes down what comes: one script for every browser, driver or none.
//
//   node scripts/motion-browser.mjs <frames.csv> [visits] [headless|chrome|safari|android|open]
//
// headless  Google Chrome without a window, 1280 x 814 at 2x: a proxy, no cell of research D27's matrix (the default)
// chrome    Google Chrome in a window of its own, on a fresh profile; leave it in front
// safari    Safari, a tab in the window it has; leave it in front
// android   Chrome on the phone attached over adb, a tab of its own; the screen is to stay on
// open      prints the address and waits: any browser on this network, an iPhone's Safari; served to the whole network
//
// Needs `./gradlew :sample:wasmJsBrowserDistribution` first. Read the file with `python3 scripts/motion-summary.py`.
import { execFileSync, spawn } from 'node:child_process';
import { createServer } from 'node:http';
import { existsSync, mkdirSync, readFileSync, readdirSync, statSync, writeFileSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { networkInterfaces } from 'node:os';
import { dirname, extname, join, resolve, sep } from 'node:path';
import { tempChromeProfile } from './chrome-profile.mjs';

const [out, visitsArg, where = 'headless'] = process.argv.slice(2);
if (!out || !['headless', 'chrome', 'safari', 'android', 'open'].includes(where)) {
  throw new Error('usage: motion-browser.mjs <frames.csv> [visits] [headless|chrome|safari|android|open]');
}
const visits = +(visitsArg ?? 11);
const DIST = resolve(process.env.DIST ?? 'sample/build/dist/wasmJs/productionExecutable');
const CHROME = '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome';
const ADB = process.env.ADB ?? `${process.env.HOME}/Library/Android/sdk/platform-tools/adb`;
if (!existsSync(join(DIST, 'index.html'))) throw new Error(`no build at ${DIST}: run :sample:wasmJsBrowserDistribution`);

const types = { '.html': 'text/html', '.js': 'text/javascript', '.mjs': 'text/javascript', '.wasm': 'application/wasm',
  '.css': 'text/css', '.ttf': 'font/ttf', '.png': 'image/png', '.json': 'application/json' };
let arrived;
const frames = new Promise(r => { arrived = r; });
const body = req => new Promise(r => { const parts = []; req.on('data', p => parts.push(p)); req.on('end', () => r(Buffer.concat(parts))); });
const server = createServer(async (req, res) => {
  const path = decodeURIComponent(new URL(req.url, 'http://x').pathname);
  if (req.method === 'POST') {
    const text = (await body(req)).toString('utf8');
    res.writeHead(204).end();
    if (path === '/say') console.log(text);
    if (path === '/frames') arrived(text);
    return;
  }
  const file = join(DIST, path === '/' ? 'index.html' : path);
  if (!file.startsWith(DIST + sep) || !existsSync(file) || statSync(file).isDirectory()) { res.writeHead(404).end(); return; }
  // Isolated from other origins, a page's performance.now() steps by 5 µs; otherwise by 100 µs, and Safari's by 1 ms.
  res.writeHead(200, { 'content-type': types[extname(file)] ?? 'application/octet-stream', 'cache-control': 'no-store',
    'cross-origin-opener-policy': 'same-origin', 'cross-origin-embedder-policy': 'require-corp' });
  res.end(readFileSync(file));
});
await new Promise(r => server.listen(0, where === 'open' ? '0.0.0.0' : '127.0.0.1', r));
const { port } = server.address();
const at = host => `http://${host}:${port}/?scene=Motion&visits=${visits}`;

const sh = (cmd, ...args) => execFileSync(cmd, args, { encoding: 'utf8' }).trim();
let profile = null;
if (where === 'headless' || where === 'chrome') {
  profile = tempChromeProfile('b216');
  profile.own(spawn(CHROME, [...(where === 'headless' ? ['--headless=new', '--force-device-scale-factor=2'] : []),
    '--window-size=1280,814', `--user-data-dir=${profile.dir}`, '--no-first-run', '--no-default-browser-check',
    '--disable-background-timer-throttling', '--disable-renderer-backgrounding', '--disable-backgrounding-occluded-windows',
    at('127.0.0.1')], { stdio: 'ignore' }));
} else if (where === 'safari') {
  sh('open', '-a', 'Safari', at('127.0.0.1'));
} else if (where === 'android') {
  sh(ADB, 'reverse', `tcp:${port}`, `tcp:${port}`);
  // The shell on the phone reads the address once more: its & has to stay inside quotes.
  sh(ADB, 'shell', `am start -a android.intent.action.VIEW -d '${at('127.0.0.1')}' com.android.chrome`);
} else {
  const near = Object.values(networkInterfaces()).flat().filter(i => i.family === 'IPv4' && !i.internal).map(i => i.address);
  console.log(`open ${near.map(at).join(' or ')}`);
}

// A visit is about 80 s where frames come in time; a page that says nothing for much longer is not coming.
const limit = where === 'open' ? 3_600_000 : (visits * 150 + 90) * 1000;
let timer;
const text = await Promise.race([frames, new Promise(r => { timer = setTimeout(r, limit, null); })]);
clearTimeout(timer);
await profile?.close();
if (where === 'android') sh(ADB, 'reverse', '--remove', `tcp:${port}`);
server.closeAllConnections();
server.close();
if (!text) {
  console.error(`no frames within ${limit / 1000} s`);
  process.exit(1);
}
const build = readdirSync(DIST).filter(f => f.endsWith('.wasm')).sort()
  .map(f => createHash('sha256').update(readFileSync(join(DIST, f))).digest('hex').slice(0, 12)).join(' ');
const dirty = sh('git', 'status', '--porcelain', '--', 'sample', 'mutant-core') ? '-dirty' : '';
mkdirSync(dirname(resolve(out)), { recursive: true });
writeFileSync(out, `# commit ${sh('git', 'rev-parse', '--short', 'HEAD')}${dirty}, wasm ${build}, browser ${where}\n${text}`);
console.log(`frames: ${out}`);
