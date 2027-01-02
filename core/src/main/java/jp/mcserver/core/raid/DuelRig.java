package jp.mcserver.core.raid;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import jp.mcserver.core.raid.DuelPose.Field;

/**
 * 格闘ゲーム版の姿勢を、個体の骨格の動きへ移す（§12.6）。
 *
 * <p>原作の姿勢は手・腰・足の置き場所で書かれている。ここで個体の体格に合わせて
 * 置き場所を換算し、<b>肩から手・腰から足を結ぶ関節の曲げを逆算する</b>。
 * 二足の体（騎士の第一形態・虚刃の衛士）にも、馬の体を持つ第二形態にも同じ姿勢を使える。
 *
 * <p>外套と尾は、体の動きに引かれて遅れて揺れる鎖として計算する。
 *
 * <p>結果は 1 tick ごとのキーフレームになる。<b>実行時の計算は増えない。</b>
 */
final class DuelRig {

    /** 原作の体格。腕の長さ、足の長さ、肩の高さ（腰の上から）と横の位置。 */
    private static final double DUEL_ARM = 0.87;
    private static final double DUEL_SHOULDER_Y = 0.54;
    private static final double DUEL_SHOULDER_X = 0.42;
    private static final double DUEL_WAIST = 0.13;

    /** 腕を伸ばしきっても届かないとき、関節の隙間として許す伸び。 */
    private static final double SLACK = 1.04;

    /** 突きの切っ先を下げる高さ（ブロック）。プレイヤーは個体よりずっと背が低い。 */
    private static final double AIM_HEIGHT = 1.2;

    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final Vec3 FORWARD = new Vec3(0, 0, 1);
    private static final Vec3 RIGHT = new Vec3(-1, 0, 0);

    /**
     * 脚の動かし方と、体の傾き・風。
     *
     * @param stride 駆ける脚の振れ幅（0 なら姿勢のとおりに踏ん張る）
     * @param phase  駆ける脚の位相（ラジアン）
     * @param bank   体ごとの横への傾き（度）
     * @param wind   前から受ける風。走る速さに応じて外套が流れる
     * @param air    脚を地面から離して畳む割合
     * @param rear   馬の体が後脚で立ち上がる割合
     * @param line   二足の足を、体の真ん中の線へ寄せて運ぶ割合
     */
    record Footing(double stride, double phase, double bank, double wind, double air,
                   double rear, double line) {

        static final Footing PLANTED = new Footing(0, 0, 0, 0.004, 0, 0);

        Footing(double stride, double phase, double bank, double wind, double air, double rear) {
            this(stride, phase, bank, wind, air, rear, 0);
        }

        static Footing run(double stride, double phase) {
            return new Footing(stride, phase, 0, 0.004 + 0.022 * stride, 0, 0);
        }

        /** 歩き。足を1本の線の上へ運び、膝をまっすぐ前へ出す（がに股にしない）。 */
        static Footing walk(double phase) {
            return new Footing(1, phase, 0, 0.026, 0, 0, 1);
        }

        Footing banked(double degrees) {
            return new Footing(stride, phase, degrees, wind, air, rear, line);
        }

        static Footing airborne(double air) {
            return new Footing(0, 0, 0, 0.02, air, 0);
        }

        static Footing rearing(double rear) {
            return new Footing(0, 0, 0, 0.004, 0, rear);
        }
    }

    /** 立ち上がりきったときの、馬の体の傾き（度）。 */
    private static final double REAR_DEGREES = 30;

    /** 歩くときの足の左右の開き。腰の幅に対する割合。 */
    private static final double LINE_WIDTH = 0.65;

    /** 切っ先を地面へ潜らせない高さ。 */
    private static final double TIP_CLEARANCE = 0.06;

    /** 左手の武器の部位名。 */
    static final String SECOND = "副剣";

    private final Rig rig;
    private final DuelPose.Style style;
    private final String body;
    private final String weapon;
    /** 左手の武器。持たない個体では null。 */
    private final String second;
    private final boolean horse;
    private final double arm;
    private final double upperArm;
    private final double leg;
    /** 構えの角度。同じ姿勢の表し方が複数あるとき、これに近いほうを選ぶ。 */
    private final Map<String, Vec3> reference = new LinkedHashMap<>();

