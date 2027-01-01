package jp.mcserver.core.arena;

/** 技の姿勢のキー。f はコマ、over は直前からの差分、e は動き方。 */
public final class Key {
    public int f;
    public String over, e;
    public float[] p;

    Key f(int v) {
        this.f = v;
        return this;
    }

    Key over(String v) {
        this.over = v;
        return this;
    }

    Key e(String v) {
        this.e = v;
        return this;
    }

    Key p(float[] v) {
        this.p = v;
        return this;
    }
}
