#!/usr/bin/env bash
#
# build.sh - ZCode for Android (com.zc.ide) zero-Gradle build orchestrator.
#
#   core/zcode-core.tar.zst -> assets/core-archive/zcode-core.tar.zst
#   core/{tools,certs,seed,bundled-skills} -> assets/runtime/* + manifest.json
#   web/ -> assets/web/{__zc_android_boot.js,__zc_plugins_catalog.json,zcode-icon.png}
#   env/{pkg,overlay,bootstrap} -> assets/env/*
#   gen_android_config + aapt (R.java) -> javac -> d8 -> aapt -> zip (-0 archives)
#   -> zipalign -> apksigner -> dist/ZCode-v4.0.0-r1.apk -> apksigner verify
#
# Flags:
#   --dev   build side-by-side dev edition (com.zc.dev, ZCode Dev, port 45208)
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
