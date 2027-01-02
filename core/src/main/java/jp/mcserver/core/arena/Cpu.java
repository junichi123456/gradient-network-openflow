package jp.mcserver.core.arena;

import java.util.*;
import java.util.function.*;

/** コンピューターの相手。人と同じ入力だけを作る。強さで、反応の遅れ・手数・ガードの割合が変わる。 */
public final class Cpu {

    /** 乱数。照合のときだけ差し替える。 */
    public static DoubleSupplier random = new Random()::nextDouble;

    static double R() {
        return random.getAsDouble();
    }

    record Option(String id, double x0, double x1, double y0, double y1, double w) {}

    static Option O(String id, double x0, double x1, double y0, double y1, double w) {
        return new Option(id, x0, x1, y0, y1, w);
    }

    // 技, 前方距離の下限, 上限, 高さの下限, 上限, 重み
    static final Option[][] G = {
        new Option[] {
            O("jab", 0, 3, -.8, 1, 2),
            O("ftilt", 1, 3.7, -.8, 1, 3),
            O("utilt", -1, 2.2, .6, 3.2, 2),
            O("dtilt", .6, 3.4, -1, .5, 2),
            O("fsmash", 1.2, 4, -.8, 1, 1.3),
            O("usmash", -.6, 1.1, .8, 4.2, 1.5),
            O("dsmash", -2.4, 2.4, -.8, .7, 1),
            O("grab", 0, 1.5, -.5, .6, 2),
            O("sspecial", 2.5, 7, -.6, 1, .8),
            O("nspecial", 5, 14, -.8, 1, 1.4),
            O("dspecial", 0, 3, -1, 1.5, .25)
        },
        new Option[] {
            O("jab", 0, 2.6, -.8, 1, 2),
            O("ftilt", .5, 3, -.8, 1.4, 3),
            O("utilt", -1.5, 2, .5, 3.2, 2),
            O("dtilt", .4, 2.8, -1, .5, 2),
            O("fsmash", .8, 3.2, -.8, 1.4, 1.2),
            O("usmash", -1.6, 1.8, .7, 4, 1.5),
            O("dsmash", -2.4, 2.6, -.8, .7, 1),
            O("grab", 0, 1.5, -.5, .6, 2),
            O("sspecial", 2.5, 6.5, -.6, .8, .8),
            O("nspecial", 4, 13, -2, 4, 1.4),
            O("dspecial", 1.4, 6, -1, 4, .7)
        },
        new Option[] {
            O("jab", 0, 2.1, -.8, 1.2, 2),
            O("ftilt", .9, 3, -.8, 1.4, 3),
            O("utilt", -1.1, 1.4, .8, 3.8, 2.4),
            O("dtilt", .8, 3.7, -1, .6, 2),
            O("fsmash", 1, 4.1, -.8, 1.2, 1.5),
            O("usmash", -1.3, 1.4, .9, 4.4, 1.8),
            O("dsmash", -3.1, 3.1, -.8, .8, 1.4),
            O("grab", 0, 1.5, -.5, .6, 2),
            O("sspecial", 3, 11, -1, 1.2, 2.2),
            O("nspecial", 3.6, 15, -4, 6, 2.6),
            O("dspecial", 2.6, 6.6, -2.5, 3.5, 1.1)
        },
        new Option[] {
            O("jab", 0, 2.7, -.8, 1.2, 1.6),
            O("ftilt", .6, 3.1, -.8, 1.4, 3),
            O("utilt", -1.4, 2.2, .6, 3.6, 2.2),
            O("dtilt", .5, 3, -1, .5, 2),
            O("fsmash", 1.6, 5.2, -.8, 1.2, 1.4),
            O("usmash", -2, 2.6, .5, 4.4, 1.6),
            O("dsmash", -3.3, 3.3, -.8, .8, 1.2),
            O("grab", 0, 1.5, -.5, .6, 2),
            O("sspecial", 2.5, 11, -.8, 1.4, 1.8),
            O("nspecial", 3.5, 9.5, -2, 5, 2.2),
            O("dspecial", 1.4, 8, -.8, 1.4, 1)
        },
        new Option[] {
            O("jab", .4, 3.6, -.8, 1.2, 2),
            O("ftilt", 1.4, 4.4, -.8, 1.4, 3),
            O("utilt", -1, 2.8, .8, 4, 2.2),
            O("dtilt", .4, 2.4, -1, .6, 2),
            O("fsmash", 2, 5.4, -.8, 1.4, 1.4),
            O("usmash", -.2, 1.9, 1, 5, 1.5),
            O("dsmash", -3.4, 3.4, -.8, 1, 1.2),
            O("grab", 0, 2, -.5, .6, 2),
            O("sspecial", 3, 13, -.8, 1.4, 2),
            O("nspecial", 2.2, 5.6, -.8, 1.4, .5),
            O("dspecial", -4, 4, -.8, .6, .6)
        },
        new Option[] {
            O("jab", 0, 2.3, -.8, 1.2, 2),
            O("ftilt", .6, 2.9, -.8, 1.4, 3),
            O("utilt", -1.1, 1.4, .8, 3.8, 2.4),
            O("dtilt", .5, 2.8, -1, .5, 2),
            O("fsmash", 1, 3.5, -.8, 1.4, 1.7),
            O("usmash", -1.4, 1.6, .9, 4.6, 2.2),
            O("dsmash", -3, 3, -.8, .9, 1.4),
            O("grab", 0, 1.5, -.5, .6, 2),
            O("sspecial", 5, 13, -2, 4, 1.8),
            O("nspecial", 4, 15, -3, 4, 2.2),
            O("dspecial", 0, 3, -1, 1.5, .3)
        },
    };
    /** 追憶の近衛。武器ごとに間合いが違う。 */
    static final Option[][] ARMS = {
        armed(0, 2.7, 3, 3.3, 3.5, .4, 2.7),
        armed(0, 2.6, 2.8, 3.5, 3.6, .4, 2.7),
        armed(0, 2.9, 3.1, 3.5, 3.8, 1.4, 4.6),
        armed(0, 3.5, 3.5, 4.6, 4.4, 1.3, 5),
        armed(0, 2.7, 3.1, 2.9, 3.9, 1.4, 4.6)
    };