    DuelRig(Rig rig, DuelPose.Style style) {
        this.rig = rig;
        this.style = style;
        this.body = rig.root().name();
        this.horse = rig.partNames().contains("馬胴");
        this.weapon = List.of("槍", "王笏", "剣").stream().filter(rig.partNames()::contains)
                .findFirst().orElseThrow();
        this.second = rig.partNames().contains(SECOND) ? SECOND : null;
        this.upperArm = -at("右前腕").y();
        this.arm = upperArm - at(weapon).y();
        this.leg = horse ? 1.5 : at(body).y() + at("右足").y();
        Frame stance = new Frame(style.base, Footing.PLANTED);
        Map<String, Skeleton.Mat4> world = stance.solve(stance.flat, stance.secondFlat, new LinkedHashMap<>());
        world.keySet().forEach(part -> reference.put(part, relative(part, world).rotationDeg()));
    }

    /** 台本を1回限りの動きにする。 */
    Animation bake(String name, DuelScript script, IntFunction<Footing> footing) {
        return bake(name, script.end(), false, script::at, footing);
    }

    /**
     * @param loop 繰り返す動きか。外套の揺れが継ぎ目で飛ばないよう、数周ぶん回してから書き出す
     */
    Animation bake(String name, int duration, boolean loop, IntFunction<DuelPose> pose,
                   IntFunction<Footing> footing) {
        List<Skeleton.Mat4> turns = new ArrayList<>();
        List<Vec3> blades = new ArrayList<>();
        List<Vec3> others = new ArrayList<>();
        List<Frame> frames = new ArrayList<>();
        for (int tick = 0; tick <= duration; tick++) {
            Frame frame = new Frame(pose.apply(tick), footing.apply(tick));
            frames.add(frame);
            turns.add(frame.turn);
            blades.add(rotate(frame.turn, frame.blade));
            others.add(rotate(frame.turn, frame.secondBlade));
        }
        Map<String, List<Animation.Keyframe>> tracks = new LinkedHashMap<>();
        Chain cape = new Chain("外套", "外套裾");
        Chain tail = horse ? new Chain("尾") : null;
        int warmUp = loop ? duration * 3 : 40;
        for (int i = -warmUp; i < 0; i++) {
            Frame frame = frames.get(loop ? Math.floorMod(i, duration) : 0);
            cape.step(frame, i);
            if (tail != null) {
                tail.step(frame, i);
            }
        }
        Vec3 edge = null;
        Vec3 other = null;
        Map<String, Vec3> facings = new LinkedHashMap<>();
        for (int tick = 0; tick <= duration; tick++) {
            Frame frame = frames.get(tick);
            edge = edge(blades, tick, duration, loop, rotate(frame.turn, frame.flat), edge);
            if (second != null) {
                other = edge(others, tick, duration, loop, rotate(frame.turn, frame.secondFlat), other);
            }
            Skeleton.Mat4 back = turns.get(tick).inverseRigid();
            Map<String, Skeleton.Mat4> world = frame.solve(rotate(back, edge),
                    other == null ? null : rotate(back, other), facings);
            cape.step(frame, tick);
            cape.write(world);
            if (tail != null) {
                tail.step(frame, tick);
                tail.write(world);
            }
            for (String part : world.keySet()) {
                write(tracks, part, tick, world);
            }
        }
        if (loop) {
            // 終わりのキーを始まりと揃え、継ぎ目をなくす
            tracks.values().forEach(keys -> keys.set(duration, new Animation.Keyframe(duration,
                    keys.get(0).transform(), Animation.Easing.LINEAR)));
        }
        return new Animation(name, duration, loop, tracks);
    }

    /**
     * 刃の平たい面の向き。<b>振っているあいだは、刃が進む向きへ立つように柄を返す。</b>
     *
     * <p>少し先の動きまで見て決めるので、振り始めには返し終わっている。
     *
     * @param resting 振っていないときの向き
     */
    private Vec3 edge(List<Vec3> blades, int tick, int duration, boolean loop,
                      Vec3 resting, Vec3 previous) {
        Vec3 blade = blades.get(tick);
        if (style.edged()) {
            return keen(blades, tick, duration, loop, resting.times(-1), previous);
        }
        Vec3 sum = resting.times(0.15);
        for (int k = tick - 1; k <= tick + 2; k++) {
            if (k < 0 || k + 1 > duration || loop) {
                continue;
            }
            Vec3 axis = blades.get(k).cross(blades.get(k + 1));
            sum = sum.plus(axis.dot(sum) < 0 ? axis.times(-1) : axis);
        }
        Vec3 wanted = sum.perpendicularTo(blade, previous == null ? UP : previous);
        if (previous == null) {
            return wanted;
        }
        if (wanted.dot(previous) < 0) {
            wanted = wanted.times(-1);
        }
        return previous.times(0.35).plus(wanted.times(0.65)).perpendicularTo(blade, wanted);
    }

