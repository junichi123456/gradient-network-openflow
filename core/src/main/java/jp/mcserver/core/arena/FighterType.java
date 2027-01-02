package jp.mcserver.core.arena;

/** ファイターの性能。fwd は、上半身が足元の原点より前にある分（馬の体を持つ者だけ）。 */
public final class FighterType {
    public int id;
    public String key, name, sub;
    public double[] stats;
    public double len,
            back,
            weight,
            run,
            walk,
            airs,
            aira,
            jump,
            djump,
            grav,
            fall,
            fast,
            sc = 1,
            fwd;
    public int hover;

    public static final FighterType[] ALL = {
        new FighterType()
                .id(0)
                .key("lance")
                .name("LANCE KNIGHT")
                .sub("WHITE LANCER")
                .stats(new double[] {3.5, 3, 3, 4})
                .len(2.25)
                .back(.85)
                .weight(110)
                .run(.205)
                .walk(.09)
                .airs(.125)
                .aira(.0095)
                .jump(.352)
                .djump(.335)
                .grav(.0138)
                .fall(.235)
                .fast(.37),
        new FighterType()
                .id(1)
                .key("sword")
                .name("SWORD KNIGHT")
                .sub("PHANTOM BLADE")
                .stats(new double[] {4, 3, 3, 3.0})
                .len(1.95)
                .back(.35)
                .weight(98)
                .run(.202)
                .walk(.092)
                .airs(.132)
                .aira(.01)
                .jump(.35)
                .djump(.34)
                .grav(.0134)
                .fall(.225)
                .fast(.36),
        new FighterType()
                .id(2)
                .key("pilgrim")
                .name("PILGRIM")
                .sub("OF NO RETURN")
                .stats(new double[] {3, 1.5, 4.5, 2.5})
                .len(1.6)
                .back(1.05)
                .weight(101)
                .run(.138)
                .walk(.085)
                .airs(.112)
                .aira(.0085)
                .jump(.335)
                .djump(.335)
                .grav(.0118)
                .fall(.19)
                .fast(.31),
        new FighterType()
                .id(3)
                .key("king")
                .name("MAD KING")
                .sub("OF SUPREMACY")
                .stats(new double[] {4.5, 1, 4.5, 5})
                .hover(240)
                .len(2.05)
                .back(.95)
                .weight(153.4)
                .run(.12)
                .walk(.064)
                .airs(.112)
                .aira(.0088)
                .jump(.348)
                .djump(.335)
                .grav(.0142)
                .fall(.24)
                .fast(.37)
                .sc(1.1),
        new FighterType()
                .id(4)
                .key("centaur")
                .name("CENTAUR KNIGHT")
                .sub("REBELLION RENDER")
                .stats(new double[] {5, 3.5, 5, 5})
                .fwd(.5)
                .len(2.67)
                .back(.55)
                .weight(166)
                .run(.225)
                .walk(.085)
                .airs(.145)
                .aira(.0075)
                .jump(.335)
                .djump(.262)
                .grav(.0158)
                .fall(.27)
                .fast(.42),
        new FighterType()
                .id(5)
                .key("weaver")
                .name("THE WEAVER")
                .sub("OF UNRAVELING")
                .stats(new double[] {3.5, 2.5, 5, 2})
                .len(2.2)
                .back(.5)
                .weight(103)
                .run(.175)
                .walk(.078)
                .airs(.118)
                .aira(.0088)
                .jump(.33)
                .djump(.325)
                .grav(.0115)
                .fall(.18)
                .fast(.3),
        new FighterType()
                .id(6)
                .key("attendant")
                .name("ATTENDANT")
                .sub("OF REMEMBRANCE")
                .stats(new double[] {4, 5, 3.5, 2.5})
                .len(1.5)
                .back(.5)
                .weight(95)
                .run(.24)
                .walk(.104)
                .airs(.15)
                .aira(.0105)
                .jump(.352)
                .djump(.34)
                .grav(.0138)
                .fall(.235)
                .fast(.38),
    };

    /** 追憶の近衛。武器ごとに技の表が変わる（{@link Fighter#kit}）。 */
    public static final int ATTENDANT = 6;

    /** 近衛の武器。この順で持ち替え、最後まで行くと双直剣へ戻る。 */
    public enum Arm {
        TWIN("双直剣", 1.5, .16, true),
        SABER("双曲刀", 1.55, .16, true),
        AXE("戦斧", 1.75, .46, false),
        GREAT("大剣", 2.15, .26, false),
        MAUL("大槌", 1.75, .48, false);

        public final String title;
        /** 握りから切っ先までの長さ。 */
        public final double len;
        /** 両手で持つときの、左手の位置（握りから柄の側へ下がる長さ）。 */
        public final double secondGrip;
        /** 左手にも武器を持つか。 */
        public final boolean paired;

        Arm(String title, double len, double secondGrip, boolean paired) {
            this.title = title;
            this.len = len;
            this.secondGrip = secondGrip;
            this.paired = paired;
        }

        public Arm next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }

    FighterType id(int v) {
        this.id = v;
        return this;
    }

    FighterType key(String v) {
        this.key = v;
        return this;
    }

    FighterType name(String v) {
        this.name = v;
        return this;
    }

    FighterType sub(String v) {
        this.sub = v;
        return this;
    }

    FighterType stats(double[] v) {
        this.stats = v;
        return this;
    }

    FighterType len(double v) {
        this.len = v;
        return this;
    }

    FighterType back(double v) {
        this.back = v;
        return this;
    }

    FighterType weight(double v) {
        this.weight = v;
        return this;
    }

    FighterType run(double v) {
        this.run = v;
        return this;
    }

    FighterType walk(double v) {
        this.walk = v;
        return this;
    }

    FighterType airs(double v) {
        this.airs = v;
        return this;
    }

    FighterType aira(double v) {
        this.aira = v;
        return this;
    }

    FighterType jump(double v) {
        this.jump = v;
        return this;
    }

    FighterType djump(double v) {
        this.djump = v;
        return this;
    }

    FighterType grav(double v) {
        this.grav = v;
        return this;
    }

    FighterType fall(double v) {
        this.fall = v;
        return this;
    }

    FighterType fast(double v) {
        this.fast = v;
        return this;
    }

    FighterType sc(double v) {
        this.sc = v;
        return this;
    }

    FighterType fwd(double v) {
        this.fwd = v;
        return this;
    }

    FighterType hover(int v) {
        this.hover = v;
        return this;
    }
}
