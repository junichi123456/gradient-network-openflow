package jp.mcserver.core.arena;

import java.util.*;
import java.util.function.*;

/** 対戦1試合。1秒60コマの固定ステップで進み、起きたことは {@link #ev} に積む。 */
public final class Duel {
    private enum Hitr {
        HIT,
        SHIELD,
        COUNTER
    }

    public static final double LAUNCH = .0044, DECAY = .0078;
    public int stocks, time, t;
    public List<Ev> ev = new ArrayList<Ev>();
    public List<Proj> proj = new ArrayList<Proj>();
    public boolean over, free;
    public Fighter winner;
    public String why;
    public Fighter[] f;

    public Duel(int c0, int c1) {
        this(c0, c1, 3, 300);
    }

    public Duel(int c0, int c1, int stk, int sec) {
        stocks = stk;
        time = sec * 60;
        f = new Fighter[] {new Fighter(this, 0, c0), new Fighter(this, 1, c1)};
    }

    public Fighter other(Fighter a) {
        return f[1 - a.idx];
    }

    public void spawn(Fighter o, String kind) {
        if (o.chr == 5 && weave(o, kind)) return;
        var v = other(o);
        int f = o.face;
        if ("javelin".equals(kind)) {
            double c = o.charge / 45.0;
            proj.add(
                    new Proj()
                            .o(o)
                            .kind(kind)
                            .x(o.x + f * 1.5)
                            .y(o.y + 1.6)
                            .vx(f * (.33 + .17 * c))
                            .vy(-.004)
                            .len(1.6)
                            .r(.2 + c * .1)
                            .d(6 + 9 * c)
                            .ang(42)
                            .bkb(28)
                            .kbg(48 + 26 * c)
                            .life(75)
                            .pow(c));
        } else if ("phantom".equals(kind))
            for (int n = 0; n < 3; n++)
                proj.add(
                        new Proj()
                                .o(o)
                                .kind(kind)
                                .x(o.x - f * (.7 - n * .55))
                                .y(o.y + 2.35 + (n == 1 ? .5 : .1))
                                .aim(true)
                                .delay(16 + n * 7)
                                .spd(.38)
                                .face(f)
                                .a(f > 0 ? 0 : Math.PI)
                                .d(2.6)
                                .ang(60)
                                .bkb(16)
                                .kbg(28)
                                .life(58)
                                .len(1.15));
        else if ("rain".equals(kind))
            for (int n = 0; n < 5; n++)
                proj.add(
                        new Proj()
                                .o(o)
                                .kind(kind)
                                .x(o.x + f * (1.5 + n * 1.05))
                                .y(o.y + 6.6 + (n % 2) * .5)
                                .vy(-.44)
                                .a(-Math.PI / 2)
                                .delay(6 + n * 5)
                                .d(4.5)
                                .ang(78)
                                .bkb(34)
                                .kbg(42)
                                .life(60)
                                .len(1.4)
                                .r(.28));
        else if ("soul".equals(kind)) { // 魂弾: 歩くより少し遅く、ゆるく追う
            int have = Calc.count(proj, p -> p.o == o && "soul".equals(p.kind));
            for (int i = 0; i < proj.size() && have > 2; i++)
                if (proj.get(i).o == o && "soul".equals(proj.get(i).kind)) {
                    proj.get(i).life = 0;
                    have--;
                }
            for (int n = 0; n < 2; n++) {
                double a = f > 0 ? .25 - n * .5 : Math.PI - .25 + n * .5;
                proj.add(
                        new Proj()
                                .o(o)
                                .kind(kind)
                                .x(o.x + f * 1.0)
                                .y(o.y + 1.75)
                                .vx(Math.cos(a) * .105)
                                .vy(Math.sin(a) * .105)
                                .delay(2 + n * 7)
                                .turn(.03)
                                .maxV(.105)
                                .d(4)
                                .ang(62)
                                .bkb(26)
                                .kbg(34)
                                .life(150)
                                .len(.3)
                                .r(.24)
                                .swat(true));
            }
        } else if ("bier".equals(kind))
            for (int n = 0; n < 6; n++)
                proj.add(
                        new Proj()
                                .o(o)
                                .kind(kind)
                                .x(o.x + f * .9)
                                .y(o.y + 1.35 + (n % 3 - 1) * .3)
                                .vx(f * .06)
                                .delay(1 + n * 3)
                                .acc(1.09)
                                .maxV(.52)
                                .d(n == 5 ? 5 : 2)
                                .ang(n == 5 ? 42 : 50)
                                .bkb(n == 5 ? 40 : 10)
                                .kbg(n == 5 ? 70 : 8)
                                .life(62)
                                .len(.7)
                                .r(.2));
        else if ("volley".equals(kind))
            for (int n = 0; n < 7; n++)
                proj.add(
                        new Proj()
                                .o(o)
                                .kind("arrow")
                                .x(o.x + f * (1.2 + n * .95))
                                .y(o.y + 7.6 + n % 2 * .5)
                                .vx(f * .15)
                                .vy(-.42)
                                .delay(6 + n * 4)
                                .d(3)
                                .ang(72)
                                .bkb(24)
                                .kbg(34)
                                .life(60)
                                .len(1.2)
                                .r(.22));
        else if ("horse".equals(kind))
            proj.add(
                    new Proj()
                            .o(o)
                            .kind(kind)
                            .x(o.x - f * 1.4)
                            .y(o.y + 1.05)
                            .baseY(o.y)
                            .vx(f * .3)
                            .delay(12)
                            .d(12)
                            .ang(46)
                            .bkb(48)
                            .kbg(72)
                            .life(48)
                            .len(1.5)
                            .r(.75)
                            .through(true)
                            .big(true));
        else if ("wall".equals(kind)) {
            for (int i = 0; i < proj.size(); i++)
                if (proj.get(i).o == o && "wall".equals(proj.get(i).kind))
                    proj.get(i).life = Math.min(proj.get(i).life, 1);
            double wx = o.x + f * 2.1, fy = Double.NaN;
            if (o.y > -.01 && Math.abs(wx) < Stage.HALF - .2) fy = 0;
            for (var q : Stage.PLATS)
                if (Math.abs(wx - q.x) < q.w && q.y <= o.y + .1 && !(fy > q.y)) fy = q.y;
            boolean air = Double.isNaN(fy) || o.y - fy > 3;
            proj.add(
                    new Proj()
                            .o(o)
                            .kind(kind)
                            .x(wx)
                            .y(air ? o.y : fy)
                            .baseY(air ? o.y : fy)
                            .d(8)
                            .ang(78)
                            .bkb(46)
                            .kbg(52)
                            .life(air ? 30 : 260)
                            .hp(16)
                            .face(f));
        }
        ev.add(new Ev().t("spawn").kind(kind).f(o).x(o.x).y(o.y));
    }

