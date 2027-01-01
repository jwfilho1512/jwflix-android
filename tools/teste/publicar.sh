#!/usr/bin/env bash
# Envia a pasta de capturas para o ramo "capturas". Uso: publicar.sh PASTA
set -euo pipefail
[ -d "$1" ] || exit 0
copia="$(mktemp -d)"
cp -r "$1/." "$copia"
cd "$copia"
git init -q -b capturas
git config user.name "github-actions[bot]"
git config user.email "41898282+github-actions[bot]@users.noreply.github.com"
git add -A
git commit -qm "Capturas da execução ${GITHUB_RUN_NUMBER}"
git push -qf "https://x-access-token:${GH_TOKEN}@github.com/${GITHUB_REPOSITORY}.git" capturas