    private static Option[] armed(
            double near, double jab, double tilt, double smash, double combo, double from, double to) {
        return new Option[] {
            O("jab", near, jab, -.8, 1.2, 2),
            O("ftilt", .4, tilt, -.8, 1.4, 2.6),
            O("utilt", -1.3, 1.8, .5, 3.2, 2),
            O("dtilt", .3, jab, -1, .5, 1.8),
            O("fsmash", .8, smash, -.8, 1.3, 1.3),
            O("usmash", -1.6, 1.8, .7, 4, 1.5),
            O("dsmash", -2.5, 2.5, -.8, .7, 1),
            O("grab", 0, 1.5, -.5, .6, 2),
            O("sspecial", .5, combo, -.6, .9, 3),
            O("nspecial", from, to, -.6, 1.2, 1.4), // 払い切りか、近づかれるまでの溜め
            O("dspecial", 6, 20, -6, 8, .5)
        };
    }

    static final Option[] A = {
        O("nair", -1.6, 2.2, -1.3, 1.8, 2),
        O("fair", .4, 3, -1, 1.2, 3),
        O("bair", -3, -.4, -.9, 1.2, 3),
        O("uair", -1.2, 1.4, .8, 3.8, 3),
        O("dair", -.5, 1, -3.6, -.6, 1)
    };

    record Cmd(int x, int y, int b) {}