    void stepProj() {
        for (var p : proj) {
            p.age++;
            var v = other(p.o);
            if (p.delay > 0) {
                p.delay--;
                if (p.delay == 0 && p.aim) { // 正面 ±40° の範囲で相手へ向く
                    double dy = v.y + 1.1 - p.y,
                            dx = (v.x - p.x) * p.face,
                            a0 = dx > .5 ? Calc.clamp(Math.atan2(dy, dx), -.75, .7) : -.12;
                    p.vx = Math.cos(a0) * p.spd * p.face;
                    p.vy = Math.sin(a0) * p.spd;
                    p.a = Math.atan2(p.vy, p.vx);
                    ev.add(new Ev().t("fire").x(p.x).y(p.y).f(p.o));
                }
                continue;
            }
            if ("wall".equals(p.kind)) {
                stepWall(p, v);
                continue;
            }
            if (p.turn > 0) {
                double c0 = Math.atan2(p.vy, p.vx), w = Math.atan2(v.y + 1.1 - p.y, v.x - p.x) - c0;
                w -= Math.PI * 2 * Math.floor((w + Math.PI) / (Math.PI * 2));
                if (v.state != State.DEAD && v.state != State.RESPAWN)
                    c0 += Calc.clamp(w, -p.turn, p.turn);
                p.vx = Math.cos(c0) * p.maxV;
                p.vy = Math.sin(c0) * p.maxV;
            }
            if (p.acc > 0) p.vx = Calc.clamp(p.vx * p.acc, -p.maxV, p.maxV);
            if (p.swat && swung(v, p.x, p.y)) {
                p.life = 0;
                ev.add(new Ev().t("swat").x(p.x).y(p.y).p(p).f(v));
                continue;
            }
            p.x += p.vx;
            p.y += p.vy;
            p.life--;
            double a = p.angle(), h = p.len / 2;
            Pt A = new Pt(p.x - Math.cos(a) * h, p.y - Math.sin(a) * h),
                    Bq = new Pt(p.x + Math.cos(a) * h, p.y + Math.sin(a) * h);
            if (!p.hit && canHit(v) && !(v.safeT > 0 && p.o.chr == 5)) {
                Pt q = new Pt();
                double d = body(A, Bq, v, 1.8, q);
                if (d < p.r + .42
                        && (p.silk == null || p.silk.grp == null || p.silk.grp[0]++ < DAY_HITS)) {
                    p.hit = true;
                    var r =
                            touch(
                                    p.o,
                                    v,
                                    new Blow().d(p.d).ang(p.ang).bkb(p.bkb).kbg(p.kbg).big(p.big),
                                    q,
                                    Calc.sgn(p.vx != 0 ? p.vx : v.x - p.o.x),
                                    1);
                    if (r != Hitr.COUNTER && !p.through || "loose".equals(v.moveId())) p.life = 0;
                }
            }
            if ("horse".equals(p.kind)
                    && p.baseY > -.5
                    && p.baseY < .5
                    && Math.abs(p.x) > Stage.HALF + .3) p.life = 0;
            if (Bq.y <= 0
                    && A.y > -1
                    && Math.abs(Bq.x) < Stage.HALF
                    && p.vy < 0
                    && p.silk == null) {
                p.life = 0;
                ev.add(new Ev().t("stick").x(Bq.x).y(0).p(p));
            }
            if (Math.abs(p.x) > Stage.BLAST_X + 3 || p.y < Stage.BLAST_BOT - 2.5) p.life = 0;
        }
        proj.removeIf(p -> p.life <= 0);
    }