    /** 片刃の武器の刃を返すとき、1tickで柄を回してよい角度（度）。 */
    private static final double TURN_DEGREES = 26;

    /** 振りとみなす、1tickあたりの切っ先の動き（正弦）。これより遅い動きでは刃を返さない。 */
    private static final double SWING = 0.12;

    /**
     * 片刃の武器の、平たい面の向き。刃のある側（部位の +X）が、振る向きの先に立つ。
     *
     * <p>次の振りを先に見て、構えているあいだに柄を返しておく。
     */
    private static Vec3 keen(List<Vec3> blades, int tick, int duration, boolean loop,
                             Vec3 resting, Vec3 previous) {
        Vec3 blade = blades.get(tick);
        Vec3 before = previous == null ? null : previous.perpendicularTo(blade, resting);
        Vec3 wanted = null;
        for (int k = tick - 1; k <= tick + 8 && !loop; k++) {
            if (k < 0 || k + 1 > duration) {
                continue;
            }
            Vec3 axis = blades.get(k).cross(blades.get(k + 1));
            if (axis.length() > SWING) {
                wanted = axis.perpendicularTo(blade, UP);
                break;
            }
        }
        if (wanted == null) {
            wanted = tick > duration - 12 || before == null || loop ? resting.perpendicularTo(blade, UP) : before;
        }
        if (before == null) {
            // 立ち姿と同じ向きから始め、構えながら返す
            return resting.perpendicularTo(blade, UP);
        }
        double angle = Math.atan2(before.cross(wanted).dot(blade), before.dot(wanted));
        double turn = Math.max(-1, Math.min(1, angle / Math.toRadians(TURN_DEGREES))) * Math.toRadians(TURN_DEGREES);
        return before.times(Math.cos(turn)).plus(blade.cross(before).times(Math.sin(turn))).unit();
    }

    // ------------------------------------------------------------ 1tickぶんの姿勢

    /** 体ごとの回転（spin）を掛ける前の座標で解く。 */
    private final class Frame {

        private final DuelPose pose;
        private final Footing footing;
        /** 体ごとの回転と傾き。 */
        private final Skeleton.Mat4 turn;
        private final Skeleton.Mat4 torso;
        private final Skeleton.Mat4 torsoWorld;
        private final Vec3 hand;
        /** 武器の切っ先の向き。 */
        private final Vec3 blade;
        /** 振っていないときの刃の平たい面の向き。 */
        private final Vec3 flat;
        /** 左手の位置と、左手の武器の切っ先・平たい面の向き。 */
        private final Vec3 secondHand;
        private final Vec3 secondBlade;
        private final Vec3 secondFlat;

        Frame(DuelPose pose, Footing footing) {
            this.pose = pose;
            this.footing = footing;
            this.turn = tumble().rotateXYZ(0, 0, Math.toRadians(footing.bank()))
                    .rotateXYZ(0, Math.toRadians(pose.get(Field.SPIN)), 0);

            // 前へ傾けてから、体の中でひねる
            double lean = pose.get(Field.LEAN) * (horse ? 0.8 : 1);
            Skeleton.Mat4 facing = new Skeleton.Mat4().rotateXYZ(Math.toRadians(lean),
                    Math.toRadians(-pose.get(Field.TW)), 0);
            Vec3 hipLocal = horse ? new Vec3(0, -0.575, 0) : new Vec3(0, at("右足").y(), 0);
            Vec3 hip = new Vec3(0, horse ? at(body).y() + hipLocal.y() + (hy() - 1) * 0.9
                    : leg * Math.min(1.06, hy() * 0.94), pose.get(Field.HX) * leg)
                    .plus(rise(horse ? -at("馬胴").z() - at("右後足").z() : 0));
            this.torso = placed(facing, hip.minus(rotate(facing, hipLocal)));
            this.torsoWorld = new Skeleton.Mat4(turn).mul(torso);

            this.hand = reachable(point(torso, at("右腕")),
                    hand(facing, at("右腕"), -DUEL_SHOULDER_X, Field.GX, Field.GY, Field.GZ));
            this.blade = blade(hand, weapon, Field.WA, Field.WZ);
            this.flat = RIGHT.perpendicularTo(blade, UP);
            if (second == null) {
                this.secondHand = Vec3.ZERO;
                this.secondBlade = FORWARD;
            } else {
                this.secondHand = reachable(point(torso, at("左腕")),
                        hand(facing, at("左腕"), DUEL_SHOULDER_X, Field.LX, Field.LY, Field.LZ));
                Vec3 mirrored = blade(secondHand, second, Field.WB, Field.WY);
                this.secondBlade = new Vec3(-mirrored.x(), mirrored.y(), mirrored.z());
            }
            this.secondFlat = RIGHT.perpendicularTo(secondBlade, UP);
        }

