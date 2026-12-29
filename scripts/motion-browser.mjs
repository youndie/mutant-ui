#!/usr/bin/env node
// B-216: the motion bench in a browser. The page plays the gestures by itself and posts its frames back, so this only
// serves the production build, opens it, and writes down what comes: one script for every browser, driver or none.
//
//   node scripts/motion-browser.mjs <frames.csv> [visits] [headless|chrome|safari|android|windows|iphone|open]
//
// headless  Google Chrome without a window, 1280 x 814 at 2x: a proxy, no cell of research D27's matrix (the default)
// chrome    Google Chrome in a window of its own, on a fresh profile; leave it in front
// safari    Safari, a tab in the window it has; leave it in front
// android   Chrome on the phone attached over adb, a tab of its own; the screen is to stay on. Its heat is printed before and after: a run
//           begun on a phone that holds itself back is no reading (B-211)
// windows   Chrome on the Windows machine WINDOWS names to ssh (winpc by default), in a window of its own on the desktop of
//           whoever is signed in there, on a fresh profile; leave it in front
// iphone    Safari on the iPhone connected to this Mac (DEVICE, if there are several), unlocked, on this network. It opens the
//           published site, or SITE, another https address of a build: Safari runs a page of plain http without its JIT, and
//           what it measures then is not the kit (B-252). At the end the page brings its frames here
// open      prints the address and waits: any browser on this network but Safari, by plain http, served to the whole network
//
// Needs `./gradlew :sample:wasmJsBrowserDistribution` first, but for iphone. Read the file with `python3 scripts/motion-summary.py`.
import { execFileSync, spawn } from 'node:child_process';
import { createServer } from 'node:http';
import { existsSync, mkdirSync, mkdtempSync, readFileSync, readdirSync, rmSync, statSync, writeFileSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { networkInterfaces, tmpdir } from 'node:os';
import { dirname, extname, join, resolve, sep } from 'node:path';
import { gunzipSync } from 'node:zlib';
import { tempChromeProfile } from './chrome-profile.mjs';
import { heatLine } from './phone-heat.mjs';

const [out, visitsArg, where = 'headless'] = process.argv.slice(2);
if (!out || !['headless', 'chrome', 'safari', 'android', 'windows', 'iphone', 'open'].includes(where)) {
  throw new Error('usage: motion-browser.mjs <frames.csv> [visits] [headless|chrome|safari|android|windows|iphone|open]');
}
const visits = +(visitsArg ?? 11);
const DIST = resolve(process.env.DIST ?? 'sample/build/dist/wasmJs/productionExecutable');
const SITE = process.env.SITE ?? 'https://youndie.github.io/mutant-ui/';
const CHROME = '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome';
const ADB = process.env.ADB ?? `${process.env.HOME}/Library/Android/sdk/platform-tools/adb`;
if (where !== 'iphone' && !existsSync(join(DIST, 'index.html'))) throw new Error(`no build at ${DIST}: run :sample:wasmJsBrowserDistribution`);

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
    if (path === '/back') arrived(gunzipSync(Buffer.from(text, 'base64')).toString('utf8'));
    return;
  }
  if (path === '/back') {
    // The frames came in the address, after its #, which the browser keeps to itself: this page hands them over.
    res.writeHead(200, { 'content-type': 'text/html' }).end(`<!doctype html><script>
      fetch('back', { method: 'POST', body: location.hash.slice(1) }).then(() => location.replace('about:blank'));</script>`);
    return;
  }
  if (where === 'iphone') { res.writeHead(404).end(); return; }
  const file = join(DIST, path === '/' ? 'index.html' : path);
  if (!file.startsWith(DIST + sep) || !existsSync(file) || statSync(file).isDirectory()) { res.writeHead(404).end(); return; }
  // Isolated from other origins, a page's performance.now() steps by 5 µs; otherwise by 100 µs, and Safari's by 1 ms.
  res.writeHead(200, { 'content-type': types[extname(file)] ?? 'application/octet-stream', 'cache-control': 'no-store',
    'cross-origin-opener-policy': 'same-origin', 'cross-origin-embedder-policy': 'require-corp' });
  res.end(readFileSync(file));
});
await new Promise(r => server.listen(0, { iphone: '::', open: '0.0.0.0' }[where] ?? '127.0.0.1', r));
const { port } = server.address();
const at = host => `http://${host}:${port}/?scene=Motion&visits=${visits}`;

const sh = (cmd, ...args) => execFileSync(cmd, args, { encoding: 'utf8' }).trim();
const near = Object.values(networkInterfaces()).flat().filter(i => i.family === 'IPv4' && !i.internal).map(i => i.address);

