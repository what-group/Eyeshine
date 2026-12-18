#!/usr/bin/env bash
set -euo pipefail

catalog="gradle/libs.versions.toml"
agp_metadata="https://dl.google.com/dl/android/maven2/com/android/tools/build/gradle/maven-metadata.xml"

java=$(mise latest java@temurin-21)
gradle=$(mise latest gradle@9)
sdk=$(mise latest android-sdk@24)
agp_line=$(sed -nE 's/^agp = "([0-9]+)\..*/\1/p' "$catalog")
agp=$(curl -fsSL "$agp_metadata" | sed -nE "s#.*<version>($agp_line\.[0-9]+\.[0-9]+)</version>.*#\1#p" | sort -V | tail -1)

mise use --pin "java@$java" "gradle@$gradle" "android-sdk@$sdk"
mise install
sed -i.bak -E "s/^agp = \"[^\"]+\"/agp = \"$agp\"/" "$catalog" && rm "$catalog.bak"
mise exec -- gradle wrapper --gradle-version "$gradle" --distribution-type bin --quiet

echo
echo "Pinned JDK $java, Gradle $gradle, Android SDK tools $sdk and AGP $agp, and moved the wrapper to Gradle $gradle."
echo "Build and test, then commit mise.toml, $catalog and gradle/wrapper/ together."
echo "Newer major versions, which need a deliberate move (see docs/setup.md#pinned-versions):"
mise outdated --bump java gradle android-sdk 2>/dev/null || true
