#!/usr/bin/env node
// B-211: how hot the phone attached over adb is, as it reckons itself. Android holds the case (its VIRTUAL-SKIN) to steps of its own: on a
// Pixel 6a the first, status 1, is at 39 °C and the second at 43. From the first on the phone lowers its clocks, and by 44 °C the GPU is at 202 MHz
// and the big cores at a third of theirs: the same page then draws 32 frames a second where it drew 59. The battery's temperature,
// which the benches wrote down before, says nothing of it: it was 37 °C at both.
//
//   node scripts/phone-heat.mjs     prints it; exits 1 if a run begun now would be read off a phone that holds itself back
import { execFileSync } from 'node:child_process';
import { resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

/** The phone's own word on its heat: its status (0 is none), the case in °C, and the top clock it leaves its big cores, MHz. */
export function phoneHeat(adb = process.env.ADB ?? `${process.env.HOME}/Library/Android/sdk/platform-tools/adb`) {
  const shell = (command) => execFileSync(adb, ['shell', command], { encoding: 'utf8' });
  const said = shell('dumpsys thermalservice');
  const now = said.slice(said.indexOf('Current temperatures from HAL'));
  const status = Number(said.match(/^Thermal Status: (\d+)/m)?.[1] ?? NaN);
  const skin = Number(now.match(/mValue=([\d.]+)[^}]*mName=VIRTUAL-SKIN/)?.[1] ?? NaN);
  const big = Number(shell('cat /sys/devices/system/cpu/cpu6/cpufreq/scaling_max_freq 2>/dev/null || true').trim() || NaN) / 1000;
  return { status, skin, big };
}

/** The same in a line. */
export function heatLine(heat = phoneHeat()) {
  const { status, skin, big } = heat;
  return `phone heat: status ${status}, case ${skin.toFixed(1)} °C, big cores up to ${Math.round(big)} MHz${
    status > 0 ? '  <-- it holds itself back: let it cool, a run begun now compares with no other (B-211)' : ''}`;
}

if (process.argv[1] && resolve(process.argv[1]) === fileURLToPath(import.meta.url)) {
  const heat = phoneHeat();
  console.log(heatLine(heat));
  process.exit(heat.status > 0 ? 1 : 0);
}
