package jp.mcserver.core.arena;

import java.util.*;
import java.util.function.*;

/** 技と姿勢の一覧。起動したときに、差分で書いた表をコマごとの姿勢へ直す。 */
public final class MoveTable extends MoveSyntax {
    private MoveTable() {}

    static final String[] F = {
        "hx", "hy", "lean", "tw", "hd", "gx", "gy", "gz", "wa", "wz", "lx", "ly", "lz", "two", "rx",
        "ry", "kx", "ky", "spin", "roll", "pit", "jx", "jy", "qx", "qy"
    };

    static double[] over(double[] a, String o) {
        var r = a.clone();
        for (var p : pairs(o).entrySet()) {
            int i = switch (p.getKey()) {
                case "wb" -> Poses.WB; // 左手の武器。両手に持つキャラだけが使う
                case "wy" -> Poses.WY;
                default -> List.of(F).indexOf(p.getKey());
            };
            if (i < 0) throw new IllegalArgumentException("pose " + p.getKey());
            r[i] = num(p.getValue());
        }
        return r;
    }

    static float[] floats(double[] a) {
        float[] r = new float[a.length];
        for (int i = 0; i < r.length; i++) r[i] = (float) a[i];
        return r;
    }

    static final double[][] BaseP = {
        over(
                new double[Poses.N],
                "hy=1 lean=5 tw=34 gx=.1 gy=1.04 gz=.6 wa=-9 wz=5 lx=.1 ly=.95 lz=-.6 rx=-.3"
                    + " kx=.32"),
        over(
                new double[Poses.N],
                "hy=.97 lean=7 tw=36 gx=.22 gy=.98 gz=.58 wa=-20 wz=6 lx=.05 ly=.92 lz=-.62 rx=-.34"
                    + " kx=.36"),
        over(
                new double[Poses.N],
                "hy=1.02 lean=2 tw=20 gx=.6 gy=1.16 gz=.34 wa=87 lx=.36 ly=1.06 lz=-.2 rx=-.12"
                    + " kx=.16"),
        over(
                new double[Poses.N],
                "hy=1.02 lean=0 tw=26 gx=.42 gy=1.1 gz=.52 wa=76 wz=4 lx=.02 ly=.98 lz=-.56 rx=-.2"
                    + " kx=.24"),
    };
    static final double[][] AirP = {
        over(
                BaseP[0],
                "hy=1.12 lean=8 rx=-.3 ry=.22 kx=.22 ky=.48 gx=.25 gy=1.2 wa=8 lx=.3 ly=1.35"
                    + " lz=-.62"),
        over(
                BaseP[1],
                "hy=1.12 lean=8 rx=-.34 ry=.2 kx=.24 ky=.46 gx=.15 gy=1.2 wa=205 lx=.35 ly=1.4"
                    + " lz=-.6"),
        over(
                BaseP[2],
                "hy=1.1 lean=4 rx=-.16 ry=.2 kx=.14 ky=.32 gx=.56 gy=1.3 wa=84 lx=.4 ly=1.3"
                    + " lz=-.4"),
        over(
                BaseP[3],
                "hy=1.1 lean=5 rx=-.26 ry=.2 kx=.2 ky=.42 gx=.4 gy=1.3 wa=66 lx=.2 ly=1.3 lz=-.6"),
    };

    public static double nearest(double a, double r) {
        return a + Math.floor((r - a) / 360 + .5) * 360;
    }

    static Map<String, Move> bake(int c, Move[] set) {
        return c == 5
                ? bake(baseW(), airW(), false, set)
                : c == 4 ? bake(baseC(), airC(), false, set) : bake(BaseP[c], AirP[c], false, set);
    }