    /* 相手の武器の攻撃が、その場所に届いているか（魂弾と城壁は攻撃で消せる） */
    static boolean swung(Fighter v, double x, double y) {
        if (v.state != State.ATTACK || v.hitlag > 0) return false;
        for (var h : v.move.hits)
            if (v.sf >= h.a && v.sf <= h.b && !h.pull) {
                double dx = (x - v.x) * v.face,
                        m = h.t == 'b' ? h.x1 : h.t == 'c' ? h.x + h.r + .3 : v.length() + .7;
                if (dx > (h.both || h.ang > 100 ? -m : -.4)
                        && dx < m
                        && Math.abs(y - v.y - 1.3) < 1.7) return true;
            }
        return false;
    }

    void stepWall(Proj p, Fighter v) { // 城壁: せり上がりで打ち上げ、立っている間は相手と飛び道具を止める。攻撃を当てると崩れる
        p.life--;
        if (p.age <= 9
                && !p.hit
                && canHit(v)
                && Math.abs(v.x - p.x) < 1.05
                && v.y - p.y > -.6
                && v.y - p.y < 2.6) {
            p.hit = true;
            touch(
                    p.o,
                    v,
                    new Blow().d(p.d).ang(p.ang).bkb(p.bkb).kbg(p.kbg).big(true),
                    new Pt(v.x, v.y + 1),
                    p.face,
                    1);
        }
        if (p.age < 8) return;
        for (var q : proj)
            if (q.o != p.o
                    && !"wall".equals(q.kind)
                    && q.delay == 0
                    && !q.big
                    && Math.abs(q.x - p.x) < .75
                    && q.y > p.y - .2
                    && q.y < p.y + 2.6) {
                q.life = 0;
                p.hp -= q.d;
                ev.add(new Ev().t("wallhit").x(q.x).y(q.y).p(p).f(v));
            }
        if (swung(v, p.x, p.y + 1.2)) {
            if (!p.aim) {
                p.aim = true;
                double d = 0;
                for (var h : v.move.hits) d = Math.max(d, h.d);
                p.hp -= d;
                ev.add(new Ev().t("wallhit").x(p.x).y(p.y + 1.3).p(p).f(v));
            }
        } else p.aim = false;
        if (p.hp <= 0) {
            p.life = 0;
            return;
        }
        boolean solid =
                !(v.state == State.DEAD
                        || v.state == State.HELD
                        || v.state == State.RESPAWN
                        || v.state == State.LEDGE
                        || v.state == State.CLIMB);
        double dx = v.x - p.x;
        if (solid && Math.abs(dx) < .85 && v.y < p.y + 2.3 && v.y > p.y - 1.6) {
            int s = Calc.sgn(v.px - p.x != 0 ? v.px - p.x : -p.face);
            if (Math.abs(v.kx) > .3) {
                p.life = 0;
                return;
            }
            v.x = p.x + s * .85;
            if (v.vx * s < 0) v.vx = 0;
            if (v.kx * s < 0) v.kx *= -.4;
        }
    }

    static double ptSeg(Pt p, Pt u, Pt v, Pt q) {
        double x = v.x - u.x,
                y = v.y - u.y,
                l = x * x + y * y,
                t = l != 0 ? Calc.clamp(((p.x - u.x) * x + (p.y - u.y) * y) / l, 0, 1) : 0;
        q.x = u.x + x * t;
        q.y = u.y + y * t;
        return Calc.hypot(p.x - q.x, p.y - q.y);
    }

    static double cross(Pt o, Pt p, Pt q) {
        return (p.x - o.x) * (q.y - o.y) - (p.y - o.y) * (q.x - o.x);
    }

