#!/usr/bin/env bash
# verify-m0.sh: proves spec 000's green bar AND that its guard rails really fail when a rule is broken.
#
# Runs on the host (needs only Docker). Each negative case temporarily breaks one rule, runs the matching
# docker compose service, expects a non-zero exit *for the right reason* (a pattern in the output),
# then restores the files. A trap restores everything even if the script is interrupted.
#
#   scripts/verify-m0.sh            # about 6-10 minutes on Apple Silicon under Rosetta
#
# Logs: build/verify-m0/*.log
set -uo pipefail

cd "$(dirname "$0")/.."

LOG_DIR=build/verify-m0
DOMAIN_PKG=core/domain/src/main/kotlin/com/onbeat/backingtracks/core/domain
DOMAIN_TEST_PKG=core/domain/src/test/kotlin/com/onbeat/backingtracks/core/domain
PROBE_SRC=$DOMAIN_PKG/KtlintProbe.kt
PROBE_TEST=$DOMAIN_TEST_PKG/FailingProbeTest.kt
DOMAIN_BUILD=core/domain/build.gradle.kts
APP_MANIFEST=app/src/main/AndroidManifest.xml
APK=app/build/outputs/apk/debug/app-debug.apk
TOUCHED=("$DOMAIN_BUILD" "$APP_MANIFEST")

mkdir -p "$LOG_DIR"

# Refuse to run over uncommitted work in files this script modifies, or leftover probes.
for f in "${TOUCHED[@]}"; do
  if ! git diff --quiet -- "$f" || ! git diff --cached --quiet -- "$f"; then
    echo "verify-m0: $f has uncommitted changes; commit or stash them first." >&2
    exit 2
  fi
done
for f in "$PROBE_SRC" "$PROBE_TEST"; do
  if [[ -e "$f" ]]; then
    echo "verify-m0: leftover probe $f exists; remove it first." >&2
    exit 2
  fi
done

restore() {
  rm -f "$PROBE_SRC" "$PROBE_TEST"
  git checkout -- "${TOUCHED[@]}" 2>/dev/null || true
}
trap restore EXIT INT TERM

RESULTS=()
FAILED=0
record() { # status ac description
  RESULTS+=("$(printf '%-4s  %-6s  %s' "$1" "$2" "$3")")
  [[ "$1" == "PASS" ]] || FAILED=1
  printf '  -> %s\n' "$1"
}

run_service() { # service logname
  docker compose run --rm "$1" > "$LOG_DIR/$2.log" 2>&1
}

expect_pass() { # service ac description logname
  echo "[$2] $3"
  if run_service "$1" "$4"; then record PASS "$2" "$3"; else record FAIL "$2" "$3 (see $LOG_DIR/$4.log)"; fi
}

expect_fail() { # service ac description logname pattern
  echo "[$2] $3"
  if run_service "$1" "$4"; then
    record FAIL "$2" "$3: service passed but should have failed (see $LOG_DIR/$4.log)"
  elif grep -Eq "$5" "$LOG_DIR/$4.log"; then
    record PASS "$2" "$3"
  else
    record FAIL "$2" "$3: failed, but not for the expected reason /$5/ (see $LOG_DIR/$4.log)"
  fi
}

echo "== Green bar"
expect_pass build "AC-1" "build service produces the debug APK" build
if [[ -f "$APK" ]]; then record PASS "AC-1" "APK exists at $APK"; else record FAIL "AC-1" "APK missing at $APK"; fi
expect_pass test "AC-2" "test service passes" test
# Read the JUnit XML report: it exists even when Gradle skips the task as up to date.
DOMAIN_REPORT=core/domain/build/test-results/test/TEST-com.onbeat.backingtracks.core.domain.DurationFormattingTest.xml
if [[ -f "$DOMAIN_REPORT" ]] && grep -Eq '<testsuite [^>]*tests="[1-9][0-9]*"[^>]*failures="0"[^>]*errors="0"' "$DOMAIN_REPORT"; then
  record PASS "AC-2" "domain tests ran and passed ($(grep -o 'tests="[0-9]*"' "$DOMAIN_REPORT" | head -1))"
else
  record FAIL "AC-2" "domain test report missing or has failures ($DOMAIN_REPORT)"
fi
expect_pass lint "AC-3" "lint service passes (ktlint, detekt, Android Lint, architecture)" lint

echo "[AC-12] APK requests no INTERNET permission (aapt2 dump permissions)"
if docker compose run --rm shell -c \
  "\$ANDROID_HOME/build-tools/37.0.0/aapt2 dump permissions $APK" > "$LOG_DIR/apk-permissions.log" 2>&1 \
  && ! grep -q "android.permission.INTERNET" "$LOG_DIR/apk-permissions.log"; then
  record PASS "AC-12" "APK has no INTERNET permission"
else
  record FAIL "AC-12" "APK permission check (see $LOG_DIR/apk-permissions.log)"
fi

echo "== Guard rails (each must fail for the right reason)"

printf 'package com.onbeat.backingtracks.core.domain\n\nval   badSpacing = 1\n' > "$PROBE_SRC"
expect_fail lint "AC-4" "formatting violation fails lint" neg-ktlint "KtlintProbe\.kt:[0-9]+:[0-9]+ .*whitespace"
rm -f "$PROBE_SRC"

cat > "$PROBE_TEST" <<'EOF'
package com.onbeat.backingtracks.core.domain

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class FailingProbeTest {
    @Test
    fun `deliberately fails`() {
        1 shouldBe 2
    }
}
EOF
expect_fail test "AC-4" "failing test fails the test service" neg-test "FailingProbeTest.*FAILED"
rm -f "$PROBE_TEST"

printf '\ndependencies {\n    implementation("androidx.annotation:annotation:1.11.0")\n}\n' >> "$DOMAIN_BUILD"
expect_fail lint "AC-9" "AndroidX dependency in :core:domain fails lint" neg-pure-kotlin \
  "verifyPureKotlin: pure Kotlin modules must not depend on Android"
git checkout -- "$DOMAIN_BUILD"

perl -0pi -e 's|<application|<uses-permission android:name="android.permission.INTERNET" />\n\n    <application|' "$APP_MANIFEST"
expect_fail lint "AC-12" "INTERNET permission in :app fails lint" neg-internet \
  "requests android.permission.INTERNET"
git checkout -- "$APP_MANIFEST"

restore
echo "== Working tree"
if git diff --quiet -- "${TOUCHED[@]}" && [[ ! -e "$PROBE_SRC" && ! -e "$PROBE_TEST" ]]; then
  record PASS "-" "all temporary changes restored"
else
  record FAIL "-" "working tree not restored"
fi

echo
echo "== Summary"
printf '%s\n' "${RESULTS[@]}"
if [[ $FAILED -eq 0 ]]; then echo "verify-m0: ALL PASSED"; else echo "verify-m0: FAILURES (logs in $LOG_DIR)"; fi
exit $FAILED
