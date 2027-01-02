package jp.mcserver.core.arena;

import java.util.*;
import java.util.function.*;

/** 状態から姿勢を決める。武器の当たり判定も、ここで出した姿勢からそのまま計算する。 */
public final class Poses {
    private Poses() {}

    public static final int HX = 0,
            HY = 1,
            LEAN = 2,
            TW = 3,
            HD = 4,
            GX = 5,
            GY = 6,
            GZ = 7,
            WA = 8,
            WZ = 9,
            LX = 10,
            LY = 11,
            LZ = 12,
            TWO = 13,
            RX = 14,
            RY = 15,
            KX = 16,
            KY = 17,
            SPIN = 18,
            ROLL = 19,
            /** 左手の武器の向き。両手に武器を持つキャラだけが使う（四本足のキャラでは脚の成分）。 */
            WB = 20,
            WY = 21,
            N = 25;

    public static float[] mix(float[] a, float[] b, double t) {
        var o = new float[N];
        for (int i = 0; i < N; i++) o[i] = (float) (a[i] + ((double) b[i] - a[i]) * t);
        return o;
    }

    static float[] lerpP(float[] a, float[] b, double t) {
        return mix(a, b, Math.max(0, Math.min(1, t)));
    }

    static double ease(String e, double t) {
        switch (e) {
            case "io":
                return t * t * (3 - 2 * t);
            case "out":
                {
                    double u = 1 - t;
                    return 1 - u * u * u;
                }
            case "in":
                return t * t;
            default:
                return t;
        }
    }

    static float[] copy(float[] a) {
        return a.clone();
    }

    public static float[] eval(Move m, double t) {
        var k = m.k;
        if (t <= 0) return k[0].p;
        for (int i = 1; i < k.length; i++)
            if (t <= k[i].f) {
                var a = k[i - 1];
                var b = k[i];
                return mix(a.p, b.p, ease(b.e, (t - a.f) / Math.max(1e-3, b.f - a.f)));
            }
        return k[k.length - 1].p;
    }

    static float[] gait(
            Fighter f, double ph, double amt, double lean, boolean hold) { // 走りなど、距離に応じて足を動かすもの
        int c = f.chr;
        var b = f.poses().get("base");
        var p = copy(b);
        double s = Math.sin(ph), k = Math.cos(ph);
        p[RX] = (float) (s * .62 * amt);
        p[RY] = (float) (Math.max(0, k) * .34 * amt);
        p[KX] = (float) (-s * .62 * amt);
        p[KY] = (float) (Math.max(0, -k) * .34 * amt);
        p[HY] = (float) (.98 - .05 * amt + Math.abs(s) * .07 * amt);
        p[HX] = (float) (.05 * amt);
        p[LEAN] = (float) lean;
        p[TW] = (float) (20 + s * 12 * amt);
        if (c == FighterType.ATTENDANT) return armed(f.arm, b, p, s, k, amt, hold);
        p[LX] = (float) (s * .5 * amt + .1);
        p[LY] = (float) (1.02 + Math.max(0, s) * .2 * amt);
        if (c >= 2) return stately(c, p, s, k, amt);
        if (hold) {
            if (c == 0) {
                p[GX] = .15f;
                p[GY] = (float) (1.08 + k * .02);
                p[WA] = (float) (3 + k);
            } else {
                p[GX] = -.35f;
                p[GY] = (float) (1.0 + k * .03);
                p[WA] = (float) (200 + k * 2);
            }
        }
        return p;
    }

