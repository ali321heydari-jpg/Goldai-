#!/bin/bash
# JVM verification harness for the media SIGNAL layer (§28 handoff) — no Gradle/Android SDK required.
# Usage: bash scripts/build_media_signal.sh
# Expected: 38/38 tests green (ImagePayloadPreparer + MediaSignalSynthesizer + PadraImageAssessmentFormatter).
set -u
REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
source "$REPO_ROOT/scripts/jvm_jars.sh"
OUT="$REPO_ROOT/build/jvm-harness/out_signal"
APP="$REPO_ROOT/app/src"
rm -rf "$OUT"
mkdir -p "$OUT"
CP="$JARS/kotlin-stdlib-2.1.0.jar:$JARS/json-20240303.jar:$JARS/junit-4.13.2.jar:$JARS/hamcrest-core-1.3.jar"
echo "== kotlinc compile (media signal layer + tests) =="
java -cp "$JARS/kotlin-compiler-embeddable-2.1.0.jar:$JARS/kotlin-stdlib-2.1.0.jar:$JARS/kotlinx-coroutines-core-jvm-1.8.1.jar:$JARS/trove4j-1.0.20200330.jar:$JARS/annotations-13.0.jar" \
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -nowarn -no-stdlib \
  -classpath "$CP" \
  -d "$OUT" \
  "$APP/main/java/com/goldai/analyst/media/ImagePayloadPreparer.kt" \
  "$APP/main/java/com/goldai/analyst/media/MediaSignalSynthesizer.kt" \
  "$APP/main/java/com/goldai/analyst/media/PadraImageAssessmentFormatter.kt" \
  "$APP/test/java/com/goldai/analyst/media/ImagePayloadPreparerTest.kt" \
  "$APP/test/java/com/goldai/analyst/media/MediaSignalSynthesizerTest.kt" \
  "$APP/test/java/com/goldai/analyst/media/PadraImageAssessmentFormatterTest.kt" 2>&1 | grep -v "^warning:" | head -30
echo "== run JUnit =="
java -cp "$OUT:$CP" org.junit.runner.JUnitCore \
  com.goldai.analyst.media.ImagePayloadPreparerTest \
  com.goldai.analyst.media.MediaSignalSynthesizerTest \
  com.goldai.analyst.media.PadraImageAssessmentFormatterTest 2>&1 | tail -18
