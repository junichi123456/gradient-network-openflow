package jp.mcserver.core.raid;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 攻撃モーションに添える、武器を持たない側の動き（§12.6）。
 *
 * <p>武器の腕と胴だけが動くと、残りの体が置物に見える。踏み込む脚・構える左腕・
 * 遅れて流れる外套を足し、全身で打っているように見せる。
 *
 * <p><b>すでに動かしている部位には触れない。</b>武器とその親（胴・右腕）は攻撃モーションの側が
 * 決めているため、ここで何を足しても<b>武器の当たり判定の軌道は変わらない</b>。
 */
final class Bracing {

    /** 構えに入るまでの時間（tick）。 */
    private static final int SETTLE_TICKS = 6;

    /** 駆ける脚が1往復する時間（tick）。更新間隔（2tick）で角がつぶれない長さにする。 */
    private static final int STRIDE_TICKS = 12;

    private Bracing() {
    }

    /** 二足の構え。左足を踏み込み、左腕を胸の前へ引く。 */
    static Animation biped(Animation base) {
        Map<String, List<Animation.Keyframe>> tracks = new LinkedHashMap<>();
        guardArm(tracks, base);
        settle(tracks, base, "左足", -20, 10, 12);
        settle(tracks, base, "左すね", 20, 0, -8);
        settle(tracks, base, "右足", 10, -10, -13);
        settle(tracks, base, "右すね", 12, 0, 8);
        trail(tracks, base);
        return base.with(tracks);
    }

    /** 四足の構え。前後の脚を開いて踏ん張る。 */
    static Animation quadruped(Animation base) {
        Map<String, List<Animation.Keyframe>> tracks = new LinkedHashMap<>();
        guardArm(tracks, base);
        settle(tracks, base, "右前足", -16, -6, -10);
        settle(tracks, base, "左前足", -22, 6, 12);
        settle(tracks, base, "右前脛", 14, 0, 6);
        settle(tracks, base, "左前脛", 14, 0, -6);
        settle(tracks, base, "右後足", 18, 6, -10);
        settle(tracks, base, "左後足", 12, -6, 11);
        settle(tracks, base, "右後脛", -14, 0, 6);
        settle(tracks, base, "左後脛", -8, 0, -6);
        trail(tracks, base);
        settle(tracks, base, "尾", 18, 0, 0);
        return base.with(tracks);
    }

    /**
     * 走る区間を持つ技の脚。区間の前後は踏ん張り、区間中は駆ける。
     *
     * @param from 走り出す tick
     * @param to   止まる tick
     */
    static Animation running(Animation base, boolean quadruped, int from, int to) {
        Map<String, List<Animation.Keyframe>> tracks = new LinkedHashMap<>();
        if (quadruped) {
            // 前脚と後脚の組を半周期ずらす（襲歩）。左右はわずかにずらして揃えない
            stride(tracks, "右前足", "右前脛", from, to, 0.00, 38, 62);
            stride(tracks, "左前足", "左前脛", from, to, 0.17, 38, 62);
            stride(tracks, "右後足", "右後脛", from, to, 0.50, 36, 48);
            stride(tracks, "左後足", "左後脛", from, to, 0.67, 36, 48);
            settle(tracks, base, "尾", 38, 0, 0);
        } else {
            stride(tracks, "右足", "右すね", from, to, 0.0, 42, 66);
            stride(tracks, "左足", "左すね", from, to, 0.5, 42, 66);
        }
        guardArm(tracks, base);
        // 風を受けて外套が後ろへ流れる
        settle(tracks, base, "外套", 46, 0, 8);
        settle(tracks, base, "外套裾", 24, 0, 2);
        return base.with(tracks);
    }

