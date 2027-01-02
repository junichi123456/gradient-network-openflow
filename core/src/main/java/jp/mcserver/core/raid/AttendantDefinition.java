package jp.mcserver.core.raid;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 追憶の近衛（`raid_species.md` §6）。レイド個体の6種目。
 *
 * <p>王宮の側近が、<b>戦う相手ごと記憶の場所へ移りながら</b>斬り結ぶ。武器は場所ごとに変わり、
 * 動きも武器に合わせて変わる（{@link Arm}・{@link MemoryScene}）。
 *
 * <p>弱点は頭で、ふだんは開かない。<b>連撃を最後まで、誰も当たらずにしのぐと開く</b>
 * （{@link #COMBOS}）。
 */
public final class AttendantDefinition {

    private AttendantDefinition() {
    }

    public static final String ID = "attendant";

    // ------------------------------------------------------------ 基準値

    /** 基準体力（参加1名）。 */
    public static final long BASE_HEALTH = 640;
    public static final double HEIGHT = 3.15;
    public static final double WIDTH = 1.4;
    public static final double WEAPON_REACH = 1.9;
    public static final double STANDOFF_BLOCKS = 2.8;
    public static final double PLAYER_HEIGHT = 1.8;
    public static final double ATTACK_RANGE_BLOCKS = 10.0;
    public static final double MAX_TURN_DEGREES = 16.0;
    public static final double BASE_KNOCKBACK = 0.1;
    /** 待機中に相手を追う向きの遅れ（tick）。 */
    public static final int IDLE_TRACKING_DELAY_TICKS = 8;
    /** 武器を殴ったときに通る割合。 */
    public static final double WEAPON_DAMAGE_MULTIPLIER = 0.8;
    public static final double HEAD_MULTIPLIER = 2.5;

    // ------------------------------------------------------------ 武器

    /** 武器。場所ごとに1つ決まっている。 */
    public enum Arm {
        TWIN("双直剣", DuelPose.Style.TWIN, 7041, 7042, 1.60, 0.16),
        SABER("双曲刀", DuelPose.Style.SABER, 7043, 7044, 1.65, 0.20),
        AXE("戦斧", DuelPose.Style.AXE, 7045, 0, 1.75, 0.45),
        MAUL("大槌", DuelPose.Style.MAUL, 7046, 0, 1.70, 0.60),
        GREAT("大剣", DuelPose.Style.GREAT, 7047, 0, 2.20, 0.35);

        private final String title;
        final DuelPose.Style style;
        private final int right;
        private final int left;
        private final double length;
        private final double thick;

        Arm(String title, DuelPose.Style style, int right, int left, double length, double thick) {
            this.title = title;
            this.style = style;
            this.right = right;
            this.left = left;
            this.length = length;
            this.thick = thick;
        }

        /** 表示名。 */
        public String title() {
            return title;
        }

        /** 握りから切っ先までの長さ（ブロック）。 */
        public double length() {
            return length;
        }

        /** 左手にも持つか。 */
        public boolean paired() {
            return left != 0;
        }
    }

    // ------------------------------------------------------------ 見た目の方式

    private static final String PLATE = "IRON_BLOCK";
    private static final String CLOTH = "BLACK_CONCRETE";
    public static final String MODEL_ITEM = "PAPER";

    private static boolean authoredModels = false;

    public static boolean authoredModels() {
        return authoredModels;
    }

    /** 描いたモデルを使うかを切り替える。次に組む骨格から効く。 */
    public static void useAuthoredModels(boolean authored) {
        authoredModels = authored;
    }

    private static Appearance look(Appearance vanilla, double modelScale) {
        return authoredModels ? vanilla.authoredAs(MODEL_ITEM, modelScale) : vanilla;
    }

    // ------------------------------------------------------------ 骨格

    private static final double UPPER_ARM = 0.53;
    private static final double FOREARM = 0.53;
    private static final double THIGH = 0.76;
    private static final double HIP = THIGH * 2;
    private static final double TORSO = 2.08;
    private static final double NECK = 0.74;

    /** 腰から下げる外套（第一形態）の、半分の長さ。 */
    static final double WAIST_CLOAK = 0.66;
    /** 肩から流れる煙の外套（第二形態から）の、半分の長さ。 */
    static final double SMOKE_CLOAK = 1.06;

    /**
     * 骨格。手足は全形態で同じで、胴・頭・外套が第二形態から変わる。武器は {@code arm} で決まる。
     *
     * @param hooded 顔の見えない頭巾と、煙の外套をまとっているか
     */
    public static Rig rig(boolean hooded, Arm arm) {
        List<Rig.Part> parts = new ArrayList<>();
        parts.add(part("胴", null, pos(0, TORSO, 0), hooded ? 7021 : 7001)
                .looks(look(Appearance.box(PLATE, 0.80, 1.12, 0.56), 3)));
        parts.add(part("頭", "胴", pos(0, NECK, 0.02), hooded ? 7022 : 7002)
                .looks(look(Appearance.box(PLATE, 0.46, 0.50, 0.46), 2))
                .weakPoint(HEAD_MULTIPLIER, Rig.Gate.ON_EXPOSURE));
        parts.add(part("右肩", "胴", pos(-0.47, 0.40, 0), 7003).looks(look(Appearance.box(PLATE, 0.40, 0.40, 0.44), 2)));
        parts.add(part("左肩", "胴", pos(0.47, 0.40, 0), 7004).looks(look(Appearance.box(PLATE, 0.40, 0.40, 0.44), 2)));
        limb(parts, "右腕", "右前腕", pos(-0.45, 0.35, 0), 0.28, UPPER_ARM, UPPER_ARM + FOREARM, 7005, 7007);
        limb(parts, "左腕", "左前腕", pos(0.45, 0.35, 0), 0.28, UPPER_ARM, UPPER_ARM + FOREARM, 7006, 7008);
        limb(parts, "右足", "右すね", pos(-0.18, HIP - TORSO, 0), 0.32, THIGH, HIP, 7009, 7011);
        limb(parts, "左足", "左すね", pos(0.18, HIP - TORSO, 0), 0.32, THIGH, HIP, 7010, 7012);
        weapon(parts, "剣", "右前腕", arm.right, arm);
        if (arm.paired()) {
            weapon(parts, DuelRig.SECOND, "左前腕", arm.left, arm);
        }
        double cloak = hooded ? SMOKE_CLOAK : WAIST_CLOAK;
        parts.add(part("外套", "胴", hooded ? posRot(0, 0.47, -0.33, 14, 0, 0) : posRot(0, -0.36, -0.24, 10, 0, 0),
                hooded ? 7023 : 7013)
                .looks(look(Appearance.limb(CLOTH, 0.84, cloak, 0.06).asDecoration(), 4)));
        parts.add(part("外套裾", "外套", posRot(0, -cloak, 0, 8, 0, 0), hooded ? 7024 : 7014)
                .looks(look(Appearance.limb(CLOTH, 1.10, cloak, 0.06).asDecoration(), 4)));
        return new Rig(parts, HEIGHT, WIDTH);
    }

    private static void weapon(List<Rig.Part> parts, String name, String hand, int modelId, Arm arm) {
        parts.add(part(name, hand, posRot(0, -FOREARM, 0, -90, 0, 0), modelId)
                .looks(look(Appearance.limb(PLATE, arm.thick, arm.length, arm.thick), 4))
                .reducedDamage(WEAPON_DAMAGE_MULTIPLIER).segments(3));
    }

    private static void limb(List<Rig.Part> parts, String upper, String lower, Transform base, double thick,
                             double length, double whole, int upperId, int lowerId) {
        parts.add(part(upper, "胴", base, upperId)
                .looks(look(Appearance.limb(PLATE, thick, length, thick), 2))
                .hitShape(Appearance.limb(PLATE, thick, whole, thick)));
        parts.add(part(lower, upper, pos(0, -length, 0), lowerId)
                .looks(look(Appearance.limb(PLATE, thick, whole - length, thick).asDecoration(), 2)));
    }

    private static Rig.Part part(String name, String parent, Transform base, int modelId) {
        return new Rig.Part(name, parent, base, modelId);
    }

    private static Transform pos(double x, double y, double z) {
        return new Transform(new Vec3(x, y, z), Vec3.ZERO, Vec3.ONE);
    }

    private static Transform posRot(double x, double y, double z, double rx, double ry, double rz) {
        return new Transform(new Vec3(x, y, z), new Vec3(rx, ry, rz), Vec3.ONE);
    }

    // ------------------------------------------------------------ 待機と移動

    /** 構えて重心を移す周期（tick）。 */
    private static final int LOOM_LOOP_TICKS = 80;

    static Animation idle(boolean hooded, Arm arm) {
        return new DuelRig(rig(hooded, arm), arm.style).bake("待機", LOOM_LOOP_TICKS, true,
                tick -> DuelPose.looming(arm.style, 2 * Math.PI * tick / LOOM_LOOP_TICKS),
                tick -> DuelRig.Footing.PLANTED);
    }

    static Animation walk(boolean hooded, Arm arm) {
        return KnightDefinition.gait(new DuelRig(rig(hooded, arm), arm.style), arm.style);
    }

    // ------------------------------------------------------------ 次元の移動

    /** 次元送りの名前。 */
    public static final String SHIFT = "次元送り";
    /** 次元送りで空を斬り開く瞬間（tick）。ここで場所が変わる。 */
    public static final int SHIFT_CUT = 44;
    /** 第二形態で、同じ場所に居る長さ（tick）。 */
    public static final int SECOND_STAY_TICKS = 30 * 20;
    /** 第三形態で、同じ場所に居る長さ（tick）。 */
    public static final int THIRD_STAY_TICKS = 24 * 20;

    /** 床を走る波の高さ（ブロック）。足がこれより上にあれば当たらない。 */
    public static final double WAVE_HEIGHT = 0.45;
    /** 床を走る波の速さ（ブロック毎秒）。 */
    public static final double WAVE_SPEED = 10.0;

    /** 次元送り。攻撃の判定は持たない。 */
    public static MotionSpec shift(Arm arm, boolean hooded) {
        return AttendantMotions.shift(arm, hooded);
    }

    // ------------------------------------------------------------ 弱点の開け方

    /** 連撃。最後まで誰にも当てられずに終わると、頭が開く。 */
    public static final Set<String> COMBOS = Set.of("王宮六連", "花嵐", "辻断ち", "三連槌", "追想五連");

    /** しのぎきったときに頭が開いている長さ（tick）。 */
    public static final int EXPOSURE_TICKS = 90;

    /** この距離より内に人が居た時間だけを「しのいだ」と数える（ブロック）。遠くで待つだけでは開かない。 */
    public static final double FACED_RANGE = 8.0;

    /** 連撃の長さのうち、人が {@link #FACED_RANGE} の内に居なければならない割合。 */
    public static final double FACED_SHARE = 0.5;

    /** 連撃のあいだに詰め寄る速さ（ブロック毎tick）。人の早歩きより遅い。 */
    public static final double CHASE_BLOCKS_PER_TICK = 0.17;

    /** 振る前に向きを定める長さ（tick）。ここから振り終わりまでは、向きを変えず前へも出ない。 */
    public static final int COMMIT_TICKS = 2;

    /** 連撃をしのぎきったか。 */
    public static boolean weathered(MotionSpec finished, boolean landed, int facedTicks) {
        return COMBOS.contains(finished.name()) && !landed
                && facedTicks >= finished.animation().durationTicks() * FACED_SHARE;
    }

    /** いま振っている最中（振る直前を含む）か。 */
    public static boolean committed(MotionSpec motion, int tick) {
        return motion.damageWindows().stream()
                .anyMatch(window -> tick >= window.fromTick() - COMMIT_TICKS && tick <= window.toTick());
    }

    /** 連撃が当たらない背中側の広さ（度）。真後ろから左右へ半分ずつ。 */
    public static final double BLIND_DEGREES = 100;

    /**
     * 背中に居るので見逃すか。連撃には体ごと回る振りがあり、刃は背後も通るが、
     * 「背中へ抜ければ避けられる」という約束のほうを守る。
     *
     * @param degrees 体の正面から見た、相手の居る向き（度）。0 が正面、±180 が真後ろ
     */
    public static boolean spares(MotionSpec motion, double degrees) {
        return COMBOS.contains(motion.name()) && Math.abs(degrees) >= 180 - BLIND_DEGREES / 2;
    }

    /** 連撃の振りと振りのあいだで、相手へ詰め寄っているか。 */
    public static boolean closing(MotionSpec motion, int tick) {
        if (!COMBOS.contains(motion.name()) || tick < 4 || committed(motion, tick)) {
            return false;
        }
        return tick < motion.damageWindows().get(motion.damageWindows().size() - 1).fromTick();
    }

    // ------------------------------------------------------------ 段階

    public static final int SECOND_THRESHOLD = 80;
    public static final int THIRD_THRESHOLD = 60;
    public static final double MOVE_SPEED = 5.6;

    /** 体力の割合（%）での形態（1〜3）。 */
    public static int formAt(int healthThreshold) {
        return healthThreshold > SECOND_THRESHOLD ? 1 : healthThreshold > THIRD_THRESHOLD ? 2 : 3;
    }

    /** その形態で巡る場所。先頭から順に移り、最後まで行ったら先頭へ戻る。 */
    public static List<MemoryScene> route(int form) {
        return switch (form) {
            case 1 -> List.of(MemoryScene.PALACE);
            case 2 -> List.of(MemoryScene.FLORIST, MemoryScene.PALACE);
            default -> List.of(MemoryScene.TOWN, MemoryScene.STUDY, MemoryScene.FLORIST, MemoryScene.BEYOND,
                    MemoryScene.PALACE);
        };
    }

    private static final Map<String, RaidSpecies.Phase> STAGES = new ConcurrentHashMap<>();

    /** ある形態で、ある場所に居るときの段階。同じ形態なら体力の割合も同じである。 */
    public static RaidSpecies.Phase stage(int form, MemoryScene scene) {
        return STAGES.computeIfAbsent(form + " " + scene + " " + authoredModels, any -> compose(form, scene));
    }

    private static RaidSpecies.Phase compose(int form, MemoryScene scene) {
        boolean hooded = form > 1;
        Arm arm = scene.arm();
        int idle = form == 1 ? 34 : form == 2 ? 30 : 26;
        int threshold = form == 1 ? 100 : form == 2 ? SECOND_THRESHOLD : THIRD_THRESHOLD;
        String name = List.of("第一形態", "第二形態", "第三形態").get(form - 1);
        var behavior = new RaidSpecies.Behavior(idle, 40, MOVE_SPEED, idle(hooded, arm), walk(hooded, arm));
        return new RaidSpecies.Phase(name + "・" + scene.title(), threshold, AttendantMotions.of(arm, hooded, idle),
                switch (form) {
                    case 1 -> "連撃を最後まで避けきると、頭が開く";
                    case 2 -> "次元を行き来し、場所とともに武器が変わる";
                    default -> "五つの場所を巡る。武器ごとに間合いを変えよ";
                }, null, behavior, rig(hooded, arm));
    }

    public static RaidSpecies boss() {
        return new RaidSpecies(ID, "追憶の近衛", BASE_HEALTH, rig(false, Arm.TWIN), List.of(
                stage(1, route(1).get(0)), stage(2, route(2).get(0)), stage(3, route(3).get(0))));
    }
}
