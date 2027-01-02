package jp.mcserver.core.arena;

/** 闘技場。本舞台と浮いた足場3つ、場外の境目。 */
public final class Stage {
    public static final double HALF = 9.5,
            THICK = 2.2,
            BLAST_X = 24,
            BLAST_TOP = 17.5,
            BLAST_BOT = -11;
    public static final Plat MAIN = new Plat().w(HALF);
    public static final Plat[] PLATS = {
        new Plat().x(-5.4).y(3.3).w(1.95),
        new Plat().x(5.4).y(3.3).w(1.95),
        new Plat().y(6.3).w(1.95)
    };

    private Stage() {}
}