    /** @param both 構えへ戻るとき、横の傾きと左手の武器も近い側へ回すか */
    static Map<String, Move> bake(double[] base, double[] air, boolean both, Move[] set) {
        var d = new HashMap<String, Move>();
        for (var m : set) {
            var b = m.air ? air : base;
            var cur = b.clone();
            m.k = new Key[m.keys.length + 1];
            m.k[0] = new Key().f(0).p(floats(cur)).e("io");
            for (int i = 0; i < m.keys.length; i++) {
                var k = m.keys[i];
                if (k.over.contains("spin")) m.spin = true;
                if (k.over.equals("B")) {
                    var n = b.clone();
                    n[Poses.WA] = nearest(b[Poses.WA], cur[Poses.WA]);
                    n[Poses.SPIN] = nearest(0, cur[Poses.SPIN]);
                    if (both)
                        for (int a : new int[] {Poses.WZ, Poses.WB, Poses.WY, Poses.ROLL})
                            n[a] = nearest(b[a], cur[a]);
                    cur = n;
                } else cur = over(cur, k.over);
                m.k[i + 1] = new Key().f(k.f).p(floats(cur)).e(k.e);
            }
            d.put(m.id, m);
        }
        return d;
    }

    @SuppressWarnings("unchecked")
    public static final Map<String, Move>[] MOVES =
            new Map[] {
                bake(0, LanceMoves.lance()),
                bake(1, SwordMoves.sword()),
                bake(2, PilgrimMoves.pilgrim()),
                bake(3, KingMoves.king()),
                bake(4, CentaurMoves.centaur()),
                bake(5, WeaverMoves.weaver()),
                null // 下で、双直剣の表を入れる
            };

    /* 技以外のポーズ。[騎士][名前] */
    static float[] pose(int c, boolean air, String o, String... per) {
        return floats(over(over(air ? AirP[c] : BaseP[c], o), c < per.length ? per[c] : ""));
    } // per は騎士ごとの上書き

