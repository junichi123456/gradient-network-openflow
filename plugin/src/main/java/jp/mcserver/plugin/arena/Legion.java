package jp.mcserver.plugin.arena;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import jp.mcserver.core.arena.Duel;
import jp.mcserver.core.arena.Ev;
import jp.mcserver.core.arena.Fighter;
import jp.mcserver.core.arena.FighterType;
import jp.mcserver.core.arena.HitBox;
import jp.mcserver.core.arena.Poses;
import jp.mcserver.core.arena.Proj;
import jp.mcserver.core.arena.Pt;
import jp.mcserver.core.arena.Silk;
import jp.mcserver.core.arena.Stage;
import jp.mcserver.core.arena.State;
import jp.mcserver.core.raid.ArenaFigure;
import jp.mcserver.core.raid.MadKingDefinition;
import jp.mcserver.core.raid.Procession;
import jp.mcserver.core.raid.Vec3;
import jp.mcserver.core.raid.WeaverDefinition;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.joml.Quaternionf;

/**
 * 巡礼者の葬列、狂王の軍勢と城壁、半人半馬の蹄、織女の糸と星の演出。
 *
 * <p>当たり判定には関わらない。技のどのコマで何が出るかは、元のゲームの割り当てに合わせてある。
 */
final class Legion {

    private static final int PILGRIM = 2;
    private static final int KING = 3;
    private static final int CENTAUR = 4;
    private static final int WEAVER = 5;
    private static final int ATTENDANT = FighterType.ATTENDANT;

    private static final int WHITE = 0xffffff;
    private static final int GOLD = 0xffc060;
    private static final int HAZE = 0x8a55e0;
    private static final int BLUE = 0x3f86ff;
    private static final int STAR = 0xf4f0ff;
    private static final int MOON = 0x5f8cff;
    private static final int THREAD = 0xb98a3c;

    /** 兵と馬の大きさ（モデルの1単位が何ブロックか、の16倍）。 */
    private static final double TROOP = 3.3;
    private static final double SHADE = 3.5;
    private static final double SPEAR = 6;
    private static final double BELL = 7;
    private static final int BELL_MODEL = 5018;
    private static final int[] SHADES = ArenaFigure.SHADES.stream()
            .mapToInt(Procession.Shade::model).toArray();

    /** 対戦の側に頼むこと。 */
    interface Stagehand {
        void sound(String name, double x);

        void dust(double x, double y, int count);

        void shake(double power);
    }

    private enum Kind { SHADE, ARCHER, SPEAR, BELL }

    /** 技に合わせて現れ、進んで消えるもの。 */
    private static final class Ghost {
        Kind kind;
        int model;
        double x;
        double y;
        double z;
        double vx;
        double vy;
        double scale;
        int face;
        int age;
        int life;
    }

    private static final class Circle {
        double x;
        double y;
        double z;
        double size;
        int age;
        int life;
    }

    private final Location origin;
    private final Duel duel;
    private final Sparks sparks;
    private final Stagehand hand;
    private final Props props;
    private final List<Ghost> ghosts = new ArrayList<>();
    private final List<Circle> circles = new ArrayList<>();
    private final int[] frame = {-1, -1};
    private final int[] gait = {-1, -1};
    private final int[] shining = new int[2];
    private final boolean[] dropping = new boolean[2];

    Legion(Location origin, Duel duel, Sparks sparks, Stagehand hand) {
        this.origin = origin;
        this.duel = duel;
        this.sparks = sparks;
        this.hand = hand;
        this.props = new Props(origin);
    }

    // ------------------------------------------------------------ 部品

    private static double random(double from, double to) {
        return from + ThreadLocalRandom.current().nextDouble() * (to - from);
    }

    /** キャラの色。同じキャラどうしなら、2人目は別の色にする。 */
    private int hue(Fighter f) {
        boolean second = f.idx == 1 && duel.f[0].chr == f.chr;
        return switch (f.chr) {
            case PILGRIM -> second ? 0xff6a40 : 0x2fc79a;
            case WEAVER -> second ? 0x6f9cff : 0xff3448;
            case ATTENDANT -> second ? 0xff6a50 : 0xffd27a;
            default -> second ? 0xff4458 : 0x7a5cff;
        };
    }

    private void motes(double x, double y, double z, double wide, double high, int color, int count,
                       double size) {
        origin.getWorld().spawnParticle(Particle.DUST, origin.clone().add(x, y, z), count, wide,
                high, .2, 0, new Particle.DustOptions(Color.fromRGB(color), (float) size), true);
    }

    private void puff(double x, double y, double size, int color, int count) {
        sparks.flash(x, y, color, size * 1.1, 12);
        motes(x, y, .3, size * .4, size * .4, color, count, 1.3);
    }

    private void crumble(double x, double y, double z, double height, int color, int count) {
        motes(x, y + height / 2, z, .25, height / 4, color, count, 1.2);
    }

    private void ghost(Kind kind, int model, double x, double y, double z, double vx, double vy,
                       int life, double scale, int face) {
        Ghost g = new Ghost();
        g.kind = kind;
        g.model = model;
        g.x = x;
        g.y = y;
        g.z = z;
        g.vx = vx;
        g.vy = vy;
        g.life = life;
        g.scale = scale;
        g.face = face;
        ghosts.add(g);
    }

    private void shade(int which, double x, double y, double vx, int life, int face, double z) {
        ghost(Kind.SHADE, SHADES[which], x, y, z, vx, 0, life, SHADE, face);
    }

