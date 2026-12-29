#!/bin/bash
# JVM verification harness for the self-improvement loop (§29 handoff): signal journal +
# outcome resolver + lesson engine — no Gradle/Android SDK required.
# Usage: bash scripts/build_self_improvement.sh
# Expected: 25/25 tests green (SignalJournalTest + SelfImprovementEngineTest).
set -u
REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
source "$REPO_ROOT/scripts/jvm_jars.sh"
OUT="$REPO_ROOT/build/jvm-harness/out_learning"
APP="$REPO_ROOT/app/src"
rm -rf "$OUT"
mkdir -p "$OUT"
CP="$JARS/kotlin-stdlib-2.1.0.jar:$JARS/json-20240303.jar:$JARS/junit-4.13.2.jar:$JARS/hamcrest-core-1.3.jar"
echo "== kotlinc compile (self-improvement layer + tests) =="
java -cp "$JARS/kotlin-compiler-embeddable-2.1.0.jar:$JARS/kotlin-stdlib-2.1.0.jar:$JARS/kotlinx-coroutines-core-jvm-1.8.1.jar:$JARS/trove4j-1.0.20200330.jar:$JARS/annotations-13.0.jar" \
  org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -nowarn -no-stdlib \
  -classpath "$CP" \
  -d "$OUT" \
  "$APP/main/java/com/goldai/analyst/analysis/IndicatorEngine.kt" \
  "$APP/main/java/com/goldai/analyst/signal/SignalJournal.kt" \
  "$APP/main/java/com/goldai/analyst/signal/SelfImprovementEngine.kt" \
  "$APP/test/java/com/goldai/analyst/signal/SignalJournalTest.kt" \
  "$APP/test/java/com/goldai/analyst/signal/SelfImprovementEngineTest.kt" 2>&1 | grep -v "^warning:" | head -30
echo "== run JUnit =="
java -cp "$OUT:$CP" org.junit.runner.JUnitCore \
  com.goldai.analyst.signal.SignalJournalTest \
  com.goldai.analyst.signal.SelfImprovementEngineTest 2>&1 | tail -18
