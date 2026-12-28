# レイド個体のリソースパック

`raid_model_spec.md` に沿ってモデルを置く場所である。**騎士型（`knight`）・虚刃の衛士
（`hollow_guard`）の2種目を1つのパックに入れている。** どちらも `custom_model_data` で
振り分ける仕組みは共通で、`assets/minecraft/items/paper.json` に両種目ぶんがまとまっている。

モデルもテクスチャも、参照画像に合わせた彫刻から**自動で生成している**（`raid_model_spec.md` §8）。
PNG を手で塗る必要は無い。以前の塗り絵の扱いは `PAINTING.md` にある。

**Minecraft 26.3 専用である**（パックの形式 97.1）。

## 入れ方

```powershell
# フォルダのまま置ける（zip でなくてよい）
Copy-Item -Recurse -Force E:\raid-dev\resourcepack E:\raid-test-pack
```

> **置き場所はランチャーによって違う。** 公式ランチャーの既定は
> `%APPDATA%\.minecraft\resourcepacks` だが、MultiMC / Prism などは
> **インスタンスごと**にゲームディレクトリを持つ。
>
> | ランチャー | resourcepacks の場所 |
> |---|---|
> | 公式（既定） | `%APPDATA%\.minecraft\resourcepacks` |
> | MultiMC / Prism | `<インスタンス>\.minecraft\resourcepacks` |
>
> このプロジェクトの検証環境は MultiMC であり、実際の場所は
> `C:\Users\junem\AppData\Roaming\.minecraft\mods\MultiMC\instances\1.21.4\.minecraft\resourcepacks` である。

> **Minecraft はシンボリックリンクのパックを既定で拒否する。** 1.20 以降のセキュリティ機能で、
> リンク先が許可リストに無いパックは**一覧に出ない**（エラーも出ない）。
> リンクを使いたい場合は、インスタンスの `.minecraft` 直下の `allowed_symlinks.txt` に
> `[glob]E:/raid-dev/**` を足して**ゲームを再起動**する。区切りは `/` である。

### 方法A: 同期スクリプト（推奨）

`git pull` のあとに実行すると、実体をコピーして最新にする。

```powershell
powershell -ExecutionPolicy Bypass -File E:\raid-dev\resourcepack\sync-pack.ps1
```

置き場所が違うときは `-Packs` で渡す。**26.3 のインスタンスのフォルダを指すこと。**
既定値は、検証を始めたころの `instances\1.21.4` のままである。

```powershell
powershell -ExecutionPolicy Bypass -File E:\raid-dev\resourcepack\sync-pack.ps1 -Packs "<26.3のインスタンス>\.minecraft\resourcepacks"
```

> **`.ps1` は BOM 付き UTF-8 で保存する。** BOM が無いと Windows PowerShell 5.1 が
> ANSI（CP932）として読み、日本語のコメントが化けて**改行ごと飲み込まれ**、
> 構文が壊れる。`.gitattributes` で `*.ps1` を変換対象外にしてある。

> **リンクを消すときは `Remove-Item -Recurse` を使わない。** ディレクトリの
> シンボリックリンクに対して**リンク先の中身まで消すことがある**。
> スクリプトは `[System.IO.Directory]::Delete($path, $false)` でリンクだけを消している。

### 方法B: 手で置く

シンボリックリンクを張ると `git pull` がそのまま反映されるが、上記の
`allowed_symlinks.txt` の設定が必要である。

```powershell
# 管理者権限の PowerShell
$packs = "C:\Users\junem\AppData\Roaming\.minecraft\mods\MultiMC\instances\1.21.4\.minecraft\resourcepacks"
New-Item -ItemType SymbolicLink -Path "$packs\raid-dev" -Target E:\raid-dev\resourcepack
Test-Path "$packs\raid-dev\pack.mcmeta"   # True になれば置けている
```

リンクが作れない場合は実体をコピーする（`git pull` のたびにコピーし直す）。

```powershell
Copy-Item -Recurse -Force E:\raid-dev\resourcepack "$packs\raid-dev"
```

置いたあと、ゲーム内の**リソースパック画面で「使用可能」から「選択済み」へ移す**。
リンクを張った場合は `F3 + T` で再読み込みできる（ゲームの再起動は不要）。

## 更新を反映する

```powershell
cd E:\raid-dev
git pull
powershell -ExecutionPolicy Bypass -File E:\raid-dev\resourcepack\sync-pack.ps1
```