    static Map<String, float[]> poses(int c) {
        return Map.ofEntries(
                Map.entry("base", pose(c, false, "")),
                Map.entry("air", pose(c, true, "")),
                Map.entry(
                        "rise",
                        pose(
                                c,
                                true,
                                "hy=1.18 lean=2 rx=-.18 ry=.08 kx=.28 ky=.55 lx=.2 ly=1.6",
                                "wa=14",
                                "wa=215",
                                "wa=82 gy=1.35 rx=-.1 kx=.14 ky=.35",
                                "wa=62")),
                Map.entry(
                        "fall",
                        pose(
                                c,
                                true,
                                "hy=1.12 lean=10 rx=-.35 ry=.35 kx=.3 ky=.3 lx=.2 ly=1.75 lz=-.75"
                                    + " gy=1.45",
                                "wa=22",
                                "wa=160",
                                "wa=94 rx=-.16 ry=.2 kx=.14 ky=.2 lx=.35",
                                "wa=104")),
                Map.entry(
                        "crouch",
                        pose(
                                c,
                                false,
                                "hy=.66 lean=26 gy=.68 gx=.3 rx=-.48 kx=.44 ly=.75 lx=.35",
                                "wa=4",
                                "wa=0",
                                "wa=86 gy=.95 lean=12 hy=.74",
                                "wa=70 gy=.9 lean=12 hy=.76")),
                Map.entry(
                        "squat",
                        pose(
                                c,
                                false,
                                "hy=.74 lean=16 gy=.85 rx=-.34 kx=.36",
                                "",
                                "",
                                "lean=8 hy=.86 gy=1",
                                "lean=8 hy=.84 gy=1")),
                Map.entry(
                        "shield",
                        pose(
                                c,
                                false,
                                "hy=.86 lean=-2 tw=20 gx=.5 gy=1.3 gz=.45 lx=.45 ly=1.35 lz=-.2"
                                    + " rx=-.42 kx=.36",
                                "wa=100",
                                "wa=82",
                                "wa=90 hy=.96",
                                "wa=86 hy=.96")),
                Map.entry(
                        "stun",
                        pose(
                                c,
                                false,
                                "hy=.8 lean=28 hd=25 gx=.3 gy=.7 wa=-40 lx=.3 ly=.6 rx=-.3 kx=.3")),
                Map.entry(
                        "hit",
                        pose(
                                c,
                                true,
                                "hy=.98 lean=-26 hd=-20 tw=10 gx=.1 gy=1.7 wa=60 lx=.3 ly=1.75"
                                    + " rx=-.1 ry=.1 kx=.5 ky=.3")),
                Map.entry(
                        "tumble",
                        pose(
                                c,
                                true,
                                "hy=1.1 lean=-14 hd=-20 tw=0 gx=-.3 gy=1.9 wa=100 lx=.1 ly=2"
                                    + " rx=-.15 ry=.5 kx=.3 ky=.65")),
                Map.entry(
                        "down",
                        pose(
                                c,
                                false,
                                "hy=.3 hx=0 lean=-78 hd=0 tw=10 gx=-.7 gy=.25 gz=.7 wa=178 lx=-.8"
                                    + " ly=.2 lz=-.8 rx=.75 ry=0 kx=.85 ky=.05")),
                Map.entry(
                        "ledge",
                        pose(
                                c,
                                true,
                                "hy=.75 lean=6 tw=20 gx=-.15 gy=.55 wa=-100 lx=.42 ly=1.95 lz=-.25"
                                    + " rx=-.1 ry=-.05 kx=.12 ky=.15")),
                Map.entry(
                        "stepF",
                        pose(
                                c,
                                false,
                                "hy=.76 hx=.12 lean=30 tw=10 gx=-.1 gy=.95 rx=-.66 ry=.1 kx=.55"
                                    + " lx=-.25 ly=1.1",
                                "wa=4",
                                "wa=196",
                                "wa=100 gy=1.1 gx=.2 hy=.92 lean=14 rx=-.4 kx=.35",
                                "wa=110 gy=1.1 hy=.9 lean=16")),
                Map.entry(
                        "stepB",
                        pose(
                                c,
                                false,
                                "hy=.78 hx=-.14 lean=-16 tw=28 gx=.3 gy=1.2 rx=-.6 kx=.5 ky=.12"
                                    + " lx=.35 ly=1.4",
                                "wa=14",
                                "wa=30",
                                "wa=80 hy=.92 lean=-8 rx=-.35 kx=.3 ky=.05",
                                "wa=70 hy=.92 lean=-10")),
                Map.entry(
                        "grab",
                        pose(
                                c,
                                false,
                                "lean=20 tw=45 hx=.15 lx=1 ly=1.4 lz=-.15 gx=-.3 gy=1.05 kx=.55",
                                "wa=-15",
                                "wa=190",
                                "wa=94 gx=.1 lean=10",
                                "wa=120 gx=.05 lean=12")),
                Map.entry(
                        "hold",
                        pose(
                                c,
                                false,
                                "lean=6 tw=48 hx=.05 lx=.85 ly=1.6 lz=-.1 gx=-.3 gy=1 kx=.4",
                                "wa=-15",
                                "wa=200",
                                "wa=92 gx=.1",
                                "wa=112 gx=.05")),
                Map.entry(
                        "held",
                        pose(
                                c,
                                true,
                                "hy=1.15 lean=-10 hd=-10 gx=.1 gy=.75 wa=-80 lx=-.3 ly=1.45 rx=-.05"
                                    + " ry=.12 kx=.1 ky=.2")),
                Map.entry(
                        "win",
                        pose(
                                c,
                                false,
                                "",
                                "hy=1.03 lean=-3 tw=25 gx=.38 gy=1.35 gz=.5 wa=88 wz=0 lx=0 ly=1"
                                    + " lz=-.62 rx=-.25 kx=.25",
                                "hy=1.03 lean=2 tw=25 gx=.55 gy=1.32 gz=.1 wa=-90 wz=0 two=1"
                                    + " rx=-.25 kx=.25",
                                "hy=1.03 lean=0 tw=8 gx=.2 gy=1.2 gz=.78 wa=88 wz=0 lx=.42 ly=1.2"
                                    + " lz=-.2 hd=8",
                                "hy=.66 hx=-.12 lean=-6 tw=16 gx=.55 gy=1.05 gz=.62 wa=84 lx=.32"
                                    + " ly=.86 lz=-.6 rx=.42 ry=0 kx=.5 ky=0")),
                Map.entry(
                        "select",
                        pose(
                                c,
                                false,
                                "",
                                "gx=.12 gy=1.18 gz=.5 wa=-13 wz=-14 tw=26 lean=0 hd=0 rx=-.26"
                                    + " kx=.26 lx=-.05 ly=.98 lz=-.68",
                                "gx=.36 gy=1.2 gz=.42 wa=-17 wz=-12 tw=26 lean=0 rx=-.28 kx=.28"
                                    + " lx=-.05 ly=.92 lz=-.7",
                                "gx=.26 gy=1.2 gz=.74 wa=88 wz=0 tw=8 lean=0 lx=.3 ly=1.0 lz=-.56",
                                "gx=.42 gy=1.12 gz=.6 wa=80 wz=0 tw=22 lean=-2 lx=.02 ly=.98"
                                    + " lz=-.6")),
                Map.entry(
                        "lose",
                        pose(
                                c,
                                false,
                                "hy=.55 lean=24 hd=20 gx=.5 gy=.95 gz=.3 rx=-.55 kx=.4 lx=.35"
                                    + " ly=.5",
                                "wa=88",
                                "wa=-88",
                                "wa=86 gx=.5 gy=.95 hy=.72 lean=14",
                                "wa=86 gx=.5 hy=.7")));
    }

