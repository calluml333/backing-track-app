#!/usr/bin/env bash
# shellcheck disable=SC2329 # check functions are called indirectly, by name, through check()
# verify-guardrails.sh: proves the green bar passes AND that every guard rail really fails when its rule
# is broken. Covers spec 000 (M0), spec 001 (TrackDeck Lite and Pro editions) and spec 008 (area labels, JDK guard rail).
#
# Needs only Docker, bash, git, grep, perl and unzip, so it runs the same on macOS and on Linux CI.
# Each negative case temporarily breaks one rule, runs the matching docker compose service, expects a
# non-zero exit *for the right reason* (a pattern in the output), then restores the files. A trap
# restores everything even if the script is interrupted.
#
#   scripts/verify-guardrails.sh     # about 10-15 minutes on Apple Silicon under Rosetta
#
# Logs: build/verify-guardrails/*.log
set -uo pipefail
cd "$(dirname "$0")/.." || exit 2

LOG_DIR=build/verify-guardrails
DOMAIN_PKG=core/domain/src/main/kotlin/com/jetoh/trackdeck/core/domain
DOMAIN_TEST_PKG=core/domain/src/test/kotlin/com/jetoh/trackdeck/core/domain
PROBE_SRC=$DOMAIN_PKG/KtlintProbe.kt
PROBE_TEST=$DOMAIN_TEST_PKG/FailingProbeTest.kt
LEAK_DIR=app/src/main/kotlin/com/jetoh/trackdeck/pro
PROBE_LEAK=$LEAK_DIR/LeakProbe.kt
DOMAIN_BUILD=core/domain/build.gradle.kts
APP_MANIFEST=app/src/main/AndroidManifest.xml
APK_DIR=app/build/outputs/apk
REPORTS=app/build/reports/architecture
BUILD_TOOLS=$(sed -nE 's/^android-buildTools = "([^"]+)"/\1/p' gradle/libs.versions.toml)
TOUCHED=("$DOMAIN_BUILD" "$APP_MANIFEST")
JDK_OVERRIDE=gradle/gradle-daemon-jvm.properties # written by Android Studio; would switch Gradle to another JDK
AREA_PROBE=UNMAPPED_PROBE # a root file that matches no area in .github/labeler.yml
PROBES=("$PROBE_SRC" "$PROBE_TEST" "$PROBE_LEAK" "$JDK_OVERRIDE" "$AREA_PROBE")
EDITIONS=(lite pro)

mkdir -p "$LOG_DIR"

# Refuse to run over uncommitted work in files this script modifies, or leftover probes.
for f in "${TOUCHED[@]}"; do
  if ! git diff --quiet -- "$f" || ! git diff --cached --quiet -- "$f"; then
    echo "verify-guardrails: $f has uncommitted changes; commit or stash them first." >&2
    exit 2
  fi
done
# 008/AC-8: a JDK override would make every build below run on another JDK. Say why, before the generic check.
if [[ -e "$JDK_OVERRIDE" ]]; then
  echo "verify-guardrails: $JDK_OVERRIDE exists (Android Studio writes it). Delete it, and set Studio's" >&2
  echo "  Gradle JDK to a JDK 21 instead of daemon JVM criteria (README, ADR-0003)." >&2
  exit 2
fi
for f in "${PROBES[@]}"; do
  if [[ -e "$f" ]]; then
    echo "verify-guardrails: leftover probe $f exists; remove it first." >&2
    exit 2
  fi
done
if [[ -e "$LEAK_DIR" ]]; then
  echo "verify-guardrails: $LEAK_DIR exists in shared code; Pro-only code belongs in app/src/pro/." >&2
  exit 2
fi

restore() {
  git rm -q --cached --ignore-unmatch "$AREA_PROBE" > /dev/null 2>&1 || true
  rm -f "${PROBES[@]}"
  rmdir "$LEAK_DIR" 2>/dev/null || true
  git checkout -- "${TOUCHED[@]}" 2>/dev/null || true
}
trap restore EXIT INT TERM