ゲーム内で:

```
F3 + T                  # リソースパックを読み直す
/raid model authored    # 描いたモデルで出し直す（騎士型・虚刃の衛士とも1つのスイッチで切り替わる）
/raid model vanilla     # バニラの素材と見比べる
```

**モデルとプラグインは組で更新する。** 骨格の部位が増えているため、パックだけ新しくすると
腕や足の下半分が出ない。jar もビルドし直すこと。サーバーを起動し直すとバニラの素材に戻る（既定値）。

## 本番で配る

検証中は手で置いてよいが、参加者に配るときはサーバーから自動で渡す。パックを **zip** にして
どこかに置き、`server.properties` に URL と sha1 を書く。

```powershell
# zip にする（pack.mcmeta が zip の直下に来るようにする）
Compress-Archive -Path E:\raid-dev\resourcepack\* -DestinationPath E:\raid-pack.zip -Force
# sha1 を取る
(Get-FileHash E:\raid-pack.zip -Algorithm SHA1).Hash.ToLower()
```

```properties
resource-pack=https://example.com/raid-pack.zip
resource-pack-sha1=<上で出た値>
require-resource-pack=true
resource-pack-prompt=騎士型の見た目に必要です
```

> **zip の直下に `pack.mcmeta` が来ること。** フォルダを1段挟むと読み込まれない。
> `templates/` は以前の塗り絵の原本であってパックの中身ではないため、zip から外してよい。

> **sha1 は zip を更新するたびに変わる。** 書き換えを忘れると、参加者側で古いパックが
> 使われ続ける。

## 効いていないときの切り分け

```
/give @s minecraft:paper[minecraft:custom_model_data={floats:[9000]}] 1
```

手に持った紙が色付きの立方体になるかで、どちら側の問題か分かる。

| 結果 | 意味 |
|---|---|
| 立方体になる | パックは効いている。プラグインの `custom_model_data` の書き込み側の問題 |
| 紙のまま | パックが読み込まれていない（置き場所・選択済みか・バージョン警告を確認） |
| 紫と黒の欠損モデル | パックは効いているが**テクスチャが見つからない**（`textures/item/` の外に置いた）か、**モデルの JSON が壊れている** |

## 中身

| ファイル | 役割 | 生成 |
|---|---|---|
| `pack.mcmeta` | パックの宣言。形式 97.1（26.3） | 手書き |
| `assets/minecraft/items/paper.json` | `custom_model_data` からモデルへの振り分け（両種目ぶんをまとめる） | **自動** |
| `assets/minecraft/models/knight/p1/*.json` | 騎士型・第一形態の部位（15件） | **自動** |
| `assets/minecraft/models/knight/p2/*.json` | 騎士型・第二形態の部位（21件） | **自動** |
| `assets/minecraft/models/hollow_guard/*.json` | 虚刃の衛士の部位（14件）と浮遊剣（`blade_*`、剣陣を除いて6件） | **自動** |
| `assets/minecraft/textures/item/knight/sculpt_*.png` | 騎士型のテクスチャ（2枚） | **自動** |
| `assets/minecraft/textures/item/hollow_guard/sculpt.png`・`phantom.png` | 虚刃の衛士と浮遊剣のテクスチャ | **自動** |
| 上の2フォルダのそれ以外の PNG・`templates/` | 以前の塗り絵。いまは使っていない（`PAINTING.md`） | 触らない |
| `assets/minecraft/models/knight/calibration.json` | 較正用の 16 単位の立方体。**種目を問わず共通の1個** | 手書き |

**自動**は次で書き出す。生成し直すと上書きされる。

```sh
./core/generate-pack.sh
```

## 較正用の立方体

`custom_model_data 9000`。面ごとに色が違うので、向きと反転が読める。

| 面 | 色 |
|---|---|
| 上 | 黄緑 |
| 下 | 赤 |
| 北（−Z） | 青 |
| 南（+Z） | 黄 |
| 西（−X） | 白 |
| 東（+X） | 黒 |

さらに**モデル座標 (0,0,0) の角に、3単位のマゼンタの小さな立方体**を付けてある。
これが立方体のどの角に付いているかで、モデルの原点がどこかが分かる。

使い方は `raid_model_spec.md` §7、または `local_test_setup.md` の較正の節を見ること。