    private void circle(double x, double y, double z, double size, int life) {
        Circle c = new Circle();
        c.x = x;
        c.y = y;
        c.z = z;
        c.size = size;
        c.life = life;
        circles.add(c);
    }

    // ------------------------------------------------------------ 起きたこと

    /** この演出で引き受けたなら true。 */
    boolean happen(Ev e) {
        Fighter f = e.f;
        double x = e.x;
        double y = e.y;
        if (f != null && f.chr == CENTAUR && centaur(e) || f != null && f.chr == WEAVER && weaver(e)
                || f != null && f.chr == ATTENDANT && attendant(e)) {
            return true;
        }
        switch (e.t) {
            case "swing" -> {
                return swing(f, e.m.id, x);
            }
            case "spawn" -> {
                return spawned(f, e.kind, x, y);
            }
            case "float" -> {
                hand.sound("circle", x);
                sparks.floor(x, y + .5, GOLD, 2, 18);
                circle(x, y - .1, 0, 2.6, 26);
            }
            case "floatend" -> {
                sparks.floor(x, y + .5, GOLD, 1.2, 12);
                sparks.burst(x, y + .3, hue(f), 5, .8, 12);
            }
            case "swat" -> {
                hand.sound("sent", x);
                puff(x, y, .8, HAZE, 8);
            }
            case "wallhit" -> {
                hand.sound("stone", x);
                hand.dust(x, y, 5);
                sparks.burst(x, y, 0x7a5cff, 5, .9, 12);
            }
            case "stick" -> {
                switch (e.p.kind) {
                    case "arrow" -> {
                        hand.sound("stick", x);
                        sparks.burst(x, .1, hue(e.p.o), 3, .6, 10);
                        hand.dust(x, 0, 2);
                    }
                    case "soul", "bier", "horse" -> { }
                    default -> {
                        return false;
                    }
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private boolean swing(Fighter f, String id, double x) {
        if (f.chr == PILGRIM) {
            hand.sound(switch (id) {
                case "dspecial" -> "bellpull";
                case "uspecial" -> "bellpush";
                case "usmash", "dair" -> "bellbig";
                case "dsmash" -> "knock";
                case "nspecial", "sspecial" -> "soul";
                default -> "bell";
            }, x);
            if (id.equals("sspecial") || id.equals("fsmash")) {
                hand.sound("swing0", x);
            }
            return true;
        }
        if (f.chr == KING) {
            switch (id) {
                case "usmash", "nspecial", "sspecial", "dspecial" -> hand.sound("circle", x);
                case "dsmash" -> hand.sound("decree", x);
                default -> {
                    return false;
                }
            }
            return true;
        }
        return false;
    }

    private boolean spawned(Fighter f, String kind, double x, double y) {
        switch (kind) {
            case "soul" -> hand.sound("soul", x);
            case "bier" -> {
                hand.sound("bier", x);
                sparks.ring(x + f.face * .9, y + 1.35, BLUE, 1, 14);
            }
            case "volley" -> {
                hand.sound("circle", x);
                for (Proj p : duel.proj) {
                    if (p.o == f && p.kind.equals("arrow") && p.age == 0) {
                        circle(p.x, p.y + .3, 0, 1.3, 30 + p.delay);
                    }
                }
            }
            case "horse" -> {
                hand.sound("hoof", x);
                circle(x - f.face * 1.4, y + .04, 0, 3.4, 40);
            }
            case "wall" -> {
                hand.sound("stone", x);
                hand.dust(x + f.face * 2.1, y, 12);
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private boolean attendant(Ev e) {
        Fighter f = e.f;
        switch (e.t) {
            case "swing" -> { } // 連撃は1つの技で何度も振る。音は当たる直前に鳴らす
            case "arm" -> {
                hand.sound("sent", f.x);
                sparks.ring(f.x + f.face * .3, f.y + 1.7, hue(f), 1.3, 14);
                sparks.flash(f.x + f.face * .3, f.y + 1.7, WHITE, .9, 10);
            }
            case "armor" -> {
                hand.sound("block0", e.x);
                sparks.flash(e.x, e.y, WHITE, 1.1, 10);
            }
            case "charge" -> {
                hand.sound("charge", f.x);
                if (f.move != null) {
                    Pt tip = Poses.tip(f);
                    sparks.gather(tip.x, tip.y, hue(f), .6 + f.charge * .012, 8);
                }
            }
            case "full" -> {
                hand.sound("circle", f.x);
                shine(f, 1.5);
            }
            case "bounce" -> {
                sparks.ring(f.x, f.y + .3, hue(f), 1.5, 14);
                hand.shake(.2);
                return false;
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** 溜まりきった武器の輝き。 */
    private void shine(Fighter f, double size) {
        Pt tip = Poses.tip(f);
        sparks.flash(tip.x, tip.y, WHITE, size * .7, 10);
        sparks.ring(tip.x, tip.y, hue(f), size, 14);
    }

    private void attendantMove(Fighter f) {
        if (f.move.keep && f.sf == f.move.chargeF && f.charge >= f.move.chargeMax && ++shining[f.idx] % 24 == 0) {
            shine(f, .9);
        }
        HitBox[] hits = f.move.hits;
        for (int n = 0; n < hits.length; n++) {
            boolean fresh = n == 0 || hits[n].a != hits[n - 1].a;
            int ahead = f.move.chargeMax > 0 && hits[n].a - 2 <= f.move.chargeF ? 1 : 2; // 溜めで止まるコマは避ける
            if (fresh && f.sf == Math.max(1, hits[n].a - ahead)) {
                hand.sound(f.move.id.endsWith("smash") || f.move.last || !f.arm.paired ? "swing1" : "swing0", f.x);
            }
        }
        if (f.move.id.equals("uspecial") && f.move.aim != null && f.sf == (int) f.move.aim[0]) { // 振り上げて跳ぶ
            hand.sound("jump", f.x);
            hand.dust(f.x, f.y, 10);
            sparks.ring(f.x + f.face * .6, f.y + 1.1, hue(f), 1.6, 14);
        }
        if (f.move.last && hits.length > 0 && f.sf == hits[hits.length - 1].a) {
            sparks.ring(f.x + f.face * 1.3, f.y + 1.2, hue(f), 1.9, 16);
            if (f.ground != null && !f.arm.paired) {
                hand.dust(f.x + f.face * 1.3, f.y, 10);
                hand.shake(.16);
            }
        }
        if (f.arm == FighterType.Arm.MAUL && f.ground != null
                && hits.length > 0 && f.sf == hits[hits.length - 1].b
                && (f.move.id.equals("fsmash") || f.move.id.equals("dsmash"))) {
            hand.sound("stone", f.x);
            hand.dust(f.x + f.face * (f.move.id.equals("dsmash") ? 0 : 1.7), f.y, 16);
            hand.shake(.26);
        }
    }

    private boolean centaur(Ev e) {
        Fighter f = e.f;
        switch (e.t) {
            case "swing" -> {
                // 振る音は当たる直前に鳴らす
                if (e.m.id.equals("quake")) {
                    stomp(e.x + f.face * .2, e.y, 3.7, 1, hue(f));
                } else if (e.m.id.equals("nspecial")) {
                    hand.sound("charge", e.x);
                }
            }
            case "leap" -> {
                hand.sound("hoof", e.x);
                hand.sound("jump", e.x);
                hand.dust(e.x, e.y, 10);
                sparks.floor(e.x, e.y + .1, hue(f), 2.4, 18);
            }
            case "armor" -> {
                hand.sound("block0", e.x);
                sparks.flash(e.x, e.y, WHITE, 1.1, 10);
                sparks.burst(e.x, e.y, 0xffd9a0, 6, 1, 12);
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** 蹄が地面を打つ。 */
    private void stomp(double x, double y, double size, double power, int color) {
        hand.sound("hoof", x);
        if (power > .5) {
            hand.sound("stone", x);
        }
        sparks.floor(x, y + .06, color, size, 18);
        hand.dust(x, y, (int) (6 + power * 10));
        hand.shake(.06 + power * .24);
        for (int i = -2; i <= 2; i++) {
            if (i != 0) {
                sparks.beam(x + i * size * .35, y - .1, Math.PI / 2, .3, .8 + power * 1.3, color, 13);
            }
        }
    }

    private boolean weaver(Ev e) {
        Fighter f = e.f;
        double x = e.x;
        double y = e.y;
        switch (e.t) {
            case "swing" -> {
                if (!e.m.special) {
                    hand.sound(e.m.id.endsWith("smash") ? "swing1" : "swing0", x);
                }
            }
            case "spawn" -> hand.sound("silk", x);
            case "glide" -> {
                hand.sound("starrun", x);
                sparks.ring(x, y + 1.2, GOLD, 1.6, 14);
            }
            case "tether" -> {
                hand.sound("silk", x);
                sparks.burst(f.ledgeSide * Stage.HALF, 0, GOLD, 5, .7, 12);
            }
            case "charge" -> {
                if (f.move == null || !f.move.special) {
                    return false;
                }
                sparks.flash(x + f.face * .5, y + 2, f.charge >= Duel.MOON_AT ? MOON : STAR,
                        .7 + f.charge * .02, 10);
            }
            case "silk" -> {
                switch (e.kind) {
                    case "starlit", "moonlit" -> hand.sound(e.kind, x);
                    case "bind" -> {
                        hand.sound("silkbind", x);
                        sparks.ring(x, y, GOLD, 1.6, 16);
                        if (e.a != null) {
                            sparks.flash(e.a.x, e.a.y + 1.2, GOLD, 1.6, 14);
                            sparks.burst(e.a.x, e.a.y + 1.2, GOLD, 8, 1.2, 16);
                        }
                    }
                    default -> {
                        boolean moon = e.kind.equals("moon");
                        hand.sound(moon ? "moonrun" : "starrun", x);
                        sparks.ring(x, y, moon ? MOON : STAR, moon ? 2.2 : 1.2, 16);
                    }
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    // ------------------------------------------------------------ 技のコマに合わせて

    void step() {
        for (Fighter f : duel.f) {
            int k = f.idx;
            if (f.chr < PILGRIM) {
                continue;
            }
            boolean attacking = f.state == State.ATTACK && f.move != null;
            boolean held = attacking && f.chr == WEAVER && f.hitlag == 0
                    && (f.move.id.equals("glide") || f.move.id.equals("nspecial") && f.charge > 0);
            if (attacking && (f.sf != frame[k] || held)) {
                switch (f.chr) {
                    case PILGRIM -> pilgrimMove(f);
                    case KING -> kingMove(f);
                    case CENTAUR -> centaurMove(f);
                    case ATTENDANT -> attendantMove(f);
                    default -> weaverMove(f);
                }
            }
            frame[k] = attacking ? f.sf : -1;
            boolean drop = attacking && f.chr == KING && f.move.id.equals("dair") && f.sf > 15;
            if (dropping[k] && !drop && f.ground != null && f.state == State.LAND) {
                sparks.floor(f.x, f.y + .06, GOLD, 3.4, 20);
                sparks.floor(f.x, f.y + .06, hue(f), 2.2, 24);
                hand.dust(f.x, f.y, 14);
                hand.shake(.24);
                hand.sound("stone", f.x);
            }
            dropping[k] = drop;
            if (f.chr == CENTAUR) {
                hooves(f);
            }
        }
        for (Proj p : duel.proj) {
            flying(p);
        }
        circles.removeIf(c -> ++c.age >= c.life);
        for (var it = ghosts.iterator(); it.hasNext(); ) {
            Ghost g = it.next();
            g.age++;
            g.x += g.vx;
            g.y += g.vy;
            if (g.kind == Kind.SPEAR) {
                g.vy *= .78;
            }
            if (g.age < g.life) {
                continue;
            }
            it.remove();
            switch (g.kind) {
                case BELL -> puff(g.x, g.y - .6, 1.1, 0x2fc79a, 8);
                case SHADE -> crumble(g.x, g.y, g.z, 1.9, HAZE, 9);
                default -> crumble(g.x, g.y, g.z, 2.2, 0x7a5cff, 7);
            }
        }
    }

    private void pilgrimMove(Fighter f) {
        String id = f.move.id;
        int s = f.sf;
        int d = f.face;
        double x = f.x;
        double y = f.y;
        int h = hue(f);
        for (HitBox b : f.move.hits) {
            // 杖の先から、靄が当たる場所へ流れて咲く
            if (b.t == 'c' && s == b.a && !b.pull && !id.equals("uspecial")) {
                boolean air = id.equals("fair") || id.equals("uair") || id.equals("bair");
                double bx = x + d * b.x;
                double by = y + b.y;
                puff(bx, by, b.r, air ? BLUE : HAZE, 5 + (int) (b.d * .5));
                Pt tip = Poses.tip(f);
                motes((tip.x + bx) / 2, (tip.y + by) / 2, .2, Math.abs(bx - tip.x) / 4,
                        Math.abs(by - tip.y) / 4, h, 5, 1);
            }
        }
        switch (id) {
            case "fsmash" -> {
                if (s == 17) {
                    shade(0, x + d * .9, y, d * .1, 30, d, .1);
                } else if (s == 20) {
                    shade(1, x + d * .3, y, d * .16, 30, d, -.5);
                } else if (s == 22) {
                    shade(2, x + d * 1.6, y, d * .12, 26, d, .5);
                }
            }
            case "ftilt" -> {
                if (s == 10) {
                    shade(3, x + d * 1.1, y, d * .1, 20, d, -.35);
                }
            }
            case "dash" -> {
                if (s == 8) {
                    shade(1, x + d * .2, y, d * .15, 26, d, -.5);
                    shade(3, x + d, y, d * .13, 24, d, .4);
                }
            }
            case "dtilt" -> {
                if (s == 8) {
                    for (int i = 0; i < 5; i++) {
                        sparks.beam(x + d * (1.2 + i * .56), y - .1, Math.PI / 2, .25, 1.2, HAZE, 14);
                    }
                    circle(x + d * 1.75, y + .04, 0, 1.6, 18);
                    circle(x + d * 2.95, y + .04, 0, 1.6, 18);
                }
            }
            case "usmash" -> {
                if (s == 14) {
                    ghost(Kind.BELL, BELL_MODEL, x, y + 3.9, 0, 0, 0, 22, BELL, d);
                }
            }
            case "dair" -> {
                if (s == 14) {
                    ghost(Kind.BELL, BELL_MODEL, x + d * .2, y + .6, 0, 0, -.05, 14, BELL * .55, d);
                }
            }
            case "dsmash" -> {
                if (s == 13) {
                    sparks.floor(x, y + .05, h, 3.4, 22);
                    sparks.floor(x, y + .05, WHITE, 2.2, 28);
                    circle(x, y + .05, 0, 5.8, 30);
                    hand.dust(x, y, 10);
                    hand.shake(.13);
                }
            }
            case "uspecial" -> {
                if (s >= 10 && s <= 18 && s % 4 == 2) {
                    sparks.ring(x, y + 1.2, h, 2.6, 20);
                    if (s == 10) {
                        puff(x, y + 1, 1.2, h, 12);
                    }
                }
            }
            case "dspecial" -> {
                if (s == 10 || s == 14 || s == 18) {
                    sparks.gather(x + d * .2, y + 1.1, h, 6.4, 24);
                }
            }
            case "jab3", "utilt" -> {
                boolean up = id.equals("utilt");
                if (s == (up ? 7 : 11)) {
                    sparks.ring(x + d * (up ? .15 : 1.3), y + (up ? 2.7 : 1.4), WHITE, 1.2, 14);
                }
            }
            default -> { }
        }
    }

    private void kingMove(Fighter f) {
        String id = f.move.id;
        int s = f.sf;
        int d = f.face;
        double x = f.x;
        double y = f.y;
        int h = hue(f);
        boolean grounded = f.ground != null;
        switch (id) {
            case "usmash" -> {
                for (int i = 0; i < 5; i++) {
                    double sx = x + d * (-1.8 + i * 1.05);
                    double sz = i % 2 * .8 - .4;
                    if (s == 13 && grounded) {
                        circle(sx, y + .04, sz, 1.3, 34);
                    } else if (s == 16) {
                        ghost(Kind.SPEAR, MadKingDefinition.ARROW_MODEL, sx, y - 1.4, sz, 0, .46,
                                16 + i % 3, SPEAR, 1);
                    }
                }
                if (s == 16) {
                    hand.sound("spear", x);
                }
            }
            case "dsmash" -> {
                if (s == 16) {
                    sparks.floor(x, y + .05, GOLD, 3.8, 22);
                    sparks.floor(x, y + .05, h, 2.6, 28);
                    for (int i = -3; i <= 3; i++) {
                        if (i != 0) {
                            sparks.beam(x + i, y - .1, Math.PI / 2, .35, 1.6, h, 14);
                        }
                    }
                    hand.dust(x, y, 12);
                    hand.shake(.18);
                }
            }
            case "fsmash" -> {
                if (s == 21) {
                    hand.sound("spear", x);
                    sparks.flash(x + d * 3.1, y + 1.35, h, 1.5, 12);
                    sparks.beam(x + d * 1.4, y + 1.35, d > 0 ? 0 : Math.PI, .4, 2.2, h, 9);
                }
            }
            case "uspecial" -> {
                if (s == 9) {
                    if (grounded) {
                        circle(x, y + .04, 0, 3, 34);
                    }
                    sparks.floor(x, y + .5, GOLD, 2, 18);
                } else if (s > 11 && s < 34 && s % 3 == 0) {
                    motes(x, y, 0, .25, .1, h, 2, 1.2);
                }
            }
            case "dair" -> {
                if (s > 14 && s < 34 && s % 3 == 0) {
                    motes(x, y + .9, 0, .3, .5, h, 3, 1.1);
                }
            }
            case "nspecial" -> {
                if (s == 12 && grounded) {
                    for (int i = 0; i < 2; i++) {
                        double back = x - d * (1.3 + i * 1.1);
                        circle(back, y + .04, -.5 + i, 1.5, 50);
                        ghost(Kind.ARCHER, MadKingDefinition.ARCHER_MODEL, back, y, -.5 + i, 0, 0, 40,
                                TROOP, d);
                    }
                }
            }
            case "dspecial" -> {
                if (s == 14 && grounded) {
                    circle(x + d * 2.1, y + .04, 0, 3, 34);
                }
            }
            default -> { }
        }
    }

    private void centaurMove(Fighter f) {
        String id = f.move.id;
        int s = f.sf;
        int d = f.face;
        double x = f.x;
        double y = f.y;
        int h = hue(f);
        boolean grounded = f.ground != null;
        boolean late = !id.equals("dspecial") && !id.equals("quake") && !id.equals("uspecial");
        if (f.move.hits.length > 0 && late && s == Math.max(1, f.move.hits[0].a - 3)) {
            hand.sound(id.endsWith("smash") || f.move.special ? "swing1" : "swing0", x);
        }
        switch (id) {
            case "nspecial" -> {
                Pt tip = Poses.tip(f);
                if (s > 20 && s < 58 && s % 3 == 0) {
                    motes(tip.x, tip.y, .2, .35, .35, h, 3, 1.1);
                }
                if (s == 50) {
                    sparks.gather(tip.x, tip.y, h, 1.6, 10);
                } else if (s == 60) {
                    hand.sound("spear", x);
                    hand.sound("stone", x);
                    sparks.beam(x + d * .6, y + 1.9, d > 0 ? -.33 : Math.PI + .33, .8, 5.2, h, 16);
                    sparks.ring(tip.x, tip.y, h, 2.6, 18);
                    sparks.flash(tip.x, tip.y, h, 1.2, 12);
                    hand.dust(x + d * 1.2, y, 12);
                    hand.shake(.24);
                }
            }
            case "sspecial" -> {
                if (s < f.move.charging[0] || s > f.move.charging[1]) {
                    return;
                }
                if (s % 3 == 0) {
                    motes(x + d * .4, y + 1.4, .1, .9, .5, h, 4, 1.1);
                    Pt tip = Poses.tip(f);
                    sparks.beam(tip.x, tip.y + random(-.2, .2), d > 0 ? Math.PI : 0, .07, 1.3, WHITE, 8);
                }
                if (grounded && s % 4 == 0) {
                    hand.dust(x - d * 1.1, y, 3);
                }
                if (s % 9 == 0) {
                    hand.sound("hoof", x);
                }
                if (s == (int) f.move.charging[0]) {
                    sparks.ring(x + d * 1.2, y + 1.6, h, 2.6, 16);
                    hand.shake(.1);
                }
            }
            case "dspecial" -> {
                if (s == 14 || s == 22 || s == 42) {
                    if (grounded) {
                        stomp(x + d * .55, y, 4.2, s == 42 ? .8 : .25, h);
                    } else {
                        hand.sound("hoof", x);
                        sparks.ring(x + d * .65, y + .2, h, 1.3, 14);
                    }
                }
            }
            case "uspecial" -> {
                if (s == 42) {
                    hand.sound("swing1", x);
                    sparks.ring(x, y + 1, h, 2, 14);
                }
                if ((s > 13 && s < 34 || s > 42) && s % 3 == 0) {
                    motes(x - d * .2, y + (s > 42 ? 1.4 : .2), 0, .5, s > 42 ? .6 : .2, h, 3, 1.2);
                }
            }
            case "usmash", "fsmash" -> {
                if (s == (id.equals("usmash") ? 17 : 23)) {
                    Pt tip = Poses.tip(f);
                    hand.sound("spear", x);
                    sparks.flash(tip.x, tip.y, h, .9, 10);
                    sparks.ring(tip.x, tip.y, h, 1.5, 14);
                }
            }
            case "dsmash" -> {
                if (s >= 14 && s <= 28 && s % 5 == 4) {
                    sparks.floor(x, y + 1, h, 3.4, 16);
                    if (grounded) {
                        hand.dust(x, y, 4);
                    }
                }
            }
            default -> { }
        }
    }

    /** 歩く・走る蹄の音と土ぼこり。 */
    private void hooves(Fighter f) {
        int beat = f.state == State.RUN ? (int) Math.floor(Math.abs(f.walk) * 1.5 / Math.PI) : -1;
        if (beat >= 0 && beat != gait[f.idx]) {
            hand.sound("hoof", f.x);
            hand.dust(f.x - f.face * .8, f.y, 2);
        }
        gait[f.idx] = beat;
    }

    private void weaverMove(Fighter f) {
        int s = f.sf;
        int d = f.face;
        double x = f.x;
        double y = f.y;
        int h = hue(f);
        for (HitBox b : f.move.hits) {
            if (s != b.a) {
                continue;
            }
            if (b.t != 'c') {
                hand.sound("leg", x);
                sparks.floor(x, y + .05, h, 3, 18);
                hand.dust(x, y, 8);
                hand.shake(.1);
                continue;
            }
            double bx = x + d * b.x;
            double by = y + b.y;
            double angle = Math.atan2(b.y - 1.6, d * b.x);
            sparks.beam(x + Math.cos(angle) * .5, y + 1.6 + Math.sin(angle) * .5, angle, .16,
                    Math.max(.8, Math.hypot(b.x, b.y - 1.6) + b.r * .6), h, 9);
            sparks.burst(bx, by, h, 3 + (int) (b.d * .25), .7, 9);
            if (b.d > 6 || b.g == 0) {
                hand.sound("leg", bx);
            }
        }
        switch (f.move.id) {
            case "nspecial" -> {
                if (s < 15 && f.charge == Duel.MOON_AT && s == f.move.chargeF) {
                    // 月が溜まった合図
                    hand.sound("starlit", x);
                    sparks.ring(x + d * .95, y + 2.75, MOON, 1.5, 16);
                    sparks.flash(x + d * .95, y + 2.75, WHITE, 1.6, 12);
                    sparks.burst(x + d * .95, y + 2.75, MOON, 8, 1.3, 16);
                    sparks.floor(x, y + .05, MOON, 1.7, 18);
                }
            }
            case "glide" -> {
                if (s < 3) {
                    sparks.flash(x, y + 1.2, GOLD, 1.2, 8);
                }
            }
            case "uspecial" -> {
                if (s > 11 && s < 34 && s % 3 == 0) {
                    motes(x, y + .2, 0, .3, .2, h, 2, 1);
                }
            }
            case "dspecial" -> {
                if (s == 4) {
                    hand.sound("silk", x);
                    sparks.gather(x, y + 1.2, GOLD, 2, 14);
                }
            }
            default -> { }
        }
    }

    // ------------------------------------------------------------ 飛び道具

    /** ここで描く飛び道具か。 */
    static boolean owns(Proj p) {
        return p.o.chr >= PILGRIM;
    }

    private void flying(Proj p) {
        if (!owns(p) || p.delay > 0) {
            return;
        }
        switch (p.kind) {
            case "soul" -> {
                if (p.age % 4 == 0) {
                    motes(p.x - p.vx * 2, p.y - p.vy * 2, 0, .08, .08, HAZE, 1, 1.3);
                }
            }
            case "horse" -> {
                if (p.age % 3 == 0) {
                    hand.dust(p.x - Math.signum(p.vx), p.baseY, 2);
                    motes(p.x, p.y + .3, 0, .6, .5, hue(p.o), 2, 1);
                }
                if (p.age % 18 == 4) {
                    hand.sound("hoof", p.x);
                }
            }
            case "star", "moon" -> {
                if (p.age % 2 == 0) {
                    motes(p.x, p.y, 0, .12, .12, p.kind.equals("moon") ? MOON : STAR, 1, 1.2);
                }
            }
            default -> { }
        }
    }

    /** 飛び道具が消えた。 */
    void gone(Proj p) {
        int h = hue(p.o);
        switch (p.kind) {
            case "soul" -> puff(p.x, p.y, .6, HAZE, 6);
            case "bier" -> sparks.flash(p.x, p.y, BLUE, .7, 9);
            case "horse" -> crumble(p.x, p.baseY, 0, 2.3, h, 26);
            case "wall" -> {
                crumble(p.x, p.y, 0, 2.4, 0x9a90b8, 16);
                crumble(p.x, p.y, .5, 2.4, h, 10);
                hand.dust(p.x, p.y, 10);
                hand.sound("stone", p.x);
            }
            case "arrow" -> sparks.burst(p.x, p.y, h, 3, .5, 9);
            case "star", "moon" -> {
                boolean moon = p.kind.equals("moon");
                sparks.burst(p.x, p.y, moon ? MOON : STAR, moon ? 9 : 6, moon ? 1.6 : 1, 14);
                sparks.ring(p.x, p.y, moon ? MOON : STAR, moon ? 2.2 : 1.2, 14);
            }
            default -> { }
        }
    }

    // ------------------------------------------------------------ 描く

    /** 正面（モデルの +Z）を x の正負へ向ける。 */
    private static Quaternionf facing(double d) {
        return Body.rotation(new Vec3(0, 0, -d), new Vec3(0, 1, 0), new Vec3(d, 0, 0));
    }

    /** 切っ先（モデルの -Y）を、角度 a へ向ける。 */
    private static Quaternionf pointing(double a) {
        Vec3 up = new Vec3(-Math.cos(a), -Math.sin(a), 0);
        Vec3 thin = new Vec3(0, 0, 1);
        return Body.rotation(up.cross(thin), up, thin);
    }

    void draw() {
        props.begin();
        for (Proj p : duel.proj) {
            if (owns(p)) {
                draw(p);
            }
        }
        for (Ghost g : ghosts) {
            draw(g);
        }
        for (Circle c : circles) {
            double k = Math.min(1, c.age / 7.0) * Math.min(1, (c.life - c.age) / 10.0);
            props.model(c, MadKingDefinition.CIRCLE_MODEL, c.x, c.y, c.z,
                    new Quaternionf().rotateY((float) (c.age * .02)), c.size * k, 1, c.size * k);
        }
        int n = 0;
        for (Silk s : duel.silk) {
            draw(s, n++);
        }
        for (Fighter f : duel.f) {
            draw(f);
        }
        props.end();
    }

    private void draw(Proj p) {
        boolean waiting = p.delay > 0;
        double k = Math.min(1, p.age / 8.0);
        int d = p.vx < 0 ? -1 : 1;
        int h = hue(p.o);
        switch (p.kind) {
            case "soul" -> {
                double size = k * (1 + .08 * Math.sin(p.age * .3));
                props.orb(p, p.x, p.y, .2, .85 * size, .85 * size, p.age * .05, HAZE, .45);
                props.orb(List.of(p, "核"), p.x, p.y, .24, .34 * size, .42 * size, -p.age * .07,
                        0xe8dcff, .8);
            }
            case "bier" -> {
                if (!waiting) {
                    double q = Math.clamp(Math.abs(p.vx) / .3, .5, 1.6);
                    props.band(p, p.x - d * 1.2 * q * k, p.y, p.x + d * .35 * k, p.y, .2, .26 * k, BLUE, .6);
                    props.band(List.of(p, "核"), p.x - d * .4 * q * k, p.y, p.x + d * .3 * k, p.y, .22,
                            .12 * k, 0xd8ecff, .95);
                }
            }
            case "arrow" -> {
                if (!waiting) {
                    props.model(p, MadKingDefinition.ARROW_MODEL, p.x, p.y, .1, pointing(p.angle()),
                            TROOP, TROOP, TROOP);
                    double a = p.angle();
                    props.band(List.of(p, "尾"), p.x - Math.cos(a) * 1.6, p.y - Math.sin(a) * 1.6, p.x, p.y,
                            .05, .08, h, .5);
                }
            }
            case "horse" -> {
                double q = TROOP * (waiting ? Math.clamp(p.age / 12.0, .05, 1) : 1);
                List<Integer> frames = MadKingDefinition.RIDER_FRAMES;
                int at = waiting ? 0 : p.age / 4 % frames.size();
                props.model(p, frames.get(at), p.x, p.baseY - q / 16, 0, facing(d), q, q, q);
            }
            case "wall" -> wall(p);
            case "star" -> {
                double q = k * 2.6;
                props.model(p, WeaverDefinition.STAR_MODEL, p.x, p.y, .15,
                        new Quaternionf().rotateZ((float) (-p.age * .22 * d)), q, q, q);
                props.orb(List.of(p, "光"), p.x, p.y, .05, 1.3 * k, 1.3 * k, 0, STAR, .13);
                props.band(List.of(p, "尾"), p.x - p.vx * 5, p.y - p.vy * 5, p.x, p.y, .04, .3, STAR, .4);
            }
            case "moon" -> {
                double q = k * 1.7;
                props.model(p, WeaverDefinition.MOON_MODEL, p.x, p.y, .15,
                        new Quaternionf().rotateY((float) (p.age * .02)), q, q, q);
                props.orb(List.of(p, "光"), p.x, p.y, -.9, 2.5 * k, 2.5 * k, p.age * .01, MOON, .14);
            }
            default -> { }
        }
    }

    /** 城壁。せり上がり、尽きる前に揺れて沈む。 */
    private void wall(Proj p) {
        double down = p.life < 10 ? p.life / 10.0 : 1;
        double x = p.x + (p.life < 60 && p.life % 6 < 3 || p.aim ? .04 : 0);
        double y = p.y - 2.6 * (1 - Math.min(1, p.age / 8.0) * down);
        for (int i = 0; i < 4; i++) {
            props.block(List.of(p, i), i % 3 == 0 ? Material.POLISHED_BLACKSTONE_BRICKS
                            : Material.CRACKED_POLISHED_BLACKSTONE_BRICKS, x, y + .525 + i / 2 * 1.05,
                    i % 2 * 1.1 - .55, .9, 1.05, 1.1);
        }
        props.block(List.of(p, "笠"), Material.GILDED_BLACKSTONE, x, y + 2.17, 0, 1.02, .14, 2.34);
        for (int i = 0; i < 3; i++) {
            props.block(List.of(p, "歯", i), Material.POLISHED_BLACKSTONE, x, y + 2.42, (i - 1) * .92, .9,
                    .36, .44);
        }
        // カメラの側の端に、王の結晶の光を入れる
        props.band(List.of(p, "晶"), x, y + .5, x, y + 1.8, 1.13, .14, hue(p.o), .9);
    }

    private void draw(Ghost g) {
        double in = Math.min(1, g.age / 7.0);
        double out = Math.min(1, (g.life - g.age) / 6.0);
        switch (g.kind) {
            case BELL -> {
                double size = g.scale * in * (.4 + .6 * out);
                props.model(g, g.model, g.x, g.y, 0,
                        new Quaternionf().rotateZ((float) (Math.sin(g.age * .45) * .3 * out)), size, size, size);
                props.orb(List.of(g, "光"), g.x, g.y - .4, -.9, 1.5 * g.scale / BELL, 1.5 * g.scale / BELL,
                        0, 0x2fc79a, .15 * out);
            }
            case SPEAR -> props.model(g, g.model, g.x, g.y + 1.2 - (1 - out) * 1.2, g.z,
                    pointing(Math.PI / 2), g.scale, g.scale, g.scale);
            default -> {
                double wide = g.scale * (.6 + .4 * in);
                double tall = g.scale * in * (.5 + .5 * out);
                props.model(g, g.model, g.x, g.y + .05, g.z, facing(g.face), wide, tall, wide);
            }
        }
    }

    /** 糸。細いくすんだ金で、星（白）か月（青）を待つあいだだけ光る。 */
    private void draw(Silk s, int order) {
        if (s.age < 0) {
            return;
        }
        double k = Math.min(1, s.age / 9.0);
        k = 1 - (1 - k) * (1 - k);
        double fade = s.run != null || s.lit > 0 ? 1 : Math.min(1, s.life / 45.0);
        double x1 = s.x0 + (s.x1 - s.x0) * k;
        double y1 = s.y0 + (s.y1 - s.y0) * k;
        boolean second = s.o.idx == 1 && duel.f[0].chr == s.o.chr;
        props.band(s, s.x0, s.y0, x1, y1, -.3 - order * .002, .05, second ? 0x9fb2dc : THREAD, .85 * fade);
        if (s.lit > 0) {
            int color = s.lit == 2 ? MOON : STAR;
            double q = s.run != null ? 1 : Math.clamp(1.25 - s.litT
                    / (double) (s.lit == 2 ? Duel.MOON_GLOW : Duel.STAR_GLOW), 0, 1);
            props.band(List.of(s, "光"), s.x0, s.y0, x1, y1, -.29, .1 + .16 * q, color, .4 * q);
            props.band(List.of(s, "芯"), s.x0, s.y0, x1, y1, -.28, .06, color, q);
        }
    }

    private void draw(Fighter f) {
        boolean attacking = f.state == State.ATTACK;
        if (f.chr == WEAVER && attacking && f.move.id.equals("nspecial") && f.charge > 0
                && f.sf < f.move.spawnF) {
            // 手元の光が育ち、溜まると小さな月になる
            boolean full = f.charge >= Duel.MOON_AT;
            double q = Math.min(1, f.charge / (double) Duel.MOON_AT);
            double x = f.x + f.face * .95;
            double y = f.y + 2.75;
            double size = full ? 1.5 * (1 + .12 * Math.sin(f.charge * .9)) : .25 + .5 * q;
            props.orb(List.of(f, "溜め"), x, y, .5, size, size, f.charge * .06, full ? MOON : STAR, .5);
            if (full) {
                props.model(List.of(f, "月"), WeaverDefinition.MOON_MODEL, x, y, .6,
                        new Quaternionf().rotateY((float) (f.charge * .06)), .75, .75, .75);
            }
        }
        if (f.state == State.TETHER) {
            double q = Math.min(1, f.sf / 4.0);
            double x = f.x + f.face * .35;
            double y = f.y + 2.05;
            for (int n = -1; n <= 1; n += 2) {
                props.band(List.of(f, "綱", n), x, y + n * .06, x + (f.ledgeSide * Stage.HALF - x) * q,
                        y + (.02 - y) * q, .35, .05, 0xd0a04c, .95);
            }
        }
        double k = 0;
        double size = 1;
        if (f.chr == WEAVER && attacking && f.move.id.equals("dspecial") && f.sf > 2 && f.sf < 42) {
            k = Math.min(1, (f.sf - 2) / 5.0) * (f.sf > 34 ? 1 - (f.sf - 34) / 8.0 : 1);
        }
        if (f.bound > 0) {
            k = Math.min(1, (Duel.BIND_TIME - f.bound + 1) / 4.0) * Math.min(1, f.bound / 5.0);
            size = f.chr == CENTAUR ? 1.3 : f.chr == KING ? 1.05 : .95;
        }
        if (k > .02) {
            double wide = COCOON * size * (1.5 - .5 * k);
            props.model(List.of(f, "繭"), WeaverDefinition.COCOON_MODEL,
                    f.x + (f.bound > 0 ? Math.sin(f.bound * 2.2) * .03 : 0), f.y, 0,
                    new Quaternionf().rotateY((float) ((1 - k) * 2.5)), wide, COCOON * size * k, wide);
        }
    }

    private static final double COCOON = 2.45;

    /** 出ているものをすべて消す。 */
    void clear() {
        ghosts.clear();
        circles.clear();
        frame[0] = frame[1] = -1;
        props.clear();
    }

    void remove() {
        props.remove();
    }

    /** 出している表示の数。負荷の確認に使う。 */
    int size() {
        return props.size();
    }
}
