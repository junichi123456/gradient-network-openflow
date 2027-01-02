package jp.mcserver.core.raid;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import jp.mcserver.core.Raid;

/**
 * 格闘ゲーム版「Fallen Arena 3D」から移した動きの検証（§12.6）。
 *
 * <p>見た目の良し悪しではなく、<b>原作と同じ姿勢か・避けられる速さか・描画側で破綻しないか</b>を
 * 数値で確かめる。
 */
public final class DuelPortTests {

    private DuelPortTests() {
    }

    /** 当たり始めるまでに必要な構えの長さ（tick）。0.5秒。 */
    private static final int READY_TICKS = 10;

    public static void run(BiConsumer<String, Boolean> check) {
        original(check);
        Map<RaidSpecies, Double> bosses = new LinkedHashMap<>();
        KnightDefinition.useAuthoredModels(true);
        HollowGuardDefinition.useAuthoredModels(true);
        MadKingDefinition.useAuthoredModels(true);
        try {
            bosses.put(KnightDefinition.boss(), KnightDefinition.WEAPON_REACH);
            bosses.put(HollowGuardDefinition.boss(), HollowGuardDefinition.WEAPON_REACH);
            bosses.put(MadKingDefinition.boss(), MadKingDefinition.WEAPON_REACH);
        } finally {
            KnightDefinition.useAuthoredModels(false);
            HollowGuardDefinition.useAuthoredModels(false);
            MadKingDefinition.useAuthoredModels(false);
        }
        moves(check, bosses);
        variants(check);
        orbitFacing(check);
    }

    /** どの個体の動きにも共通の検査。 */
    static void moves(BiConsumer<String, Boolean> check, Map<RaidSpecies, Double> bosses) {
        telegraphs(check, bosses.keySet());
        hits(check, bosses);
        rendering(check, bosses.keySet());
        traffic(check, bosses.keySet());
        ground(check, bosses.keySet());
        transitions(check, bosses.keySet());
    }

    // ------------------------------------------------------------ 原作との一致

    /**
     * 原作の js/moves.js を実行して求めた、全フレーム・全成分の重み付きの和。
     *
     * <p>原作は単精度で計算しているため、和の差が 0.01 までは一致とみなす。
     */
    private static void original(BiConsumer<String, Boolean> check) {
        Map<DuelMove, Double> sums = new LinkedHashMap<>();
        sums.put(DuelMove.LANCE_JAB, 907.728229);
        sums.put(DuelMove.LANCE_JAB2, 1591.850799);
        sums.put(DuelMove.LANCE_JAB3, 1279.863914);
        sums.put(DuelMove.LANCE_FTILT, -62.651839);
        sums.put(DuelMove.LANCE_UTILT, 108541.706581);
        sums.put(DuelMove.LANCE_DTILT, -26658.568270);
        sums.put(DuelMove.LANCE_FSMASH, -1655.299075);
        sums.put(DuelMove.LANCE_USMASH, 128757.151584);
        sums.put(DuelMove.LANCE_DSMASH, 2824567.666799);
        sums.put(DuelMove.LANCE_SSPECIAL, 2556.161144);
        sums.put(DuelMove.LANCE_COUNTER, -1886.216300);
        sums.put(DuelMove.SWORD_JAB, -10404.832099);
        sums.put(DuelMove.SWORD_JAB2, 31748.722620);
        sums.put(DuelMove.SWORD_JAB3, -18003.274206);
        sums.put(DuelMove.SWORD_FTILT, -37804.065137);
        sums.put(DuelMove.SWORD_UTILT, 246778.999505);
        sums.put(DuelMove.SWORD_FSMASH, -14286.560227);
        sums.put(DuelMove.SWORD_USMASH, 591378.962902);
        sums.put(DuelMove.SWORD_DSMASH, 3048502.044782);
        sums.put(DuelMove.SWORD_SSPECIAL, 82734.755406);
        String different = "";
        for (var entry : sums.entrySet()) {
            DuelMove move = entry.getKey();
            double sum = 0;
            for (int frame = 0; frame <= move.frames(); frame++) {
                sum += weigh(move.at(frame)) * (1 + frame / 7.0);
            }
            if (Math.abs(sum - entry.getValue()) > 0.01) {
                different += " " + move.name();
            }
        }
        check.accept("移した20技の姿勢は、全フレームで原作と一致する" + different,
                different.isEmpty());
        double lance = 0;
        double sword = 0;
        for (int i = 0; i < 12; i++) {
            lance += weigh(DuelPose.gait(DuelPose.Style.LANCE, i / 4.0 * 2.1)) * (1 + i / 7.0);
            sword += weigh(DuelPose.gait(DuelPose.Style.SWORD, i / 4.0 * 2.1)) * (1 + i / 7.0);
        }
        check.accept("走る姿勢は原作と一致する", Math.abs(lance - 5138.400906) < 0.01
                && Math.abs(sword - 43253.255480) < 0.01);
    }