    /** 近衛の歩きと走り。武器ごとに、流す・担ぐ・引きずるを変える。 */
    static float[] armed(
            FighterType.Arm arm, float[] b, float[] p, double s, double k, double amt, boolean run) {
        if (!run) { // 構えを崩さずに詰める
            p[HY] = (float) (b[HY] + (Math.abs(s) - .5) * .05 * amt);
            p[TW] = (float) (b[TW] + s * 8 * amt);
            p[GY] = (float) (b[GY] + k * .03);
            p[LY] = (float) (b[LY] - k * .03);
            return p;
        }
        p[LEAN] = 30;
        p[HD] = -14;
        p[TW] = (float) (s * 9);
        switch (arm) {
            case TWIN, SABER -> { // 両の剣を翼のように後ろへ流す
                double open = arm == FighterType.Arm.SABER ? 26 : 10;
                p[GX] = -.3f;
                p[GY] = (float) (1.02 + k * .03);
                p[GZ] = .6f;
                p[WA] = (float) (188 + k * 2);
                p[WZ] = (float) -open;
                p[LX] = -.3f;
                p[LY] = (float) (1.02 - k * .03);
                p[LZ] = -.6f;
                p[WB] = (float) (188 - k * 2);
                p[WY] = (float) -open;
            }
            case AXE -> { // 片手で引きずり、空いた腕を振る
                p[TW] = (float) (26 + s * 8);
                p[GX] = -.38f;
                p[GY] = (float) (.9 + k * .03);
                p[GZ] = .62f;
                p[WA] = (float) (190 + k * 2);
                p[WZ] = -8;
                p[LX] = (float) (.5 + s * .26); // 肩の真下を通すと、肘が反対側へ跳ねる
                p[LY] = (float) (.92 + Math.max(0, s) * .14);
                p[LZ] = -.5f;
            }
            case GREAT -> { // 脇に構えて、切っ先を後ろへ
                p[TW] = (float) (44 + s * 6);
                p[GX] = -.16f;
                p[GY] = (float) (1.0 + k * .03);
                p[GZ] = .5f;
                p[WA] = (float) (176 + k * 2);
                p[WZ] = -6;
            }
            default -> { // 肩に担いだまま走る
                p[LEAN] = 22;
                p[TW] = (float) (b[TW] + s * 8);
                p[GX] = (float) (b[GX] + .1);
                p[GY] = (float) (b[GY] + k * .03);
                p[WA] = (float) (b[WA] + 10 + k * 3);
            }
        }
        return p;
    }

    static float[] stately(
            int c, float[] p, double s, double k, double amt) { // 巡礼者は滑るように、王は杖をついて歩く。どちらも走らない
        var b = MoveTable.POSES[c].get("base");
        double a = c == 2 ? .45 : .8;
        for (int i = RX; i <= KY; i++) p[i] = (float) (p[i] * a);
        p[HY] = (float) (1.02 + (c == 2 ? Math.sin(s) * .01 : (Math.abs(s) - .5) * .05 * amt));
        p[LEAN] = (float) (c == 2 ? 3 + amt * 3 : 2 + amt * 5);
        p[TW] = (float) (b[TW] + s * (c == 2 ? 3 : 8) * amt);
        for (int i : new int[] {GX, GY, GZ, WA, WZ, LX, LY, LZ}) p[i] = b[i];
        p[WA] = (float) (b[WA] + s * (c == 2 ? 3 : 7) * amt);
        p[GX] = (float) (b[GX] + s * .08 * amt);
        p[GY] = (float) (b[GY] + k * .03);
        if (c == 3) p[LX] = (float) (b[LX] - s * .18 * amt);
        return p;
    }

    public static Pt tip(Fighter f) {
        Pt a = new Pt(), b = new Pt();
        weaponSeg(f, of(f), .5, .95, a, b);
        return b;
    } // 杖の先

