#!/usr/bin/env bash
# Runs every quality check of the repo. Prints one line per step and, for a step that fails, what it reported.
#
#   scripts/check.sh [pipeline|android|all] [Gradle arguments]
#
#   scripts/check.sh all
#   scripts/check.sh android -Pfivee.pinnedVersions   # a dependency with a newer version is no error
set -euo pipefail

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
target="${1:-all}"
gradle_arguments=("${@:2}")
output="$(mktemp -d)"
trap 'rm -rf "$output"' EXIT

log() { printf '==> %s\n' "$*"; }
die() { printf 'error: %s\n' "$*" >&2; exit 1; }
need() { command -v "$1" >/dev/null 2>&1 || die "required command not found: $1"; }

# step NAME COMMAND...: runs the command; its output is shown only when it fails.
step() {
    local name="$1" log_file started=$SECONDS
    shift
    log_file="$(mktemp -p "$output")"
    if "$@" >"$log_file" 2>&1; then
        log "$name: ok ($((SECONDS - started)) s)"
    else
        log "$name: FAILED"
        cat "$log_file"
        return 1
    fi
}

check_pipeline() {
    need uv
    cd "$repo_root/pipeline"
    step "pipeline: sync" uv sync --locked
    step "pipeline: ruff lint" uv run --locked ruff check
    step "pipeline: ruff format" uv run --locked ruff format --check
    step "pipeline: ty" uv run --locked ty check
    step "pipeline: pytest" uv run --locked pytest -q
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
    # --continue: one run reports every problem, not only the first.
    step "android: spotless, lint, unit tests, androidTest compile, assembleDebug" \
        ./gradlew --console=plain --quiet --continue ${gradle_arguments[@]+"${gradle_arguments[@]}"} \
        spotlessCheck lintDebug :core:model:lint :core:rules:lint testDebugUnitTest :core:model:test \
        :core:rules:test :build-logic:convention:test assembleDebugAndroidTest assembleDebug
}

case "$target" in
    pipeline) check_pipeline ;;
    android) check_android ;;
    all)
        # Side by side: they share nothing. Both are waited for, so that both report.
        failed=0
        (check_pipeline) &
        pipeline=$!
        (check_android) || failed=1
        wait "$pipeline" || failed=1
        ((failed == 0)) || die "some checks failed, see above"
        ;;
    *) die "unknown target '$target' (use: pipeline | android | all)" ;;
esac

log "all checks passed ($target)"