    /** 跳躍。しゃがみ、空中で脚を畳み、着地で深く沈む。 */
    static Animation leaping(Animation base, boolean quadruped, int start, int landing) {
        Map<String, List<Animation.Keyframe>> tracks = new LinkedHashMap<>();
        String[][] legs = quadruped
                ? new String[][] {{"右前足", "右前脛"}, {"左前足", "左前脛"},
                        {"右後足", "右後脛"}, {"左後足", "左後脛"}}
                : new String[][] {{"右足", "右すね"}, {"左足", "左すね"}};
        for (int i = 0; i < legs.length; i++) {
            boolean hind = quadruped && i >= 2;
            double side = i % 2 == 0 ? -1 : 1;
            double sign = hind ? -1 : 1;
            double fold = i % 2 == 0 ? 1 : 0.8;
            tracks.put(legs[i][0], List.of(key(0, 0, 0, 0),
                    key(start, -18 * sign, 0, 8 * side), key(start + 8, 14, 0, 4 * side),
                    key(start + 20, -52 * fold * (hind ? 0.4 : 1), 0, 6 * side),
                    key(landing - 6, -30 * fold * (hind ? 0.4 : 1), 0, 8 * side),
                    key(landing, -16 * sign, 0, 12 * side),
                    key(base.durationTicks(), 0, 0, 6 * side)));
            tracks.put(legs[i][1], List.of(key(0, 0, 0, 0), key(start, 30 * sign, 0, 0),
                    key(start + 8, 4, 0, 0), key(start + 20, 78 * fold, 0, 0),
                    key(landing - 6, 34 * fold, 0, 0), key(landing, 26 * sign, 0, -6 * side),
                    key(base.durationTicks(), 0, 0, -4 * side)));
        }
        guardArm(tracks, base);
        // 上昇で押さえつけられ、落下で舞い上がる
        tracks.put("外套", List.of(key(0, 6, 0, -8), key(start, 14, 0, -8),
                key(start + 14, -8, 0, 0), key(landing - 10, 74, 0, 0), key(landing, 60, 0, 0),
                key(Math.min(base.durationTicks(), landing + 14), 6, 0, -8)));
        tracks.put("外套裾", List.of(key(0, 4, 0, 0), key(start + 14, -6, 0, 0),
                key(landing - 10, 34, 0, 0), key(landing, 40, 0, 0),
                key(Math.min(base.durationTicks(), landing + 18), 4, 0, 0)));
        return base.with(tracks);
    }

    /** 左腕を曲げて胸の前に構える。 */
    private static void guardArm(Map<String, List<Animation.Keyframe>> tracks, Animation base) {
        settle(tracks, base, "左腕", -26, 0, 14);
        settle(tracks, base, "左前腕", -74, -18, -10);
    }

    /** 外套は体より遅れて流れ、終わりに戻りきらない。 */
    private static void trail(Map<String, List<Animation.Keyframe>> tracks, Animation base) {
        int end = base.durationTicks();
        int middle = Math.max(2, end / 2);
        tracks.put("外套", List.of(key(0, 6, 0, -8), key(middle, 28, 6, 4), key(end, 16, -6, -10)));
        tracks.put("外套裾", List.of(key(0, 4, 0, 0),
                key(Math.max(3, end * 2 / 3), 30, 0, 6), key(end, 18, 0, -6)));
    }

    private static void settle(Map<String, List<Animation.Keyframe>> tracks, Animation base,
                               String part, double x, double y, double z) {
        int end = base.durationTicks();
        int settle = Math.min(SETTLE_TICKS, Math.max(1, end / 3));
        tracks.put(part, List.of(key(0, 0, 0, 0),
                key(settle, x, y, z).with(Animation.Easing.EASE_OUT), key(end, x, y, z)));
    }

    /**
     * 1本の脚の駆ける動き。
     *
     * @param phase 周期の中でのずれ（0〜1）
     * @param swing 付け根の振れ幅（度）
     * @param knee  前へ運ぶあいだの膝の曲がり（度）
     */
    private static void stride(Map<String, List<Animation.Keyframe>> tracks, String upper,
                               String lower, int from, int to, double phase, double swing,
                               double knee) {
        List<Animation.Keyframe> hip = new ArrayList<>(List.of(key(0, 0, 0, 0)));
        List<Animation.Keyframe> shin = new ArrayList<>(List.of(key(0, 0, 0, 0)));
        for (int tick = Math.max(from, 1); tick <= to; tick += 2) {
            double angle = Math.PI * 2 * ((double) (tick - from) / STRIDE_TICKS + phase);
            hip.add(key(tick, -swing * Math.sin(angle), 0, 0).with(Animation.Easing.LINEAR));
            // 脚が後ろから前へ戻るあいだだけ膝を畳む
            shin.add(key(tick, 6 + knee * Math.max(0, Math.cos(angle)), 0, 0)
                    .with(Animation.Easing.LINEAR));
        }
        tracks.put(upper, hip);
        tracks.put(lower, shin);
    }

    private static Animation.Keyframe key(int tick, double x, double y, double z) {
        return new Animation.Keyframe(tick, new Transform(Vec3.ZERO, new Vec3(x, y, z), Vec3.ONE));
    }
}
