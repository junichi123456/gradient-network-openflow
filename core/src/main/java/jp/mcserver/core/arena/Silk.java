package jp.mcserver.core.arena;

/** 綻びの織女の糸。lit は 0 張っただけ、1 星を待つ、2 月を待つ。 */
public final class Silk {
    public Fighter o;
    public double x0, y0, x1, y1;
    public int age, life = Duel.SILK_LIFE, lit, litT;
    public Proj run;
    public int[] grp;

    public double length() {
        return Calc.hypot(x1 - x0, y1 - y0);
    }

    Silk o(Fighter v) {
        this.o = v;
        return this;
    }

    Silk x0(double v) {
        this.x0 = v;
        return this;
    }

    Silk y0(double v) {
        this.y0 = v;
        return this;
    }

    Silk x1(double v) {
        this.x1 = v;
        return this;
    }

    Silk y1(double v) {
        this.y1 = v;
        return this;
    }

    Silk age(int v) {
        this.age = v;
        return this;
    }

    Silk life(int v) {
        this.life = v;
        return this;
    }

    Silk lit(int v) {
        this.lit = v;
        return this;
    }

    Silk litT(int v) {
        this.litT = v;
        return this;
    }

    Silk run(Proj v) {
        this.run = v;
        return this;
    }

    Silk grp(int[] v) {
        this.grp = v;
        return this;
    }
}