    static double segDist(Pt a, Pt b, Pt c, Pt d, Pt q) { // 線分同士の距離と最近点
        if (cross(a, b, c) * cross(a, b, d) < 0 && cross(c, d, a) * cross(c, d, b) < 0) {
            double t = cross(c, d, a) / (cross(c, d, a) - cross(c, d, b));
            q.x = a.x + (b.x - a.x) * t;
            q.y = a.y + (b.y - a.y) * t;
            return 0;
        }
        Pt w = new Pt();
        double best = ptSeg(a, c, d, q), e = ptSeg(b, c, d, w);
        if (e < best) {
            best = e;
            q.set(w);
        }
        e = ptSeg(c, a, b, w);
        if (e < best) {
            best = e;
            q.set(w);
        }
        e = ptSeg(d, a, b, w);
        if (e < best) {
            best = e;
            q.set(w);
        }
        return best;
    }

    /* 体までの距離。人の体は縦の線、馬の体は上半身の線と胴の線 */
    static double body(Pt a, Pt b, Fighter v, double top, Pt q) {
        if (v.c.fwd == 0) return segDist(a, b, new Pt(v.x, v.y + .4), new Pt(v.x, v.y + top), q);
        double fx = v.x + v.face * v.c.fwd, by = v.y + (v.state == State.DOWN ? .5 : 1.05);
        Pt w = new Pt();
        double
                d =
                        segDist(
                                a,
                                b,
                                new Pt(fx, v.y + .4),
                                new Pt(fx, v.y + top + (top < 1 ? .3 : .6)),
                                q),
                e = segDist(a, b, new Pt(fx, by), new Pt(v.x - v.face * 1.05, by), w);
        if (e < d) {
            d = e;
            q.set(w);
        }
        return d;
    }

    static boolean canHit(Fighter v) {
        State s = v.state;
        return !(s == State.DEAD
                        || s == State.HELD
                        || s == State.RESPAWN
                        || s == State.WIN
                        || s == State.LOSE)
                && !v.dodging();
    }

    /* 当たった相手がガード・カウンター中かを見て処理する */
    Hitr touch(Fighter a, Fighter v, Blow h, Pt pt, int dir, double mul) {
        if (caught(a, v)) return Hitr.COUNTER;
        var m = v.move;
        double d = h.d * mul;
        if (v.state == State.ATTACK
                && m.counter != null
                && v.sf >= m.counter[0]
                && v.sf <= m.counter[1]) {
            v.face = Calc.sgn(a.x - v.x);
            v.start("counter");
            v.ctr = Calc.clamp(d * 1.25, 10, 34);
            v.inv = 14;
            v.hitlag = 14;
            if (h.body) a.hitlag = 22;
            ev.add(new Ev().t("counter").f(v).x(v.x).y(v.y + 1.3));
            return Hitr.COUNTER;
        }
        if (v.state == State.SHIELD || v.state == State.SHSTUN) {
            boolean perfect = v.state == State.SHIELD && v.sf <= 4;
            if (!perfect) v.shield -= d * 1.15;
            int lag = (int) Math.floor(Math.min(12, d * .45 + 4));
            if (h.body) a.hitlag = lag;
            v.hitlag = lag;
            if (v.shield <= 0) {
                v.shieldBreak();
                return Hitr.SHIELD;
            }
            v.enter(State.SHSTUN);
            v.stun = perfect ? 3 : (int) Math.floor(d * .75 + 3);
            v.vx = dir * Math.min(.22, d * .013);
            if (h.body) a.vx -= dir * .04;
            ev.add(new Ev().t("block").f(v).x(pt.x).y(pt.y).perfect(perfect));
            return Hitr.SHIELD;
        }
        hurt(a, v, h, pt, dir, mul, false);
        return Hitr.HIT;
    }

