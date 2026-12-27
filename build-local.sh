#!/usr/bin/env bash
# Offline build using an existing Minecraft Forge 1.21.11 server installation.
set -euo pipefail
libs="$(cd "${1:?Pass the Forge server directory}/libraries" && pwd)"
cd "$(dirname "$0")"
server=$(find "$libs/net/minecraftforge/forge" -name 'forge-1.21.11-61.*-server.jar' -print -quit)
if [[ -z "$server" ]]; then
    echo 'Minecraft Forge 1.21.11 (61.x) server jar missing' >&2
    exit 1
fi
classpath="$server:$(find "$libs" -name '*.jar' | paste -sd:)"
mkdir -p build/libs
stage=$(mktemp -d build/local.XXXXXX)
mapfile -t sources < <(find src/main/java -name '*.java')
mapfile -t checks < <(find src/test/java -name '*.java')
compiler=(java -m jdk.compiler/com.sun.tools.javac.Main -source 21 -target 21 -encoding UTF-8 -proc:none)
"${compiler[@]}" -cp "$classpath" -d "$stage/main" "${sources[@]}"
"${compiler[@]}" -cp "$stage/main" -d "$stage/checks" "${checks[@]}"
java -cp "$stage/main:$stage/checks" io.github.kiriiillsss.skyhook.LaunchCheck
echo 'MixinConfigs: skyhook.mixins.json' > "$stage/manifest"
java -m jdk.jartool/sun.tools.jar.Main --create --file build/libs/SkyHook-Client-Forge-1.21.11-1.1.0.jar \
    --manifest "$stage/manifest" -C "$stage/main" . -C src/main/resources .
