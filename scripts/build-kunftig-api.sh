#!/usr/bin/env bash
# Compila a kunftig-api no commit em que o mod de produção foi feito, contra a API do Crucible de libs/.
# Usar o mesmo commit do mod garante que o plugin só chama o que existe no servidor.
#
#   scripts/build-kunftig-api.sh /caminho/do/repositorio/Kunftig 8349814
set -euo pipefail

KUNFTIG="${1:?uso: $0 <repositório Kunftig> <commit>}"
COMMIT="${2:?uso: $0 <repositório Kunftig> <commit>}"
CRUCIBLE_API="$(ls libs/crucible-api-*.jar | head -n 1)"
OUT="libs/kunftig-api-0.1.0-dev-${COMMIT}.jar"

WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

git -C "$KUNFTIG" archive "$COMMIT" api/src/main/java | tar -x -C "$WORK"
find "$WORK/api/src/main/java" -name '*.java' > "$WORK/sources.txt"
mkdir -p "$WORK/classes"
javac --release 8 -nowarn -proc:none -encoding UTF-8 -cp "$CRUCIBLE_API" -d "$WORK/classes" @"$WORK/sources.txt"
jar cf "$OUT" -C "$WORK/classes" .
echo "Escrito $OUT (Kunftig $COMMIT)"
