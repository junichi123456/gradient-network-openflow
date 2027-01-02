package jp.mcserver.core.arena;

/** 回避ステップ（ガード＋左右）。軽く押すと MIN、押し続けると MAX コマ動く。無敵は出始めの INV コマだけ。 */
final class StepRule {
    static final double V = .15;
    static final int MIN = 4, MAX = 12, INV = 8, REC = 10;

    private StepRule() {}
}
