#!/usr/bin/env bash
# Runs every quality check of the repo. Usage: scripts/check.sh [pipeline|android|all]
set -euo pipefail

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
target="${1:-all}"

log() { printf '\n==> %s\n' "$*"; }
die() { printf 'error: %s\n' "$*" >&2; exit 1; }
need() { command -v "$1" >/dev/null 2>&1 || die "required command not found: $1"; }

check_pipeline() {
    need uv
    cd "$repo_root/pipeline"
    log "pipeline: sync"
    uv sync --locked
    log "pipeline: ruff lint"
    uv run --locked ruff check
    log "pipeline: ruff format check"
    uv run --locked ruff format --check
    log "pipeline: ty type check"
    uv run --locked ty check
    log "pipeline: pytest"
    uv run --locked pytest -q
}

check_android() {
    if [[ -z "${JAVA_HOME:-}" && -d /opt/android-studio/jbr ]]; then
        export JAVA_HOME=/opt/android-studio/jbr
    fi
    if [[ -z "${ANDROID_HOME:-}" && -z "${ANDROID_SDK_ROOT:-}" && -d "$HOME/Android/Sdk" \
        && ! -f "$repo_root/android/local.properties" ]]; then
        export ANDROID_HOME="$HOME/Android/Sdk"
    fi
    cd "$repo_root/android"
    [[ -x ./gradlew ]] || die "android/gradlew is missing or not executable"
    # :core:model and :core:rules are pure Kotlin modules, so they have `lint`/`test` instead of the
    # Android variant tasks. :build-logic:convention:test covers the version and signing rules of the
    # release build.
    log "android: spotless, lint, unit tests, androidTest compile, assembleDebug"
    ./gradlew --console=plain \
        spotlessCheck lintDebug :core:model:lint :core:rules:lint testDebugUnitTest :core:model:test \
        :core:rules:test :build-logic:convention:test assembleDebugAndroidTest assembleDebug
}

case "$target" in
    pipeline) check_pipeline ;;
    android) check_android ;;
    all)
        (check_pipeline)
        (check_android)
        ;;
    *) die "unknown target '$target' (use: pipeline | android | all)" ;;
esac

log "all checks passed ($target)"