        private double hy() {
            return pose.get(Field.HY);
        }

        /** 体ごと浮き、腰を中心に前へ回り、軸を傾ける動き。 */
        private Skeleton.Mat4 tumble() {
            double up = pose.get(Field.UP);
            double pitch = pose.get(Field.PITCH);
            double roll = pose.get(Field.ROLL);
            if (up == 0 && pitch == 0 && roll == 0) {
                return new Skeleton.Mat4();
            }
            // 軸を傾けたぶん、低くなる側の足が床へ潜らないよう持ち上げる
            up += Math.abs(Math.sin(Math.toRadians(roll))) * 0.55;
            return new Skeleton.Mat4().translate(0, up + leg, 0)
                    .rotateXYZ(Math.toRadians(pitch), 0, 0).rotateXYZ(0, 0, Math.toRadians(roll)).translate(0, -leg, 0);
        }

        /** 原作の手の位置を、肩からの相対として個体の腕の長さへ換算する。 */
        private Vec3 hand(Skeleton.Mat4 facing, Vec3 shoulder, double duelX, Field x, Field y,
                          Field z) {
            double tilt = Math.toRadians(pose.get(Field.LEAN) * 0.35);
            Vec3 waist = new Vec3(0, hy() + DUEL_WAIST * Math.cos(tilt),
                    pose.get(Field.HX) + DUEL_WAIST * Math.sin(tilt));
            Vec3 duelShoulder = waist.plus(rotate(facing,
                    new Vec3(duelX, DUEL_SHOULDER_Y, 0)));
            Vec3 duelHand = new Vec3(-pose.get(z), pose.get(y), pose.get(x));
            return point(torso, shoulder)
                    .plus(duelHand.minus(duelShoulder).times(arm / DUEL_ARM));
        }

        private Vec3 reachable(Vec3 shoulder, Vec3 hand) {
            Vec3 line = hand.minus(shoulder);
            double limit = arm * SLACK;
            return line.length() <= limit ? hand : shoulder.plus(line.unit().times(limit));
        }

        private Vec3 blade(Vec3 hand, String weapon, Field elevation, Field aside) {
            double wa = Math.toRadians(pose.get(elevation));
            double wz = Math.toRadians(pose.get(aside));
            double flat = Math.cos(wa) * Math.cos(wz);
            // 前へ向けているあいだは、切っ先がプレイヤーの高さへ来るまで下げる
            if (flat > 0) {
                double drop = Math.asin(Math.max(0, Math.min(0.6,
                        (hand.y() - AIM_HEIGHT) / rig.part(weapon).hitLook().scale().y())));
                double lift = Math.sin(wa);
                wa -= drop * flat * Math.max(0, 1 - Math.abs(lift) * 1.2);
            }
            // 刃が長くなったぶん、低い振りでは切っ先が地面へ潜る。真下への突きだけは突き立てる
            double floor = (TIP_CLEARANCE - hand.y()) / rig.part(weapon).hitLook().scale().y();
            double steep = Math.max(0, Math.min(1, (-Math.sin(wa) - 0.7) / 0.15));
            if (floor > -1 && Math.sin(wa) < floor) {
                double level = Math.asin(floor);
                level = Math.cos(wa) >= 0 ? level : Math.PI - level;
                level += 2 * Math.PI * Math.rint((wa - level) / (2 * Math.PI));
                wa = lerp(level, wa, steep);
            }
            return new Vec3(-Math.cos(wa) * Math.sin(wz), Math.sin(wa),
                    Math.cos(wa) * Math.cos(wz));
        }

