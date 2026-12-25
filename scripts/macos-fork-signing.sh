#!/bin/sh

# The fork has no Apple Developer ID, so its Mac builds are signed with one
# self-signed certificate. macOS remembers Microphone, Accessibility and Screen
# Recording grants against an app's designated requirement. An ad-hoc signature's
# is the hash of that one build, so every update lost its permissions; this
# certificate's is the same for every build, so they carry over.
#
#   app/fork-signing.pem       the certificate (public, committed)
#   secrets/macos-signing.key  its private key (git-ignored; never print it)
#
# Sourced by build-app.sh and test-fork-signing.sh. Nobody has to trust the
# certificate: updates are checked with the fork's ed25519 key (src/updater/fork.rs).

# hex_fork_key <root>: the private key's path, from HEX_FORK_SIGNING_KEY, this
# checkout, or the main checkout this worktree belongs to. Fails when absent.
hex_fork_key() {
  common=$(git -C "$1" rev-parse --path-format=absolute --git-common-dir 2>/dev/null || true)
  for candidate in "${HEX_FORK_SIGNING_KEY:-}" "$1/secrets/macos-signing.key" "${common%/.git}/secrets/macos-signing.key"; do
    if [ -n "$candidate" ] && [ -s "$candidate" ]; then
      printf '%s\n' "$candidate"
      return 0
    fi
  done
  return 1
}

# hex_fork_create <key> <certificate>: made the pair once. A new pair costs
# every Mac its permissions one more time, so it never replaces an existing one.
hex_fork_create() {
  if [ -e "$1" ] || [ -e "$2" ]; then
    echo "$1 or $2 already exists; not replacing the signing identity." >&2
    return 1
  fi
  fork_config=$(mktemp "${TMPDIR:-/tmp}/hex-fork-cert.XXXXXX")
  cat >"$fork_config" <<'CONFIG'
[req]
distinguished_name = name
x509_extensions = extensions
prompt = no
[name]
CN = almatkai Hex
[extensions]
basicConstraints = critical, CA:false
keyUsage = critical, digitalSignature
extendedKeyUsage = critical, codeSigning
CONFIG
  fork_status=0
  (umask 077 && /usr/bin/openssl req -x509 -newkey rsa:2048 -nodes -sha256 -days 10950 \
    -config "$fork_config" -keyout "$1" -out "$2" 2>/dev/null) || fork_status=$?
  rm -f "$fork_config"
  [ "$fork_status" = 0 ] && chmod 600 "$1" && chmod 644 "$2"
}

# hex_fork_identity <certificate>: its SHA-1, the name codesign and code
# requirements know it by.
hex_fork_identity() {
  /usr/bin/openssl x509 -in "$1" -noout -fingerprint -sha1 | sed 's/.*=//; s/://g'
}

# hex_fork_requirement <identifier> <certificate>: what macOS remembers.
hex_fork_requirement() {
  printf 'identifier "%s" and certificate leaf = H"%s"\n' "$1" "$(hex_fork_identity "$2" | tr 'A-F' 'a-f')"
}

# hex_fork_keychain_open <key> <certificate>: puts the identity in a temporary
# keychain that codesign can search, without touching the login keychain (locked
# over SSH). Call hex_fork_keychain_close when done, from an EXIT trap too.
hex_fork_keychain_open() {
  if [ "$(/usr/bin/openssl rsa -in "$1" -noout -modulus 2>/dev/null)" != "$(/usr/bin/openssl x509 -in "$2" -noout -modulus)" ]; then
    echo "$1 is not the private key of $2." >&2
    return 1
  fi
  fork_directory=$(mktemp -d "${TMPDIR:-/tmp}/hex-fork-signing.XXXXXX") || return 1
  fork_directory=$(CDPATH= cd -- "$fork_directory" && pwd -P)
  fork_keychain="$fork_directory/signing.keychain-db"
  fork_password=$(/usr/bin/openssl rand -hex 16)
  # A PKCS#12 file is the only way in that `security` accepts with a certificate.
  (umask 077 && /usr/bin/openssl pkcs12 -export -inkey "$1" -in "$2" \
    -out "$fork_directory/identity.p12" -passout "pass:$fork_password") &&
    security create-keychain -p "$fork_password" "$fork_keychain" &&
    security set-keychain-settings "$fork_keychain" &&
    security unlock-keychain -p "$fork_password" "$fork_keychain" &&
    security import "$fork_directory/identity.p12" -k "$fork_keychain" -P "$fork_password" -T /usr/bin/codesign >/dev/null &&
    security set-key-partition-list -S apple-tool:,apple: -s -k "$fork_password" "$fork_keychain" >/dev/null &&
    hex_fork_search_list add
}

hex_fork_keychain_close() {
  [ -n "${fork_directory:-}" ] || return 0
  hex_fork_search_list remove || true
  security delete-keychain "$fork_keychain" 2>/dev/null || true
  rm -rf "$fork_directory"
  fork_directory=
}

# Adds or removes only our keychain, whatever else the user's list holds now.
hex_fork_search_list() {
  (
    fork_action=$1
    current=$(security list-keychains -d user | sed 's/^[[:space:]]*"//; s/"[[:space:]]*$//')
    set --
    while IFS= read -r entry; do
      if [ -n "$entry" ] && [ "$entry" != "$fork_keychain" ]; then
        set -- "$@" "$entry"
      fi
    done <<LIST
$current
LIST
    if [ "$fork_action" = add ]; then
      set -- "$@" "$fork_keychain"
    fi
    security list-keychains -d user -s "$@"
  )
}
