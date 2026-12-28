#!/bin/sh
set -eu

root=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
. "$root/scripts/macos-signing.sh"
. "$root/scripts/macos-fork-signing.sh"
# HEX_TEST_BUILD=1 builds the CI test app: ad-hoc signed, under its own
# name and bundle ID so it installs beside the released Hex and never
# touches its permissions; it never checks for updates.
# HEX_LOCAL_BUILD=1 marks a build made from a checkout for its owner's own
# machine (Developer ID signed as usual): it shows "Local build · updates off"
# with its commit and never checks for or offers updates.
# HEX_RELEASE_UNSIGNED=1 builds the release app (Hex, anomaly.hex) without a
# Developer ID, signed with the fork's own certificate so macOS keeps its
# permissions across updates (scripts/macos-fork-signing.sh). Only a local
# build may go without that key: it is then ad-hoc signed.
if [ "${HEX_RELEASE_UNSIGNED:-}" = 1 ]; then
  team_id=
  identity=-
  app_name=Hex
  bundle_id=anomaly.hex
  fork_certificate="$root/app/fork-signing.pem"
  if ! fork_key=$(hex_fork_key "$root"); then
    if [ "${HEX_LOCAL_BUILD:-}" != 1 ]; then
      echo "secrets/macos-signing.key is missing: this release would lose every Mac's permissions (docs/releasing-fork.md)." >&2
      exit 1
    fi
    echo "No secrets/macos-signing.key: ad-hoc signing, so macOS will ask for Hex's permissions again." >&2
  fi
elif [ "${HEX_TEST_BUILD:-}" = 1 ]; then
  team_id=
  identity=-
  app_name="Hex Test"
  bundle_id=anomaly.hex.test
else
  team_id=${HEX_TEAM_ID:?Set HEX_TEAM_ID to the Apple Developer signing team}
  identity=$(hex_codesign_identity "$team_id")
  app_name=Hex
  bundle_id=anomaly.hex
fi
# Every build carries the `capture` experiment (dormant until enabled), with
# Scrawl's `scrawl-helper` beside `hex`, where the engine looks for it.
# crates/capture/build.rs compiles the helper from crates/capture/helper into
# target/release.
icon_output="$root/target/AppIcon.assets"
icon_info="$root/target/AppIcon-info.plist"
version=$(hex_version "$root")
build_number=$(hex_build_number "$version")
bundle_name="$app_name.app"
executable_name=hex

bundle="$root/target/app/$bundle_name"
executable="$bundle/Contents/MacOS/$executable_name"

sign() {
  if [ -n "${fork_key:-}" ]; then
    codesign --force --timestamp=none --sign "$(hex_fork_identity "$fork_certificate")" "$@"
  elif [ "$identity" = - ]; then
    codesign --force --sign - "$@"
  else
    codesign --force --timestamp --options runtime --sign "$identity" "$@"
  fi
}

export MACOSX_DEPLOYMENT_TARGET=15.0
# Cargo may run through a wrapper that does not forward the environment (Kit's
# HiveMind-backed cargo), so build-time variables also travel as --config.
env_args=()
if [ "${HEX_LOCAL_BUILD:-}" = 1 ]; then
  HEX_COMMIT=$(git -C "$root" rev-parse HEAD 2>/dev/null || printf '%s' "${HEX_COMMIT:-}")
elif [ -z "${HEX_COMMIT:-}" ] && [ "${HEX_TEST_BUILD:-}" = 1 ]; then
  HEX_COMMIT=$(git -C "$root" rev-parse --short=7 HEAD 2>/dev/null || true)
fi
for name in HEX_LOCAL_BUILD HEX_TEST_BUILD HEX_COMMIT HEX_BUILD_CHANNEL; do
  value=${!name:-}
  if [ -n "$value" ]; then
    case "$value" in
      *\'*) echo "$name must not contain a single quote" >&2; exit 1 ;;
    esac
    env_args+=(--config "env.$name='$value'")
  fi
done
# HEX_CARGO_FEATURES=mlx adds GigaAM Multilingual on MLX (Apple Silicon,
# off by default; docs/plans/gigaam-mlx.md): build.rs builds MLX through
# CMake and leaves mlx.metallib in target/release, bundled below.
feature_args=()
if [ -n "${HEX_CARGO_FEATURES:-}" ]; then
  feature_args+=(--features "$HEX_CARGO_FEATURES")
fi
# The helper's embedded Info.plist names Hex, not Scrawl.
SCRAWL_HELPER_PLIST="$root/packaging/macos/scrawl-helper-Info.plist" \
  cargo build --locked --release ${env_args[@]+"${env_args[@]}"} ${feature_args[@]+"${feature_args[@]}"} --manifest-path "$root/Cargo.toml" >&2