        /**
         * 部位ごとの姿勢（世界座標）を求める。
         *
         * @param thin    刃の平たい面の向き
         * @param other   左手の武器の、平たい面の向き。持たなければ null
         * @param facings 手足の正面の向き。直前のtickの値を受け取り、このtickの値を書き戻す
         */
        private Map<String, Skeleton.Mat4> solve(Vec3 thin, Vec3 other, Map<String, Vec3> facings) {
            Map<String, Skeleton.Mat4> parts = new LinkedHashMap<>();
            parts.put(body, torso);
            Vec3 neck = point(torso, at("頭"));
            parts.put("頭", placed(new Skeleton.Mat4().rotateXYZ(
                    Math.toRadians(pose.get(Field.LEAN) * 0.4 + pose.get(Field.HD)),
                    Math.toRadians(-pose.get(Field.TW) * style.headTurn()), 0), neck));

            Vec3 up = blade.times(-1);
            Vec3 z = thin.perpendicularTo(up, FORWARD);
            Vec3 pole = new Vec3(-0.35, -0.6, -0.75);
            limb(parts, facings, "右腕", "右前腕", point(torso, at("右腕")), hand, upperArm,
                    arm - upperArm, pole, FORWARD, blade);
            parts.put(weapon, Skeleton.Mat4.of(up.cross(z), up, z, hand));

            Vec3 left = hand(new Skeleton.Mat4().rotateXYZ(
                            Math.toRadians(pose.get(Field.LEAN) * (horse ? 0.8 : 1)),
                            Math.toRadians(-pose.get(Field.TW)), 0),
                    at("左腕"), DUEL_SHOULDER_X, Field.LX, Field.LY, Field.LZ);
            left = left.lerp(hand.minus(blade.times(style.secondGrip * arm / DUEL_ARM)),
                    Math.max(0, Math.min(1, pose.get(Field.TWO))));
            Vec3 leftShoulder = point(torso, at("左腕"));
            limb(parts, facings, "左腕", "左前腕", leftShoulder, second == null ? reachable(leftShoulder, left)
                            : secondHand, upperArm,
                    arm - upperArm, new Vec3(0.35, -0.6, -0.75), FORWARD, second == null ? FORWARD : secondBlade);
            if (second != null) {
                Vec3 above = secondBlade.times(-1);
                Vec3 face = other.perpendicularTo(above, FORWARD);
                parts.put(second, Skeleton.Mat4.of(above.cross(face), above, face, secondHand));
            }

            if (horse) {
                horseLegs(parts, facings);
            } else {
                foot(parts, facings, "右足", "右すね", Field.RX, Field.RY, 0);
                foot(parts, facings, "左足", "左すね", Field.KX, Field.KY, Math.PI);
            }
            if (rig.partNames().contains("剣陣")) {
                // 周囲に浮かぶ剣は体のひねりに付き合わせない。体ごと回るときだけ一緒に回る
                parts.put("剣陣", placed(new Skeleton.Mat4(),
                        at(body).plus(new Vec3(0, (hy() - 1) * 0.3, 0))));
            }
            parts.replaceAll((name, local) -> new Skeleton.Mat4(turn).mul(local));
            return parts;
        }

        /** 二足の脚。 */
        private void foot(Map<String, Skeleton.Mat4> parts, Map<String, Vec3> facings,
                          String thigh, String shin, Field x, Field y, double lag) {
            Vec3 joint = at(thigh);
            double side = Math.signum(joint.x());
            Vec3 hip = point(torso, joint);
            double forward = pose.get(x) * leg;
            double lift = pose.get(y) * leg;
            double angle = footing.phase() + lag;
            forward = lerp(forward, Math.sin(angle) * 0.62 * leg, footing.stride());
            lift = lerp(lift, Math.max(0, Math.cos(angle)) * 0.34 * leg, footing.stride());
            lift += footing.air() * leg * 0.25;
            // 近衛は、腰を落とすほど足を横へも開いて踏ん張る
            double wide = style.braced() ? 0.08 + Math.max(0, 1.02 - hy()) * 1.05 * (1 - footing.stride()) : 0;
            double across = lerp(joint.x() + side * (0.05 + wide), joint.x() * LINE_WIDTH, footing.line());
            leg(parts, facings, thigh, shin, hip, upright(new Vec3(across, lift, forward)), leg / 2,
                    new Vec3(side * lerp(0.12, 0, footing.line()), 0.25, 1), 0.34);
        }

        /** 後脚で立ち上がったぶんの動き。後脚の付け根から前へ {@code ahead} の点が動く量。 */
        private Vec3 rise(double ahead) {
            double angle = Math.toRadians(REAR_DEGREES * footing.rear());
            return new Vec3(0, ahead * Math.sin(angle), ahead * (Math.cos(angle) - 1));
        }

