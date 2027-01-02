# レイド検証サーバーを、このPCへ導入する。
#
# install.bat をダブルクリックすると、これが動く。もう一度実行すると更新になる。
# ワールドと設定は消さない。
#
# 注意: UTF-8 (BOM 付き) で保存すること。BOM が無いと Windows PowerShell 5.1 が
# 日本語を化けさせ、構文が壊れる。

param(
    # すべてを入れるフォルダ
    [string]$Root = "E:\マルチサーバーテスト用",
    # MultiMC のインスタンスが並ぶフォルダ。この中から、遊ぶ版のものを探す
    [string]$Instances = "C:\Users\junem\AppData\Roaming\.minecraft\mods\MultiMC\instances",
    # 遊ぶ側の .minecraft。空なら上のフォルダから探す
    [string]$Client = "",
    # これまでの検証用サーバー。あれば中身を引き継ぐか尋ねる
    [string]$Previous = "E:\raid-test",
    # 質問への答えを先に決めておく（自動で試すとき用）: ask / yes / no
    [string]$TakeOver = "ask",
    [string]$AcceptEula = "ask"
)

$ErrorActionPreference = "Stop"
$ProgressPreference = "SilentlyContinue"
[Net.ServicePointManager]::SecurityProtocol = [Net.ServicePointManager]::SecurityProtocol -bor [Net.SecurityProtocolType]::Tls12

$GameVersion = "26.4.1"
$PaperName = "paper-26.4.1-93.jar"
$PaperHash = "ba670a4a7c901911a4c54a5ac234c20428db3ea5c50bacb11ca2c5d614f12d5f"
$PaperUrl = "https://fill-data.papermc.io/v1/objects/$PaperHash/$PaperName"
$JavaMajor = 25
$PackName = "raid-dev"
$Utf8 = New-Object System.Text.UTF8Encoding($false)

function Step([string]$text) { Write-Host ""; Write-Host "== $text" -ForegroundColor Cyan }
function Done([string]$text) { Write-Host "   $text" -ForegroundColor Green }
function Note([string]$text) { Write-Host "   $text" -ForegroundColor Yellow }
function Stop-Install([string]$text) {
    Write-Host ""
    Write-Host "中止しました: $text" -ForegroundColor Red
    exit 1
}

# はい / いいえ を窓で尋ねる
function Confirm-Choice([string]$preset, [string]$title, [string]$text) {
    if ($preset -ne "ask") { return ($preset -eq "yes") }
    Add-Type -AssemblyName System.Windows.Forms
    $answer = [System.Windows.Forms.MessageBox]::Show($text, $title, "YesNo", "Question")
    return ($answer -eq [System.Windows.Forms.DialogResult]::Yes)
}

function Get-JavaMajor([string]$java) {
    try {
        $info = New-Object System.Diagnostics.ProcessStartInfo($java, "-version")
        $info.UseShellExecute = $false
        $info.RedirectStandardError = $true
        $info.RedirectStandardOutput = $true
        $process = [System.Diagnostics.Process]::Start($info)
        $text = $process.StandardError.ReadToEnd()
        $process.WaitForExit()
        if ($text -match 'version "(\d+)') { return [int]$Matches[1] }
    } catch { }
    return 0
}

function Find-Java {
    $candidates = @()
    if ($env:JAVA_HOME) { $candidates += (Join-Path (Join-Path $env:JAVA_HOME "bin") "java.exe") }
    foreach ($command in @(Get-Command java -All -ErrorAction SilentlyContinue)) {
        $candidates += $command.Source
    }
    foreach ($pattern in @("Microsoft\jdk-*", "Eclipse Adoptium\jdk-*", "Java\jdk-*", "Zulu\zulu-*")) {
        if ($env:ProgramFiles) {
            $candidates += @(Get-ChildItem -Path (Join-Path $env:ProgramFiles $pattern) -Directory -ErrorAction SilentlyContinue |
                ForEach-Object { Join-Path $_.FullName "bin\java.exe" })
        }
    }
    foreach ($java in $candidates) {
        if ((Test-Path -LiteralPath $java) -and ((Get-JavaMajor $java) -eq $JavaMajor)) { return $java }
    }
    return $null
}

function Get-ServerPort([string]$folder) {
    $file = Join-Path $folder "server.properties"
    if (Test-Path -LiteralPath $file) {
        foreach ($line in [System.IO.File]::ReadAllLines($file)) {
            if ($line -match '^server-port=(\d+)') { return [int]$Matches[1] }
        }
    }
    return 25565
}