RESULTS=()
FAILED=0
record() { # status ac description
  RESULTS+=("$(printf '%-4s  %-9s  %s' "$1" "$2" "$3")")
  [[ "$1" == "PASS" ]] || FAILED=1
  printf '  -> %s\n' "$1"
}

check() { # ac description command...
  local ac=$1 desc=$2
  shift 2
  echo "[$ac] $desc"
  if "$@"; then record PASS "$ac" "$desc"; else record FAIL "$ac" "$desc"; fi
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

apk() { echo "$APK_DIR/$1/debug/app-$1-debug.apk"; }

# ---------------------------------------------------------------------------------------------------
echo "== Source checks"

# 001/AC-2 (and T1a): no old product or maker names left in code. History lives in specs/000-* and ADRs.
old_names_absent() {
  ! git grep -n -i -E 'backingtracks|backing tracks|onbeat' -- \
    app core feature build-logic docker gradle settings.gradle.kts build.gradle.kts docker-compose.yml \
    > "$LOG_DIR/old-names.log"
}
check "001/AC-2" "no old names (Backing Tracks, OnBeat) in code (see $LOG_DIR/old-names.log)" old_names_absent

# 001/AC-3: the edition flavors are defined once, in the convention plugins.
flavors_only_in_build_logic() {
  ! git grep -n 'productFlavors' -- '*.kts' '*.kt' ':!build-logic/**' > "$LOG_DIR/flavors.log"
}
check "001/AC-3" "productFlavors appears only in build-logic/" flavors_only_in_build_logic

# 008/AC-8: the JDK override Android Studio writes is ignored by git, so it can't be committed.
check "008/AC-8" "$JDK_OVERRIDE is ignored by git" git check-ignore -q "$JDK_OVERRIDE"

# 008/AC-4: every tracked file maps to at least one area label.
areas_complete() { scripts/verify-areas.sh > "$LOG_DIR/areas.log" 2>&1; }
check "008/AC-4" "every tracked file has an area (see $LOG_DIR/areas.log)" areas_complete

# 008/AC-4: a file outside every area fails the check, and is named. `git add -N` makes it tracked.
unmapped_file_fails() {
  : > "$AREA_PROBE"
  git add -N "$AREA_PROBE"
  local rc=0
  scripts/verify-areas.sh > "$LOG_DIR/neg-areas.log" 2>&1 || rc=$?
  git rm -q --cached "$AREA_PROBE"
  rm -f "$AREA_PROBE"
  [[ $rc -eq 1 ]] && grep -q "^  $AREA_PROBE\$" "$LOG_DIR/neg-areas.log"
}
check "008/AC-4" "a file outside every area fails the check" unmapped_file_fails

# ---------------------------------------------------------------------------------------------------
echo "== Green bar"
expect_pass build "000/AC-1" "build service passes" build
for e in "${EDITIONS[@]}"; do
  check "001/AC-8" "$e debug APK exists at $(apk "$e")" test -f "$(apk "$e")"
done

expect_pass test "000/AC-2" "test service passes" test
# Read the JUnit XML report: it exists even when Gradle skips the task as up to date.
DOMAIN_REPORT=core/domain/build/test-results/test/TEST-com.jetoh.trackdeck.core.domain.DurationFormattingTest.xml
domain_tests_passed() {
  [[ -f "$DOMAIN_REPORT" ]] &&
    grep -Eq '<testsuite [^>]*tests="[1-9][0-9]*"[^>]*failures="0"[^>]*errors="0"' "$DOMAIN_REPORT"
}
check "000/AC-2" "domain tests ran and passed" domain_tests_passed

expect_pass lint "000/AC-3" "lint service passes (ktlint, detekt, Android Lint, architecture)" lint
for v in LiteDebug LiteRelease ProDebug ProRelease; do
  check "001/AC-9" "no-INTERNET check ran for $v" test -f "$REPORTS/verify${v}NoInternetPermission.txt"
done
for v in LiteDebug LiteRelease; do
  check "001/AC-7" "Pro-leak check ran for $v" test -f "$REPORTS/verify${v}NoProCode.txt"
done

# ---------------------------------------------------------------------------------------------------
echo "== APK contents"
# One container run for all aapt2 calls (each docker run costs about 20 s under Rosetta).
docker compose run --rm shell -c "
  for e in ${EDITIONS[*]}; do
    apk=$APK_DIR/\$e/debug/app-\$e-debug.apk
    echo \"### \$e badging\"
    \$ANDROID_HOME/build-tools/$BUILD_TOOLS/aapt2 dump badging \$apk | grep -E '^package:|^application-label:'
    echo \"### \$e permissions\"
    \$ANDROID_HOME/build-tools/$BUILD_TOOLS/aapt2 dump permissions \$apk
    echo \"### \$e signer\"
    \$ANDROID_HOME/build-tools/$BUILD_TOOLS/apksigner verify --print-certs \$apk | grep 'certificate SHA-256 digest'
  done
  echo \"### debug key\"
  keytool -list -v -keystore config/debug.keystore -storepass android | grep 'SHA256:'" > "$LOG_DIR/aapt2.log" 2>&1
section() { awk -v h="### $1" '$0 == h {on=1; next} /^### / {on=0} on' "$LOG_DIR/aapt2.log"; }

# No associative arrays: macOS ships bash 3.2.
label_for() { case $1 in lite) echo "TrackDeck Lite (debug)" ;; pro) echo "TrackDeck Pro (debug)" ;; esac; }
no_internet() { section "$1 permissions" | grep -q "^package:" && ! section "$1 permissions" | grep -q INTERNET; }
for e in "${EDITIONS[@]}"; do
  label=$(label_for "$e")
  check "001/AC-4" "$e package is com.jetoh.trackdeck.$e.debug" \
    grep -q "^package: name='com.jetoh.trackdeck.$e.debug'" <(section "$e badging")
  check "001/AC-1" "$e launcher label is '$label'" \
    grep -qx "application-label:'$label'" <(section "$e badging")
  check "000/AC-12" "$e APK requests no INTERNET permission" no_internet "$e"