    public void hurt(Fighter a, Fighter v, Blow h, Pt pt, int dir, double mul, boolean thrown) {
        if (v.victim != null && v.victim.state == State.HELD) {
            v.victim.enter(State.AIR);
            v.victim = null;
        }
        double d = h.d * mul, p = v.dmg + d;
        v.dmg = Math.min(999, p);
        a.stat.dealt += d;
        a.stat.hits++;
        a.stat.max = Math.max(a.stat.max, d);
        var am = v.move != null ? v.move.armor : null;
        if (!thrown
                && v.state == State.ATTACK
                && am != null
                && v.sf >= am[0]
                && v.sf <= am[1]
                && d <= am[2]) {
            if (h.body) a.hitlag = 5;
            ev.add(new Ev().t("armor").f(v).a(a).x(pt.x).y(pt.y).d(d));
            return;
        } // 突進中は弱い技では止まらない
        a.combo = v.state == State.HIT && !thrown ? a.combo + 1 : 1;
        a.comboT = 90;
        double kb =
                ((p / 10 + p * d / 20) * (200 / (v.c.weight + 100)) * 1.4 + 18) * h.kbg / 100
                        + h.bkb;
        int lag = thrown ? 4 : (int) Math.floor(Math.min(h.big ? 20 : 13, d * .6 + 4));
        double co = Math.cos(h.ang * Calc.DEG);
        v.pend = new Pend().ang(h.ang).dir(dir).v(kb * LAUNCH);
        v.kdir = dir * (co < 0 ? -1 : 1);
        if (!thrown && Math.abs(h.ang) < 100) v.face = -dir;
        v.enter(State.HIT);
        v.stun = (int) Math.floor(kb * .38) + 1;
        v.tumble = kb > 82;
        if (h.hold > 0) { // 連撃のつなぎ。ふっとばさず、次が届くまで固める
            v.stun = h.hold;
            v.tumble = false;
        }
        if (a.combo == 1) a.linked = false;
        if (h.link) { // つなぎの一撃だけを繰り返して、抜けられなくなるのを防ぐ
            if (a.linked) v.stun = Math.min(v.stun, 8);
            a.linked = true;
        }
        v.slam = null;
        v.hitlag = lag;
        if (h.body) a.hitlag = lag;
        v.flip = 0;
        // このまま飛べば場外に届くか（決定打の演出に使う）
        double reach = kb * LAUNCH * (kb * LAUNCH) / (2 * DECAY), ax = Math.abs(co);
        boolean lethal =
                kb > 120
                        && (reach * ax
                                        > Stage.BLAST_X
                                                - Math.abs(v.x)
                                                + (v.x * v.kdir > 0 ? 0 : 2 * Math.abs(v.x))
                                || reach * Math.sin(h.ang * Calc.DEG) * .72
                                        > Stage.BLAST_TOP - v.y);
        ev.add(
                new Ev()
                        .t("hit")
                        .f(v)
                        .a(a)
                        .x(pt.x)
                        .y(pt.y)
                        .d(d)
                        .kb(kb)
                        .big(h.big)
                        .dir(v.kdir)
                        .ang(h.ang)
                        .lethal(lethal)
                        .last(lethal && v.stocks == 1)
                        .combo(a.combo));
    }

    void hits(Fighter a) {
        var m = a.move;
        if (a.state != State.ATTACK || a.hitlag > 0 || m.hits.length == 0) return;
        var v = other(a);
        if (!canHit(v)) return;
        double top = v.state == State.CROUCH ? 1.2 : v.state == State.DOWN ? .5 : 1.85;
        double[] sp0 = v.span(a.x, a.face);
        double lo = sp0[0], hi = sp0[1];
        Pt V0 = new Pt(v.x, v.y + .4), V1 = new Pt(v.x, v.y + top);
        double chg = m.chargeMax > 0 ? 1 + m.gain * a.charge / m.chargeMax : 1;
        double push = m.push > 0 ? 1 + m.push * a.charge / m.chargeMax : 1;
        for (var h : m.hits) {
            if (a.sf < h.a
                    || a.sf > h.b
                    || (a.hitIds >> h.g & 1) != 0
                    || h.gnd && a.ground == null
                    || h.sky && a.ground != null) continue;
            boolean ok = false;
            Pt pt = V0;
            double mul = chg;
            if (h.t == 'w') {
                // 両手の武器で当てる技は、4分の1コマごとに右・左の順で見る
                for (int n = h.hand == 2 ? 7 : 3; n >= 0; n--) {
                    Pt A = new Pt(), Bq = new Pt(), q = new Pt();
                    float[] at = Poses.eval(m, a.sf - (h.hand == 2 ? n / 2 : n) * .25);
                    if (h.hand == 1 || h.hand == 2 && n % 2 == 0)
                        Poses.secondSeg(a, at, h.s, h.e, A, Bq);
                    else Poses.weaponSeg(a, at, h.s, h.e, A, Bq);
                    double d = body(A, Bq, v, top, q);
                    if (d < h.r + .4) {
                        ok = true;
                        pt = q;
                        if (h.tip != 0 && Calc.hypot(q.x - Bq.x, q.y - Bq.y) < .6) {
                            mul *= h.tip;
                            ev.add(new Ev().t("tip").x(q.x).y(q.y));
                        }
                        break;
                    }
                }
            } else if (h.t == 'c') {
                Pt c = new Pt(a.x + h.x * a.face, a.y + h.y), q = new Pt();
                double d = body(c, c, v, top, q);
                if (d < h.r + .4) {
                    ok = true;
                    pt = new Pt((q.x + c.x) / 2, (q.y + c.y) / 2);
                }
            } else {
                if (hi > h.x0 && lo < h.x1 && V1.y - a.y > h.y0 && V0.y - a.y < h.y1) {
                    ok = true;
                    pt = new Pt(v.x, v.y + 1.1);
                }
            }
            if (!ok) continue;
            if (h.pull) { // 迎鈴: 目の前まで引き寄せる
                a.hitIds |= 1 << h.g;
                double gx = v.x - a.x,
                        gy = v.y - a.y,
                        dist = Math.max(0, Calc.hypot(gx, gy) - 1.5),
                        sp = Math.sqrt(2 * DECAY * (v.ground != null ? 1.7 : 1) * dist) / LAUNCH,
                        an = v.ground != null ? 0 : Math.atan2(-gy, Math.abs(gx)) / Calc.DEG;
                touch(
                        a,
                        v,
                        new Blow()
                                .d(h.d)
                                .ang(Calc.clamp(an, -70, 70))
                                .bkb(Math.max(20, sp))
                                .kbg(0)
                                .body(true),
                        new Pt(v.x, v.y + 1.1),
                        -Calc.sgn(gx != 0 ? gx : a.face),
                        1);
                return;
            }
            a.hitIds |= 1 << h.g;
            double sd = v.x - a.x;
            int dir = h.both ? Calc.sgn(sd != 0 ? sd : a.face) : a.face;
            touch(
                    a,
                    v,
                    new Blow()
                            .d(h.ctr ? (a.ctr != 0 ? a.ctr : 10) : h.d)
                            .ang(h.ang)
                            .bkb(h.bkb * push)
                            .kbg(h.kbg * push)
                            .big(h.big)
                            .hold(h.hold)
                            .link(h.link)
                            .body(true),
                    pt,
                    dir,
                    mul);
            return;
        }
    }

