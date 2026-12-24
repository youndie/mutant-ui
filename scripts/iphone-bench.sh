#!/usr/bin/env bash
# B-217: the sample on a real iPhone, with no Xcode project of the sample's own: the Kotlin/Native executable bundled by
# hand (scripts/ios-bundle.sh), signed with a development profile, installed and launched with devicectl.
#
#   scripts/iphone-bench.sh profile                      ask Apple for the development profile, once (see below)
#   scripts/iphone-bench.sh bundle                       build and sign the app, touching no phone
#   scripts/iphone-bench.sh show [Demo|Morph]            build, install and open the sample as a user sees it, on that page
#   scripts/iphone-bench.sh run <log> [rounds] [scene-ms] [Scene,Scene]
#                                                        build, install, run the frame bench: its stdout into <log>,
#                                                        frames.csv beside
#   scripts/iphone-bench.sh motion <log> [visits]        likewise the motion bench (B-216); read its frames.csv with
#                                                        scripts/motion-summary.py
#
# DEVICE=<name or udid> picks the phone; the only one connected by default. It has to be unlocked.
# TEAM=<id> picks the signing team; the only one with a development certificate on this Mac by default.
# ID=<bundle id> is the app's, io.github.youndie.mutant.sample by default.
#
# `profile` builds an empty app with Xcode's automatic signing, for its one side effect: it registers the bundle id with
# the team and brings a profile that lists the team's phones. A free team's profile lives seven days, after which
# `profile` is run again, and the first app of a free team is trusted by hand on the phone: Settings, General, VPN &
# Device Management.
set -euo pipefail
cd "$(dirname "$0")/.."

ID="${ID:-io.github.youndie.mutant.sample}"
OUT=sample/build/iphone
APP="$OUT/MutantSample.app"
PROFILES="$HOME/Library/Developer/Xcode/UserData/Provisioning Profiles"

die() {
  echo "$1" >&2
  exit 1
}

# The team is the certificate's organisational unit; the identity's own name carries another number.
team() {
  if [ -n "${TEAM:-}" ]; then
    echo "$TEAM"
    return
  fi
  local teams
  teams="$(security find-certificate -a -c "Apple Development" -p | python3 -c '
import re, subprocess, sys
found = set()
for pem in re.findall("-----BEGIN.*?END CERTIFICATE-----", sys.stdin.read(), re.S):
    text = subprocess.run(["openssl", "x509", "-noout", "-subject", "-checkend", "0", "-nameopt", "multiline"],
                          input=pem, capture_output=True, text=True)
    unit = re.search(r"organizationalUnitName\s*=\s*(\S+)", text.stdout)
    if text.returncode == 0 and unit:
        found.add(unit.group(1))
print("\n".join(sorted(found)))')"
  [ -n "$teams" ] || die "no valid Apple Development certificate on this Mac"
  [ "$(wc -l <<< "$teams")" -eq 1 ] || die "several teams have a certificate here, set TEAM to one of: $(tr '\n' ' ' <<< "$teams")"
  echo "$teams"
}

# The newest profile for this app that has not run out: its path and the SHA-1 of the certificate it names, which is the
# one to sign with. A Mac can hold two identities of one name.
profile() {
  python3 - "$PROFILES" "$1.$ID" <<'PY'
import datetime, glob, hashlib, os, plistlib, subprocess, sys
folder, app = sys.argv[1:]
best = None
for path in glob.glob(os.path.join(glob.escape(folder), "*.mobileprovision")):
    raw = subprocess.run(["security", "cms", "-D", "-i", path], capture_output=True).stdout
    if not raw:
        continue
    p = plistlib.loads(raw)
    ends = p["ExpirationDate"]
    if p["Entitlements"].get("application-identifier") != app or ends < datetime.datetime.now(datetime.timezone.utc).replace(tzinfo=None):
        continue
    if best is None or ends > best[0]:
        best = (ends, path, hashlib.sha1(p["DeveloperCertificates"][0]).hexdigest().upper())
if best:
    print(best[2])
    print(best[1])
PY
}

mint() {
  # Not a local: the trap outlives the function.
  stub="$(mktemp -d)"
  trap 'rm -rf "$stub"' EXIT
  python3 - "$stub" "$1" "$ID" <<'PY'
import os, sys
root, team, app = sys.argv[1:]
os.makedirs(f"{root}/Stub.xcodeproj")
open(f"{root}/main.swift", "w").write("import UIKit\n")
settings = {
    "CODE_SIGN_STYLE": "Automatic", "DEVELOPMENT_TEAM": team, "PRODUCT_BUNDLE_IDENTIFIER": app, "PRODUCT_NAME": "Stub",
    "GENERATE_INFOPLIST_FILE": "YES", "SDKROOT": "iphoneos", "IPHONEOS_DEPLOYMENT_TARGET": "16.0", "SWIFT_VERSION": "5.0",
}
of = "".join(f'{k} = "{v}"; ' for k, v in settings.items())
objects = {
    "01": "isa = PBXBuildFile; fileRef = 02;",
    "02": 'isa = PBXFileReference; lastKnownFileType = sourcecode.swift; path = main.swift; sourceTree = "<group>";',
    "03": "isa = PBXFileReference; explicitFileType = wrapper.application; path = Stub.app; sourceTree = BUILT_PRODUCTS_DIR;",
    "04": 'isa = PBXGroup; children = (02, 03); sourceTree = "<group>";',
    "05": "isa = PBXSourcesBuildPhase; files = (01);",
    "06": 'isa = PBXNativeTarget; buildConfigurationList = 08; buildPhases = (05); buildRules = (); dependencies = (); '
          'name = Stub; productName = Stub; productReference = 03; productType = "com.apple.product-type.application";',
    "07": 'isa = PBXProject; buildConfigurationList = 09; compatibilityVersion = "Xcode 14.0"; mainGroup = 04; targets = (06);',
    "08": "isa = XCConfigurationList; buildConfigurations = (0A); defaultConfigurationName = Debug;",
    "09": "isa = XCConfigurationList; buildConfigurations = (0B); defaultConfigurationName = Debug;",
    "0A": f"isa = XCBuildConfiguration; name = Debug; buildSettings = {{ {of}}};",
    "0B": "isa = XCBuildConfiguration; name = Debug; buildSettings = { };",
}
pad = lambda s: __import__("re").sub(r"\b0([0-9AB])\b", r"A0000000000000000000000\1", s)
body = "".join(f"{pad(k)} = {{ {pad(v)} }};\n" for k, v in objects.items())
open(f"{root}/Stub.xcodeproj/project.pbxproj", "w").write(
    "// !$*UTF8*$!\n{ archiveVersion = 1; classes = {}; objectVersion = 56; objects = {\n" + body
    + "}; rootObject = " + pad("07") + "; }\n")
PY
  xcodebuild -quiet -project "$stub/Stub.xcodeproj" -target Stub -sdk iphoneos -allowProvisioningUpdates \
    SYMROOT="$stub/build" OBJROOT="$stub/obj" build
}

