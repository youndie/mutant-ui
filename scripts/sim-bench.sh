#!/usr/bin/env bash
# B-138: the sample on the iOS simulator, with no Xcode project: the Kotlin/Native executable bundled by hand into an app,
# signed ad hoc, installed into a simulator and launched. Its numbers are the Mac's through the simulator, not a phone's.
#
#   scripts/sim-bench.sh bundle                          build the release executable and bundle it
#   scripts/sim-bench.sh show [Demo]                     install and open the sample as a user sees it, on that page
#   scripts/sim-bench.sh run <log> [rounds] [scene-ms] [Scene,Scene]
#                                                        install, run the frame bench, its stdout into <log>, frames.csv beside
#   scripts/sim-bench.sh motion <log> [visits]           likewise the motion bench (B-216); read its frames.csv with
#                                                        scripts/motion-summary.py
#
# SIM=<name or udid> picks the simulator ("iPhone 17" by default); it is booted if it is not.
set -euo pipefail

SIM="${SIM:-iPhone 17}"
ID=io.github.youndie.mutant.sample
APP=sample/build/ios-sim/MutantSample.app

bundle() {
  scripts/ios-bundle.sh iosSimulatorArm64 "$APP" "$ID"
  codesign --force --sign - "$APP" >/dev/null
}

install() {
  xcrun simctl boot "$SIM" 2>/dev/null || true
  xcrun simctl bootstatus "$SIM" -b >/dev/null
  xcrun simctl install "$SIM" "$APP"
}

commit() {
  local c
  c="$(git rev-parse --short HEAD)"
  [ -z "$(git status --short)" ] || c="$c-dirty"
  echo "$c"
}

case "${1:-}" in
  bundle)
    bundle
    ;;
  show)
    install
    xcrun simctl launch --terminate-running-process "$SIM" "$ID" ${2:+-page "$2"}
    ;;
  run|motion)
    log="$2"
    if [ "$1" = motion ]; then
      args=(-motion YES -visits "${3:-11}")
    else
      args=(-bench YES -rounds "${3:-6}" -sceneMs "${4:-10000}")
      [ -n "${5:-}" ] && args+=(-scenes "$5")
    fi
    install
    mkdir -p "$(dirname "$log")"
    {
      echo "# host: $(sysctl -n machdep.cpu.brand_string), macOS $(sw_vers -productVersion); simulator $(xcrun simctl list devices | grep -m1 -F -e "    $SIM (" -e "($SIM)" | sed 's/^ *//')"
      echo "# runtime: $(xcrun simctl list runtimes | grep -m1 iOS | sed 's/^ *//')"
      echo "# commit $(commit); binary sha256 $(shasum -a 256 "$APP/MutantSample" | cut -c1-16)"
    } > "$log"
    # The console ends when the app exits, and the app never exits: read until DONE, then take it down from inside the
    # loop. Breaking alone leaves `simctl launch` waiting for a write that never comes, and the script hangs.
    xcrun simctl launch --console-pty --terminate-running-process "$SIM" "$ID" "${args[@]}" 2>&1 | while IFS= read -r line; do
      echo "$line" >> "$log"
      [[ "$line" == DONE* ]] && { xcrun simctl terminate "$SIM" "$ID" || true; break; }
    done || true
    cp "$(xcrun simctl get_app_container "$SIM" "$ID" data)/Documents/frames.csv" "${log%.log}-frames.csv"
    tail -15 "$log"
    ;;
  *)
    sed -n 2,12p "$0"
    exit 2
    ;;
esac
