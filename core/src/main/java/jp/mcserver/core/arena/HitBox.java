package jp.mcserver.core.arena;

/** 当たり判定。t は w 武器・c 円・b 四角。a〜b コマの間だけ出る。 */
public final class HitBox {
    public char t;
    public int a, b, g;
    public double d, ang, bkb, kbg, s = .15, e = 1, r = .17, tip, x, y, x0, x1, y0, y1;
    public boolean big, both, ctr, pull, gnd, sky;
    /** ほかの攻撃へつなぐ一撃。同じ連続の中で2度目に当てても、もうつながらない。 */
    public boolean link;
    /** 当たる武器。0 右手・1 左手・2 両方。 */
    public int hand;
    /** 当てた相手を、決まったコマ数だけ固める（連撃のつなぎ）。0 ならふっとびの強さで決まる。 */
    public int hold;

    HitBox t(char v) {
        this.t = v;
        return this;
    }

    HitBox a(int v) {
        this.a = v;
        return this;
    }

    HitBox b(int v) {
        this.b = v;
        return this;
    }

    HitBox g(int v) {
        this.g = v;
        return this;
    }

    HitBox d(double v) {
        this.d = v;
        return this;
    }

    HitBox ang(double v) {
        this.ang = v;
        return this;
    }

    HitBox bkb(double v) {
        this.bkb = v;
        return this;
    }

    HitBox kbg(double v) {
        this.kbg = v;
        return this;
    }

    HitBox s(double v) {
        this.s = v;
        return this;
    }

    HitBox e(double v) {
        this.e = v;
        return this;
    }

    HitBox r(double v) {
        this.r = v;
        return this;
    }

    HitBox tip(double v) {
        this.tip = v;
        return this;
    }

    HitBox x(double v) {
        this.x = v;
        return this;
    }

    HitBox y(double v) {
        this.y = v;
        return this;
    }

    HitBox x0(double v) {
        this.x0 = v;
        return this;
    }

    HitBox x1(double v) {
        this.x1 = v;
        return this;
    }

    HitBox y0(double v) {
        this.y0 = v;
        return this;
    }

    HitBox y1(double v) {
        this.y1 = v;
        return this;
    }

    HitBox big(boolean v) {
        this.big = v;
        return this;
    }

    HitBox both(boolean v) {
        this.both = v;
        return this;
    }

    HitBox ctr(boolean v) {
        this.ctr = v;
        return this;
    }

    HitBox pull(boolean v) {
        this.pull = v;
        return this;
    }

    HitBox gnd(boolean v) {
        this.gnd = v;
        return this;
    }

    HitBox sky(boolean v) {
        this.sky = v;
        return this;
    }
}