    private static double weigh(DuelPose pose) {
        double sum = 0;
        for (DuelPose.Field field : DuelPose.Field.values()) {
            sum += pose.get(field) * (field.ordinal() + 1);
        }
        return sum;
    }

    // ------------------------------------------------------------ 避けられるか

    private static void telegraphs(BiConsumer<String, Boolean> check, Iterable<RaidSpecies> bosses) {
        String hasty = "";
        for (RaidSpecies boss : bosses) {
            for (var phase : boss.phases()) {
                for (MotionSpec motion : phase.motions()) {
                    int free = 0;
                    int from = -1;
                    for (var window : motion.damageWindows()) {
                        if (window.fromTick() == from) {
                            // 両手の武器が同時に当たる振り
                            continue;
                        }
                        from = window.fromTick();
                        // 連続技の2発目以降は、前の判定が終わってからが構えになる
                        if (window.fromTick() != window.toTick()
                                && window.fromTick() - free < READY_TICKS) {
                            hasty += " " + motion.name() + window.fromTick();
                        }
                        free = window.toTick();
                    }
                }
            }
        }
        check.accept("どの振りにも0.5秒以上の構えがある" + hasty, hasty.isEmpty());
    }

    /** 立っている相手に当たるか。振りの途中で通り抜けないかを見る。 */
    private static void hits(BiConsumer<String, Boolean> check, Map<RaidSpecies, Double> bosses) {
        String missed = "";
        String behind = "";
        for (var entry : bosses.entrySet()) {
            for (var phase : entry.getKey().phases()) {
                Rig rig = phase.rig().orElseThrow();
                for (MotionSpec motion : phase.motions()) {
                    double range = Math.min(motion.usage().maxRange(), 3.5);
                    for (var window : motion.damageWindows()) {
                        if (window.fromTick() == window.toTick()) {
                            continue;
                        }
                        if (!strikes(rig, motion, window, 0, range, entry.getValue())) {
                            double far = 0;
                            while (strikes(rig, motion, window, 0, far, entry.getValue())) {
                                far += 0.05;
                            }
                            missed += String.format(" %s%s%d（%.2fまで）", phase.name(),
                                    motion.name(), window.fromTick(), far);
                        }
                        if (List.of("旋風槍", "双月", "投げ払い", "輪舞", "散華", "薙ぎ払い", "大輪").contains(motion.name())) {
                            for (int angle = 0; angle < 360; angle += 15) {
                                if (!strikes(rig, motion, window, angle, range,
                                        entry.getValue())) {
                                    behind += " " + phase.name() + motion.name() + angle;
                                }
                            }
                        }
                    }
                }
            }
        }
        check.accept("正面で待つ相手を、振りの途中で通り抜けない" + missed, missed.isEmpty());
        check.accept("回る技は全方位に当たる" + behind, behind.isEmpty());
    }

