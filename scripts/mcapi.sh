#!/usr/bin/env bash
# Look up the exact Yarn-mapped API of a Minecraft 1.21.11 class without running Gradle.
# Usage: scripts/mcapi.sh net.minecraft.client.MinecraftClient [grep-pattern]
#        scripts/mcapi.sh --find PlayerMoveC2SPacket        (search class names)
set -euo pipefail
JDK="${JAVA_HOME:-$(dirname "$(dirname "$(command -v javap)")")}"
JAR=$(ls ~/.gradle/caches/fabric-loom/minecraftMaven/net/minecraft/minecraft-merged/1.21.11-net.fabricmc.yarn.1_21_11.1.21.11+build.6-v2/*.jar | head -1)
if [ "${1:-}" = "--find" ]; then
  "$JDK/bin/jar" tf "$JAR" | grep -i "$2" | grep '\.class$' | sed 's#/#.#g; s#\.class$##' | head -40
  exit 0
fi
OUT=$("$JDK/bin/javap" -cp "$JAR" -p "$1")
if [ -n "${2:-}" ]; then echo "$OUT" | grep -i -- "$2"; else echo "$OUT"; fi