/** Chrome in the Windows machine's own session: a program started by ssh has no desktop, one started by a task has. */
function onWindows(url) {
  const host = process.env.WINDOWS ?? 'winpc';
  const name = `mutant-motion-${port}`;
  // Joined by PowerShell, not by a backslash here: in a template literal `\\$` swallows it, the path becomes %TEMP% itself,
  // and the clean-up below empties it.
  const dir = `$dir = Join-Path $env:TEMP '${name}';`;
  const powershell = script => execFileSync('ssh', ['-o', 'BatchMode=yes', host,
    `powershell -NoProfile -EncodedCommand ${Buffer.from(`$ProgressPreference='SilentlyContinue'; ${script}`, 'utf16le').toString('base64')}`],
    { encoding: 'utf8', stdio: ['ignore', 'pipe', 'inherit'] }).trim();
  // The page is the machine's own 127.0.0.1, so it is isolated and its clock is the fine one.
  const tunnel = spawn('ssh', ['-o', 'BatchMode=yes', '-o', 'ExitOnForwardFailure=yes', '-N', '-R', `${port}:127.0.0.1:${port}`, host], { stdio: 'inherit' });
  const flags = `--user-data-dir="$dir" --no-first-run --no-default-browser-check --window-size=1280,814 --disable-background-timer-throttling --disable-renderer-backgrounding --disable-backgrounding-occluded-windows ${process.env.CHROME_FLAGS ?? ''} "${url}"`;
  let open = true;
  const close = () => {
    if (!open) return;
    open = false;
    powershell(`Unregister-ScheduledTask -TaskName '${name}' -Confirm:$false -ErrorAction SilentlyContinue;
      Get-CimInstance Win32_Process -Filter "Name='chrome.exe'" | Where-Object { $_.CommandLine -like '*${name}*' } | ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue };
      Start-Sleep 2; ${dir}
      if ((Split-Path $dir -Leaf) -ne '${name}') { throw "not the profile: $dir" }
      if (Test-Path -LiteralPath $dir) { Remove-Item -LiteralPath $dir -Recurse -Force }`);
    tunnel.kill();
  };
  process.once('exit', close);
  for (const signal of ['SIGINT', 'SIGTERM', 'SIGHUP']) process.once(signal, () => process.exit(1));
  powershell(`$ErrorActionPreference = 'Stop'; ${dir}
    $chrome = "$env:ProgramFiles\\Google\\Chrome\\Application\\chrome.exe";
    $does = New-ScheduledTaskAction -Execute $chrome -Argument @"
${flags}
"@;
    $who = New-ScheduledTaskPrincipal -UserId ([Security.Principal.WindowsIdentity]::GetCurrent().Name) -LogonType Interactive -RunLevel Limited;
    $on = New-ScheduledTaskSettingsSet -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries;
    Register-ScheduledTask -TaskName '${name}' -Action $does -Principal $who -Settings $on | Out-Null;
    Start-ScheduledTask -TaskName '${name}'`);
  return { close };
}

/** The iPhone's number: DEVICE, or the only one connected. */
function iphone() {
  if (process.env.DEVICE) return process.env.DEVICE;
  const dir = mkdtempSync(join(tmpdir(), 'b218-'));
  try {
    sh('xcrun', 'devicectl', 'list', 'devices', '--json-output', join(dir, 'list.json'));
    const found = JSON.parse(readFileSync(join(dir, 'list.json'), 'utf8')).result.devices
      .filter(d => d.hardwareProperties.platform === 'iOS' && d.hardwareProperties.reality === 'physical'
        && d.connectionProperties.tunnelState !== 'unavailable');
    if (found.length !== 1) throw new Error(`${found.length} iPhones are connected: connect one, or set DEVICE`);
    return found[0].hardwareProperties.udid;
  } finally {
    rmSync(dir, { recursive: true, force: true });
  }
}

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
  console.log(heatLine());
  sh(ADB, 'reverse', `tcp:${port}`, `tcp:${port}`);
  sh(ADB, 'shell', 'input keyevent KEYCODE_WAKEUP');
  // The shell on the phone reads the address once more: its & has to stay inside quotes.
  sh(ADB, 'shell', `am start -a android.intent.action.VIEW -d '${at('127.0.0.1')}' com.android.chrome`);
} else if (where === 'windows') {
  profile = onWindows(at('127.0.0.1'));
} else if (where === 'iphone') {
  sh('xcrun', 'devicectl', 'device', 'process', 'launch', '--device', iphone(), '--terminate-existing', '--payload-url',
    // The name after the #, so that the site is not told it.
    `${SITE}?scene=Motion&visits=${visits}#back=${sh('scutil', '--get', 'LocalHostName').toLowerCase()}.local:${port}`, 'com.apple.mobilesafari');
} else {
  console.log(`open ${near.map(at).join(' or ')}`);
}

// A visit is about 80 s where frames come in time; a page that says nothing for much longer is not coming.
const limit = where === 'open' ? 3_600_000 : (visits * 150 + 90) * 1000;
let timer;
const text = await Promise.race([frames, new Promise(r => { timer = setTimeout(r, limit, null); })]);
clearTimeout(timer);
await profile?.close();
if (where === 'android') {
  sh(ADB, 'reverse', '--remove', `tcp:${port}`);
  console.log(heatLine());
}
server.closeAllConnections();
server.close();
if (!text) {
  console.error(`no frames within ${limit / 1000} s`);
  process.exit(1);
}
const hash = bytes => createHash('sha256').update(bytes).digest('hex').slice(0, 12);

/** The site's build: what it serves, and since when; which commit that is, it does not say. */
async function published() {
  const script = await fetch(new URL('sample.js', SITE));
  const names = [...new Set((await script.text()).match(/[0-9a-f]{20}\.wasm/g))].sort();
  const parts = await Promise.all(names.map(async f => hash(Buffer.from(await (await fetch(new URL(f, SITE))).arrayBuffer()))));
  return `# site ${SITE} of ${script.headers.get('last-modified')}, wasm ${parts.join(' ')}, browser ${where}`;
}
const dirty = sh('git', 'status', '--porcelain', '--', 'sample', 'mutant-core') ? '-dirty' : '';
mkdirSync(dirname(resolve(out)), { recursive: true });
const built = () => readdirSync(DIST).filter(f => f.endsWith('.wasm')).sort().map(f => hash(readFileSync(join(DIST, f)))).join(' ');
writeFileSync(out, `${where === 'iphone' ? await published()
  : `# commit ${sh('git', 'rev-parse', '--short', 'HEAD')}${dirty}, wasm ${built()}, browser ${where}`}\n${text}`);
console.log(`frames: ${out}`);