    private static boolean strikes(Rig rig, MotionSpec motion, MotionSpec.DamageWindow window,
                                   double degrees, double distance, double reach) {
        double x = Math.sin(Math.toRadians(degrees)) * distance;
        double z = Math.cos(Math.toRadians(degrees)) * distance;
        for (int tick = window.fromTick(); tick <= window.toTick(); tick++) {
            for (Vec3 point : Skeleton.swept(rig, motion.animation(), window.part(), tick)) {
                double high = Math.max(0, Math.max(-point.y(),
                        point.y() - KnightDefinition.PLAYER_HEIGHT));
                if (new Vec3(point.x() - x, high, point.z() - z).length() <= reach) {
                    return true;
                }
            }
        }
        return false;
    }

    // ------------------------------------------------------------ 描画側で破綻しないか

    /** 描画側は回転を近道で補間する。1回の更新で半回転に近づくと、逆回りに見える。 */
    private static void rendering(BiConsumer<String, Boolean> check, Iterable<RaidSpecies> bosses) {
        double worst = 0;
        String where = "";
        for (RaidSpecies boss : bosses) {
            for (var phase : boss.phases()) {
                Rig rig = phase.rig().orElseThrow();
                for (MotionSpec motion : phase.motions()) {
                    Map<String, Skeleton.Mat4> before = null;
                    for (int tick = 0; tick <= motion.animation().durationTicks(); tick++) {
                        if (tick % 2 != 0 && !motion.swingingAt(tick)) {
                            continue;
                        }
                        var now = turns(rig, sample(motion.animation(), tick));
                        if (before != null) {
                            for (String part : now.keySet()) {
                                if (part.endsWith("腕")) {
                                    // 肘から先は後ろから前へ1tickで渡ることがある。
                                    // どちら回りに補間しても見分けられない長さである
                                    continue;
                                }
                                double angle = angle(before.get(part), now.get(part));
                                if (angle > worst) {
                                    worst = angle;
                                    where = phase.name() + motion.name() + tick + part;
                                }
                            }
                        }
                        before = now;
                    }
                }
            }
        }
        check.accept(String.format("1回の更新で回る角度は170度未満（最大 %.0f度 %s）", worst, where),
                worst < 170);
    }

    /** 振りのあいだ毎tick送っても、描いたモデルなら定員が見ていて通信量の上限に収まる。 */
    private static void traffic(BiConsumer<String, Boolean> check, Iterable<RaidSpecies> bosses) {
        int worst = 0;
        for (RaidSpecies boss : bosses) {
            for (var phase : boss.phases()) {
                for (MotionSpec motion : phase.motions()) {
                    Animation animation = motion.animation();
                    int displays = phase.rig().orElseThrow()
                            .movingDisplays(animation.animatedParts());
                    for (int from = 0; from <= animation.durationTicks(); from++) {
                        int sends = 0;
                        for (int tick = from; tick < from + 20; tick++) {
                            sends += tick % 2 == 0 || motion.swingingAt(tick) ? 1 : 0;
                        }
                        worst = Math.max(worst, sends * displays * Raid.MAX_PARTICIPANTS);
                    }
                }
            }
        }
        check.accept("最も激しい1秒でも姿勢更新は上限に収まる（" + worst + "件）",
                worst <= MotionBudget.MAX_UPDATES_PER_SECOND);
    }

