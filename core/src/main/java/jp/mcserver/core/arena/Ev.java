package jp.mcserver.core.arena;

/** 対戦の中で起きたこと。演出と音はこれを読んで出す。 */
public final class Ev {
    public String t, kind, why;
    public Fighter f, a, w;
    public double x, y, d, kb, ang;
    public Move m;
    public boolean big, lethal, last, perfect, top;
    public int dir, side, combo;
    public Proj p;

    Ev t(String v) {
        this.t = v;
        return this;
    }

    Ev kind(String v) {
        this.kind = v;
        return this;
    }

    Ev why(String v) {
        this.why = v;
        return this;
    }

    Ev f(Fighter v) {
        this.f = v;
        return this;
    }

    Ev a(Fighter v) {
        this.a = v;
        return this;
    }

    Ev w(Fighter v) {
        this.w = v;
        return this;
    }

    Ev x(double v) {
        this.x = v;
        return this;
    }

    Ev y(double v) {
        this.y = v;
        return this;
    }

    Ev d(double v) {
        this.d = v;
        return this;
    }

    Ev kb(double v) {
        this.kb = v;
        return this;
    }

    Ev ang(double v) {
        this.ang = v;
        return this;
    }

    Ev m(Move v) {
        this.m = v;
        return this;
    }

    Ev big(boolean v) {
        this.big = v;
        return this;
    }

    Ev lethal(boolean v) {
        this.lethal = v;
        return this;
    }

    Ev last(boolean v) {
        this.last = v;
        return this;
    }

    Ev perfect(boolean v) {
        this.perfect = v;
        return this;
    }

    Ev top(boolean v) {
        this.top = v;
        return this;
    }

    Ev dir(int v) {
        this.dir = v;
        return this;
    }

    Ev side(int v) {
        this.side = v;
        return this;
    }

    Ev combo(int v) {
        this.combo = v;
        return this;
    }

    Ev p(Proj v) {
        this.p = v;
        return this;
    }
}