    public static float[] of(Fighter f) { // 状態 → ポーズ
        int c = f.chr;
        if (c == 4) return ofCentaur(f);
        if (c == 5) return ofWeaver(f);
        var A = f.poses();
        double s = f.sf;
        switch (f.state) {
            case State.ATTACK:
                return eval(f.move, s);
            case State.WALK:
                return gait(f, f.walk * 3.4, .6, 8, false);
            case State.RUN:
                return gait(f, f.walk * 2.1, 1, 22, true);
            case State.CROUCH:
                return A.get("crouch");
            case State.SQUAT:
            case State.LAND:
                return A.get("squat");
            case State.AIR:
                {
                    var p = lerpP(A.get("fall"), A.get("rise"), (f.vy + .12) / .3);
                    if (f.flip > 0) {
                        p[ROLL] = (float) (360 * (1 - f.flip / 24.0));
                        p[RY] = .65f;
                        p[KY] = .7f;
                    }
                    return p;
                }
            case State.HELPLESS:
                {
                    var p = copy(A.get("fall"));
                    p[HD] = 20;
                    p[LEAN] = 20;
                    return p;
                }
            case State.FLOAT:
                {
                    var p =
                            lerpP(
                                    A.get("fall"),
                                    eval(MoveTable.MOVES[c].get("uspecial"), 30),
                                    s / 8);
                    p[HY] += (float) (Math.sin(s * .09) * .035);
                    return p;
                } // 玉座に座る
            case State.SHIELD:
            case State.SHSTUN:
                return A.get("shield");
            case State.ROLL:
                {
                    var p = copy(A.get("crouch"));
                    p[ROLL] = (float) (360 * f.rollDir * f.face * Math.min(1, s / 20));
                    p[HY] = .8f;
                    p[RY] = .25f;
                    p[KY] = .3f;
                    return p;
                }
            case State.STEP:
                {
                    var p = f.rollDir * f.face > 0 ? A.get("stepF") : A.get("stepB");
                    return f.stepEnd ? lerpP(p, A.get("base"), (s - f.stepN - 2) / 8) : p;
                }
            case State.SPOT:
                return lerpP(A.get("crouch"), A.get("base"), s / 24);
            case State.AIRDODGE:
                {
                    var p = copy(A.get("air"));
                    p[SPIN] = (float) (360 * Math.min(1, s / 22));
                    p[RY] = .55f;
                    p[KY] = .6f;
                    return p;
                }
            case State.HIT:
                {
                    if (!f.tumble) return A.get("hit");
                    var p = copy(A.get("tumble"));
                    p[ROLL] = (float) (-f.sf * 13 * (f.kdir * f.face < 0 ? 1 : -1));
                    return p;
                }
            case State.DOWN:
                return A.get("down");
            case State.GETUP:
                return lerpP(A.get("crouch"), A.get("base"), s / 22);
            case State.TECH:
                return lerpP(A.get("crouch"), A.get("base"), s / 20);
            case State.BREAK:
                return A.get("stun");
            case State.LEDGE:
                return A.get("ledge");
            case State.CLIMB:
                return lerpP(A.get("ledge"), A.get("crouch"), s / 14);
            case State.GRAB:
                return s < 6
                        ? lerpP(A.get("base"), A.get("grab"), s / 6)
                        : lerpP(A.get("grab"), A.get("base"), (s - 12) / 18);
            case State.HOLD:
                return A.get("hold");
            case State.THROW:
                {
                    var a = copy(A.get("hold"));
                    var b = copy(A.get("hold"));
                    if (f.throwDir == 'f') {
                        a[LX] = .1f;
                        a[TW] = 20;
                        b[LX] = 1.05f;
                        b[TW] = 60;
                        b[LEAN] = 24;
                    } else if (f.throwDir == 'b') {
                        b[SPIN] = 180;
                        a[LEAN] = -8;
                        b[LEAN] = 10;
                        b[LX] = 1;
                    } else if (f.throwDir == 'u') {
                        a[LY] = .95f;
                        a[HY] = .75f;
                        b[LY] = 2.3f;
                        b[LX] = .35f;
                        b[LEAN] = -14;
                    } else {
                        a[LY] = 2.1f;
                        a[LX] = .4f;
                        b[LY] = .5f;
                        b[LX] = .75f;
                        b[HY] = .72f;
                        b[LEAN] = 34;
                    }
                    return s < 9 ? lerpP(A.get("hold"), a, s / 9) : lerpP(a, b, (s - 9) / 4);
                }
            case State.HELD:
                return A.get("held");
            case State.WIN:
                return A.get("win");
            case State.LOSE:
                return A.get("lose");
            default:
                return A.get("base");
        }
    }

    /* 武器の線分をワールド座標で返す（s0,s1 は長さに対する割合。負なら柄側） */
    public static void weaponSeg(Fighter f, float[] p, double s0, double s1, Pt a, Pt b) {
        a.set(weaponPoint(f, p, s0));
        b.set(weaponPoint(f, p, s1));
    }

