package jp.mcserver.core.arena;

import java.util.HashMap;
import java.util.Map;

/**
 * 追憶の近衛の、技以外の姿勢。構えはレイドの近衛（{@code DuelPose.Style}）と同じ形である。
 *
 * <p>左手の武器は wb（上下の向き）と wy（横の向き。右手の wz と鏡合わせ）で書く。
 */
final class AttendantPoses {

    private AttendantPoses() {
    }

    /** 地上の構え。 */
    static String base(FighterType.Arm arm) {
        return switch (arm) {
            // 切っ先を下げ、力を抜いて立つ
            case TWIN -> "hy=.97 lean=9 tw=26 hd=-7 gx=.06 gy=.9 gz=.7 wa=-30 wz=30 lx=.3 ly=.9 lz=-.62"
                    + " wb=-30 wy=12 rx=-.34 kx=.34";
            // 腰を落とし、左を前・右を引く
            case SABER -> "hy=.91 lean=17 tw=40 hd=-9 gx=-.06 gy=.98 gz=.66 wa=-32 wz=30 lx=.5 ly=.95"
                    + " lz=-.6 wb=-12 wy=8 rx=-.42 kx=.42";
            // 片手で提げ、刃を右後ろの床すれすれに引く
            case AXE -> "hy=.9 lean=20 tw=58 hd=-12 gx=-.16 gy=.9 gz=.66 wa=-14 wz=128 lx=.56 ly=1.06"
                    + " lz=-.34 rx=-.46 kx=.44";
            // 柄を頬の横へ引き上げ、切っ先を相手へ据える
            case GREAT -> "hy=.94 lean=2 tw=66 hd=-4 gx=-.1 gy=1.5 gz=.4 wa=2 two=1 rx=-.5 kx=.44";
            // 頭を右肩へ担ぎ、重さを受けて立つ
            case MAUL -> "hx=-.02 hy=.99 lean=4 tw=24 hd=-6 gx=.18 gy=1.26 gz=.3 wa=132 wz=12 two=1"
                    + " rx=-.22 kx=.24";
        };
    }

    private static String pick(FighterType.Arm arm, String... per) {
        return " " + per[Math.min(arm.ordinal(), per.length - 1)];
    }

    /** 構えからの差分で書いた姿勢。 */
    static double[] at(FighterType.Arm arm, boolean air, String changes) {
        double[] pose = MoveTable.over(new double[Poses.N], base(arm));
        if (air) {
            pose = MoveTable.over(pose, "hy=1.12 lean=8 rx=-.34 ry=.2 kx=.24 ky=.46" + pick(arm,
                    "gx=-.02 gy=1.25 gz=.62 wa=200 wz=-10 lx=-.02 ly=1.25 lz=-.62 wb=200 wy=-10",
                    "gx=-.02 gy=1.3 gz=.62 wa=188 wz=-24 lx=-.02 ly=1.3 lz=-.62 wb=188 wy=-24",
                    "gx=-.1 gy=1.25 gz=.62 wa=200 wz=-6 lx=.4 ly=1.4 lz=-.5",
                    "gx=.05 gy=1.35 gz=.46 wa=168 wz=-6",
                    "gx=.16 gy=1.38 gz=.34 wa=138 wz=6"));
        }
        return MoveTable.over(pose, changes);
    }

    private static float[] pose(FighterType.Arm arm, boolean air, String changes, String... per) {
        return MoveTable.floats(at(arm, air, changes + (per.length == 0 ? "" : pick(arm, per))));
    }

    /** 左手を空けて使う姿勢。両手で持つ武器からは手を離し、左手の剣は上へ向けて逃がす。 */
    private static final String FREE = " two=0 wb=100 wy=0 ";