    static double wide(Fighter a, Fighter b) {
        return .8 + (a.c.fwd + b.c.fwd) * .7;
    }

    static boolean solid(Fighter f) {
        State s = f.state;
        return f.ground != null
                && !(s == State.ROLL
                        || s == State.STEP
                        || s == State.DEAD
                        || s == State.HELD
                        || s == State.HOLD
                        || s == State.THROW);
    }

    public void step(Input i0, Input i1) {
        Fighter a = f[0], b = f[1];
        a.feed(i0);
        b.feed(i1);
        t++;
        a.step();
        b.step();
        for (var q : f) if (q.state == State.HOLD || q.state == State.THROW) q.holdVictim();
        if (solid(a) && solid(b) && a.ground == b.ground && Math.abs(a.x - b.x) < wide(a, b)) {
            double dd = a.x - b.x;
            int s = Calc.sgn(dd != 0 ? dd : -1);
            double p = Math.min(.04, (wide(a, b) - Math.abs(dd)) / 2);
            a.x += s * p;
            b.x -= s * p;
        } // 押し合い
        hits(a);
        hits(b);
        stepSilk();
        stepProj();
        for (var q : f) {
            if (q.state == State.DEAD || over || q.hitlag > 0) continue;
            if (Math.abs(q.x) > Stage.BLAST_X
                    || q.y < Stage.BLAST_BOT
                    || (q.y > Stage.BLAST_TOP && q.state == State.HIT && q.ky > 0)) knockOut(q);
        }
        if (!over && !free && t >= time) {
            double d = a.stocks * 1000 - a.dmg - (b.stocks * 1000 - b.dmg);
            finish(Math.abs(d) < .5 ? null : d > 0 ? a : b, "time");
        }
    }

    void knockOut(Fighter q) {
        var o = other(q);
        if (q.state == State.HELD) o.enter(State.IDLE);
        ev.add(
                new Ev()
                        .t("ko")
                        .f(q)
                        .x(Calc.clamp(q.x, -Stage.BLAST_X, Stage.BLAST_X))
                        .y(Calc.clamp(q.y, Stage.BLAST_BOT, Stage.BLAST_TOP))
                        .side(Math.abs(q.x) > Stage.BLAST_X ? Calc.sgn(q.x) : 0)
                        .top(q.y > Stage.BLAST_TOP));
        if (!free) q.stocks--;
        q.stat.falls++;
        o.stat.kos++;
        q.victim = null;
        q.pend = null;
        q.enter(State.DEAD);
        q.dead = 70;
        q.ground = null;
        q.vx = q.vy = q.kx = q.ky = 0;
        q.dmg = 0;
        if (q.stocks <= 0) finish(o, "ko");
    }

    void finish(Fighter w, String y) {
        over = true;
        winner = w;
        why = y;
        ev.add(new Ev().t("over").w(w).why(y));
    }

