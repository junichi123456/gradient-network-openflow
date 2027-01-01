package jp.mcserver.core.arena;

/** 1コマぶんの入力。x・y は -1〜1、k は押しているボタン。 */
public final class Input {
    public double x, y;
    public boolean[] k = new boolean[6];
    public boolean tapJump, flick;
    /** 強攻撃の向き。十字キーから入る。0 は押していない。 */
    public int tx, ty;
    /** 最小のジャンプ。 */
    public boolean hop;
    /** 人の操作か。向きとボタンの数コマのずれを補う。元のゲームには無い。 */
    public boolean assist;

    /** ボタンの番号。 */
    public static final int JUMP = 0,
            ATTACK = 1,
            SPECIAL = 2,
            SHIELD = 3,
            SMASH = 4,
            GRAB = 5,
            COUNT = 6;

    Input x(double v) {
        this.x = v;
        return this;
    }

    Input y(double v) {
        this.y = v;
        return this;
    }

    Input k(boolean[] v) {
        this.k = v;
        return this;
    }

    Input tapJump(boolean v) {
        this.tapJump = v;
        return this;
    }

    Input flick(boolean v) {
        this.flick = v;
        return this;
    }
}
