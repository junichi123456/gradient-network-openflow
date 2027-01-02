package jp.mcserver.core.arena;

/** 飛び道具。槍・幻影剣・矢・魂・城壁・星・月など。 */
public final class Proj {
    public Fighter o;
    public String kind;
    public int age, delay, life = 90, face;
    public double x,
            y,
            vx,
            vy,
            r = .22,
            len = 1.2,
            a = Double.NaN,
            spd,
            pow,
            d = 3,
            ang = 45,
            bkb = 20,
            kbg = 40;
    public boolean hit, aim, through, big, swat;
    public double turn, acc, maxV, hp, baseY;
    public Silk silk;

    /** 向いている角度（ラジアン）。 */
    public double angle() {
        return Double.isNaN(a) ? Math.atan2(vy, vx) : a;
    }

    Proj o(Fighter v) {
        this.o = v;
        return this;
    }

    Proj kind(String v) {
        this.kind = v;
        return this;
    }

    Proj age(int v) {
        this.age = v;
        return this;
    }

    Proj delay(int v) {
        this.delay = v;
        return this;
    }

    Proj life(int v) {
        this.life = v;
        return this;
    }

    Proj face(int v) {
        this.face = v;
        return this;
    }

    Proj x(double v) {
        this.x = v;
        return this;
    }

    Proj y(double v) {
        this.y = v;
        return this;
    }

    Proj vx(double v) {
        this.vx = v;
        return this;
    }

    Proj vy(double v) {
        this.vy = v;
        return this;
    }

    Proj r(double v) {
        this.r = v;
        return this;
    }

    Proj len(double v) {
        this.len = v;
        return this;
    }

    Proj a(double v) {
        this.a = v;
        return this;
    }

    Proj spd(double v) {
        this.spd = v;
        return this;
    }

    Proj pow(double v) {
        this.pow = v;
        return this;
    }

    Proj d(double v) {
        this.d = v;
        return this;
    }

    Proj ang(double v) {
        this.ang = v;
        return this;
    }

    Proj bkb(double v) {
        this.bkb = v;
        return this;
    }

    Proj kbg(double v) {
        this.kbg = v;
        return this;
    }

    Proj hit(boolean v) {
        this.hit = v;
        return this;
    }

    Proj aim(boolean v) {
        this.aim = v;
        return this;
    }

    Proj through(boolean v) {
        this.through = v;
        return this;
    }

    Proj big(boolean v) {
        this.big = v;
        return this;
    }

    Proj swat(boolean v) {
        this.swat = v;
        return this;
    }

    Proj turn(double v) {
        this.turn = v;
        return this;
    }

    Proj acc(double v) {
        this.acc = v;
        return this;
    }

    Proj maxV(double v) {
        this.maxV = v;
        return this;
    }

    Proj hp(double v) {
        this.hp = v;
        return this;
    }

    Proj baseY(double v) {
        this.baseY = v;
        return this;
    }

    Proj silk(Silk v) {
        this.silk = v;
        return this;
    }
}