    public static final int SILK_LIFE = 660,
            SILK_MAX = 6,
            STAR_GLOW = 14,
            MOON_GLOW = 22,
            BIND_TIME = 34,
            BIND_SAFE = 40,
            STAR_MAX = 3,
            DAY_GLOW = 10,
            DAY_HITS = 2,
            MOON_AT = 18;
    public static final double TWI_LEN = 11.3, Ext = 1.15, DAY_H = 7.8;
    public final List<Silk> silk = new ArrayList<Silk>();
    int sr = 20011;

    double random(double a, double b) {
        sr = sr * 1664525 + 1013904223;
        return a + (sr >>> 8) / 16777216.0 * (b - a);
    }

    void lay(Fighter o, double x0, double y0, double x1, double y1) {
        lay(o, x0, y0, x1, y1, 0);
    }

    void lay(Fighter o, double x0, double y0, double x1, double y1, int wait) {
        silk.add(new Silk().o(o).x0(x0).y0(y0).x1(x1).y1(y1).age(-wait));
        int n = Calc.count(silk, s -> s.o == o && s.run == null);
        for (int i = 0; i < silk.size() && n > SILK_MAX; i++)
            if (silk.get(i).o == o && silk.get(i).lit == 0) {
                silk.remove(i--);
                n--;
            } // 古い糸からほどける
    }

    boolean weave(Fighter o, String kind) {
        var v = other(o);
        int f = o.face;
        double x = o.x, y = o.y;
        if ("twilight".equals(kind)) o.glideX = x + f * (.7 + TWI_LEN);
        if ("twilight".equals(kind)) o.glideY = y;
        if ("twilight".equals(kind))
            for (int n = 0; n < 2; n++)
                lay(
                        o,
                        x + f * .7,
                        y + (n == 0 ? 1.15 : 3.05),
                        x + f * (.7 + TWI_LEN),
                        y + (n == 0 ? 1.15 : 3.05),
                        n * 3);
        else if ("stitch".equals(kind))
            lay(
                    o,
                    x + f * .7,
                    y + 1.25,
                    x + f * (.7 + TWI_LEN / 2 * Ext),
                    y + 1.25); // 横通常: 横必殺の1/2の15%増し
        else if (kind.startsWith("air")) { // 空中攻撃: 横必殺の1/3の15%増しを、打つ向きへ
            double l = TWI_LEN / 3 * Ext;
            char c = kind.charAt(3);
            if (c == 'N') lay(o, x - f * l / 2, y + 1.15, x + f * l / 2, y + 1.15);
            else if (c == 'F') lay(o, x + f * .5, y + 1.15, x + f * (.5 + l), y + 1.15);
            else if (c == 'B') lay(o, x - f * .5, y + 1.2, x - f * (.5 + l), y + 1.2);
            else if (c == 'U') lay(o, x + f * .1, y + 1.7, x + f * .1, y + 1.7 + l);
            else {
                double b = y + .5 - l;
                if (y >= 0 && b < 0 && Math.abs(x) < Stage.HALF) b = 0;
                lay(o, x + f * .2, b + l, x + f * .2, b);
            } // 下向きは足場に埋めない
        } else if ("night".equals(kind)) {
            boolean on =
                    v.state != State.DEAD
                            && v.state != State.RESPAWN
                            && Math.abs(v.x) < Stage.HALF + 1.5;
            lay(o, x, y - .2, x, y + 9);
            double q = on ? v.x : x + f * 4;
            lay(o, q, (on ? v.y : y) - .2, q, (on ? v.y : y) + 9, 4);
        } else if ("day".equals(kind)) {
            for (int n = 0; n < 2; n++) {
                double a = random(20, 55) * Calc.DEG * f, q = x + f * (n == 0 ? .9 : -2.2);
                lay(o, q, y, q + Math.tan(a) * DAY_H, y + DAY_H, n * 3);
            } // 手前と背後から、前へ傾く2本
            var grp = new int[1];
            for (var s : silk)
                if (s.o == o && s.lit == 0) {
                    s.lit = 1;
                    s.litT = DAY_GLOW;
                    s.grp = grp;
                } // 1回の上スマッシュの星は、同じ相手に DAY_HITS 発まで。残りはすり抜ける
            ev.add(
                    new Ev()
                            .t("silk")
                            .kind("starlit")
                            .f(o)
                            .x(x)
                            .y(y)); // 張ってすぐ、場の自分の糸すべてを星が走る（同時3つの上限とは別）
        } else if ("sun".equals(kind))
            for (int n = 0; n < 3; n++) {
                double a = random(20, 55) * Calc.DEG * (n == 1 ? -f : f),
                        q = x + f * (n == 0 ? 2.1 : n == 1 ? 5 : -2.3);
                lay(o, q - Math.tan(a) * 10 * Ext, y + 10 * Ext, q, y, n * 3);
            }
        else if ("star".equals(kind)) {
            boolean moon = o.charge >= MOON_AT;
            var a = new ArrayList<Silk>();
            for (var s : silk) if (s.o == o && s.lit == 0 && s.age >= 0) a.add(s);
            Pt c = new Pt(v.x, v.y + 1.1), q = new Pt();
            a.sort(
                    Comparator.comparingDouble(
                            s -> ptSeg(c, new Pt(s.x0, s.y0), new Pt(s.x1, s.y1), q)));
            IntUnaryOperator busy =
                    t ->
                            Calc.count(
                                    proj,
                                    p -> p.o == o && "star".equals(p.kind) && !p.hit && p.life > t);
            int wait = Calc.count(silk, s -> s.o == o && s.lit == 1 && s.run == null),
                    n = 0; // 星は同時に3つまで。走り出す時点でまだ残っている星を数える
            for (int i = 0; i < a.size() && n < (moon ? 1 : STAR_MAX); i++) {
                int g = (moon ? MOON_GLOW : STAR_GLOW) + n * 2;
                if (!moon) {
                    while (g < 34 && wait + n + busy.applyAsInt(g) >= STAR_MAX) g++;
                    if (wait + n + busy.applyAsInt(g) >= STAR_MAX) break;
                } // 空くまで少し待たせる
                a.get(i).lit = moon ? 2 : 1;
                a.get(i).litT = g;
                n++;
            } // 相手に近い糸から光る
            if (a.size() == 0) launch(o, moon, x + f * 1.2, y + 1.6, f, 0, moon ? 5.5 : 7.5, null);
            else if (n > 0)
                ev.add(new Ev().t("silk").kind(moon ? "moonlit" : "starlit").f(o).x(x).y(y));
            if (a.size() == 0) return true;
        } else return false;
        if (!"star".equals(kind)) ev.add(new Ev().t("spawn").kind(kind).f(o).x(x).y(y));
        return true;
    }