        /** 馬の体と四つ足。馬の体は上半身のひねりにわずかだけ付き合う。 */
        private void horseLegs(Map<String, Skeleton.Mat4> parts,
                               Map<String, Vec3> facings) {
            Vec3 rest = at(body).plus(at("馬胴"));
            double dip = (hy() - 1) * 0.9 - 0.06 + footing.air() * 0.1;
            double gallop = footing.stride() * 0.06 * Math.sin(footing.phase() * 2);
            Skeleton.Mat4 trunk = placed(new Skeleton.Mat4().rotateXYZ(
                            Math.toRadians(footing.stride() * 4 * Math.sin(footing.phase())
                                    - footing.air() * 8 - footing.rear() * REAR_DEGREES),
                            Math.toRadians(-pose.get(Field.TW) * 0.12), 0),
                    new Vec3(0, rest.y() + dip + gallop, rest.z() + pose.get(Field.HX) * 0.6)
                            .plus(rise(-at("右後足").z())));
            parts.put("馬胴", trunk);
            String[][] legs = {{"右前足", "右前脛"}, {"左前足", "左前脛"},
                    {"右後足", "右後脛"}, {"左後足", "左後脛"}};
            double[] lag = {0, 0.17, 0.5, 0.67};
            // 踏ん張るときは、踏み込む足の動きを前脚へ、支える足の動きを後脚へ少しだけ写す
            double[] stance = {pose.get(Field.RX) * 0.3 + 0.1, pose.get(Field.KX) * 0.6 - 0.1,
                    pose.get(Field.RX) * 0.35, -0.12};
            for (int i = 0; i < 4; i++) {
                boolean fore = i < 2;
                Vec3 joint = at(legs[i][0]);
                double side = Math.signum(joint.x());
                double forward = stance[i];
                double lift = 0;
                double angle = footing.phase() + Math.PI * 2 * lag[i];
                forward = lerp(forward, Math.sin(angle) * 0.85, footing.stride());
                lift = lerp(lift, Math.max(0, Math.cos(angle)) * 0.55, footing.stride());
                forward = lerp(forward, fore ? 0.35 : -0.45, footing.air());
                lift = lerp(lift, fore ? 0.95 : 0.35, footing.air());
                if (fore) {
                    // 前脚は宙で掻く。左右をずらして生き物らしくする
                    forward = lerp(forward, i == 0 ? 0.55 : 0.30, footing.rear());
                    lift = lerp(lift, i == 0 ? 1.75 : 1.45, footing.rear());
                }
                Vec3 target = new Vec3(joint.x() * 1.12, lift, rest.z() + joint.z() + forward);
                leg(parts, facings, legs[i][0], legs[i][1], point(trunk, joint),
                        upright(target), 0.75,
                        new Vec3(side * 0.08, 0.1, fore ? 1 : -1), 0.18);
            }
        }

        /**
         * 脚を1本置く。
         *
         * @param toe 足首から爪先までの長さ。すねが前へ倒れるぶん、爪先が地面に潜らないよう
         *            踵を浮かせる
         */
        private void leg(Map<String, Skeleton.Mat4> parts, Map<String, Vec3> facings,
                         String thigh, String shin, Vec3 hip, Vec3 target, double half, Vec3 pole, double toe) {
            Vec3 sole = planted(hip, target, half * 2);
            for (int i = 0; i < 2; i++) {
                Vec3 knee = joint(hip, sole, half, half, pole);
                double tilt = knee.minus(sole).unit().z();
                double sink = tilt > 0 ? tilt * toe : -tilt * toe * 0.4;
                sole = planted(hip, target.plus(new Vec3(0, sink, 0)), half * 2);
            }
            limb(parts, facings, thigh, shin, hip, sole, half, half, pole, FORWARD, FORWARD);
        }

        /** 体ごと横へ傾けても、足は地面に付いたままにする。 */
        private Vec3 upright(Vec3 target) {
            if (footing.bank() == 0) {
                return target;
            }
            Skeleton.Mat4 spin = new Skeleton.Mat4()
                    .rotateXYZ(0, Math.toRadians(pose.get(Field.SPIN)), 0);
            return rotate(turn.inverseRigid(), rotate(spin, target));
        }

        /** 届かない足は、地面に付けたまま体のほうへ引き寄せる。 */
        private Vec3 planted(Vec3 hip, Vec3 target, double length) {
            double limit = length * 0.995;
            double drop = hip.y() - target.y();
            if (drop >= limit) {
                return new Vec3(hip.x(), hip.y() - limit, hip.z());
            }
            double allowed = Math.sqrt(limit * limit - drop * drop);
            double dx = target.x() - hip.x();
            double dz = target.z() - hip.z();
            double flat = Math.hypot(dx, dz);
            double k = flat <= allowed ? 1 : allowed / flat;
            return new Vec3(hip.x() + dx * k, target.y(), hip.z() + dz * k);
        }
    }

