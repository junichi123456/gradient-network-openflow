package jp.mcserver.core.arena;

import java.util.*;
import java.util.function.*;

/**
 * 技の表の書き方。座標は足元が原点（x 前・y 上・z カメラ側）、角度は度。wa は武器の向き（0 前・90 上・180 後）。
 *
 * <p>K(コマ, 直前のキーからの差分, 動き方)。差分 "B" は構えに戻る。 W(開始, 終了, ダメージ, 角度, 基礎, 伸び, 追加) は武器の当たり判定、 C(開始, 終了, x,
 * y, 半径, …) は円、B(開始, 終了, x0, x1, y0, y1, …) は四角。
 */
class MoveSyntax {
    static double num(String s) {
        return s.equals("NaN") ? Double.NaN : Double.parseDouble(s);
    }

    static Map<String, String> pairs(String s) {
        var d = new LinkedHashMap<String, String>();
        for (String w : s.trim().split(" +")) {
            int i = w.indexOf('=');
            if (i > 0) d.put(w.substring(0, i), w.substring(i + 1));
        }
        return d;
    }

    static double[] doubles(String[] a) {
        double[] r = new double[a.length];
        for (int i = 0; i < r.length; i++) r[i] = num(a[i]);
        return r;
    }

    static int[] ints(String[] a) {
        int[] r = new int[a.length];
        for (int i = 0; i < r.length; i++) r[i] = Integer.parseInt(a[i]);
        return r;
    }

    static Key K(int f, String over) {
        return K(f, over, "io");
    }

    static Key K(int f, String over, String e) {
        return new Key().f(f).over(over).e(e);
    }

    static HitBox options(HitBox h, String o) {
        for (var p : pairs(o).entrySet())
            switch (p.getKey()) {
                case "s":
                    h.s = num(p.getValue());
                    break;
                case "e":
                    h.e = num(p.getValue());
                    break;
                case "r":
                    h.r = num(p.getValue());
                    break;
                case "g":
                    h.g = (int) num(p.getValue());
                    break;
                case "tip":
                    h.tip = num(p.getValue());
                    break;
                case "hand":
                    h.hand = (int) num(p.getValue());
                    break;
                case "hold":
                    h.hold = (int) num(p.getValue());
                    break;
                case "link":
                    h.link = true;
                    break;
                case "big":
                    h.big = true;
                    break;
                case "both":
                    h.both = true;
                    break;
                case "ctr":
                    h.ctr = true;
                    break;
                case "pull":
                    h.pull = true;
                    break;
                case "gnd":
                    h.gnd = true;
                    break;
                case "sky":
                    h.sky = true;
                    break;
                default:
                    throw new IllegalArgumentException("hit option " + p.getKey());
            }
        return h;
    }

    static HitBox W(int a, int b, double d, double ang, double bkb, double kbg) {
        return W(a, b, d, ang, bkb, kbg, "");
    }

    static HitBox W(int a, int b, double d, double ang, double bkb, double kbg, String o) {
        return options(new HitBox().t('w').a(a).b(b).d(d).ang(ang).bkb(bkb).kbg(kbg), o);
    }

    static HitBox C(
            int a,
            int b,
            double x,
            double y,
            double r,
            double d,
            double ang,
            double bkb,
            double kbg) {
        return C(a, b, x, y, r, d, ang, bkb, kbg, "");
    }

    static HitBox C(
            int a,
            int b,
            double x,
            double y,
            double r,
            double d,
            double ang,
            double bkb,
            double kbg,
            String o) {
        return options(
                new HitBox().t('c').a(a).b(b).x(x).y(y).r(r).d(d).ang(ang).bkb(bkb).kbg(kbg), o);
    }

    static HitBox B(
            int a,
            int b,
            double x0,
            double x1,
            double y0,
            double y1,
            double d,
            double ang,
            double bkb,
            double kbg) {
        return B(a, b, x0, x1, y0, y1, d, ang, bkb, kbg, "");
    }

    static HitBox B(
            int a,
            int b,
            double x0,
            double x1,
            double y0,
            double y1,
            double d,
            double ang,
            double bkb,
            double kbg,
            String o) {
        return options(
                new HitBox()
                        .t('b')
                        .a(a)
                        .b(b)
                        .x0(x0)
                        .x1(x1)
                        .y0(y0)
                        .y1(y1)
                        .d(d)
                        .ang(ang)
                        .bkb(bkb)
                        .kbg(kbg),
                o);
    }

    static Move M(String id, String name, int dur, String opt, Key[] keys, HitBox... hits) {
        var m = new Move().id(id).name(name).dur(dur).keys(keys).hits(hits);
        for (var p : pairs(opt).entrySet()) {
            var v = p.getValue();
            var a = v.split(",");
            switch (p.getKey()) {
                case "next":
                    m.next = v;
                    break;
                case "from":
                    m.from = (int) num(v);
                    break;
                case "chain":
                    m.chain = v;
                    break;
                case "last":
                    m.last = true;
                    break;
                case "swap":
                    m.swap = (int) num(v);
                    break;
                case "keep":
                    m.keep = true;
                    break;
                case "gain":
                    m.gain = num(v);
                    break;
                case "push":
                    m.push = num(v);
                    break;
                case "soft":
                    m.soft = num(v);
                    break;
                case "slide":
                    m.slide = num(v);
                    break;
                case "dashMove":
                    m.dashMove = true;
                    break;
                case "air":
                    m.air = true;
                    break;
                case "land":
                    m.land = (int) num(v);
                    break;
                case "special":
                    m.special = true;
                    break;
                case "up":
                    m.up = true;
                    break;
                case "once":
                    m.once = true;
                    break;
                case "chargeF":
                    m.chargeF = (int) num(v);
                    break;
                case "chargeMax":
                    m.chargeMax = (int) num(v);
                    break;
                case "charging":
                    m.charging = doubles(a);
                    break;
                case "counter":
                    m.counter = ints(a);
                    break;
                case "inv":
                    m.inv = ints(a);
                    break;
                case "bind":
                    m.bind = ints(a);
                    break;
                case "vel":
                    m.velSteer = "steer".equals(a[1]);
                    m.vel = new double[] {num(a[0]), m.velSteer ? 0 : num(a[1]), num(a[2])};
                    break;
                case "aim":
                    m.aim = doubles(a);
                    break;
                case "turn":
                    m.turn = Integer.parseInt(v);
                    break;
                case "reach":
                    m.reach = num(v);
                    break;
                case "leap":
                    m.leap = doubles(a);
                    break;
                case "loop":
                    m.loop = ints(a);
                    break;
                case "armor":
                    m.armor = doubles(a);
                    break;
                case "rush":
                    m.rush = num(v);
                    break; // aim: 飛び出すコマ, 曲げられる終わり, 飛び終わり, 速さ, 1コマに曲がる角度, 真上からの角度の上限（省くと80）
                case "blink":
                    m.blinkA = Integer.parseInt(a[0]);
                    m.blinkB = Integer.parseInt(a[1]);
                    m.blinkMode = a[2];
                    m.blinkV = num(a[3]);
                    break;
                case "spawn":
                    m.spawnF = Integer.parseInt(a[0]);
                    m.spawnKind = a[1];
                    break;
                default:
                    throw new IllegalArgumentException("move option " + p.getKey());
            }
        }
        return m;
    }
}