    private static void ground(BiConsumer<String, Boolean> check, Iterable<RaidSpecies> bosses) {
        double lowest = 0;
        String where = "";
        for (RaidSpecies boss : bosses) {
            for (var phase : boss.phases()) {
                Rig rig = phase.rig().orElseThrow();
                List<Animation> all = new java.util.ArrayList<>(phase.motions().stream()
                        .map(MotionSpec::animation).toList());
                all.add(phase.behavior().idle());
                all.add(phase.behavior().walk());
                for (Animation animation : all) {
                    for (int tick = 0; tick <= animation.durationTicks(); tick++) {
                        for (var placed : Skeleton.placements(rig, animation, tick)) {
                            if (!placed.part().contains("すね") && !placed.part().contains("脛")) {
                                continue;
                            }
                            double sole = foot(rig, animation, tick, placed.part());
                            if (sole < lowest) {
                                lowest = sole;
                                where = phase.name() + animation.name() + tick + placed.part();
                            }
                        }
                    }
                }
            }
        }
        check.accept(String.format("足が地面に潜らない（最も低い足首 %.3f %s）", lowest, where),
                lowest > -0.02);
    }

    /** すねの下端の高さ。 */
    private static double foot(Rig rig, Animation animation, int tick, String shin) {
        Skeleton.Mat4 world = worlds(rig, sample(animation, tick)).get(shin);
        double length = rig.part(shin).appearance().scale().y();
        return world.position().y() - world.axis(1).y() * length;
    }

    /** 技の始まりと終わりのつなぎで、体や腕が一回転しないか。 */
    private static void transitions(BiConsumer<String, Boolean> check,
                                    Iterable<RaidSpecies> bosses) {
        double worst = 0;
        String where = "";
        for (RaidSpecies boss : bosses) {
            for (var phase : boss.phases()) {
                Rig rig = phase.rig().orElseThrow();
                Animation idle = phase.behavior().idle();
                for (MotionSpec motion : phase.motions()) {
                    Animation animation = motion.animation();
                    int[][] cuts = {{0, 0}, {1, animation.durationTicks()}};
                    for (int[] cut : cuts) {
                        boolean leaving = cut[0] == 1;
                        var pose = sample(leaving ? animation : idle, leaving ? cut[1] : 7);
                        var transition = new PoseTransition();
                        transition.begin(pose);
                        var before = turns(rig, pose);
                        for (int tick = 0; tick <= 8; tick += 2) {
                            pose = transition.apply(sample(leaving ? idle : animation, tick), 2,
                                    part -> rig.part(part).base().rotationDeg());
                            var now = turns(rig, pose);
                            for (String part : now.keySet()) {
                                double angle = angle(before.get(part), now.get(part));
                                if (angle > worst) {
                                    worst = angle;
                                    where = phase.name() + motion.name()
                                            + (leaving ? "の終わり" : "の始まり") + part;
                                }
                            }
                            before = now;
                        }
                    }
                }
            }
        }
        check.accept(String.format("技の始まりと終わりで体が一回転しない（1回の更新で最大 %.0f度 %s）",
                worst, where), worst < 120);
    }

    /** 同じ技は、描いたモデルでもバニラの素材でも同じ軌道になる。 */
    private static void variants(BiConsumer<String, Boolean> check) {
        var vanilla = KnightDefinition.knightPhaseOne();
        KnightDefinition.useAuthoredModels(true);
        RaidSpecies.Phase authored;
        try {
            authored = KnightDefinition.knightPhaseOne();
        } finally {
            KnightDefinition.useAuthoredModels(false);
        }
        boolean same = true;
        for (MotionSpec motion : vanilla.motions()) {
            for (int tick = 0; tick <= motion.animation().durationTicks(); tick += 5) {
                Vec3 a = Skeleton.hitPoints(vanilla.rig().orElseThrow(), motion.animation(), tick)
                        .get("槍").get(0);
                Vec3 b = Skeleton.hitPoints(authored.rig().orElseThrow(),
                        authored.motion(motion.name()).animation(), tick).get("槍").get(0);
                same &= a.minus(b).length() < 1e-9;
            }
        }
        check.accept("見た目の方式を変えても槍の軌道は変わらない", same);
    }

