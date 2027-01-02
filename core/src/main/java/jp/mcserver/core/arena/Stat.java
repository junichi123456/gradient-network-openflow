package jp.mcserver.core.arena;

/** 1人ぶんの集計。 */
public final class Stat {
    public double dealt, max;
    public int kos, falls, hits;

    Stat dealt(double v) {
        this.dealt = v;
        return this;
    }

    Stat max(double v) {
        this.max = v;
        return this;
    }

    Stat kos(int v) {
        this.kos = v;
        return this;
    }

    Stat falls(int v) {
        this.falls = v;
        return this;
    }

    Stat hits(int v) {
        this.hits = v;
        return this;
    }
}
