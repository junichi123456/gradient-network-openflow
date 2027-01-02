package jp.mcserver.core.raid;

import java.util.List;

/**
 * 格闘ゲーム版の技（§12.6）。姿勢のキーと、武器が当たる区間を持つ。
 *
 * <p><b>時間は原作のフレーム（毎秒60）のまま持つ。</b>tick（毎秒20）への割り当ては
 * {@link DuelScript} が行う。振りは原作の速さのまま、構えだけを延ばすためである。
 *
 * @param name     原作での技の名前
 * @param frames   技の長さ
 * @param hitFrom  武器が当たり始めるフレーム
 * @param hitTo    武器が当たり終わるフレーム
 * @param keys     姿勢のキー。先頭は構え
 */
record DuelMove(String name, DuelPose.Style style, int frames, int hitFrom, int hitTo,
                List<Key> keys) {

    /** キーへ向かう緩急。 */
    enum Ease {
        SMOOTH, OUT, IN, LINEAR;

        double apply(double t) {
            return switch (this) {
                case SMOOTH -> t * t * (3 - 2 * t);
                case OUT -> 1 - Math.pow(1 - t, 3);
                case IN -> t * t;
                case LINEAR -> t;
            };
        }
    }

    record Key(int frame, DuelPose pose, Ease ease) {
    }

    /** 直前のキーからの差分で書いたキー。{@code changes} が null なら構えへ戻る。 */
    record Step(int frame, Ease ease, String changes) {
    }

    /** 構え以外のすべてのキーに差分を加えた同じ技。体格に合わせて間合いを直すときに使う。 */
    DuelMove adjusted(String changes) {
        List<Key> moved = new java.util.ArrayList<>(keys);
        for (int i = 1; i < moved.size() - 1; i++) {
            Key key = moved.get(i);
            moved.set(i, new Key(key.frame(), key.pose().with(changes), key.ease()));
        }
        return new DuelMove(name, style, frames, hitFrom, hitTo, List.copyOf(moved));
    }

    /** 振りかぶりきるフレーム（当たり始める前の最後のキー）。 */
    int windupFrame() {
        int frame = 0;
        for (Key key : keys) {
            if (key.frame() < hitFrom) {
                frame = key.frame();
            }
        }
        return frame;
    }

    /** 振り切るフレーム（当たり始めたあとの最初のキー）。 */
    int followFrame() {
        return keys.stream().mapToInt(Key::frame).filter(frame -> frame > hitFrom)
                .findFirst().orElse(hitTo);
    }

    /** 指定したフレームの姿勢。 */
    DuelPose at(double frame) {
        Key before = keys.get(0);
        for (Key key : keys) {
            if (frame <= key.frame()) {
                int span = key.frame() - before.frame();
                return span == 0 ? key.pose() : before.pose().toward(key.pose(),
                        key.ease().apply((frame - before.frame()) / span));
            }
            before = key;
        }
        return before.pose();
    }

    private static final Ease SMOOTH = Ease.SMOOTH;
    private static final Ease OUT = Ease.OUT;
    static final String BACK = null;

    static Step key(int frame, Ease ease, String changes) {
        return new Step(frame, ease, changes);
    }

    /**
     * @param wide 横へ薙ぐ技か。突きと縦斬りは、右手で持っていても切っ先が体の正面へ来るように
     *             武器の振れを補う。薙ぐ技では補わない
     */
    static DuelMove move(DuelPose.Style style, String name, int frames, int hitFrom,
                                 int hitTo, boolean wide, Step... steps) {
        DuelPose current = style.base;
        List<Key> keys = new java.util.ArrayList<>(List.of(new Key(0, current, SMOOTH)));
        for (Step step : steps) {
            if (step.changes() == null) {
                current = style.base.near(current);
            } else {
                current = current.with(step.changes());
                if (!wide && !(" " + step.changes()).contains(" wz ")) {
                    double forward = Math.cos(Math.toRadians(current.get(DuelPose.Field.WA)));
                    double turn = Math.toDegrees(Math.asin(Math.min(0.9,
                            current.get(DuelPose.Field.GZ) * 0.95 / style.length)));
                    current = current.with(DuelPose.Field.WZ, Math.abs(forward) < 0.3
                            ? 0 : -Math.signum(forward) * turn);
                }
                if (!wide && style.paired() && !(" " + step.changes()).contains(" wy ")) {
                    double forward = Math.cos(Math.toRadians(current.get(DuelPose.Field.WB)));
                    double turn = Math.toDegrees(Math.asin(Math.max(-0.9, Math.min(0.9,
                            -current.get(DuelPose.Field.LZ) * 0.95 / style.length))));
                    current = current.with(DuelPose.Field.WY, Math.abs(forward) < 0.3
                            ? 0 : -Math.signum(forward) * turn);
                }
            }
            keys.add(new Key(step.frame(), current, step.ease()));
        }
        return new DuelMove(name, style, frames, hitFrom, hitTo, List.copyOf(keys));
    }

    // ------------------------------------------------------------ 技
    // 値は原作の js/moves.js から機械的に写したもの。手で直さないこと

    /** 突き（原作の jab）。 */
    static final DuelMove LANCE_JAB = move(DuelPose.Style.LANCE, "突き", 19, 5, 7, false,
            key(3, SMOOTH, "gx -0.15 gy 1.25 wa 0 tw 50 wz 0"),
            key(6, OUT, "gx 0.85 gy 1.32 gz 0.4 tw -20 lean 9 hx 0.1 wa 1"),
            key(9, SMOOTH, ""),
            key(19, SMOOTH, BACK));

    /** 二段突き（原作の jab2）。 */
    static final DuelMove LANCE_JAB2 = move(DuelPose.Style.LANCE, "二段突き", 21, 5, 7, false,
            key(3, SMOOTH, "gx 0 gy 1.35 wa 8 tw 40"),
            key(6, OUT, "gx 0.9 gy 1.4 gz 0.4 tw -25 lean 10 hx 0.16 wa 6"),
            key(9, SMOOTH, ""),
            key(21, SMOOTH, BACK));

    /** 払い突き（原作の jab3）。 */
    static final DuelMove LANCE_JAB3 = move(DuelPose.Style.LANCE, "払い突き", 34, 8, 11, false,
            key(6, SMOOTH, "gx -0.3 gy 1.2 wa -4 tw 58 hx -0.08"),
            key(9, OUT, "gx 1.02 gy 1.3 gz 0.35 tw -32 lean 15 hx 0.25 wa 3 kx 0.6"),
            key(16, SMOOTH, ""),
            key(34, SMOOTH, BACK));

    /** 長槍突き（原作の ftilt）。 */
    static final DuelMove LANCE_FTILT = move(DuelPose.Style.LANCE, "長槍突き", 32, 9, 13, false,
            key(7, SMOOTH, "gx -0.4 gy 1.2 wa -2 tw 62 hx -0.12 lean 0"),
            key(10, OUT, "gx 1.08 gy 1.3 gz 0.32 tw -35 lean 16 hx 0.28 wa 0 kx 0.65"),
            key(16, SMOOTH, ""),
            key(32, SMOOTH, BACK));

    /** 半月払い（原作の utilt）。 */
    static final DuelMove LANCE_UTILT = move(DuelPose.Style.LANCE, "半月払い", 32, 6, 13, false,
            key(5, SMOOTH, "gx 0.55 gy 1.2 wa -10 tw 20 hy 0.9"),
            key(14, OUT, "gx -0.1 gy 2.05 wa 165 tw 30 hy 1.05 lean -8 lx -0.2 ly 1.4"),
            key(18, SMOOTH, ""),
            key(32, SMOOTH, BACK));

    /** 足払い（原作の dtilt）。 */
    static final DuelMove LANCE_DTILT = move(DuelPose.Style.LANCE, "足払い", 28, 6, 11, true,
            key(5, SMOOTH,
                    "hy 0.72 gx 0.3 gy 0.62 gz 0.5 wa -4 wz 85 tw 60 lean 16 rx -0.5 kx 0.45"),
            key(12, OUT, "gx 0.45 gy 0.55 gz 0.05 wz -75 tw -45 lean 24"),
            key(15, SMOOTH, ""),
            key(28, SMOOTH, BACK));

    /** 一閃突き（原作の fsmash）。 */
    static final DuelMove LANCE_FSMASH = move(DuelPose.Style.LANCE, "一閃突き", 54, 17, 21, false,
            key(13, SMOOTH,
                    "gx -0.55 gy 1.12 gz 0.55 wa -1 tw 72 hx -0.3 lean -4 hy 0.86 rx -0.6 kx 0.45 "
                            + "lx 0.55 ly 1.35"),
            key(18, OUT,
                    "gx 1.12 gy 1.26 gz 0.3 tw -42 lean 24 hx 0.5 wa 0 kx 1 rx -0.5 lx -0.5 ly "
                            + "1.1"),
            key(30, SMOOTH, ""),
            key(54, SMOOTH, BACK));

    /** 天貫（原作の usmash）。 */
    static final DuelMove LANCE_USMASH = move(DuelPose.Style.LANCE, "天貫", 50, 14, 20, false,
            key(11, SMOOTH, "hy 0.7 gx 0.32 gy 0.78 wa 84 tw 30 lean 6 two 1"),
            key(15, OUT, "hy 1.18 gx 0.32 gy 1.95 wa 90 tw 5 lean -4 rx -0.18 kx 0.2"),
            key(25, SMOOTH, ""),
            key(50, SMOOTH, BACK));

    /** 旋風槍（原作の dsmash）。 */
    static final DuelMove LANCE_DSMASH = move(DuelPose.Style.LANCE, "旋風槍", 50, 10, 21, false,
            key(9, SMOOTH, "hy 0.74 gx 0.5 gy 0.62 gz 0.1 wa -3 tw 0 lean 16 spin -30 two 0"),
            key(22, OUT, "spin 690"),
            key(27, SMOOTH, "spin 720"),
            key(50, SMOOTH, "hy 1 gx 0.1 gy 1.04 gz 0.6 wa -9 tw 34 lean 5"));

    /** 流星槍（原作の dair）。 */
    static final DuelMove LANCE_DAIR = move(DuelPose.Style.LANCE, "流星槍", 46, 14, 18, false,
            key(12, SMOOTH, "gx 0.3 gy 1.85 wa -88 tw 10 two 1 ry 0.7 ky 0.75 lean 4"),
            key(15, OUT, "gx 0.3 gy 1.05 wa -90 ry 0.55 ky 0.7 lean 16"),
            key(27, SMOOTH, ""),
            key(46, SMOOTH, BACK));

    /** ランスチャージ（原作の sspecial）。 */
    static final DuelMove LANCE_SSPECIAL = move(DuelPose.Style.LANCE, "ランスチャージ", 62, 15, 36, false,
            key(13, SMOOTH, "gx -0.25 gy 1.05 gz 0.5 wa 0 tw 45 lean 14 hy 0.85 rx -0.55 kx 0.3"),
            key(17, OUT,
                    "gx 0.75 gy 1.15 gz 0.3 wa 0 tw -35 lean 32 hx 0.2 kx 0.75 rx -0.75 ry "
                            + "0.2"),
            key(36, SMOOTH, ""),
            key(62, SMOOTH, BACK));

    /** 反撃の一突き（原作の counter）。 */
    static final DuelMove LANCE_COUNTER = move(DuelPose.Style.LANCE, "反撃の一突き", 36, 7, 12, false,
            key(4, SMOOTH, "gx -0.4 gy 1.2 wa 0 tw 65"),
            key(8, OUT, "gx 1.1 gy 1.3 gz 0.3 wa 0 tw -42 lean 22 hx 0.4 kx 0.9"),
            key(18, SMOOTH, ""),
            key(36, SMOOTH, BACK));

    /** 袈裟斬り（原作の jab）。 */
    static final DuelMove SWORD_JAB = move(DuelPose.Style.SWORD, "袈裟斬り", 20, 5, 8, true,
            key(4, SMOOTH, "gx 0.15 gy 1.6 wa 60 wz 70 tw 55"),
            key(8, OUT, "gx 0.7 gy 1.05 gz 0.15 wa -25 wz -50 tw -25 lean 14 hx 0.1"),
            key(10, SMOOTH, ""),
            key(20, SMOOTH, BACK));

    /** 逆袈裟（原作の jab2）。 */
    static final DuelMove SWORD_JAB2 = move(DuelPose.Style.SWORD, "逆袈裟", 22, 3, 7, true,
            key(2, SMOOTH, "gx 0.65 gy 1 gz 0.15 wa -25 wz -60 tw -25"),
            key(7, OUT, "gx 0.5 gy 1.5 gz 0.4 wa 35 wz 60 tw 30 lean 4"),
            key(10, SMOOTH, ""),
            key(22, SMOOTH, BACK));

    /** 幻影の一太刀（原作の jab3）。 */
    static final DuelMove SWORD_JAB3 = move(DuelPose.Style.SWORD, "幻影の一太刀", 38, 8, 12, false,
            key(7, SMOOTH, "gx -0.1 gy 1.95 wa 140 tw 55 hx -0.05"),
            key(12, OUT, "gx 0.85 gy 0.95 wa -45 tw -25 lean 22 hx 0.28 kx 0.65 gz 0.35"),
            key(18, SMOOTH, ""),
            key(38, SMOOTH, BACK));

    /** 横薙ぎ（原作の ftilt）。 */
    static final DuelMove SWORD_FTILT = move(DuelPose.Style.SWORD, "横薙ぎ", 33, 8, 13, true,
            key(7, SMOOTH, "gx 0 gy 1.35 gz 0.55 wa 4 wz 105 tw 72 hx -0.1"),
            key(13, OUT, "gx 0.55 gy 1.2 gz 0.05 wa 0 wz -80 tw -45 lean 14 hx 0.24 kx 0.6"),
            key(18, SMOOTH, ""),
            key(33, SMOOTH, BACK));

    /** 昇月（原作の utilt）。 */
    static final DuelMove SWORD_UTILT = move(DuelPose.Style.SWORD, "昇月", 33, 6, 13, false,
            key(5, SMOOTH, "gx 0.55 gy 0.8 wa -30 tw 10 hy 0.85 lean 16"),
            key(14, OUT, "gx -0.05 gy 2.05 wa 170 tw 40 hy 1.06 lean -8"),
            key(18, SMOOTH, ""),
            key(33, SMOOTH, BACK));

    /** 巨剣断（原作の fsmash）。 */
    static final DuelMove SWORD_FSMASH = move(DuelPose.Style.SWORD, "巨剣断", 58, 17, 22, false,
            key(15, SMOOTH,
                    "gx -0.35 gy 2 gz 0.5 wa 130 wz 40 tw 68 hx -0.25 lean -14 hy 0.9 rx -0.55 kx "
                            + "0.4 lx 0.5 ly 1.4"),
            key(22, OUT,
                    "gx 0.85 gy 0.85 gz 0.3 wa -28 wz -32 tw -30 lean 30 hx 0.42 hy 0.82 kx 0.85 "
                            + "rx -0.55 lx -0.45 ly 1.1"),
            key(34, SMOOTH, ""),
            key(58, SMOOTH, BACK));

    /** 天輪（原作の usmash）。 */
    static final DuelMove SWORD_USMASH = move(DuelPose.Style.SWORD, "天輪", 52, 12, 19, false,
            key(11, SMOOTH, "gx 0.6 gy 0.75 wa -25 tw 0 hy 0.74 lean 20"),
            key(20, OUT, "gx -0.25 gy 2.05 wa 205 tw 50 hy 1.1 lean -14 rx -0.2 kx 0.25"),
            key(27, SMOOTH, ""),
            key(52, SMOOTH, BACK));

    /** 双月（原作の dsmash）。 */
    static final DuelMove SWORD_DSMASH = move(DuelPose.Style.SWORD, "双月", 52, 10, 21, false,
            key(9, SMOOTH, "gx 0.55 gy 0.95 gz 0.2 wa 0 tw 10 hy 0.8 lean 10 spin -45"),
            key(23, OUT, "spin 690"),
            key(28, SMOOTH, "spin 720"),
            key(52, SMOOTH, "hx 0 hy 0.97 lean 7 tw 36 gx 0.22 gy 0.98 gz 0.58 wa -20 wz 6"));

    /** 幻影斬（原作の sspecial）。 */
    static final DuelMove SWORD_SSPECIAL = move(DuelPose.Style.SWORD, "幻影斬", 52, 18, 23, false,
            key(11, SMOOTH, "gx -0.35 gy 1.05 wa 185 tw 62 lean 24 hy 0.84 rx -0.5 kx 0.5"),
            key(18, SMOOTH, ""),
            key(23, OUT, "gx 0.85 gy 1.35 gz 0.35 wa 10 tw -30 lean 20 hx 0.2 kx 0.75"),
            key(32, SMOOTH, ""),
            key(52, SMOOTH, BACK));
}
