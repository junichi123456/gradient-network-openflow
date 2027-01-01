package jp.mcserver.core.arena;

/** 1回の打撃。body は本体の攻撃（攻めた側も止まる）。 */
public final class Blow {
    public double d, ang, bkb, kbg;
    public boolean big, body;

    Blow d(double v) {
        this.d = v;
        return this;
    }

    Blow ang(double v) {
        this.ang = v;
        return this;
    }

    Blow bkb(double v) {
        this.bkb = v;
        return this;
    }

    Blow kbg(double v) {
        this.kbg = v;
        return this;
    }

    Blow big(boolean v) {
        this.big = v;
        return this;
    }

    Blow body(boolean v) {
        this.body = v;
        return this;
    }
}