device() {
  if [ -n "${DEVICE:-}" ]; then
    echo "$DEVICE"
    return
  fi
  local list found
  list="$(mktemp)"
  xcrun devicectl list devices --json-output "$list" > /dev/null
  found="$(python3 - "$list" <<'PY'
import json, sys
for d in json.load(open(sys.argv[1]))["result"]["devices"]:
    h = d["hardwareProperties"]  # a booted simulator is on the list too, connected
    if h.get("platform") == "iOS" and h.get("reality") == "physical" \
            and d["connectionProperties"].get("tunnelState") != "unavailable":
        print(h["udid"])
PY
)"
  rm -f "$list"
  [ -n "$found" ] || die "no iPhone is connected: plug one in, unlock it and trust this Mac"
  [ "$(wc -l <<< "$found")" -eq 1 ] || die "several iPhones are connected, set DEVICE to one"
  echo "$found"
}

bundle() {
  local team="$1" found identity
  found="$(profile "$team")"
  [ -n "$found" ] || die "no valid profile for $ID: run scripts/iphone-bench.sh profile"
  identity="$(sed -n 1p <<< "$found")"
  scripts/ios-bundle.sh iosArm64 "$APP" "$ID"
  cp "$(sed -n 2p <<< "$found")" "$APP/embedded.mobileprovision"
  cat > "$OUT/entitlements.plist" <<PLIST
<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0"><dict>
  <key>application-identifier</key><string>$team.$ID</string>
  <key>com.apple.developer.team-identifier</key><string>$team</string>
  <key>get-task-allow</key><true/>
</dict></plist>
PLIST
  codesign --force --sign "$identity" --entitlements "$OUT/entitlements.plist" "$APP"
}

commit() {
  local c
  c="$(git rev-parse --short HEAD)"
  [ -z "$(git status --short)" ] || c="$c-dirty"
  echo "$c"
}

case "${1:-}" in
  profile)
    mint "$(team)"
    [ -n "$(profile "$(team)")" ] || die "Xcode built the stub, but left no profile for $ID"
    ;;
  bundle)
    bundle "$(team)"
    codesign --verify --strict "$APP"
    ;;
  show)
    phone="$(device)"
    bundle "$(team)"
    xcrun devicectl device install app --device "$phone" "$APP" > /dev/null
    xcrun devicectl device process launch --device "$phone" --terminate-existing -- "$ID" ${2:+-page "$2"}
    ;;
  run|motion)
    log="${2:?a log to write}"
    if [ "$1" = motion ]; then
      args=(-motion YES -visits "${3:-11}")
    else
      args=(-bench YES -rounds "${3:-6}" -sceneMs "${4:-10000}")
      [ -n "${5:-}" ] && args+=(-scenes "$5")
    fi
    phone="$(device)"
    bundle "$(team)"
    xcrun devicectl device install app --device "$phone" "$APP" > /dev/null
    mkdir -p "$(dirname "$log")"
    info="$(mktemp)"
    xcrun devicectl device info details --device "$phone" --json-output "$info" > /dev/null
    # The model and the system, never the phone's name or its number: the log is public.
    {
      python3 - "$info" <<'PY'
import json, sys
r = json.load(open(sys.argv[1]))["result"]
h, s = r["hardwareProperties"], r["deviceProperties"]
print(f"# phone: {h.get('marketingName')} ({h.get('productType')}), iOS {s.get('osVersionNumber')} ({s.get('osBuildUpdate')})")
PY
      echo "# commit $(commit); binary sha256 $(shasum -a 256 "$APP/MutantSample" | cut -c1-16)"
    } > "$log"
    rm -f "$info"
    # `--`, or devicectl reads -motion as its own -t.
    # The app never exits: read until DONE, then end the console, which ends the app with it.
    xcrun devicectl device process launch --device "$phone" --terminate-existing --console -- "$ID" "${args[@]}" >> "$log" 2>&1 &
    console=$!
    trap 'kill "$console" 2>/dev/null || true' EXIT
    until grep -q '^DONE' "$log"; do
      kill -0 "$console" 2>/dev/null || { tail -5 "$log" >&2; die "the bench ended before DONE"; }
      sleep 2
    done
    xcrun devicectl device copy from --device "$phone" --domain-type appDataContainer --domain-identifier "$ID" \
      --source Documents/frames.csv --destination "${log%.log}-frames.csv" > /dev/null
    tail -16 "$log"
    ;;
  *)
    sed -n 2,23p "$0"
    exit 2
    ;;
esac