    /** 左手の武器の線分。奥行きの向きは、右手と鏡合わせに書いてある。 */
    public static void secondSeg(Fighter f, float[] p, double s0, double s1, Pt a, Pt b) {
        float[] q = copy(p);
        q[GX] = p[LX];
        q[GY] = p[LY];
        q[GZ] = p[LZ];
        q[WA] = p[WB];
        q[WZ] = -p[WY];
        weaponSeg(f, q, s0, s1, a, b);
    }

    static Pt weaponPoint(Fighter f, float[] p, double s) {
        double wa = p[WA] * Math.PI / 180,
                wz = p[WZ] * Math.PI / 180,
                sp = p[SPIN] * Math.PI / 180,
                ro = -p[ROLL] * Math.PI / 180,
                l = s * f.length();
        double x = p[GX] + Math.cos(wa) * Math.cos(wz) * l,
                y = p[GY] + Math.sin(wa) * l - 1.1,
                z = p[GZ] + Math.cos(wa) * Math.sin(wz) * l,
                x1 = x * Math.cos(sp) + z * Math.sin(sp);
        double sc = f.c.sc;
        return new Pt(
                f.x + f.face * sc * (x1 * Math.cos(ro) - y * Math.sin(ro)),
                f.y + sc * 1.1 + sc * (x1 * Math.sin(ro) + y * Math.cos(ro)));
    }

    public static final int PIT = 20, JX = 21, JY = 22, QX = 23, QY = 24;

    /* 四本の足を順に運ぶ。ph=進み具合, a=歩幅の半分, up=足を上げる高さ, d=右前・左前・右後・左後のずれ */
    static void legs(float[] p, double ph, double a, double up, double... d) {
        int[] X = {RX, KX, JX, QX};
        double[] b = {.5, .62, -.95, -.9};
        for (int i = 0; i < 4; i++) {
            double t = ph + d[i];
            p[X[i]] = (float) (b[i] + Math.cos(t) * a);
            p[X[i] + 1] = (float) (Math.max(0, -Math.sin(t)) * up);
        }
    }

    static void gallop(float[] p, double ph) {
        legs(p, ph, .56, .42, 2.6, 3.3, 0, .6);
        p[PIT] += (float) (Math.sin(ph + 1.2) * 4);
        p[HY] += (float) (Math.sin(ph * 2) * .03);
    }

