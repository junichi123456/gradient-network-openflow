# リソースパックをクライアントへ同期する。
#
# Minecraft はシンボリックリンクのパックを既定で拒否するため、実体をコピーする。
# git pull のあとにこれを実行すれば、パックが最新になる。
#
#   powershell -ExecutionPolicy Bypass -File E:\raid-dev\resourcepack\sync-pack.ps1
#
# 置き場所が違うときは -Packs で渡す。遊ぶ版（26.4.1）のインスタンスのフォルダを指すこと。
#
#   ... -File E:\raid-dev\resourcepack\sync-pack.ps1 -Packs "<インスタンス>\.minecraft\resourcepacks"
#
# 注意: このファイルは UTF-8 (BOM 付き) で保存すること。BOM が無いと Windows
# PowerShell 5.1 が ANSI として読み、日本語のコメントが化けて構文が壊れる。

param(
    [string]$Packs = "C:\Users\junem\AppData\Roaming\.minecraft\mods\MultiMC\instances\26.4.1\.minecraft\resourcepacks"
)
$dest = Join-Path $packs "raid-dev"

if (-not (Test-Path $packs)) {
    Write-Error "resourcepacks フォルダが見つかりません: $packs"
    exit 1
}

# 既存がリンクなら、リンクだけを消してから置き直す。
# Remove-Item -Recurse はリンク先の中身まで消すことがあるため使わない。
if (Test-Path $dest) {
    $item = Get-Item $dest -Force
    if ($item.LinkType) {
        Write-Host "リンクを実体に置き換えます"
        [System.IO.Directory]::Delete($dest, $false)
    }
}

# /MIR で余分なファイルも消し、完全な写しにする
# templates は以前の塗り絵の原本であり、パックの中身ではないため配らない
robocopy $PSScriptRoot $dest /MIR /NFL /NDL /NJH /NJS /XF sync-pack.ps1 /XD templates | Out-Null

if (Test-Path (Join-Path $dest "pack.mcmeta")) {
    Write-Host "同期しました: $dest"
    Write-Host "ゲーム内のリソースパック画面で「選択済み」へ移してください (F3+T で再読み込み)"
} else {
    Write-Error "コピーに失敗しました"
    exit 1
}