done

# 002 (ADR-0007): both debug APKs are signed with the committed debug key, so a new build can update the app.
debug_key_digest() { section "debug key" | sed -E 's/.*SHA256: *//' | tr -d ': ' | tr 'A-F' 'a-f'; }
signed_with_debug_key() {
  local expected actual
  expected=$(debug_key_digest)
  actual=$(section "$1 signer" | sed -E 's/.*digest: *//' | tr -d ' ' | sort -u)
  [[ -n "$expected" && "$actual" == "$expected" ]]
}
for e in "${EDITIONS[@]}"; do
  check "002/ADR-7" "$e debug APK is signed with config/debug.keystore" signed_with_debug_key "$e"
done

# 001/AC-7: the Pro-only placeholder ships in Pro and never in Lite (searched in the APKs' dex files).
# Count rather than `grep -q`: an early exit would kill unzip with SIGPIPE, which pipefail reports as failure.
dex_has_placeholder() {
  local n
  n=$(unzip -p "$(apk "$1")" 'classes*.dex' | grep -ac 'Lcom/jetoh/trackdeck/pro/ProPlaceholder;')
  [[ "${n:-0}" -gt 0 ]]
}
check "001/AC-7" "Pro APK contains ProPlaceholder" dex_has_placeholder pro
lite_lacks_placeholder() { ! dex_has_placeholder lite; }
check "001/AC-7" "Lite APK does not contain ProPlaceholder" lite_lacks_placeholder