    static float[] ofCentaur(Fighter f) {
        var A = MoveTable.POSES[f.chr];
        double s = f.sf;
        switch (f.state) {
            case State.ATTACK:
                {
                    var p = eval(f.move, s);
                    if (f.move.rush > 0 && s >= f.move.charging[0] && s <= f.move.charging[1]) {
                        p = copy(p);
                        gallop(p, s * .5);
                    }
                    return p;
                }
            case State.WALK:
                {
                    var p = copy(A.get("base"));
                    double ph = f.walk * 4.2;
                    legs(p, ph, .33, .22, 1.57, 4.71, 0, 3.14);
                    p[HY] += (float) (Math.sin(ph * 2) * .015);
                    p[TW] += (float) (Math.sin(ph) * 4);
                    p[LEAN] = 6;
                    return p;
                }
            case State.RUN:
                {
                    var p = copy(A.get("base"));
                    double ph = f.walk * 1.5;
                    gallop(p, ph);
                    p[LEAN] = 18;
                    p[TW] = (float) (21 + Math.sin(ph) * 10);
                    p[GX] = .66f;
                    p[GY] = (float) (1.91 + Math.cos(ph) * .03);
                    p[WA] = -12;
                    p[LX] = (float) (.72 + Math.sin(ph) * .3);
                    p[LY] = 1.88f;
                    return p;
                }
            case State.CROUCH:
                return A.get("crouch");
            case State.SQUAT:
            case State.LAND:
                return A.get("squat");
            case State.AIR:
                {
                    var p = lerpP(A.get("fall"), A.get("rise"), (f.vy + .12) / .3);
                    return f.flip > 0
                            ? lerpP(p, A.get("kick"), Math.sin(f.flip / 24.0 * Math.PI))
                            : p;
                } // 宙返りはせず、脚を蹴り込む
            case State.HELPLESS:
                {
                    var p = copy(A.get("fall"));
                    p[HD] = 20;
                    p[LEAN] = 26;
                    return p;
                }
            case State.SHIELD:
            case State.SHSTUN:
                return A.get("shield");
            case State.ROLL:
                {
                    var p = copy(A.get("squat"));
                    gallop(p, s * .55 * f.rollDir * f.face);
                    if (f.rollDir == f.face)
                        p[SPIN] = (float) (-180 * Math.max(0, Math.min(1, (s - 14) / 14)));
                    return p;
                }
            case State.STEP:
                {
                    var p = f.rollDir * f.face > 0 ? A.get("stepF") : A.get("stepB");
                    return f.stepEnd ? lerpP(p, A.get("base"), (s - f.stepN - 2) / 8) : p;
                }
            case State.SPOT:
                return lerpP(A.get("crouch"), A.get("base"), s / 24);
            case State.AIRDODGE:
                {
                    var p = copy(A.get("kick"));
                    p[SPIN] = (float) (360 * Math.min(1, s / 22));
                    return p;
                }
            case State.HIT:
                {
                    if (!f.tumble) return A.get("hit");
                    var p = copy(A.get("tumble"));
                    p[ROLL] = (float) (-f.sf * 11 * (f.kdir * f.face < 0 ? 1 : -1));
                    return p;
                }
            case State.DOWN:
                return A.get("down");
            case State.GETUP:
                return lerpP(A.get("down"), A.get("base"), s / 22);
            case State.TECH:
                return lerpP(A.get("crouch"), A.get("base"), s / 20);
            case State.BREAK:
                return A.get("stun");
            case State.LEDGE:
                return A.get("ledge");
            case State.CLIMB:
                return lerpP(A.get("ledge"), A.get("crouch"), s / 12);
            case State.HELD:
                return A.get("held");
            case State.WIN:
                return A.get("win");
            case State.LOSE:
                return A.get("lose");
            case State.GRAB:
                return s < 6
                        ? lerpP(A.get("base"), A.get("grab"), s / 6)
                        : lerpP(A.get("grab"), A.get("base"), (s - 12) / 18);
            case State.HOLD:
                return A.get("hold");
            case State.THROW:
                {
                    var a = copy(A.get("hold"));
                    var b = copy(A.get("hold"));
                    if (f.throwDir == 'f') {
                        a[LX] = .5f;
                        a[TW] = 20;
                        b[LX] = 1.5f;
                        b[TW] = 60;
                        b[LEAN] = 26;
                    } else if (f.throwDir == 'b') {
                        b[SPIN] = 180;
                        b[LEAN] = 10;
                    } else if (f.throwDir == 'u') {
                        a[LY] = 1.5f;
                        a[HY] = 1.15f;
                        b[LY] = 2.85f;
                        b[LX] = .8f;
                        b[LEAN] = -12;
                        b[PIT] = 14;
                        b[HY] = 1.45f;
                        b[RY] = .5f;
                        b[KY] = .4f;
                    } else {
                        a[LY] = 2.7f;
                        a[PIT] = 14;
                        a[HY] = 1.45f;
                        a[RY] = .6f;
                        a[KY] = .5f;
                        b[LY] = 1f;
                        b[LX] = 1.15f;
                        b[HY] = 1.15f;
                        b[LEAN] = 36;
                    }
                    return s < 9 ? lerpP(A.get("hold"), a, s / 9) : lerpP(a, b, (s - 9) / 4);
                }
            default:
                return A.get("base");
        }
    }