    static float[] poseC(boolean air, String o) {
        return floats(over(air ? airC() : baseC(), o));
    }

    static double[] baseC() {
        return over(
                new double[Poses.N],
                "hx=-.19 hy=1.32 lean=4 tw=34 gx=.53 gy=1.87 gz=.59 wa=-18 wz=5 lx=.66 ly=1.78"
                    + " lz=-.59 rx=.46 kx=.66 jx=-1.02 qx=-.88");
    }

    static double[] airC() {
        return over(
                baseC(),
                "hy=1.42 pit=5 rx=.78 ry=.5 kx=.95 ky=.32 jx=-1.15 jy=.18 qx=-1.3 qy=.32 gx=.6"
                    + " gy=1.95 gz=.55 wa=-8 lx=.75 ly=2.1");
    }

    static Map<String, float[]> posesC() {
        return Map.ofEntries(
                Map.entry("base", poseC(false, "")),
                Map.entry("air", poseC(true, "")),
                Map.entry(
                        "rise",
                        poseC(
                                true,
                                "hy=1.5 pit=17 rx=.95 ry=.85 kx=.85 ky=.62 jx=-1.25 jy=.02 qx=-1.15"
                                    + " qy=.1 gy=2.15 wa=6 lean=0")),
                Map.entry(
                        "fall",
                        poseC(
                                true,
                                "hy=1.42 pit=-5 rx=.72 ry=.12 kx=.95 ky=.2 jx=-1.1 jy=.42 qx=-1.25"
                                    + " qy=.52 lx=.6 ly=2.4 lz=-.75 gy=2.05 wa=0 lean=10")),
                Map.entry(
                        "kick",
                        poseC(
                                true,
                                "hy=1.55 pit=10 rx=1.05 ry=.9 kx=.95 ky=.7 jx=-.7 jy=.6 qx=-.6"
                                    + " qy=.7 gy=2.2 wa=10")),
                Map.entry(
                        "crouch",
                        poseC(
                                false,
                                "hy=1 lean=30 gx=.85 gy=1.4 wa=-10 rx=.4 kx=.85 jx=-1.15 qx=-.8"
                                    + " lx=.95 ly=1.35")),
                Map.entry(
                        "squat",
                        poseC(false, "hy=1.08 lean=18 gx=.7 gy=1.6 rx=.42 kx=.8 jx=-1.12 qx=-.85")),
                Map.entry(
                        "shield",
                        poseC(
                                false,
                                "hy=1.2 lean=6 tw=24 gx=1.05 gy=1.9 gz=.42 wa=80 wz=0 lx=1.05"
                                    + " ly=1.95 lz=-.1 rx=.35 kx=.85 jx=-1.12")),
                Map.entry(
                        "stun",
                        poseC(
                                false,
                                "hy=1.12 lean=42 hd=25 gx=1 gy=1.25 wa=-32 lx=1 ly=1.2 lz=-.4 rx=.3"
                                    + " kx=.9")),
                Map.entry(
                        "hit",
                        poseC(
                                true,
                                "hy=1.36 pit=9 lean=-24 hd=-20 tw=8 gx=.45 gy=2.4 wa=45 lx=.7"
                                    + " ly=2.45 rx=.8 ry=.35 kx=.95 ky=.5 jx=-1.1 jy=0 qx=-.85"
                                    + " qy=0")),
                Map.entry(
                        "tumble",
                        poseC(
                                true,
                                "hy=1.2 pit=0 lean=-14 hd=-20 tw=0 gx=.2 gy=2.4 wa=90 lx=.5 ly=2.5"
                                    + " rx=.7 ry=.3 kx=1 ky=.5 jx=-1.1 jy=.3 qx=-.8 qy=.5")),
                Map.entry(
                        "down",
                        poseC(
                                false,
                                "hx=-.2 hy=.52 pit=-3 lean=58 hd=20 tw=20 gx=1.35 gy=.5 gz=.6 wa=-6"
                                    + " lx=1.25 ly=.35 lz=-.5 rx=.75 kx=1 jx=-1.15 qx=-.9")),
                Map.entry(
                        "ledge",
                        poseC(
                                true,
                                "hx=-.22 hy=.28 pit=58 lean=22 tw=8 hd=-10 gx=-.35 gy=.85 gz=.62"
                                    + " wa=-96 wz=0 lx=.4 ly=1.8 lz=-.3 rx=.12 ry=.1 kx=.02 ky=-.05"
                                    + " jx=-.62 jy=-1.25 qx=-.5 qy=-1.1")),
                Map.entry(
                        "stepF",
                        poseC(
                                false,
                                "hx=.02 hy=1.15 pit=-3 lean=28 tw=14 gx=.7 gy=1.8 wa=-6 rx=1.15"
                                    + " ry=.3 kx=.9 ky=.1 jx=-1.4 jy=.05 qx=-1.25 qy=.2")),
                Map.entry(
                        "stepB",
                        poseC(
                                false,
                                "hx=-.36 hy=1.18 pit=6 lean=-12 tw=28 gx=.5 gy=2 wa=0 rx=.8 ry=.25"
                                    + " kx=1 ky=.1 jx=-.7 qx=-.5 qy=.1")),
                Map.entry(
                        "grab",
                        poseC(
                                false,
                                "hx=-.05 lean=24 tw=46 lx=1.4 ly=1.95 lz=-.15 gx=.2 gy=1.85 wa=-14"
                                    + " kx=.95")),
                Map.entry(
                        "hold",
                        poseC(
                                false,
                                "lean=8 tw=48 hx=-.12 lx=1.25 ly=2.0 lz=-.1 gx=.2 gy=1.85 wa=-12"
                                    + " kx=.85")),
                Map.entry(
                        "held",
                        poseC(
                                true,
                                "hy=1.35 pit=12 lean=-10 hd=-10 gx=.5 gy=1.5 wa=-60 lx=.4 ly=2.2"
                                    + " rx=.6 ry=.4 kx=.7 ky=.3 jx=-.95 jy=0 qx=-.8 qy=0")),
                Map.entry(
                        "win",
                        poseC(
                                false,
                                CentaurMoves.Up
                                        + "gx=.45 gy=2.95 gz=.98 wa=76 wz=150 lx=.85 ly=2.35 lz=-.6"
                                        + " tw=22")),
                Map.entry(
                        "select",
                        poseC(
                                false,
                                "gx=.6 gy=1.88 gz=.6 wa=-24 wz=14 tw=30 lean=3 lx=.62 ly=1.78"
                                    + " lz=-.62")),
                Map.entry(
                        "lose",
                        poseC(
                                false,
                                "hy=.84 pit=-9 lean=34 hd=22 gx=1.15 gy=1.15 gz=.45 wa=-62 lx=.95"
                                    + " ly=.9 lz=-.4 rx=.35 kx=.95 jx=-1.1 qx=-.85")));
    }

