package jp.mcserver.core.raid;

/**
 * 格闘ゲーム版「Fallen Arena 3D」の姿勢（§12.6）。
 *
 * <p>関節の角度ではなく<b>手・腰・足の置き場所と武器の向き</b>で書く。体格に依らないため、
 * 同じ姿勢を騎士・ケンタウロス・虚刃の衛士へ移せる（{@link DuelRig}）。
 *
 * <p>座標は原作のまま、足元を原点として x が前、y が上、z が右である。
 * 身長およそ 2.2 の体を前提とした値で、実際の体格への換算は移す側が行う。
 */
final class DuelPose {

    /** 武器と構え。 */
    enum Style {
        /** 白槍の騎士。 */
        LANCE(2.25, "hx 0 hy 1.0 lean 5 tw 34 gx 0.1 gy 1.04 gz 0.6 wa -9 wz 5 "
                + "lx 0.1 ly 0.95 lz -0.6 rx -0.3 kx 0.32", 0.42),
        /** 幻影剣の騎士。 */
        SWORD(1.95, "hx 0 hy 0.97 lean 7 tw 36 gx 0.22 gy 0.98 gz 0.58 wa -20 wz 6 "
                + "lx 0.05 ly 0.92 lz -0.62 rx -0.34 kx 0.36", 0.16),
        /** 覇権の狂王（`raid_species.md` §3）。王笏を杖のように立て、背筋を伸ばして立つ。原作には無い。 */
        SCEPTRE(1.95, "hx 0 hy 1.05 lean 0 tw 12 gx 0.30 gy 1.12 gz 0.66 wa 85 wz 5 "
                + "lx 0.16 ly 0.98 lz -0.60 rx -0.10 kx 0.16", 0.30),
        /** 追憶の近衛（`raid_species.md` §6）の双直剣。両手の切っ先を斜め下へ開いて立つ。ここから下は原作に無い。 */
        TWIN(1.45, "hx 0 hy 1.05 lean 3 tw 14 gx 0.16 gy 0.86 gz 0.62 wa -40 wz 16 "
                + "lx 0.16 ly 0.86 lz -0.62 wb -40 wy 16 rx -0.14 kx 0.18", 0.16),
        /** 双曲刀。腰を落とし、左を前・右を引いて構える。 */
        SABER(1.50, "hx 0 hy 0.99 lean 10 tw 34 gx -0.06 gy 0.98 gz 0.66 wa -34 wz 30 "
                + "lx 0.42 ly 1.02 lz -0.44 wb -8 wy 4 rx -0.28 kx 0.32", 0.16),
        /** 戦斧。柄を斜めに渡し、刃を右後ろへ寝かせる。 */
        AXE(1.60, "hx 0 hy 1.01 lean 7 tw 42 gx 0.12 gy 0.92 gz 0.42 wa 118 wz 34 two 1 rx -0.24 kx 0.26", 0.46),
        /** 大槌。頭を右肩へ担ぐ。 */
        MAUL(1.60, "hx -0.02 hy 1.02 lean 4 tw 38 gx 0.16 gy 1.24 gz 0.34 wa 136 wz 16 two 1 rx -0.22 kx 0.24", 0.48),
        /** 大剣。両手で腰の横へ引き、切っ先を前へ向ける。 */
        GREAT(1.95, "hx 0 hy 1.00 lean 7 tw 40 gx 0.10 gy 0.98 gz 0.44 wa 14 wz 8 two 1 rx -0.26 kx 0.28", 0.26);

        /** 握りから切っ先までの長さ（原作の体格での値）。 */
        final double length;
        /** 地上の構え。 */
        final DuelPose base;
        /** 両手で持つときの、左手の位置（握りから柄の側へ下がる長さ）。 */
        final double secondGrip;

        Style(double length, String base, double secondGrip) {
            this.length = length;
            this.base = new DuelPose(new double[Field.values().length]).with(base);
            this.secondGrip = secondGrip;
        }

        /** 左手にも武器を持つ構えか。 */
        boolean paired() {
            return this == TWIN || this == SABER;
        }

        /** 刃が片側にしか無い武器か。刃のある側を、振る向きへ返す。 */
        boolean edged() {
            return this == SABER || this == AXE;
        }
    }

    /**
     * 姿勢の成分。名前は原作に合わせてある。
     *
     * <p>hx・hy 腰 / lean 前傾 / tw 右肩を引くひねり / hd うつむき / gx・gy・gz 右手 /
     * wa 武器の仰角（0 前・90 上・180 後） / wz 武器の右への振れ / lx・ly・lz 左手 /
     * two 左手を柄へ添える割合 / rx・ry 右足 / kx・ky 左足 / spin 体ごとの回転 /
     * wb 左手の武器の仰角 / wy 左手の武器の左への振れ。角度は度。
     */
    enum Field {
        HX, HY, LEAN, TW, HD, GX, GY, GZ, WA, WZ, LX, LY, LZ, TWO, RX, RY, KX, KY, SPIN, WB, WY
    }

    private final double[] values;

    private DuelPose(double[] values) {
        this.values = values;
    }

