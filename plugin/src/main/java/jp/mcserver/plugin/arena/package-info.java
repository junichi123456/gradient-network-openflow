/**
 * 闘技場（`minecraft_server_spec.md` §28）。横から見る2人対戦の格闘ゲームを、専用の次元で動かす。
 *
 * <p>勝ち負けの計算はすべて {@code jp.mcserver.core.arena} にあり、元のゲームと1コマ単位で一致する。
 * ここが受け持つのは、操作を集めること・体を描くこと・画面と音である。
 */
package jp.mcserver.plugin.arena;
