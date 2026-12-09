#!/usr/bin/env bash
# Prepares the cached SDK volume, then runs the requested command.
set -euo pipefail

# Seed accepted licences into the SDK volume (it starts empty and outlives image rebuilds).
mkdir -p "${ANDROID_HOME}/licenses"
cp -n "${ANDROID_LICENSES_SEED}/licenses/"* "${ANDROID_HOME}/licenses/" 2>/dev/null || true

# `docker compose run --rm shell -c '...'` passes arguments starting with "-": run them through bash.
if [[ $# -eq 0 ]]; then
  exec bash
elif [[ "$1" == -* ]]; then
  exec bash "$@"
else
  exec "$@"
fi