    void launch(
            Fighter o, boolean moon, double x, double y, double dx, double dy, double len, Silk s) {
        double v = moon ? .13 : .52;
        var p =
                new Proj()
                        .o(o)
                        .kind(moon ? "moon" : "star")
                        .x(x)
                        .y(y)
                        .vx(dx * v)
                        .vy(dy * v)
                        .life((int) Math.ceil(len / v))
                        .silk(s)
                        .len(.3);
        if (moon) {
            p.d = 17;
            p.ang = 66;
            p.bkb = 48;
            p.kbg = 80;
            p.r = .95;
            p.big = p.through = true;
        } else {
            p.d = s == null ? 5.7 : 9.5;
            p.ang = 54;
            p.bkb = 41.8;
            p.kbg = 64.7;
            p.r = .55;
        }
        if (s != null) s.run = p;
        proj.add(p);
        ev.add(new Ev().t("silk").kind(moon ? "moon" : "star").f(o).x(x).y(y).p(p));
    }

    void stepSilk() {
        for (var q : f) {
            if (q.safeT > 0) q.safeT--;
            if (q.bound > 0) q.bound--;
            if (q.state == State.HIT || q.state == State.DEAD) q.bound = 0;
        }
        for (int i = 0; i < silk.size(); i++) {
            var s = silk.get(i);
            s.age++;
            if (s.o.state == State.DEAD && s.run == null) s.life = 0;
            if (s.run != null) {
                if (s.run.life <= 0) s.life = 0;
            } else if (s.lit > 0) {
                if (--s.litT <= 0) {
                    double l = Math.max(.01, s.length());
                    launch(s.o, s.lit == 2, s.x0, s.y0, (s.x1 - s.x0) / l, (s.y1 - s.y0) / l, l, s);
                }
            } else s.life--;
            if (s.life <= 0) silk.remove(i--);
        }
    }

    /* 覆う糸に触れた者は固まる。固まっている間と解けた直後は、星と月は当たらない */
    boolean caught(Fighter a, Fighter v) {
        var m = v.move;
        if (v.state != State.ATTACK || m.bind == null || v.sf < m.bind[0] || v.sf > m.bind[1])
            return false;
        v.face = Calc.sgn(a.x - v.x != 0 ? a.x - v.x : v.face);
        v.start("loose");
        v.inv = 14;
        if (a.state != State.DEAD && a.state != State.RESPAWN) {
            a.hitlag = a.bound = BIND_TIME;
            a.safeT = BIND_TIME + BIND_SAFE;
        }
        ev.add(new Ev().t("silk").kind("bind").f(v).a(a).x(v.x).y(v.y + 1.2));
        return true;
    }
}
