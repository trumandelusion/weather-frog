#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
if [[ -n "${JAVA_HOME:-}" ]]; then export PATH="$JAVA_HOME/bin:$PATH"; fi
mkdir -p build/tests
javac -encoding UTF-8 -d build/tests app/src/main/java/app/weatherfrog/Conditions.java app/src/main/java/app/weatherfrog/WeatherMotion.java tests/ConditionsTest.java tests/WeatherMotionTest.java
java -cp build/tests app.weatherfrog.ConditionsTest
java -cp build/tests app.weatherfrog.WeatherMotionTest