    static Map<String, float[]> all(FighterType.Arm arm) {
        Map<String, float[]> all = new HashMap<>();
        all.put("base", pose(arm, false, ""));
        all.put("air", pose(arm, true, ""));
        all.put("rise", pose(arm, true, "hy=1.18 lean=2 rx=-.18 ry=.08 kx=.28 ky=.55",
                "gy=1.15 wa=214 ly=1.15 wb=214", "gy=1.2 wa=206 ly=1.2 wb=206", "gy=1.1 wa=214 ly=1.6",
                "gy=1.2 wa=186", "gy=1.3 wa=150"));
        all.put("fall", pose(arm, true, "hy=1.12 lean=10 rx=-.35 ry=.35 kx=.3 ky=.3",
                "gx=-.1 gy=1.6 wa=150 ly=1.6 lx=-.1 wb=150", "gx=-.1 gy=1.62 wa=140 lx=-.1 ly=1.62 wb=140",
                "gy=1.6 wa=150 ly=1.75 lz=-.7", "gy=1.62 wa=138", "gy=1.6 wa=112"));
        all.put("crouch", pose(arm, false, "hy=.66 lean=26 rx=-.48 kx=.44",
                "gx=.1 gy=.62 wa=-8 wz=40 lx=.42 ly=.66 wb=-6 wy=14", "gx=.06 gy=.68 wa=-6 wz=40 lx=.54 ly=.7 wb=-4 wy=10",
                "gy=.66 wa=-4 ly=.72", "gy=1.16 gx=0 wa=0 tw=60", "gx=.2 gy=.95 wa=140"));
        all.put("squat", pose(arm, false, "hy=.76 lean=16 rx=-.34 kx=.36",
                "gy=.78 ly=.78", "gy=.82 ly=.82", "gy=.78 ly=.9", "gy=1.3", "gy=1.08"));
        all.put("shield", pose(arm, false, "hy=.86 lean=-2 tw=8 rx=-.42 kx=.36",
                "gx=.5 gy=1.2 gz=.34 wa=66 wz=-34 lx=.5 ly=1.2 lz=-.34 wb=66 wy=-34",
                "gx=.5 gy=1.2 gz=.34 wa=60 wz=-40 lx=.5 ly=1.2 lz=-.34 wb=60 wy=-40",
                "gx=.5 gy=1.1 gz=.4 wa=84 wz=0 lx=.52 ly=1.6 lz=.1", "gx=.5 gy=1.5 gz=.4 wa=-76 wz=0",
                "gx=.5 gy=1.0 gz=.3 wa=84 wz=0"));
        all.put("stun", pose(arm, false, "hy=.8 lean=28 hd=25 tw=20 gx=.3 gy=.75 gz=.5 wa=-40 wz=10 lx=.3 ly=.7"
                + " lz=-.5 wb=-40 wy=10 rx=-.3 kx=.3 two=0"));
        all.put("hit", pose(arm, true, "hy=.98 lean=-26 hd=-20 tw=10 gx=.1 gy=1.7 gz=.6 wa=60 wz=10 lx=.3 ly=1.75"
                + " lz=-.6 wb=70 wy=10 rx=-.1 ry=.1 kx=.5 ky=.3 two=0"));
        all.put("tumble", pose(arm, true, "hy=1.1 lean=-14 hd=-20 tw=0 gx=-.3 gy=1.9 gz=.6 wa=100 wz=0 lx=.1 ly=2"
                + " lz=-.6 wb=80 wy=0 rx=-.15 ry=.5 kx=.3 ky=.65 two=0"));
        all.put("down", pose(arm, false, "hy=.3 hx=0 lean=-78 hd=0 tw=10 gx=-.7 gy=.25 gz=.7 wa=178 wz=0 lx=-.8 ly=.2"
                + " lz=-.8 wb=178 wy=0 rx=.75 ry=0 kx=.85 ky=.05 two=0"));
        all.put("ledge", pose(arm, true, FREE + "hy=.75 lean=6 tw=20 gx=-.15 gy=.55 gz=.6 wa=-100 wz=0 lx=.42 ly=1.95"
                + " lz=-.25 rx=-.1 ry=-.05 kx=.12 ky=.15"));
        all.put("stepF", pose(arm, false, "hy=.76 hx=.12 lean=32 tw=10 rx=-.66 ry=.1 kx=.55",
                "gx=-.25 gy=.95 wa=192 wz=-10 lx=-.25 ly=.95 wb=192 wy=-10",
                "gx=-.25 gy=.98 wa=188 wz=-26 lx=-.25 ly=.98 wb=188 wy=-26",
                "gx=-.36 gy=.86 wa=192 wz=0 lx=.3 ly=1.1", "gx=-.14 gy=1 wa=176", "gx=.2 gy=1.1 wa=146"));
        all.put("stepB", pose(arm, false, "hy=.78 hx=-.14 lean=-16 tw=28 rx=-.6 kx=.5 ky=.12",
                "gx=.3 gy=1.1 wa=10 lx=.35 ly=1.15 wb=10", "gx=.3 gy=1.1 wa=10 lx=.4 ly=1.15 wb=14",
                "gy=.95 wa=-10", "gy=1.4 wa=8", "gy=1.2 wa=120"));
        all.put("grab", pose(arm, false, FREE + "lean=20 tw=45 hx=.15 lx=1 ly=1.4 lz=-.15 gx=-.3 gy=1.05 kx=.55",
                "wa=190 wz=0", "wa=190 wz=0", "wa=190 wz=0", "wa=176", "wa=132 gx=-.05"));
        all.put("hold", pose(arm, false, FREE + "lean=6 tw=48 hx=.05 lx=.85 ly=1.6 lz=-.1 gx=-.3 gy=1 kx=.4",
                "wa=196 wz=0", "wa=196 wz=0", "wa=196 wz=0", "wa=176", "wa=132 gx=-.05"));
        all.put("held", pose(arm, true, "hy=1.15 lean=-10 hd=-10 gx=.1 gy=.75 wa=-80 wz=0 lx=-.3 ly=1.0 wb=-80 wy=0"
                + " rx=-.05 ry=.12 kx=.1 ky=.2 two=0"));
        all.put("win", pose(arm, false, "hy=1.03 lean=-5 hd=8 tw=20 rx=-.26 kx=.26",
                "gx=.2 gy=.98 gz=.8 wa=-30 wz=72 lx=.2 ly=.98 lz=-.8 wb=-30 wy=72",
                "gx=.5 gy=1.2 gz=.2 wa=62 wz=-30 lx=.1 ly=1 lz=-.76 wb=-20 wy=80",
                "gx=.5 gy=1.66 gz=.3 wa=-88 wz=0 lx=-.05 ly=1 lz=-.6", "gx=.16 gy=1.3 gz=.36 wa=138",
                "gx=.5 gy=1.7 gz=.1 wa=-88 wz=0"));
        all.put("select", pose(arm, false, ""));
        all.put("lose", pose(arm, false, "hy=.55 lean=24 hd=20 gx=.5 gy=1.1 gz=.3 wa=-88 wz=0 lx=.35 ly=.5 wb=-10 wy=40"
                + " rx=-.55 kx=.4 two=0"));
        return Map.copyOf(all);
    }
}