rm -rf "$bundle"
mkdir -p "$bundle/Contents/MacOS" "$bundle/Contents/Resources" "$bundle/Contents/Library"
cp "$root/target/release/hex" "$executable"
case ",${HEX_CARGO_FEATURES:-}," in
  *,mlx,*)
    # MLX's kernels; src/gigaam_mlx.rs hands MLX this path before any op.
    # Resources are sealed by the bundle signature; no nested code to sign.
    if [ "$(uname -m)" = arm64 ]; then
      cp "$root/target/release/mlx.metallib" "$bundle/Contents/Resources/mlx.metallib"
    fi
    ;;
esac
cp "$root/target/release/scrawl-helper" "$bundle/Contents/MacOS/scrawl-helper"
cp "$root/app/Info.plist" "$bundle/Contents/Info.plist"
cp "$root/LICENSE" "$root/THIRD_PARTY_NOTICES.md" "$bundle/Contents/Resources/"
# TinyASR is built in, so the app is distributed under its licence.
cp "$root/third_party/tinyasr/LICENSE" "$bundle/Contents/Resources/GPL-3.0.txt"
HEX_VERSION="$version" HEX_BUILD_NUMBER="$build_number" HEX_TEAM_ID="$team_id" HEX_CODESIGN_IDENTITY="${identity#-}" HEX_SKIP_INSTALL_SCRIPT=1 \
  "$root/scripts/build-hex-microphone-driver.sh" "$bundle/Contents/Library" >&2
/usr/libexec/PlistBuddy -c "Set :CFBundleShortVersionString $version" "$bundle/Contents/Info.plist"
/usr/libexec/PlistBuddy -c "Set :CFBundleVersion $build_number" "$bundle/Contents/Info.plist"
/usr/libexec/PlistBuddy -c "Set :CFBundleIdentifier $bundle_id" "$bundle/Contents/Info.plist"
/usr/libexec/PlistBuddy -c "Set :CFBundleExecutable $executable_name" "$bundle/Contents/Info.plist"
plutil -replace CFBundleName -string "$app_name" "$bundle/Contents/Info.plist"
plutil -replace CFBundleDisplayName -string "$app_name" "$bundle/Contents/Info.plist"
# Links into the playground (src/rune_ui/story_link.rs); a test build's own
# scheme never opens the installed Hex.
url_scheme=hex
[ "${HEX_TEST_BUILD:-}" = 1 ] && url_scheme=hex-test
/usr/libexec/PlistBuddy -c "Set :CFBundleURLTypes:0:CFBundleURLName $bundle_id" "$bundle/Contents/Info.plist"
/usr/libexec/PlistBuddy -c "Set :CFBundleURLTypes:0:CFBundleURLSchemes:0 $url_scheme" "$bundle/Contents/Info.plist"
# Camera access by the helper is attributed to Hex, its responsible process;
# cover the optional recording overlay and cabled iPhone mirroring.
plutil -replace NSCameraUsageDescription -string "Hex uses your camera when you add it to a screen recording. Camera access also lets Hex mirror and record a connected iPhone's screen." "$bundle/Contents/Info.plist"
rm -rf "$icon_output"
mkdir -p "$icon_output"
xcrun actool "$root/app/AppIcon.icon" \
  --compile "$icon_output" \
  --platform macosx \
  --minimum-deployment-target 15.0 \
  --app-icon AppIcon \
  --standalone-icon-behavior all \
  --output-partial-info-plist "$icon_info" \
  --output-format human-readable-text \
  --warnings \
  --notices >&2
cp "$icon_output/AppIcon.icns" "$icon_output/Assets.car" "$bundle/Contents/Resources/"

if [ -n "${fork_key:-}" ]; then
  trap hex_fork_keychain_close EXIT
  trap 'exit 1' HUP INT TERM
  hex_fork_keychain_open "$fork_key" "$fork_certificate"
fi
sign "$bundle/Contents/Library/HexMicrophone.driver"
# The camera entitlement belongs to Hex as the helper's responsible process.
sign --identifier "$bundle_id.scrawl-helper" "$bundle/Contents/MacOS/scrawl-helper"
sign --entitlements "$root/.github/release/hex.entitlements" "$bundle"
codesign --verify --deep --strict --verbose=2 "$bundle"
if [ -n "${fork_key:-}" ]; then
  # What macOS will remember for this build must be what it remembers for all.
  codesign --verify -R="$(hex_fork_requirement "$bundle_id" "$fork_certificate")" "$bundle"
  codesign -d -r- "$bundle" 2>/dev/null | grep -Fq "$(hex_fork_requirement "$bundle_id" "$fork_certificate")" || {
    echo "The app's designated requirement is not the fork certificate's." >&2
    exit 1
  }
fi
echo "$bundle"