    static float[] ofWeaver(Fighter f) {
        var A = MoveTable.POSES[f.chr];
        double s = f.sf;
        switch (f.state) {
            case State.ATTACK:
                return eval(f.move, s);
            case State.WALK:
                {
                    var p = copy(A.get("base"));
                    p[LEAN] = 4;
                    return p;
                }
            case State.RUN:
                {
                    var p = copy(A.get("base"));
                    p[LEAN] = 13;
                    return p;
                }
            case State.CROUCH:
                return A.get("crouch");
            case State.SQUAT:
            case State.LAND:
                return A.get("squat");
            case State.AIR:
                {
                    var p = lerpP(A.get("fall"), A.get("rise"), (f.vy + .12) / .3);
                    return f.flip > 0
                            ? lerpP(p, A.get("kick"), Math.sin(f.flip / 24.0 * Math.PI))
                            : p;
                }
            case State.HELPLESS:
                return A.get("help");
            case State.SHIELD:
            case State.SHSTUN:
                return A.get("shield");
            case State.ROLL:
                {
                    var p = copy(A.get("roll"));
                    if (f.rollDir == f.face)
                        p[SPIN] = (float) (-180 * Math.max(0, Math.min(1, (s - 14) / 14)));
                    return p;
                }
            case State.STEP:
                {
                    var p = f.rollDir * f.face > 0 ? A.get("stepF") : A.get("stepB");
                    return f.stepEnd ? lerpP(p, A.get("base"), (s - f.stepN - 2) / 8) : p;
                }
            case State.SPOT:
                return lerpP(A.get("crouch"), A.get("base"), s / 24);
            case State.AIRDODGE:
                {
                    var p = copy(A.get("kick"));
                    p[SPIN] = (float) (360 * Math.min(1, s / 22));
                    return p;
                }
            case State.HIT:
                {
                    if (!f.tumble) return A.get("hit");
                    var p = copy(A.get("tumble"));
                    p[ROLL] = (float) (-f.sf * 11 * (f.kdir * f.face < 0 ? 1 : -1));
                    return p;
                }
            case State.DOWN:
                return A.get("down");
            case State.GETUP:
                return s < 11
                        ? lerpP(A.get("down"), A.get("getup"), s / 11)
                        : lerpP(A.get("getup"), A.get("base"), (s - 11) / 11);
            case State.TECH:
                return lerpP(A.get("crouch"), A.get("base"), s / 20);
            case State.BREAK:
                return A.get("stun");
            case State.TETHER:
                return lerpP(A.get("base"), A.get("ledge"), s / 5);
            case State.LEDGE:
                return A.get("ledge");
            case State.CLIMB:
                return lerpP(A.get("ledge"), A.get("crouch"), s / 12);
            case State.HELD:
                return A.get("held");
            case State.WIN:
                return A.get("win");
            case State.LOSE:
                return A.get("lose");
            case State.GRAB:
                return s < 6
                        ? lerpP(A.get("base"), A.get("grab"), s / 6)
                        : lerpP(A.get("grab"), A.get("base"), (s - 12) / 18);
            case State.HOLD:
                return A.get("hold");
            case State.THROW:
                {
                    var a = copy(A.get("hold"));
                    var b = copy(A.get("hold"));
                    if (f.throwDir == 'f') {
                        a[RX] = a[KX] = .7f;
                        a[JX] = a[QX] = .8f;
                        b[RX] = b[KX] = 2.2f;
                        b[JX] = b[QX] = 2f;
                        b[LEAN] = 20;
                    } else if (f.throwDir == 'b') {
                        b[SPIN] = 180;
                        b[LEAN] = 8;
                    } else if (f.throwDir == 'u') {
                        a[RY] = a[KY] = .9f;
                        a[HY] = -.2f;
                        b[RX] = b[KX] = .7f;
                        b[RY] = b[KY] = 3.4f;
                        b[JX] = b[QX] = .7f;
                        b[JY] = b[QY] = 2.8f;
                        b[LEAN] = -8;
                    } else {
                        a[RY] = a[KY] = 2.8f;
                        b[RY] = b[KY] = .5f;
                        b[JY] = b[QY] = .5f;
                        b[HY] = -.3f;
                        b[LEAN] = 26;
                    }
                    return s < 9 ? lerpP(A.get("hold"), a, s / 9) : lerpP(a, b, (s - 9) / 4);
                }
            default:
                return A.get("base");
        }
    }
}
