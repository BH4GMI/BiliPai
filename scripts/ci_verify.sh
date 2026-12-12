#!/usr/bin/env bash

set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

SNAPSHOT_DIR="build/failure-audit"
BASELINE_SNAPSHOT="${ASTRATEST_BASELINE:-${SNAPSHOT_DIR}/snapshot-baseline.tsv}"
PYTHON_BIN="${PYTHON_BIN:-python3}"

run_step() {
  local label="$1"
  shift
  printf '\n==> %s\n' "$label"
  "$@"
}

mkdir -p "$SNAPSHOT_DIR"
RUN_DIR="$(mktemp -d "${SNAPSHOT_DIR}/ci-verify.XXXXXXXX")"
AFTER_SNAPSHOT="${RUN_DIR}/snapshot-after.tsv"
INIT_SCRIPT="${RUN_DIR}/reports.gradle"
cat > "$INIT_SCRIPT" <<'GRADLE'
gradle.projectsEvaluated {
    if (gradle.parent != null) return
    [':app', ':design-system'].each { module ->
        def project = gradle.rootProject.project(module)
        def runDir = project.rootProject.file(project.property('astraTestReportDir'))
        project.tasks.named('testDebugUnitTest').configure { task ->
            task.reports.junitXml.outputLocation.set(new File(runDir, project.name + '-xml'))
            task.outputs.upToDateWhen { false }
        }
    }
}
GRADLE

test_status=0
gate_status=0
lint_status=0
assemble_status=0

if [[ ! -f "$BASELINE_SNAPSHOT" ]]; then
  printf 'Baseline missing: %s. Set ASTRATEST_BASELINE.\n' "$BASELINE_SNAPSHOT" >&2
  gate_status=1
fi

run_step "Unit tests (app + design-system)" \
  ./gradlew --init-script "$INIT_SCRIPT" --no-build-cache "-PastraTestReportDir=$RUN_DIR" \
    :app:testDebugUnitTest :design-system:testDebugUnitTest --continue \
  || test_status=$?

if run_step "Snapshot current test results" \
  "$PYTHON_BIN" scripts/compare_unit_test_failures.py snapshot \
    --results "app=${RUN_DIR}/app-xml" \
    --results "design-system=${RUN_DIR}/design-system-xml" \
    --out "$AFTER_SNAPSHOT"; then
  if [[ -f "$BASELINE_SNAPSHOT" ]]; then
    run_step "Compare against baseline snapshot" \
      "$PYTHON_BIN" scripts/compare_unit_test_failures.py compare \
        --before "$BASELINE_SNAPSHOT" --after "$AFTER_SNAPSHOT" \
        --minimum-counts scripts/unit_test_case_count.txt \
      || gate_status=$?
  fi
else
  gate_status=$?
  printf 'This run did not produce complete JUnit XML.\n' >&2
fi

run_step "Android Lint" ./gradlew :app:lintDebug || lint_status=$?
run_step "Debug assemble" ./gradlew :app:assembleDebug || assemble_status=$?

printf '\nExit codes: unit tests=%s snapshot gate=%s lint=%s assemble=%s\n' \
  "$test_status" "$gate_status" "$lint_status" "$assemble_status"
printf 'Report directory: %s\n' "$RUN_DIR"
for status in "$test_status" "$gate_status" "$lint_status" "$assemble_status"; do
  if (( status != 0 )); then
    exit "$status"
  fi
done