    static final Map<String, Cmd> CMD =
            Map.ofEntries(
                    Map.entry("jab", new Cmd(0, 0, Input.ATTACK)),
                    Map.entry("ftilt", new Cmd(1, 0, Input.ATTACK)),
                    Map.entry("utilt", new Cmd(0, 1, Input.ATTACK)),
                    Map.entry("dtilt", new Cmd(0, -1, Input.ATTACK)),
                    Map.entry("fsmash", new Cmd(1, 0, Input.SMASH)),
                    Map.entry("usmash", new Cmd(0, 1, Input.SMASH)),
                    Map.entry("dsmash", new Cmd(0, -1, Input.SMASH)),
                    Map.entry("grab", new Cmd(1, 0, Input.GRAB)),
                    Map.entry("nspecial", new Cmd(0, 0, Input.SPECIAL)),
                    Map.entry("sspecial", new Cmd(1, 0, Input.SPECIAL)),
                    Map.entry("dspecial", new Cmd(0, -1, Input.SPECIAL)),
                    Map.entry("nair", new Cmd(0, 0, Input.ATTACK)),
                    Map.entry("fair", new Cmd(1, 0, Input.ATTACK)),
                    Map.entry("bair", new Cmd(-1, 0, Input.ATTACK)),
                    Map.entry("uair", new Cmd(0, 1, Input.ATTACK)),
                    Map.entry("dair", new Cmd(0, -1, Input.ATTACK)));

    static final class Press {
        double x, y;
        int b, t;

        Press x(double v) {
            this.x = v;
            return this;
        }

        Press y(double v) {
            this.y = v;
            return this;
        }

        Press b(int v) {
            this.b = v;
            return this;
        }

        Press t(int v) {
            this.t = v;
            return this;
        }
    }

    record Seen(double x, double y, double vx, double vy, State st, Move mv, int sf, int inv) {}

    final double sk;
    int cd = 40, n, jcd, guard;
    double gap = 3;
    final Queue<Seen> q = new ArrayDeque<Seen>();
    Press press;
    String seen;

    public Cpu(int level) {
        sk = (level - 1) / 8.0;
    }

    void act(String id, Fighter me, double opx) {
        var c = CMD.get(id);
        double d = opx - me.x;
        int f =
                me.ground != null || c.b == Input.SPECIAL
                        ? Calc.sgn(d != 0 ? d : me.face)
                        : me.face;
        press = new Press().x(c.x * f).y(c.y).b(c.b).t(2);
    }

