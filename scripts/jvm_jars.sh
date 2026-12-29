#!/bin/bash
# Shared jar provisioning for the PADRA JVM verification harnesses (no Gradle/Android SDK needed).
# Source this file; afterwards $JARS points at a dir containing all required jars.
# Any missing jar is downloaded from Maven Central into $PADRA_JVM_JARS (default <repo>/build/jvm-jars).
set -u
REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
JARS="${PADRA_JVM_JARS:-$REPO_ROOT/build/jvm-jars}"
mkdir -p "$JARS"
MC="https://repo1.maven.org/maven2"
declare -A SPECS=(
  [kotlin-compiler-embeddable-2.1.0.jar]="$MC/org/jetbrains/kotlin/kotlin-compiler-embeddable/2.1.0/kotlin-compiler-embeddable-2.1.0.jar"
  [kotlin-stdlib-2.1.0.jar]="$MC/org/jetbrains/kotlin/kotlin-stdlib/2.1.0/kotlin-stdlib-2.1.0.jar"
  [json-20240303.jar]="$MC/org/json/json/20240303/json-20240303.jar"
  [junit-4.13.2.jar]="$MC/junit/junit/4.13.2/junit-4.13.2.jar"
  [hamcrest-core-1.3.jar]="$MC/org/hamcrest/hamcrest-core/1.3/hamcrest-core-1.3.jar"
  [trove4j-1.0.20200330.jar]="$MC/org/jetbrains/intellij/deps/trove4j/1.0.20200330/trove4j-1.0.20200330.jar"
  [annotations-13.0.jar]="$MC/org/jetbrains/annotations/13.0/annotations-13.0.jar"
  [kotlinx-coroutines-core-jvm-1.8.1.jar]="$MC/org/jetbrains/kotlinx/kotlinx-coroutines-core-jvm/1.8.1/kotlinx-coroutines-core-jvm-1.8.1.jar"
)
failed=0
for jar in "${!SPECS[@]}"; do
  if [ ! -s "$JARS/$jar" ]; then
    echo "  downloading $jar"
    curl -fsSL -o "$JARS/$jar" "${SPECS[$jar]}" || { echo "  FAILED: $jar"; failed=1; }
  fi
done
if [ "$failed" -ne 0 ]; then
  echo "jar provisioning failed — check network access to repo1.maven.org" >&2
  exit 1
fi
