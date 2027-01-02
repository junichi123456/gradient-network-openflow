package jp.mcserver.core.arena;

/** 足場。x は中央、y は上面、w は半分の幅。 */
public final class Plat {
    public double x, y, w;

    Plat x(double v) {
        this.x = v;
        return this;
    }

    Plat y(double v) {
        this.y = v;
        return this;
    }

    Plat w(double v) {
        this.w = v;
        return this;
    }
}
