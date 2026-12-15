# Shared helpers for scripts/device/*. Source it, do not run it.
# One heavy job (Gradle build or emulator) at a time on the whole host, across
# every Factory checkout, because the Acer has 15 GB of RAM.
set -euo pipefail

root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"

JC_DEVICE_LOCK="${JC_DEVICE_LOCK:-/tmp/jean-calcul-device.lock}"
JC_DEVICE_LEASE="${JC_DEVICE_LEASE:-$JC_DEVICE_LOCK.lease}"
JC_DEVICE_AVD="${JC_DEVICE_AVD:-jc-factory}"
JC_DEVICE_PORT="${JC_DEVICE_PORT:-5554}"
JC_DEVICE_SERIAL="emulator-$JC_DEVICE_PORT"
JC_DEVICE_SNAPSHOT="${JC_DEVICE_SNAPSHOT:-clean}"
JC_DEVICE_TTL="${JC_DEVICE_TTL:-2700}"             # seconds a lease may live
JC_DEVICE_WAIT="${JC_DEVICE_WAIT:-3600}"           # seconds to wait for the lock
JC_DEVICE_MIN_FREE_MB="${JC_DEVICE_MIN_FREE_MB:-5000}"
JC_DEVICE_IMAGE="${JC_DEVICE_IMAGE:-system-images;android-35;google_apis;x86_64}"
out_dir="$root/build/device"

die() { echo "scripts/device: $1" >&2; exit "${2:-1}"; }

# Re-enter the dev shell when the Android tools are missing.
ensure_shell() {
  if command -v adb >/dev/null 2>&1 && command -v emulator >/dev/null 2>&1; then return; fi
  [ -z "${JEANCALCUL_DEVICE_IN_SHELL:-}" ] || die "adb/emulator missing even inside nix develop"
  export JEANCALCUL_DEVICE_IN_SHELL=1
  exec nix develop "$root" --quiet -c "$0" "$@"
}

# The lock file is world-writable and opened read-only: /tmp is sticky, so
# another user's file cannot be reopened with O_CREAT (fs.protected_regular).
init_lock() {
  if [ ! -e "$JC_DEVICE_LOCK" ]; then
    ( umask 000; : > "$JC_DEVICE_LOCK" ) 2>/dev/null || true
  fi
  [ -r "$JC_DEVICE_LOCK" ] || die "cannot open lock $JC_DEVICE_LOCK"
}

# Lease format: "<checkout root> <holder pid> <expiry epoch> <token>".
lease_field() { [ -f "$JC_DEVICE_LEASE" ] && awk -v n="$1" '{print $n}' "$JC_DEVICE_LEASE" || true; }
lease_is_ours() {
  [ "$(lease_field 1)" = "$root" ] || return 1
  local pid; pid="$(lease_field 2)"
  [ -n "$pid" ] && kill -0 "$pid" 2>/dev/null
}

stop_emulator() {
  if adb -s "$JC_DEVICE_SERIAL" get-state >/dev/null 2>&1; then
    adb -s "$JC_DEVICE_SERIAL" emu kill >/dev/null 2>&1 || true
    for _ in $(seq 1 30); do
      adb -s "$JC_DEVICE_SERIAL" get-state >/dev/null 2>&1 || return 0
      sleep 1
    done
  fi
  pkill -f "qemu-system.*-avd $JC_DEVICE_AVD" 2>/dev/null || true
}