function Assert-Stopped([string]$folder) {
    if (-not (Test-Path -LiteralPath $folder)) { return }
    $port = Get-ServerPort $folder
    $listeners = [System.Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners()
    if ($listeners | Where-Object { $_.Port -eq $port }) {
        Stop-Install "サーバーが動いています（ポート $port）。サーバーの画面で stop と入力して止めてから、もう一度実行してください。"
    }
}

# 遊ぶ版のインスタンスを探す。名前は自由に付けられるため、中の構成の記録で見分ける
function Find-Client {
    if (-not (Test-Path -LiteralPath $Instances)) { return $null }
    $found = @()
    foreach ($folder in @(Get-ChildItem -LiteralPath $Instances -Directory | Sort-Object LastWriteTime -Descending)) {
        $record = Join-Path $folder.FullName "mmc-pack.json"
        if (-not (Test-Path -LiteralPath $record)) { continue }
        try {
            $parts = @(([System.IO.File]::ReadAllText($record) | ConvertFrom-Json).components)
        } catch {
            continue
        }
        if (-not ($parts | Where-Object { $_.uid -eq "net.minecraft" -and $_.version -eq $GameVersion })) { continue }
        foreach ($name in @(".minecraft", "minecraft")) {
            $game = Join-Path $folder.FullName $name
            if (Test-Path -LiteralPath $game) { $found += $game; break }
        }
    }
    if ($found.Count -gt 1) { Note "$GameVersion のインスタンスが $($found.Count) 個あります。最後に使ったものへ入れます。" }
    if ($found.Count -gt 0) { return $found[0] }
    return $null
}

# ワールドは一度新しい版で開くと元の版へ戻せない。入れ替える前に、まるごと控えを取る
function Backup-Server([string]$folder) {
    $backup = Join-Path (Join-Path $Root "backup") (Get-Date -Format "yyyyMMdd-HHmmss")
    try {
        [void][System.IO.Directory]::CreateDirectory($backup)
        $skip = @("logs", "cache", "versions", "libraries", "crash-reports", "paper.jar.download")
        Get-ChildItem -LiteralPath $folder -Force | Where-Object { $skip -notcontains $_.Name } | ForEach-Object {
            Copy-Item -LiteralPath $_.FullName -Destination $backup -Recurse -Force
        }
    } catch {
        Stop-Install "ワールドの控えを取れませんでした。サーバーには手を付けていません。空き容量を確かめてください。（$($_.Exception.Message)）"
    }
    Done "これまでのワールドと設定の控えを取りました: $backup"
}

# 自分で作ったフォルダを、中身ごと新しいものへ置き換える
function Update-Folder([string]$from, [string]$to) {
    if (Test-Path -LiteralPath $to) {
        if ((Get-Item -LiteralPath $to -Force).LinkType) {
            # リンク先の中身まで消さないよう、リンクだけを外す
            [System.IO.Directory]::Delete($to, $false)
        } else {
            Remove-Item -LiteralPath $to -Recurse -Force
        }
    }
    Copy-Item -LiteralPath $from -Destination $to -Recurse -Force
}

$bundle = Join-Path $PSScriptRoot "files"
if (-not (Test-Path -LiteralPath (Join-Path $bundle "raid-plugin.jar"))) {
    Stop-Install "files フォルダが見つかりません。ZIP を右クリックして「すべて展開」してから、展開先の install.bat を実行してください。"
}

Write-Host "レイド検証サーバーを入れます"
Step "1/6 置き場所と Java を確かめる"
$parent = Split-Path -Parent $Root
if (-not (Test-Path -LiteralPath $parent)) { Stop-Install "$parent が見つかりません。ドライブがつながっているか確かめてください。" }
if ($Client -and -not (Test-Path -LiteralPath $Client)) { Stop-Install "Minecraft のフォルダが見つかりません: $Client" }
if (-not $Client) { $Client = Find-Client }
if ($Client) {
    Done "Minecraft ${GameVersion}: $Client"
} else {
    Note "MultiMC に Minecraft $GameVersion のインスタンスが見つかりません。サーバーだけを入れます。"
}
$java = Find-Java
if (-not $java) {
    Stop-Install "Java $JavaMajor が見つかりません。PowerShell で「winget install Microsoft.OpenJDK.$JavaMajor」を実行してから、もう一度お試しください。"
}
Done "Java: $java"
$server = Join-Path $Root "server"
Assert-Stopped $server
[void][System.IO.Directory]::CreateDirectory($Root)

Step "2/6 サーバーのフォルダを用意する"
$marker = Join-Path $server "server.properties"
if (Test-Path -LiteralPath $marker) {
    Done "すでにあるので、ワールドと設定はそのまま使います: $server"
} else {
    $copy = $false
    if (Test-Path -LiteralPath (Join-Path $Previous "server.properties")) {
        $copy = Confirm-Choice $TakeOver "前のサーバーの引き継ぎ" ("これまでの検証用サーバーが見つかりました。`n$Previous`n`n" +
            "はい: ワールド・設定・権限・競走馬などの記録をコピーして引き継ぎます（元のフォルダは変更しません）`n" +
            "いいえ: 平らな新しいワールドで始めます")
    }
    [void][System.IO.Directory]::CreateDirectory($server)
    if ($copy) {
        Assert-Stopped $Previous
        $skip = @("paper.jar", "start.bat", "logs", "cache", "versions", "libraries", "crash-reports", "server.properties")
        Get-ChildItem -LiteralPath $Previous -Force | Where-Object { $skip -notcontains $_.Name } | ForEach-Object {
            Copy-Item -LiteralPath $_.FullName -Destination $server -Recurse -Force
        }
        # 途中で止まったとき「用意済み」と見誤らないよう、設定は最後に写す
        Copy-Item -LiteralPath (Join-Path $Previous "server.properties") -Destination $marker -Force
        Done "引き継ぎました: $Previous"
    } else {
        # online-mode=false なので、このPCの中からだけ入れるようにする。
        # 26.3 からはホワイトリストが既定で有効なため、切らないと自分も入れない
        [System.IO.File]::WriteAllLines($marker, [string[]]@(
            "server-ip=127.0.0.1",
            "server-port=25565",
            "online-mode=false",
            "white-list=false",
            "level-type=minecraft\:flat",
            'generator-settings={"layers"\:[{"block"\:"minecraft\:bedrock","height"\:1},{"block"\:"minecraft\:dirt","height"\:2},{"block"\:"minecraft\:grass_block","height"\:1}],"biome"\:"minecraft\:plains"}',
            "generate-structures=false",
            "difficulty=hard",
            "gamemode=creative",
            "spawn-protection=0",
            "max-players=20"
        ), $Utf8)
        Done "平らな新しいワールドの設定を作りました"
    }
}

Step "3/6 Paper $GameVersion を入れる"
$paper = Join-Path $server "paper.jar"
$current = ""
if (Test-Path -LiteralPath $paper) { $current = (Get-FileHash -LiteralPath $paper -Algorithm SHA256).Hash }
if ($current -eq $PaperHash) {
    Done "最新のものが入っています"
} else {
    $download = "$paper.download"
    try {
        Invoke-WebRequest -Uri $PaperUrl -OutFile $download -UseBasicParsing -UserAgent "raid-local-installer/1.0"
    } catch {
        Stop-Install "Paper を取得できませんでした。インターネット接続を確かめてください。（$($_.Exception.Message)）"
    }
    if ((Get-FileHash -LiteralPath $download -Algorithm SHA256).Hash -ne $PaperHash) {
        Remove-Item -LiteralPath $download -Force
        Stop-Install "取得した Paper が壊れています。もう一度実行してください。"
    }
    if ($current) { Backup-Server $server }
    Move-Item -LiteralPath $download -Destination $paper -Force
    Done "入れました: $PaperName"
}

Step "4/6 プラグインと起動ファイルを入れる"
$plugins = Join-Path $server "plugins"
[void][System.IO.Directory]::CreateDirectory($plugins)
$plugin = Join-Path $plugins "raid-plugin.jar"
$bundled = Join-Path $bundle "raid-plugin.jar"
# 別名で古いものが残っていると、どちらが動くか分からなくなる。消さずに拡張子を変えて止める
foreach ($old in @(Get-ChildItem -LiteralPath $plugins -Filter "raid-plugin*.jar")) {
    if ($old.Name -ne "raid-plugin.jar") {
        Move-Item -LiteralPath $old.FullName -Destination "$($old.FullName).old" -Force
        Note "古いプラグインを無効にしました: $($old.Name)"
    }
}
Copy-Item -LiteralPath $bundled -Destination $plugin -Force
if ((Get-FileHash -LiteralPath $plugin).Hash -ne (Get-FileHash -LiteralPath $bundled).Hash) {
    Stop-Install "プラグインを置き換えられませんでした: $plugin"
}
[System.IO.File]::WriteAllLines((Join-Path $server "start.bat"), [string[]]@(
    "@echo off",
    'cd /d "%~dp0"',
    ('"' + $java + '" -Xms2G -Xmx4G -jar paper.jar nogui'),
    "pause"
), [System.Text.Encoding]::Default)
Done "入れました: $plugin"

$eula = Join-Path $server "eula.txt"
$agreed = (Test-Path -LiteralPath $eula) -and ([System.IO.File]::ReadAllText($eula) -match '(?m)^\s*eula\s*=\s*true')
if (-not $agreed) {
    $agreed = Confirm-Choice $AcceptEula "Minecraft の利用規約" ("サーバーを動かすには Minecraft の利用規約（EULA）への同意が必要です。`n" +
        "https://aka.ms/MinecraftEULA`n`n同意しますか？")
    if ($agreed) {
        [System.IO.File]::WriteAllText($eula, "eula=true`r`n", $Utf8)
    } else {
        Note "同意されていないため、サーバーはまだ起動しません。もう一度 install.bat を実行すると選び直せます。"
    }
}

Step "5/6 リソースパックを入れる"
$pack = Join-Path $Root "resourcepack"
Update-Folder (Join-Path $bundle "resourcepack") $pack
if (-not $Client) {
    Note "見た目は、サーバーへ入ったときに自動で届きます。"
} else {
    $packs = Join-Path $Client "resourcepacks"
    [void][System.IO.Directory]::CreateDirectory($packs)
    Update-Folder $pack (Join-Path $packs $PackName)
    Done "入れました: $(Join-Path $packs $PackName)"

    # ゲームが動いているあいだに書き換えても、終了時に元へ戻されてしまう
    $options = Join-Path $Client "options.txt"
    $entry = '"file/' + $PackName + '"'
    $enabled = $false
    if (Get-Process -Name javaw -ErrorAction SilentlyContinue) {
        Note "Minecraft が動いているようなので、有効化は行いませんでした。"
    } elseif (Test-Path -LiteralPath $options) {
        $lines = [System.IO.File]::ReadAllLines($options)
        for ($i = 0; $i -lt $lines.Length; $i++) {
            if ($lines[$i] -match '^resourcePacks:\[(.*)\]\s*$') {
                $list = $Matches[1]
                if (-not $list.Contains($entry)) {
                    if ($list.Trim()) { $list = "$list,$entry" } else { $list = $entry }
                    $lines[$i] = "resourcePacks:[$list]"
                    Copy-Item -LiteralPath $options -Destination "$options.raid-backup" -Force
                    [System.IO.File]::WriteAllLines($options, $lines, $Utf8)
                }
                $enabled = $true
            }
        }
    }
    if ($enabled) {
        Done "有効にしました"
    } else {
        Note "ゲーム内の「設定 → リソースパック」で $PackName を「選択済み」へ移してください。"
    }
}

Step "6/6 ソースと設計書、コントローラーの中継ツールを入れる"
Update-Folder (Join-Path $bundle "source") (Join-Path $Root "source")
Done "入れました: $(Join-Path $Root 'source')"
# 番号を覚えたファイル（controller.txt）は残す
$pad = Join-Path $Root "controller"
[void][System.IO.Directory]::CreateDirectory($pad)
foreach ($name in @("controller.bat", "controller.ps1")) {
    Copy-Item -LiteralPath (Join-Path (Join-Path $bundle "controller") $name) -Destination (Join-Path $pad $name) -Force
}
Done "入れました: $(Join-Path $pad 'controller.bat')"

Write-Host ""
Write-Host "導入が終わりました。" -ForegroundColor Green
Write-Host "  1. $server\start.bat をダブルクリックし、Done と出るまで待つ"
if ($Client) {
    Write-Host "  2. MultiMC で $GameVersion を起動し、マルチプレイで localhost へ接続する"
} else {
    Write-Host "  2. MultiMC で $GameVersion のインスタンスを作って起動し、マルチプレイで localhost へ接続する" -ForegroundColor Yellow
}
Write-Host "  3. 初めてなら、サーバーの画面で op <自分の名前> と入力する"
Write-Host "  4. リソースパックを使うか聞かれたら「はい」を選ぶ（個体の見た目が自動で届く）"
Write-Host "  5. ゲーム内で /raid warp → /raid spawn attendant（織女は /raid spawn weaver、巡礼者は /raid spawn pilgrim、狂王は /raid spawn king、騎士は /raid spawn、衛士は /raid spawn hollow）"
Write-Host "  6. 鍛治型の外装は /raid attire wear weaver netherite red のように打つと着られる（/raid attire で使い方が出る）。馬鎧は /raid attire horse king"
Write-Host "  7. 格闘ゲームは /arena（コントローラーを使うなら $Root\controller\controller.bat を動かしておく）"
exit 0
