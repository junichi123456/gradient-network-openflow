package jp.mcserver.core.arena;

/** ヒットストップの後に始まる吹っ飛び。 */
public final class Pend {
    public double ang, v;
    public int dir;

    Pend ang(double v) {
        this.ang = v;
        return this;
    }

    Pend v(double v) {
        this.v = v;
        return this;
    }

    Pend dir(int v) {
        this.dir = v;
        return this;
    }
}
