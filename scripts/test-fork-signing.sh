#!/bin/sh
set -eu

# Two different builds signed with one fork certificate must be the same app to
# macOS (its permissions carry over), and ad-hoc ones must not: that was the bug.
root=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
. "$root/scripts/macos-fork-signing.sh"
temporary=$(mktemp -d "${TMPDIR:-/tmp}/hex-fork-signing-test.XXXXXX")
trap 'hex_fork_keychain_close; rm -rf "$temporary"' EXIT
trap 'exit 1' HUP INT TERM
before=$(security list-keychains -d user)

fail() { echo "$1" >&2; exit 1; }

app() {
  mkdir -p "$temporary/$1/Hex.app/Contents/MacOS"
  cp /usr/bin/true "$temporary/$1/Hex.app/Contents/MacOS/hex"
  cp "$root/app/Info.plist" "$temporary/$1/Hex.app/Contents/Info.plist"
  /usr/libexec/PlistBuddy -c "Set :CFBundleShortVersionString $1" "$temporary/$1/Hex.app/Contents/Info.plist"
}
sign_app() { codesign --force --timestamp=none --sign "$2" "$temporary/$1/Hex.app" 2>/dev/null; }
remembered() { codesign -d -r- "$temporary/$1/Hex.app" 2>/dev/null | sed -n 's/^#* *designated => //p'; }
same_app() { codesign --verify --strict -R="$(remembered "$1")" "$temporary/$2/Hex.app" 2>/dev/null; }

app 1.0.0
app 2.0.0
sign_app 1.0.0 -
sign_app 2.0.0 -
! same_app 1.0.0 2.0.0 || fail "Ad-hoc builds unexpectedly look like one app."

hex_fork_create "$temporary/key" "$temporary/certificate"
! hex_fork_create "$temporary/key" "$temporary/certificate" 2>/dev/null || fail "Replaced an existing signing identity."
! hex_fork_keychain_open "$temporary/key" "$root/app/fork-signing.pem" 2>/dev/null || fail "Accepted another certificate's key."
hex_fork_keychain_open "$temporary/key" "$temporary/certificate"
identity=$(hex_fork_identity "$temporary/certificate")
sign_app 1.0.0 "$identity"
sign_app 2.0.0 "$identity"
hex_fork_keychain_close

[ "$(remembered 1.0.0)" = "$(hex_fork_requirement anomaly.hex "$temporary/certificate")" ] || fail "Unexpected requirement: $(remembered 1.0.0)"
same_app 1.0.0 2.0.0 || fail "An update signed with the same certificate is another app to macOS."
# What installed copies ask of an update (src/updater/macos.rs).
codesign --verify --deep --strict -R='identifier "anomaly.hex"' "$temporary/2.0.0/Hex.app" || fail "The updater would refuse this signature."
[ "$(security list-keychains -d user)" = "$before" ] || fail "The keychain search list was not restored."

echo "Fork signing keeps the app's identity across builds."
