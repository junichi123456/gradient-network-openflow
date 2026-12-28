# 塗り絵から彫刻へ

**PNG を手で塗る必要はなくなった。** レイド個体の見た目は、参照画像に合わせて書いた彫刻から、
モデルとテクスチャの両方を生成している（`raid_model_spec.md` §8）。

以前の塗り絵は残してあるが、**いまのモデルからは参照していない**。塗っても見た目は変わらない。

| 場所 | 中身 |
|---|---|
| `assets/minecraft/textures/item/knight/` の `torso.png` など11枚 | 以前の塗り絵（騎士型） |
| `assets/minecraft/textures/item/hollow_guard/` の `guard_*.png` 5枚 | 以前の塗り絵（虚刃の衛士） |
| `templates/` | 以前の塗り絵の原本と拡大図。もう更新されない |

不要と決めたら、上の3つは消してよい。

## 見た目を直したいとき

| 直したいもの | 直す場所 |
|---|---|
| 形（板の大きさ・角の長さ・外套の広がり） | `core/src/test/java/jp/mcserver/core/raid/KnightSculpture.java` / `HollowGuardSculpture.java` |
| 色・ひび・目地・明るさ | 同じ場所の `SculptureBaker.java` の `color` と `shade` |
| 構え・動き | `KnightDefinition.java` / `HollowGuardDefinition.java` |

`sculpt_*.png` と `phantom.png` を直接塗っても見た目は変わるが、**生成し直すと消える**。