    /**
     * 走る姿勢。足・腰・腕が位相に合わせて動く。原作の「走り」と同じ式である。
     *
     * @param phase 足の位相（ラジアン）。2π で左右1歩ずつ
     */
    static DuelPose gait(Style style, double phase) {
        double s = Math.sin(phase);
        double k = Math.cos(phase);
        DuelPose pose = style.base
                .with(Field.RX, s * 0.62).with(Field.RY, Math.max(0, k) * 0.34)
                .with(Field.KX, -s * 0.62).with(Field.KY, Math.max(0, -k) * 0.34)
                .with(Field.HY, 0.93 + Math.abs(s) * 0.07).with(Field.HX, 0.05)
                .with(Field.LEAN, 22).with(Field.TW, 20 + s * 12)
                .with(Field.LX, s * 0.5 + 0.1).with(Field.LY, 1.02 + Math.max(0, s) * 0.2);
        if (style.ordinal() >= Style.TWIN.ordinal()) {
            return carried(style, pose, s, k);
        }
        return style == Style.LANCE
                ? pose.with(Field.GX, 0.15).with(Field.GY, 1.08 + k * 0.02).with(Field.WA, 3 + k)
                : pose.with(Field.GX, -0.35).with(Field.GY, 1.0 + k * 0.03)
                        .with(Field.WA, 200 + k * 2);
    }

    /** 近衛の走り。二刀は両の切っ先を後ろへ流し、両手の武器は担いだまま走る。 */
    private static DuelPose carried(Style style, DuelPose pose, double s, double k) {
        if (style.paired()) {
            return pose.with("lean 26 wz 14 wy 14 gz 0.58 lz -0.58")
                    .with(Field.GX, -0.24 - s * 0.10).with(Field.GY, 0.94 + k * 0.03).with(Field.WA, 202 + k * 2)
                    .with(Field.LX, -0.24 + s * 0.10).with(Field.LY, 0.94 - k * 0.03).with(Field.WB, 202 - k * 2);
        }
        DuelPose held = pose.with("two 1 lean 18");
        for (Field field : new Field[] {Field.GX, Field.GY, Field.GZ, Field.WA, Field.WZ}) {
            held = held.with(field, style.base.get(field));
        }
        return held.with(Field.TW, style.base.get(Field.TW) + s * 8)
                .with(Field.GY, style.base.get(Field.GY) + 0.04 + k * 0.03)
                .with(Field.WA, style.base.get(Field.WA) + k * 2);
    }

    /** 構えて呼吸する姿勢。 */
    static DuelPose breathing(Style style, double phase) {
        double s = Math.sin(phase);
        DuelPose base = style.base;
        return base.with(Field.HY, base.get(Field.HY) - 0.012 + 0.012 * s)
                .with(Field.GY, base.get(Field.GY) + 0.02 * Math.sin(phase - 0.6))
                .with(Field.LY, base.get(Field.LY) + 0.02 * Math.sin(phase - 0.9))
                .with(Field.LEAN, base.get(Field.LEAN) - 0.8 * s)
                .with(Field.HD, 2 * Math.sin(phase - 1.2))
                .with(Field.WA, base.get(Field.WA) + 1.2 * Math.sin(phase - 0.6))
                .with(Field.WB, base.get(Field.WB) + (style.paired() ? 1.2 * Math.sin(phase - 1.1) : 0));
    }

    double get(Field field) {
        return values[field.ordinal()];
    }

    DuelPose with(Field field, double value) {
        double[] copy = values.clone();
        copy[field.ordinal()] = value;
        return new DuelPose(copy);
    }

    /** 「名前 値」を空白で並べた差分を反映した姿勢。書かなかった成分はそのまま残る。 */
    DuelPose with(String changes) {
        double[] copy = values.clone();
        String[] words = changes.isBlank() ? new String[0] : changes.trim().split("\\s+");
        if (words.length % 2 != 0) {
            throw new IllegalArgumentException("姿勢の差分は名前と値の組で書く: " + changes);
        }
        for (int i = 0; i < words.length; i += 2) {
            copy[Field.valueOf(words[i].toUpperCase(java.util.Locale.ROOT)).ordinal()] =
                    Double.parseDouble(words[i + 1]);
        }
        return new DuelPose(copy);
    }

    /** 2つの姿勢の間。{@code t} は 0〜1。 */
    DuelPose toward(DuelPose to, double t) {
        double[] mixed = new double[values.length];
        for (int i = 0; i < mixed.length; i++) {
            mixed[i] = values[i] + (to.values[i] - values[i]) * t;
        }
        return new DuelPose(mixed);
    }

    /** 武器の仰角と体の回転を、{@code near} から見て遠回りにならない表し方へ揃える。 */
    DuelPose near(DuelPose near) {
        return with(Field.WA, wrap(get(Field.WA), near.get(Field.WA)))
                .with(Field.WB, wrap(get(Field.WB), near.get(Field.WB)))
                .with(Field.SPIN, wrap(get(Field.SPIN), near.get(Field.SPIN)));
    }

    private static double wrap(double angle, double near) {
        return angle + 360 * Math.rint((near - angle) / 360);
    }
}
