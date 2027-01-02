package jp.mcserver.core.arena;

/** 技1つ。 */
public final class Move {
    public String id, name;
    public int dur;
    public Key[] keys, k;
    public HitBox[] hits;
    public String next, spawnKind;
    public int from, land, chargeF, chargeMax, spawnF;
    public double slide;
    public boolean dashMove, air, special, up, once, spin;
    public double reach = 1, rush;
    public double[] leap, armor;
    public int[] loop;
    public int turn;
    public double[] charging, vel, aim;
    public boolean velSteer;
    public int[] counter, inv, bind;
    public int blinkA, blinkB;
    public String blinkMode;
    public double blinkV;
    /** 必殺技か攻撃をもう一度押すとつながる、連撃の次の一撃。 */
    public String chain;
    /** 連撃の最後の一撃。出し切ると武器が次へ進む。 */
    public boolean last;
    /** 武器を持ち替えるコマ。0 なら持ち替えない。 */
    public int swap;
    /** 最大まで溜めたあとも、押しているあいだ待てるか。 */
    public boolean keep;
    /** 最大まで溜めたときに増えるダメージの割合と、ふっとびの割合。 */
    public double gain = .4, push;
    /** 空中で落ちる速さの上限。0 なら抑えない。 */
    public double soft;

    Move id(String v) {
        this.id = v;
        return this;
    }

    Move name(String v) {
        this.name = v;
        return this;
    }

    Move dur(int v) {
        this.dur = v;
        return this;
    }

    Move keys(Key[] v) {
        this.keys = v;
        return this;
    }

    Move k(Key[] v) {
        this.k = v;
        return this;
    }

    Move hits(HitBox[] v) {
        this.hits = v;
        return this;
    }

    Move next(String v) {
        this.next = v;
        return this;
    }

    Move spawnKind(String v) {
        this.spawnKind = v;
        return this;
    }

    Move from(int v) {
        this.from = v;
        return this;
    }

    Move land(int v) {
        this.land = v;
        return this;
    }

    Move chargeF(int v) {
        this.chargeF = v;
        return this;
    }

    Move chargeMax(int v) {
        this.chargeMax = v;
        return this;
    }

    Move spawnF(int v) {
        this.spawnF = v;
        return this;
    }

    Move slide(double v) {
        this.slide = v;
        return this;
    }

    Move dashMove(boolean v) {
        this.dashMove = v;
        return this;
    }

    Move air(boolean v) {
        this.air = v;
        return this;
    }

    Move special(boolean v) {
        this.special = v;
        return this;
    }

    Move up(boolean v) {
        this.up = v;
        return this;
    }

    Move once(boolean v) {
        this.once = v;
        return this;
    }

    Move spin(boolean v) {
        this.spin = v;
        return this;
    }

    Move reach(double v) {
        this.reach = v;
        return this;
    }

    Move rush(double v) {
        this.rush = v;
        return this;
    }

    Move leap(double[] v) {
        this.leap = v;
        return this;
    }

    Move armor(double[] v) {
        this.armor = v;
        return this;
    }

    Move loop(int[] v) {
        this.loop = v;
        return this;
    }

    Move turn(int v) {
        this.turn = v;
        return this;
    }

    Move charging(double[] v) {
        this.charging = v;
        return this;
    }

    Move vel(double[] v) {
        this.vel = v;
        return this;
    }

    Move aim(double[] v) {
        this.aim = v;
        return this;
    }

    Move velSteer(boolean v) {
        this.velSteer = v;
        return this;
    }

    Move counter(int[] v) {
        this.counter = v;
        return this;
    }

    Move inv(int[] v) {
        this.inv = v;
        return this;
    }

    Move bind(int[] v) {
        this.bind = v;
        return this;
    }

    Move blinkA(int v) {
        this.blinkA = v;
        return this;
    }

    Move blinkB(int v) {
        this.blinkB = v;
        return this;
    }

    Move blinkMode(String v) {
        this.blinkMode = v;
        return this;
    }

    Move blinkV(double v) {
        this.blinkV = v;
        return this;
    }
}