    public Input think(Duel g, Fighter me) {
        var i = new Input();
        var op0 = g.other(me);
        n++;
        if (jcd > 0) jcd--;
        if (cd > 0) cd--;
        q.add(
                new Seen(
                        op0.x,
                        op0.y,
                        op0.vx + op0.kx,
                        op0.vy + op0.ky,
                        op0.state,
                        op0.move,
                        op0.sf,
                        op0.inv));
        int delay = (int) Math.floor(20 - 16 * sk + .5);
        while (q.size() > delay + 1) q.remove();
        var op = q.peek();
        if (press != null) {
            i.x = press.x;
            i.y = press.y;
            i.k[press.b] = true;
            if (--press.t <= 0) press = null;
            return i;
        } // 決めた入力を数フレーム保つ
        if (guard > 0) {
            guard--;
            i.k[Input.SHIELD] = true;
            if (guard == 1 && R() < .3 * sk && Math.abs(op.x - me.x) < 1.6) act("grab", me, op.x);
            return i;
        }
        State S = me.state;
        final double H = Stage.HALF;
        double dx = op.x - me.x, adx = Math.abs(dx), dy = op.y - me.y;
        int home = -Calc.sgn(me.x);

        if (S == State.HOLD) {
            if (me.sf > 14) {
                double edge = me.x * me.face;
                if (op0.dmg > 95 && edge < -3) i.x = -me.face;
                else if (edge > 0) i.x = me.face;
                else if (R() < .5) i.y = R() < .5 ? 1 : -1;
                else i.x = me.face;
            }
            return i;
        }
        if (S == State.HELD || S == State.BREAK) {
            i.k[Input.ATTACK] = R() < .1 + .2 * sk;
            return i;
        }
        if (S == State.RESPAWN) {
            if (me.sf > 60) i.x = Calc.sgn(dx != 0 ? dx : 1);
            return i;
        }
        if (S == State.DOWN) {
            if (me.sf > 26 + 20 * (1 - sk) && R() < .1) {
                i.x = R() < .5 ? home : 0;
                i.y = i.x != 0 ? 0 : 1;
            }
            return i;
        }
        if (S == State.HIT) {
            i.x = home;
            i.y = Math.abs(me.kx) > me.ky ? .8 : 0;
            if (me.tumble && me.vy + me.ky < 0 && me.y < 1.6 && R() < sk * .12)
                i.k[Input.SHIELD] = true;
            return i;
        }
        if (S == State.LEDGE) {
            if (me.sf > 14 && R() < .03 + .06 * sk) {
                double r = R();
                if (r < .45) i.y = 1;
                else if (r < .75) i.k[Input.JUMP] = true;
                else i.k[Input.ATTACK] = true;
            }
            return i;
        }
        if (Math.abs(me.x) > H - .1 && me.ground == null && me.y < 6) { // 復帰
            i.x = home;
            double far = Math.abs(me.x) - H;
            boolean fall = me.vy + me.ky < .02;
            if (me.chr == 5
                    && fall
                    && (S == State.AIR || S == State.HELPLESS)
                    && me.canTether()
                    && R() < .15 + .5 * sk) {
                i.k[Input.GRAB] = true;
                return i;
            } // 糸で崖をつかむ
            if (S == State.ATTACK && me.move.aim != null) {
                double up = Math.max(1, 1.2 - me.y), l = Calc.hypot(far + .6, up);
                i.x = home * (far < .4 && me.y < -2 ? 0 : (far + .6) / l);
                i.y = up / l;
                return i;
            } // 縁の少し上へ向ける
            if (S == State.ATTACK && me.move.rush > 0) {
                i.y = me.y < .5 ? 1 : 0;
                return i;
            }
            if (S == State.ATTACK && me.move.up) {
                i.y = 1;
                if (far < .4 && me.y < -2) i.x = 0;
                return i;
            }
            if (me.c.hover > 0
                    && me.floatT > 0
                    && (S == State.FLOAT
                            || (S == State.HELPLESS || S == State.AIR && me.jumps == 0)
                                    && me.vy < 0)
                    && me.y < 1.2
                    && me.y > -2.6
                    && far > .2) {
                i.k[Input.JUMP] = true;
                if (S != State.AIR || far < me.floatT * .08) return i;
            } // 玉座で戻る
            if (S == State.HELPLESS) {
                if (far < 1 && far > 0 && me.y > -2.6 && me.y < 0) i.x = home * .3;
                return i;
            }
            if (S != State.AIR || !fall) return i;
            if (me.jumps > 0 && (me.y < .3 || far > 6)) {
                if (jcd == 0) {
                    i.k[Input.JUMP] = true;
                    jcd = 16;
                }
            } else if (me.chr == 5 && far > 3 && me.y > -1.2 && me.y < 5 && !me.glided)
                press = new Press().x(home).y(0).b(Input.SPECIAL).t(36); // 糸を渡って戻る
            else if ((me.chr < 2 && far > 4.5 && me.y > 0 && me.y < 5
                            || me.chr == 4 && far > 1.2 && me.y > -1.6 && me.y < 2.5)
                    && !me.sideUsed) act("sspecial", me, 0);
            else if (me.y < -1.4 - 1.6 * sk || (far > 5.5 && me.y < 1)) {
                press = new Press().x(far > .8 ? home : 0).y(1).b(Input.SPECIAL).t(3);
                if (me.chr == 1 && me.y < -3 && far < 3) press.x = home * .35;
            }
            return i;
        }
        if (S == State.ATTACK && me.move.chargeMax > 0 && me.sf <= me.move.chargeF + 1) { // 溜め
            boolean want = op.st == State.BREAK || !(adx < 4.2 && dy < 2);
            if (want && me.charge < 40)
                i.k[me.move.special ? Input.SPECIAL : Input.SMASH] =
                        me.chr != 5 || !me.move.special || adx > 5.5 && g.t / 240 % 3 == 0;
            return i;
        }
        if (S == State.ATTACK && me.move.loop != null) {
            i.k[Input.SPECIAL] =
                    adx < 4.6 && dy < 1.4 && me.charge < 1 + 3 * sk && op.st != State.SHIELD;
            return i;
        } // 踏み鳴らし続けるか
        if (S == State.ATTACK && me.move.rush > 0) {
            if (dx * me.face < -1.5) i.x = -me.face;
            else i.y = me.ground == null ? Calc.clamp(dy, -1, 1) : 0;
            return i;
        }
        if (S == State.ATTACK && me.move.turn > 0 && me.sf <= me.move.turn) {
            if (Calc.sgn(dx) != me.face && adx > .5) i.x = Calc.sgn(dx);
            return i;
        } // 投げる前なら振り向く
        if (S == State.ATTACK && me.move.chain != null) { // 連撃。当たっているか、まだ届くなら出し切る
            i.k[Input.SPECIAL] = me.sf > 5 && n % 4 == 0 && op0.state != State.SHIELD && (op0.state == State.HIT || adx < 3.2);
            return i;
        }
        if (S == State.ATTACK && me.move.next != null && me.sf > 7 && adx < 3.4) {
            i.k[Input.ATTACK] = n % 5 == 0;
            return i;
        }
        if (!(S == State.IDLE
                || S == State.WALK
                || S == State.RUN
                || S == State.CROUCH
                || S == State.AIR
                || S == State.LAND
                || S == State.SHIELD)) return i;

        if (op.st == State.DEAD || op.st == State.RESPAWN || op.inv > 25) { // 相手が無敵のあいだは中央寄りで距離を取る
            double t = op.inv > 25 && adx < 4 ? me.x - Calc.sgn(dx) * 3 : 0,
                    x = Math.max(-7, Math.min(7, t));
            if (Math.abs(x - me.x) > .8) i.x = Calc.sgn(x - me.x) * (op.st == State.DEAD ? .6 : 1);
            return i;
        }
        // 防御
        boolean
                threat =
                        op.st == State.ATTACK
                                && op.mv != null
                                && op.mv.hits.length > 0
                                && op.sf < op.mv.hits[op.mv.hits.length - 1].b
                                && adx < 4.4
                                && Math.abs(dy) < 2.6,
                shot = false;
        for (var p : g.proj)
            if (p.o != me
                    && !"wall".equals(p.kind)
                    && p.delay == 0
                    && Math.abs(p.x - me.x) < 2.6
                    && Math.abs(p.y - me.y - 1) < 1.8) {
                shot = true;
                break;
            }
        if (threat || shot) {
            String key = (op.mv == null ? "" : op.mv.id) + ":" + g.proj.size();
            if (!key.equals(seen)) {
                seen = key;
                if (R() < .1 + .62 * sk) {
                    if (me.ground != null) {
                        double r = R();
                        if (me.chr == 5 && r > .3 && r < .3 + .25 * sk) act("dspecial", me, op.x);
                        else if (r < .62 && me.shield > 16) guard = (int) (14 + R() * 12);
                        else if (r < .8) i.k[Input.JUMP] = true;
                        else
                            press =
                                    new Press()
                                            .x(Math.abs(me.x) > H - 2 ? home : -Calc.sgn(dx))
                                            .y(0)
                                            .b(Input.SHIELD)
                                            .t((int) (3 + R() * 10));
                    } else if (R() < .5) i.k[Input.SHIELD] = true;
                    return i;
                }
            }
        }
        if (!threat) seen = null;

        // 攻撃
        if (cd <= 0) {
            double lead = 5 + 4 * sk,
                    fx = (dx + op.vx * lead) * me.face,
                    y = dy + op.vy * lead * .6;
            var list = new ArrayList<Option>();
            for (var m :
                    me.ground == null
                            ? A
                            : me.chr == FighterType.ATTENDANT ? ARMS[me.arm.ordinal()] : G[me.chr]) {
                // 近衛の持ち替えは、離れているときにたまに。そのあいだは無防備になる
                if ("dspecial".equals(m.id) && me.chr == FighterType.ATTENDANT && g.t / 60 % 12 != 5 + me.idx) continue;
                double f =
                        me.ground != null
                                        && !("utilt".equals(m.id)
                                                || "usmash".equals(m.id)
                                                || "dsmash".equals(m.id))
                                ? Math.abs(fx)
                                : fx;
                if (!(f >= m.x0 && f <= m.x1 && y >= m.y0 && y <= m.y1)) continue;
                double wt =
                        m.w
                                * (m.id.endsWith("smash") ? (op0.dmg > 70 ? 2.2 : .5) : 1)
                                * (op.st == State.SHIELD && "grab".equals(m.id) ? 5 : 1);
                if (me.chr == 5) {
                    int k = Calc.count(g.silk, s -> s.o == me && s.lit == 0);
                    if ("sspecial".equals(m.id)) wt *= k < 2 ? 2 : k < 4 ? .3 : .05;
                    else if ("nspecial".equals(m.id)) wt *= k > 0 ? 1.6 : .45;
                }
                list.add(new Option(m.id(), m.x0(), m.x1(), m.y0(), m.y1(), wt));
            }
            if (list.size() > 0 && R() < .25 + .6 * sk) {
                double s = 0;
                for (var o : list) s += o.w;
                s *= R();
                String id = list.get(list.size() - 1).id();
                for (var o : list)
                    if ((s -= o.w) <= 0) {
                        id = o.id;
                        break;
                    }
                act(id, me, op.x);
                if (me.chr == 5
                        && "sspecial".equals(id)
                        && Math.abs(me.x + press.x * 12) < H
                        && R() < .3) press.t = 36;
                cd = (int) (6 + R() * (46 - 38 * sk));
                gap = 1.4 + R() * 2.6;
                return i;
            }
            if (list.size() > 0) cd = (int) (8 + R() * 14);
        }
        // 移動
        if (me.ground == null) {
            i.x =
                    Math.abs(me.x) > H - 1.5 && Math.abs(op.x) > H
                            ? home
                            : adx > .7 ? Calc.sgn(dx) : 0;
            if (dy > 2.2 && me.jumps > 0 && me.vy < .05 && jcd == 0 && R() < .08 + .1 * sk) {
                i.k[Input.JUMP] = true;
                jcd = 24;
            }
            if (Math.abs(me.x + me.vx * 14) > H && i.x * me.x > 0) i.x = home;
            return i;
        }
        double
                tx =
                        Math.abs(op.x) > H
                                ? Calc.sgn(op.x) * (H - 1.4)
                                : op.x - Calc.sgn(dx != 0 ? dx : 1) * gap,
                dd = tx - me.x;
        if (Math.abs(dd) > .5) i.x = Calc.sgn(dd) * (Math.abs(dd) > 1.5 ? 1 : .6);
        else if (Calc.sign(dx) != me.face && adx > .3) i.x = Calc.sgn(dx) * .3;
        if (n % 50 == 0) {
            gap = R() < .25 + .4 * sk ? 1.2 + R() * 1.4 : 2.6 + R() * 2.4;
            if (me.chr >= 2 && me.chr <= 4) gap += gap > 2.6 ? 2.4 : .4;
        }
        if (me.ground != Stage.MAIN && dy < -1.5 && R() < .1) {
            i.y = -1;
            i.x = 0;
        } else if (((dy > 1.7 && adx < 4.5) || R() < .004 + .006 * sk) && jcd == 0) {
            i.k[Input.JUMP] = true;
            jcd = 30;
        }
        return i;
    }
}