    /** 回旋では、相手ではなく走っている向きへ体を向ける。 */
    private static void orbitFacing(BiConsumer<String, Boolean> check) {
        var orbit = KnightDefinition.boss().phases().get(1).motion("回旋突進").orbit()
                .orElseThrow();
        double radius = orbit.diameterBlocks() / 2;
        double start = 8;
        double entryTicks = (radius - start) / orbit.speedAfter(0);
        // 走り出しは、進む向きと正反対を向いているところから
        double yaw = 180;
        Double before = null;
        double worst = 0;
        double fastest = 0;
        double x = start;
        double z = 0;
        for (int tick = 1; tick <= orbit.ticks(); tick++) {
            double angle = orbit.angleAfter(tick);
            double r = start + (radius - start) * Math.min(1, tick / entryTicks);
            double nx = Math.cos(angle) * r;
            double nz = Math.sin(angle) * r;
            double heading = Facing.of(nx - x, nz - z);
            x = nx;
            z = nz;
            if (tick % 2 != 0) {
                continue;
            }
            double next = Facing.follow(yaw, heading, before == null ? heading : before,
                    30, 2, 0.6);
            fastest = Math.max(fastest, Math.abs(Facing.normalize(next - yaw)));
            yaw = next;
            before = heading;
            if (tick > entryTicks + 12) {
                worst = Math.max(worst, Math.abs(Facing.normalize(heading - yaw)));
            }
        }
        check.accept(String.format("回旋に乗ったあとは進行方向を向き続ける（ずれは最大 %.1f度）",
                worst), worst < 1);
        check.accept("回旋中の向き直りは1回の更新で30度を超えない", fastest <= 30 + 1e-9);
        // 傾きは旋回の内側へ。進行方向を向くと、中心は右（−X）にある
        var phase = KnightDefinition.boss().phases().get(1);
        double head = Skeleton.placements(phase.rig().orElseThrow(),
                        phase.motion("回旋突進").animation(), 150).stream()
                .filter(placed -> placed.part().equals("頭")).findFirst().orElseThrow()
                .translation().x();
        check.accept("回旋中は旋回の内側へ体を傾ける", head < -0.5);
        var pose = worlds(phase.rig().orElseThrow(),
                sample(phase.motion("回旋突進").animation(), 150));
        double widest = 0;
        for (String part : List.of("馬胴", "人胴", "頭")) {
            Vec3 front = pose.get(part).axis(2);
            widest = Math.max(widest, Math.abs(Facing.of(front.x(), front.z())));
        }
        check.accept(String.format("回旋中は馬の体も胸も頭も前を向く（ずれは最大 %.0f度）", widest),
                widest < 8);
    }

    // ------------------------------------------------------------ 補助

    private static Map<String, Transform> sample(Animation animation, int tick) {
        Map<String, Transform> sampled = new HashMap<>();
        for (String part : animation.animatedParts()) {
            sampled.put(part, animation.sample(part, tick));
        }
        return sampled;
    }

    private static Map<String, Skeleton.Mat4> worlds(Rig rig, Map<String, Transform> sampled) {
        Map<String, Skeleton.Mat4> worlds = new HashMap<>();
        for (String name : rig.partNames()) {
            Skeleton.Mat4 world = new Skeleton.Mat4();
            for (Rig.Part part : rig.chain(name)) {
                world.mul(Skeleton.local(part.base(),
                        sampled.getOrDefault(part.name(), Transform.IDENTITY)));
            }
            worlds.put(name, world);
        }
        return worlds;
    }

    private static Map<String, Skeleton.Mat4> turns(Rig rig, Map<String, Transform> sampled) {
        return worlds(rig, sampled);
    }

    /** 2つの向きの間の角度（度）。 */
    private static double angle(Skeleton.Mat4 a, Skeleton.Mat4 b) {
        double trace = a.axis(0).dot(b.axis(0)) + a.axis(1).dot(b.axis(1))
                + a.axis(2).dot(b.axis(2));
        return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, (trace - 1) / 2))));
    }
}
