#!/usr/bin/env bash
#
# build.sh - OpenClaw for Android (com.ow.app) zero-Gradle build orchestrator.
#
#   core/openclaw-core.tar.zst -> assets/core-archive/openclaw-core.tar.zst
#   core/{tools,certs,seed,bundled-skills} -> assets/runtime/* + manifest.json
#   web/ -> assets/web/{__ow_android_boot.js,__ow_plugins_catalog.json,openclaw-icon.png}
#   env/{pkg,overlay,bootstrap} -> assets/env/*
#   gen_android_config + aapt (R.java) -> javac -> d8 -> aapt -> zip (-0 archives)
#   -> zipalign -> apksigner (RSA-4096 v1+v2+v3) -> dist/OpenClaw-v2026.12.1-r1.apk
#
# Flags:
#   --dev   build side-by-side dev edition (com.ow.dev, OpenClaw Dev, port 18790)
#
set -euo pipefail

export LANG=C.UTF-8
export LC_ALL=C.UTF-8

PROJECT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
export PROJECT

. "$PROJECT/build/lib/log.sh"
. "$PROJECT/build/lib/flags.sh"
parse_args "$@"

. "$PROJECT/build/lib/paths.sh"
setup_paths

. "$PROJECT/build/lib/prereqs.sh"
check_tools

clean_build

shopt -s nullglob
for p in "$BUILD_LIB_DIR"/../phases/*.sh; do
    . "$p"
done
shopt -u nullglob
