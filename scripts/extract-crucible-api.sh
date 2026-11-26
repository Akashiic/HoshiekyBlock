#!/usr/bin/env bash
# Extrai a API do Bukkit (com os backports do Crucible) do server.jar de produção para libs/.
# Só entram org/bukkit (sem craftbukkit) e net/md_5/bungee: o que um plugin pode usar.
#
#   scripts/extract-crucible-api.sh /caminho/do/server.jar
#
# Depois, atualize o nome do jar em build.gradle.kts se a versão do Crucible mudar.
set -euo pipefail

SERVER_JAR="${1:?uso: $0 <server.jar do Crucible>}"
VERSION="$(unzip -p "$SERVER_JAR" META-INF/MANIFEST.MF | sed -n 's/^Implementation-Version: *//p' | tr -d '\r')"
OUT="libs/crucible-api-${VERSION}.jar"

WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

unzip -q "$SERVER_JAR" 'org/bukkit/*' 'net/md_5/bungee/*' -x 'org/bukkit/craftbukkit/*' -d "$WORK/classes"
mkdir -p libs
jar cf "$OUT" -C "$WORK/classes" .
echo "Escrito $OUT ($(find "$WORK/classes" -name '*.class' | wc -l) classes, Crucible $VERSION)"