# ---------------------------------------------------------------------------------------------------
echo "== JDK"
# 008/AC-7, AC-8: Gradle runs on the image's pinned JDK and has never downloaded one. One container run.
jdk_probe() { # logname
  docker compose run --rm shell -c './gradlew -q --version; echo "### jdks"; ls ~/.gradle/jdks 2>/dev/null || echo none' \
    > "$LOG_DIR/$1.log" 2>&1
}
jdk_probe jdk
check "008/AC-7" "Gradle's daemon runs on the image JDK (/opt/java/openjdk)" \
  grep -Eq '^Daemon JVM: +/opt/java/openjdk' "$LOG_DIR/jdk.log"
no_provisioned_jdks() { awk '/^### jdks/ {on=1; next} on' "$LOG_DIR/$1.log" | grep -qx none; }
check "008/AC-7" "no JDK was ever downloaded into ~/.gradle/jdks" no_provisioned_jdks jdk

# ---------------------------------------------------------------------------------------------------
echo "== Guard rails (each must fail for the right reason)"

printf 'package com.jetoh.trackdeck.core.domain\n\nval   badSpacing = 1\n' > "$PROBE_SRC"
expect_fail lint "000/AC-4" "formatting violation fails lint" neg-ktlint "KtlintProbe\.kt:[0-9]+:[0-9]+ .*whitespace"
rm -f "$PROBE_SRC"

cat > "$PROBE_TEST" <<'EOF'
package com.jetoh.trackdeck.core.domain

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class FailingProbeTest {
    @Test
    fun `deliberately fails`() {
        1 shouldBe 2
    }
}
EOF
expect_fail test "000/AC-4" "failing test fails the test service" neg-test "FailingProbeTest.*FAILED"
rm -f "$PROBE_TEST"

printf '\ndependencies {\n    implementation("androidx.annotation:annotation:1.11.0")\n}\n' >> "$DOMAIN_BUILD"
expect_fail lint "000/AC-9" "AndroidX dependency in :core:domain fails lint" neg-pure-kotlin \
  "verifyPureKotlin: pure Kotlin modules must not depend on Android"
git checkout -- "$DOMAIN_BUILD"

perl -0pi -e 's|<application|<uses-permission android:name="android.permission.INTERNET" />\n\n    <application|' "$APP_MANIFEST"
expect_fail lint "000/AC-12" "INTERNET permission in :app fails lint" neg-internet \
  "requests android.permission.INTERNET"
git checkout -- "$APP_MANIFEST"

mkdir -p "$LEAK_DIR"
printf 'package com.jetoh.trackdeck.pro\n\ninternal object LeakProbe\n' > "$PROBE_LEAK"
expect_fail lint "001/AC-7" "Pro-only class in shared code fails lint" neg-pro-leak \
  "Pro-only class found in Lite variant 'lite(Debug|Release)'"
rm -f "$PROBE_LEAK"
rmdir "$LEAK_DIR" 2>/dev/null || true

# 008/AC-7, AC-8: a Studio-style JDK override makes the build fail instead of downloading that JDK.
printf 'toolchainVersion=25\n' > "$JDK_OVERRIDE"
expect_fail build "008/AC-7" "JDK 25 override fails the build instead of downloading" neg-jdk \
  "auto-provisioning is not enabled"
rm -f "$JDK_OVERRIDE"
jdk_probe neg-jdk-after
check "008/AC-7" "still no JDK downloaded after the override" no_provisioned_jdks neg-jdk-after

restore
echo "== Working tree"
tree_restored() {
  git diff --quiet -- "${TOUCHED[@]}" || return 1
  for f in "${PROBES[@]}" "$LEAK_DIR"; do [[ ! -e "$f" ]] || return 1; done
  [[ -z "$(git ls-files -- "$AREA_PROBE")" ]] || return 1
}
check "-" "all temporary changes restored" tree_restored

echo
echo "== Summary"
printf '%s\n' "${RESULTS[@]}"
if [[ $FAILED -eq 0 ]]; then echo "verify-guardrails: ALL PASSED"; else echo "verify-guardrails: FAILURES (logs in $LOG_DIR)"; fi
exit $FAILED
