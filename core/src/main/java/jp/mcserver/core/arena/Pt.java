package jp.mcserver.core.arena;

/** 点。当たり判定の途中で書き換えて使う。 */
public final class Pt {
    public double x, y;

    public Pt() {}

    Pt(double x, double y) {
        this.x = x;
        this.y = y;
    }

    void set(Pt o) {
        x = o.x;
        y = o.y;
    }
}
