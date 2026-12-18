#!/usr/bin/env bash
set -euo pipefail

java=$(mise latest java@temurin-21)
gradle=$(mise latest gradle@8)
sdk=$(mise latest android-sdk@24)

mise use --pin "java@$java" "gradle@$gradle" "android-sdk@$sdk"
mise install
mise exec -- gradle wrapper --gradle-version "$gradle" --distribution-type bin --quiet

echo
echo "Pinned JDK $java, Gradle $gradle and Android SDK tools $sdk, and moved the wrapper to Gradle $gradle."
echo "Newer major versions, which need a deliberate move (see docs/setup.md#pinned-versions):"
mise outdated --bump java gradle android-sdk 2>/dev/null || true
