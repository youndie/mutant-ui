// A fresh Chrome profile for one run of a bench or profiler, removed when the run ends: by `close()` once Chrome has
// exited, and on any other way out too: an uncaught error, `process.exit`, Ctrl-C, SIGTERM. A profile left behind is
// 50–350 MB of what Chrome downloads on its first start, and a measuring session starts Chrome a hundred times: on
// 2026-12-18 such runs left 136 of them, 7 GB, in the temp directory of a Mac with 41 GB of disk.
//
//   const chromeProfile = tempChromeProfile('b73');
//   const chrome = chromeProfile.own(spawn(CHROME, [`--user-data-dir=${chromeProfile.dir}`, ...]));
//   ...
//   await chromeProfile.close();

import { mkdtempSync, rmSync } from 'node:fs';
import { constants, tmpdir } from 'node:os';
import { join } from 'node:path';

export function tempChromeProfile(prefix) {
  const dir = mkdtempSync(join(tmpdir(), `${prefix}-`));
  let chrome = null;
  const running = () => chrome !== null && chrome.exitCode === null && chrome.signalCode === null;
  const remove = () => rmSync(dir, { recursive: true, force: true, maxRetries: 5 });
  // An 'exit' listener cannot wait: Chrome is killed outright so it stops writing, and what it left is removed.
  process.once('exit', () => {
    if (running()) chrome.kill('SIGKILL');
    remove();
  });
  // A signal ends the run through process.exit, so the 'exit' listener above still runs.
  for (const signal of ['SIGINT', 'SIGTERM', 'SIGHUP']) {
    process.once(signal, () => process.exit(128 + constants.signals[signal]));
  }
  return {
    dir,
    /** The Chrome started on [dir], to be stopped before [dir] is removed. */
    own(proc) {
      chrome = proc;
      return proc;
    },
    /** Stops Chrome, waits for it to exit, removes the profile. */
    async close() {
      if (running()) {
        const exited = new Promise((done) => chrome.once('exit', done));
        chrome.kill();
        await exited;
      }
      remove();
    },
  };
}