    static float[] poseW(boolean air, String o) {
        return floats(over(air ? airW() : baseW(), o));
    }

    static double[] baseW() {
        return over(
                new double[Poses.N],
                "gx=.55 gy=1.7 gz=.3 lx=.55 ly=1.5 lz=-.35 rx=.9 ry=1.9 kx=.9 ky=1.7 jx=.9 jy=1.2"
                    + " qx=-.9 qy=1.2");
    }

    static double[] airW() {
        return over(baseW(), "wa=1 hy=.04 lean=4");
    }

    static Map<String, float[]> posesW() {
        return Map.ofEntries(
                Map.entry("base", poseW(false, "")),
                Map.entry("air", poseW(true, "")),
                Map.entry("rise", poseW(true, "lean=1 hy=.08")),
                Map.entry("fall", poseW(true, "lean=8")),
                Map.entry("kick", poseW(true, "wa=.35 hy=.1 lean=-3")),
                Map.entry("help", poseW(true, "lean=20 hd=18")),
                Map.entry("crouch", poseW(false, "hy=-.46 lean=18 hd=-6")),
                Map.entry("squat", poseW(false, "hy=-.26 lean=10")),
                Map.entry(
                        "shield",
                        poseW(
                                false,
                                "hy=-.1 lean=4 two=.9 gx=.5 gy=1.95 gz=.12 lx=.5 ly=1.72 lz=-.1"
                                    + " pit=1 rx=.95 ry=2.35 kx=1 ky=.95 wz=1 jx=.95 jy=1.85 qx=.95"
                                    + " qy=1.4")),
                Map.entry("stun", poseW(false, "hy=-.08 lean=8")),
                Map.entry(
                        "hit",
                        poseW(true, "lean=-24 hd=-18 tw=8 two=.5 gx=.5 gy=2.1 lx=.6 ly=2 wa=.8")),
                Map.entry(
                        "tumble",
                        poseW(
                                true,
                                "lean=-16 hd=-18 two=.6 gx=.3 gy=2.4 gz=.5 lx=.3 ly=2.4 lz=-.5")),
                Map.entry(
                        "down",
                        poseW(
                                false,
                                "hy=-.86 lean=58 hd=14 two=.9 gx=1.15 gy=.12 gz=.4 lx=1.05 ly=.12"
                                    + " lz=-.45")),
                Map.entry("getup", poseW(false, "hy=-.5 lean=30 two=.4 gx=.8 gy=.7 lx=.8 ly=.6")),
                Map.entry(
                        "ledge",
                        poseW(
                                true,
                                "hx=-.12 hy=-.12 lean=8 two=.9 gx=.35 gy=2.05 gz=.25 lx=.4 ly=2.05"
                                    + " lz=-.2 wa=.8 pit=1 rx=.55 ry=1.95 kx=.6 ky=1.95")),
                Map.entry("stepF", poseW(false, "hy=-.14 lean=22 hx=.1")),
                Map.entry("stepB", poseW(false, "hy=-.12 lean=-14 hx=-.12")),
                Map.entry("roll", poseW(false, "hy=-.3 lean=16")),
                Map.entry(
                        "grab", poseW(false, "lean=16 hx=.15 pit=1 rx=1.55 ry=1.75 kx=1.5 ky=1.1")),
                Map.entry(
                        "hold",
                        poseW(
                                false,
                                "lean=5 pit=1 wz=1 rx=1.35 ry=1.75 kx=1.3 ky=1.2 jx=1.3 jy=.8"
                                    + " qx=1.35 qy=1.5")),
                Map.entry("held", poseW(true, "lean=-10 hd=-12 two=.5 gx=.4 gy=1.3 lx=.4 ly=1.3")),
                Map.entry("win", poseW(false, "")),
                Map.entry("select", poseW(false, "")),
                Map.entry("lose", poseW(false, "hy=-.12 lean=8")));
    }

    @SuppressWarnings("unchecked")
    public static final Map<String, float[]>[] POSES =
            new Map[] {poses(0), poses(1), poses(2), poses(3), posesC(), posesW(), null};

    /** 追憶の近衛の、武器ごとの技と姿勢。 */
    @SuppressWarnings("unchecked")
    public static final Map<String, Move>[] ARM_MOVES = new Map[FighterType.Arm.values().length];

    @SuppressWarnings("unchecked")
    public static final Map<String, float[]>[] ARM_POSES = new Map[ARM_MOVES.length];

    static {
        for (var arm : FighterType.Arm.values()) {
            ARM_MOVES[arm.ordinal()] =
                    bake(
                            over(new double[Poses.N], AttendantPoses.base(arm)),
                            AttendantPoses.at(arm, true, ""),
                            true,
                            AttendantMoves.of(arm));
            ARM_POSES[arm.ordinal()] = AttendantPoses.all(arm);
        }
        MOVES[FighterType.ATTENDANT] = ARM_MOVES[0];
        POSES[FighterType.ATTENDANT] = ARM_POSES[0];
    }
}