    /** 2つの節で {@code from} と {@code to} を結び、部位の姿勢として足す。 */
    private static void limb(Map<String, Skeleton.Mat4> parts, Map<String, Vec3> facings,
                             String upper, String lower, Vec3 from, Vec3 to, double a, double b,
                             Vec3 pole, Vec3 upperFront, Vec3 lowerFront) {
        Vec3 middle = joint(from, to, a, b, pole);
        Vec3 y = from.minus(middle).unit();
        Vec3 z = eased(facings, upper, upperFront.perpendicularTo(y, UP), y);
        parts.put(upper, Skeleton.Mat4.of(y.cross(z), y, z, from));
        Vec3 lowerY = middle.minus(to).unit();
        Vec3 lowerZ = eased(facings, lower, lowerFront.perpendicularTo(lowerY, z), lowerY);
        parts.put(lower, Skeleton.Mat4.of(lowerY.cross(lowerZ), lowerY, lowerZ, middle));
    }

    /** 手足が軸まわりに1tickで回ってよい角度（度）。 */
    private static final double MAX_TWIST_DEGREES = 60;

    /**
     * 手足の正面の向きを、直前のtickから離れすぎないように寄せる。
     *
     * <p>手足が基準の向き（正面や刃の向き）と平行に近づくと、軸まわりの向きが決まらなくなり
     * 1tickで裏返る。武器の軌道には影響しない。
     */
    private static Vec3 eased(Map<String, Vec3> facings, String part, Vec3 wanted, Vec3 axis) {
        Vec3 before = facings.get(part);
        Vec3 facing = wanted;
        if (before != null) {
            Vec3 from = before.perpendicularTo(axis, wanted);
            double angle = Math.atan2(from.cross(wanted).dot(axis), from.dot(wanted));
            double limit = Math.toRadians(MAX_TWIST_DEGREES);
            if (Math.abs(angle) > limit) {
                double turn = Math.copySign(limit, angle);
                facing = from.times(Math.cos(turn)).plus(axis.cross(from).times(Math.sin(turn)))
                        .unit();
            }
        }
        facings.put(part, facing);
        return facing;
    }

    /** 肘・膝の位置。{@code pole} の側へ曲げる。届かないぶんは節を伸ばす。 */
    private static Vec3 joint(Vec3 from, Vec3 to, double a, double b, Vec3 pole) {
        Vec3 line = to.minus(from);
        double distance = Math.max(Math.abs(a - b) + 1e-3, line.length());
        double stretch = Math.max(1, distance / (a + b));
        double first = a * stretch;
        double second = b * stretch;
        double along = (first * first - second * second + distance * distance) / (2 * distance);
        double off = Math.sqrt(Math.max(0, first * first - along * along));
        Vec3 axis = line.unit();
        return from.plus(axis.times(along)).plus(pole.perpendicularTo(axis, UP).times(off));
    }

    // ------------------------------------------------------------ 外套と尾

    /** 体に引かれて遅れて揺れる鎖。節の長さは骨格から取る。 */
    private final class Chain {

        private static final int STEPS = 4;
        private static final double GRAVITY = 0.075;
        private static final double DRAG = 0.72;
        /** 節が最低でも垂れ下がる割合（長さに対する落差）。 */
        private static final double MIN_DROOP = 0.35;

        private final String[] names;
        private final String anchor;
        private final Vec3[] at;
        private final Vec3[] before;
        private final double[] lengths;
        private Vec3 pin;

        Chain(String... names) {
            this.names = names;
            this.anchor = rig.part(names[0]).parent();
            this.at = new Vec3[names.length];
            this.before = new Vec3[names.length];
            this.lengths = new double[names.length];
            for (int i = 0; i < names.length; i++) {
                lengths[i] = rig.part(names[i]).appearance().scale().y();
            }
        }

        private Skeleton.Mat4 anchorOf(Frame current) {
            return anchor.equals(body) ? current.torsoWorld
                    : current.solve(current.flat, current.secondFlat, new LinkedHashMap<>()).get(anchor);
        }

