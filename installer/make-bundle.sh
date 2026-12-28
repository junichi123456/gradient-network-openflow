#!/usr/bin/env bash
# PCへ渡す導入用の一式を作る。
#
#   installer/make-bundle.sh <ビルド済みの raid-plugin.jar> <出力する zip>
#
# 毎回すべて上書きして入れるため、名前にも画面にも版の番号は付けない。
# ソースは最新のコミットから取り出す（未コミットの変更は入らない）。
set -euo pipefail
jar="$(realpath "$1")"
out="$(realpath -m "$2")"
cd "$(dirname "$0")/.."
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT
name="raid-local-setup"
top="$work/$name"
mkdir -p "$top/files/source"
git show HEAD:installer/install.bat > "$top/install.bat"
git show HEAD:installer/install.ps1 > "$top/install.ps1"
cp "$jar" "$top/files/raid-plugin.jar"
git archive HEAD | tar -x -C "$top/files/source"
cp -r "$top/files/source/resourcepack" "$top/files/resourcepack"
rm -rf "$top/files/resourcepack/templates" "$top/files/resourcepack/sync-pack.ps1"
rm -f "$out"
(cd "$work" && zip -qr -X "$out" "$name")
echo "作りました: $out"