        void step(Frame current, int tick) {
            Skeleton.Mat4 mount = anchorOf(current);
            Vec3 goal = point(mount, at(names[0]));
            Vec3 back = rotate(mount, FORWARD).times(-1);
            Vec3 from = pin == null ? goal : pin;
            for (int step = 1; step <= STEPS; step++) {
                Vec3 pinned = from.lerp(goal, (double) step / STEPS);
                Vec3 above = pinned;
                for (int i = 0; i < names.length; i++) {
                    if (at[i] == null) {
                        at[i] = above.plus(new Vec3(0, -lengths[i], 0)).plus(back.times(0.2));
                        before[i] = at[i];
                    }
                    double sway = Math.sin(tick * Math.PI / 20 - i * 0.9) * 0.0035;
                    Vec3 wind = back.times((current.footing.wind() * (1 + i * 0.4) + sway)
                            / STEPS);
                    Vec3 next = at[i].plus(at[i].minus(before[i])
                                    .times(Math.pow(DRAG, 1.0 / STEPS)))
                            .plus(new Vec3(0, -GRAVITY / STEPS / STEPS * 2, 0)).plus(wind);
                    before[i] = at[i];
                    next = above.plus(next.minus(above).unit().times(lengths[i]));
                    // 体の内側へは入らない。背中の面より後ろへ押し出す
                    double inside = next.minus(pinned).dot(back) - 0.12 * (i + 1);
                    if (inside < 0) {
                        next = next.minus(back.times(inside));
                        next = above.plus(next.minus(above).unit().times(lengths[i]));
                    }
                    // 布は水平より上へは流れない。急に振り向いても、めくれ上がらせない
                    Vec3 hang = next.minus(above);
                    if (hang.y() > -MIN_DROOP * lengths[i]) {
                        Vec3 flat = new Vec3(hang.x(), 0, hang.z()).unit()
                                .times(lengths[i] * Math.sqrt(1 - MIN_DROOP * MIN_DROOP));
                        next = above.plus(new Vec3(flat.x(), -MIN_DROOP * lengths[i], flat.z()));
                    }
                    if (next.y() < 0.12) {
                        next = new Vec3(next.x(), 0.12, next.z());
                    }
                    at[i] = next;
                    above = next;
                }
            }
            pin = goal;
        }

        void write(Map<String, Skeleton.Mat4> parts) {
            Vec3 front = rotate(parts.get(anchor), FORWARD);
            Vec3 side = rotate(parts.get(anchor), new Vec3(1, 0, 0));
            Vec3 above = pin;
            for (int i = 0; i < names.length; i++) {
                Vec3 y = above.minus(at[i]).unit();
                Vec3 x = side.perpendicularTo(y, front);
                parts.put(names[i], Skeleton.Mat4.of(x, y, x.cross(y), above));
                above = above.minus(y.times(lengths[i]));
            }
        }
    }

    // ------------------------------------------------------------ 書き出し

    /** 親から見た姿勢を、基準の変換を差し引いたキーフレームとして足す。 */
    private void write(Map<String, List<Animation.Keyframe>> tracks, String part, int tick,
                       Map<String, Skeleton.Mat4> world) {
        Transform motion = relative(part, world);
        tracks.computeIfAbsent(part, key -> new ArrayList<>()).add(new Animation.Keyframe(tick,
                motion, Animation.Easing.LINEAR));
    }

    /** 親から見た姿勢から、骨格の基準の変換を差し引いたもの。 */
    private Transform relative(String part, Map<String, Skeleton.Mat4> world) {
        Rig.Part declared = rig.part(part);
        Skeleton.Mat4 relative = declared.isRoot() ? world.get(part)
                : world.get(declared.parent()).inverseRigid().mul(world.get(part));
        Transform base = declared.base();
        return new Transform(relative.position().minus(base.translation()),
                Angles.nearest(relative.eulerXYZDegrees().minus(base.rotationDeg()),
                        base.rotationDeg(), reference.getOrDefault(part, Vec3.ZERO)), Vec3.ONE);
    }

    private Vec3 at(String part) {
        return rig.part(part).base().translation();
    }

    private static Skeleton.Mat4 placed(Skeleton.Mat4 rotation, Vec3 position) {
        return Skeleton.Mat4.of(rotation.axis(0), rotation.axis(1), rotation.axis(2), position);
    }

    private static Vec3 rotate(Skeleton.Mat4 matrix, Vec3 vector) {
        return matrix.axis(0).times(vector.x()).plus(matrix.axis(1).times(vector.y()))
                .plus(matrix.axis(2).times(vector.z()));
    }

    private static Vec3 point(Skeleton.Mat4 matrix, Vec3 local) {
        return rotate(matrix, local).plus(matrix.position());
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }
}
