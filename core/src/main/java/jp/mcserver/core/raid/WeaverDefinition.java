package jp.mcserver.core.raid;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 綻びの織女（`raid_species.md` §5）。
 *
 * <p>消えていく三つの国を、国図へ縫い戻し続けた王宮の織り手。糸を張り、その上を星と月に走らせる。
 * 技の順番は {@link WeaverRite}、糸は {@link Loom}、星と月は {@link Luminary} が受け持つ。
 */
public final class WeaverDefinition {

    private WeaverDefinition() {
    }

    public static final String ID = "weaver";

    /** 床から冠の先までの高さと、蜘蛛の脚を除いた幅（ブロック）。 */
    public static final double HEIGHT = 3.9;
    public static final double WIDTH = 2.2;
    /** 移動の速さ（毎秒のブロック数）。段階ごとに上がる。脚の運びをこれに合わせ、床を滑らないようにする。 */
    public static final double MOVE_SPEED = 3.0;

    public static double speed(int form) {
        return MOVE_SPEED + 0.3 * form;
    }

    /** 参加1名のときの体力。 */
    public static final long BASE_HEALTH = 680;
    public static final double PLAYER_HEIGHT = 1.8;
    public static final double ATTACK_RANGE_BLOCKS = 10.0;
    /** 1回の姿勢更新で回れる角度（度）。 */
    public static final double MAX_TURN_DEGREES = 14.0;

    // ------------------------------------------------------------ 数値

    /** 弱点が開く長さ（tick）。 */
    public static final int EXPOSURE_TICKS = 60;
    /** 段階が変わったときに、攻撃が止む長さ（tick）。 */
    public static final int PHASE_REST_TICKS = 60;
    /** スポットライトで覆った糸に攻撃を当てた人の、動きと攻撃が止まる長さ（tick）。 */
    public static final int STUN_TICKS = 15;
    /** 硬直が解けたあと、また星に吹き飛ばされたあとに、星と月に当たらない長さ（tick）。 */
    public static final int MERCY_TICKS = 20;

    // ------------------------------------------------------------ 段階

    public static final String WEAVING = "第一形態「織り手」";
    public static final String SPINNING = "第二形態「蜘蛛の織機」";
    public static final String MENDING = "第三形態「世界の繕い手」";
    private static final List<String> FORMS = List.of(WEAVING, SPINNING, MENDING);

    /** 段階の名前から、0 から始まる番号を引く。 */
    public static int form(String phase) {
        return Math.max(0, FORMS.indexOf(phase));
    }

    public static RaidSpecies boss() {
        return new RaidSpecies(ID, "綻びの織女", BASE_HEALTH, rig(), List.of(
                phase(0, 100, "糸が張られた1秒後に、星が走る。月は絶えず彼女のまわりを巡る"),
                phase(1, 66, "糸と星が1本ずつ増え、遅い月も糸を渡る。星は交わる糸へ乗り移る"),
                phase(2, 33, "糸と星がさらに1本ずつ増える。糸の無い所を先に見つけろ")));
    }

    private static RaidSpecies.Phase phase(int form, int threshold, String gimmick) {
        List<MotionSpec> motions = new ArrayList<>();
        for (Eminence skill : Eminence.values()) {
            boolean later = skill == Eminence.NIGHTLIGHT || skill == Eminence.DAYLIGHT || skill == Eminence.MOONLIGHT;
            if (form > 0 || !later) {
                motions.add(MotionSpec.simple(gesture(skill)));
            }
        }
        return new RaidSpecies.Phase(FORMS.get(form), threshold, motions, gimmick, null,
                new RaidSpecies.Behavior(WeaverRite.LAY_TICKS, WALK_TICKS, speed(form), idle(), glide(form)),
                rig());
    }

    // ------------------------------------------------------------ 骨格に属さない描いたもの

    public static final int STAR_MODEL = 6041;
    /** 遠くから見る、面を減らした体のモデルの番号。元の番号に足す。 */
    public static final int AFAR = 100;
    public static final int MOON_MODEL = 6042;
    /** スポットライトで体を覆う糸。 */
    public static final int COCOON_MODEL = 6043;

    /** 弱点（頭）の倍率。 */
    public static final double HEAD_MULTIPLIER = 2.5;

    /** 攻撃を受け付ける部位。蜘蛛の脚や布は細く、剣を吸うだけになるので、見た目だけにする。 */
    static final java.util.Set<String> STRUCK = java.util.Set.of("頭", "胴", "蜘蛛の胴", "右前腕", "左前腕", "ドレス");

    /** 描いたモデルを載せるアイテム。 */
    public static final String MODEL_ITEM = "PAPER";

    private static boolean authoredModels = false;

    public static boolean authoredModels() {
        return authoredModels;
    }

    public static void useAuthoredModels(boolean authored) {
        authoredModels = authored;
    }

    // ------------------------------------------------------------ 骨格

    private static final String CLOTH = "BLACK_WOOL";
    private static final String CHITIN = "BLACKSTONE";
    private static final String PALE = "SMOOTH_QUARTZ";

    /** 部位ごとの、彫刻に対する大きさ。頭だけは細かく描いて縮める。 */
    static double size(String part) {
        return part.equals("頭") ? 0.78 : 1;
    }

    private record Piece(String name, String parent, int modelId, Appearance look) {
    }

    private static final List<Piece> PIECES = pieces();

    private static List<Piece> pieces() {
        List<Piece> pieces = new ArrayList<>(List.of(
                new Piece("胴", null, 6001, Appearance.box(CLOTH, 0.70, 1.20, 0.50)),
                new Piece("頭", "胴", 6002, Appearance.box(PALE, 0.45, 0.60, 0.45)),
                new Piece("蜘蛛の胴", "胴", 6003, Appearance.box(CHITIN, 0.75, 0.60, 0.60)),
                new Piece("右腕", "胴", 6004, Appearance.limb(CLOTH, 0.30, 0.60, 0.30)),
                new Piece("右前腕", "右腕", 6005, Appearance.limb(PALE, 0.16, 0.70, 0.16)),
                new Piece("左腕", "胴", 6006, Appearance.limb(CLOTH, 0.30, 0.60, 0.30)),
                new Piece("左前腕", "左腕", 6007, Appearance.limb(CLOTH, 0.30, 0.70, 0.30)),
                new Piece("ドレス", "胴", 6008, Appearance.limb(CLOTH, 0.70, 2.00, 0.50)),
                new Piece("右足", "ドレス", 6009, Appearance.limb(PALE, 0.16, 1.05, 0.16)),
                new Piece("左足", "ドレス", 6010, Appearance.limb(PALE, 0.16, 1.05, 0.16)),
                new Piece("裾右", "胴", 6011, Appearance.limb(CLOTH, 0.60, 2.05, 0.30)),
                new Piece("裾左", "胴", 6012, Appearance.limb(CLOTH, 0.60, 2.05, 0.30)),
                new Piece("金衣右", "胴", 6013, Appearance.box("GOLD_BLOCK", 0.30, 1.80, 0.08)),
                new Piece("金衣左", "胴", 6014, Appearance.box("GOLD_BLOCK", 0.30, 1.80, 0.08)),
                new Piece("金衣内", "胴", 6015, Appearance.box("GOLD_BLOCK", 0.20, 1.20, 0.08))));
        for (int i = 0; i < WeaverPose.LIMBS.length; i++) {
            WeaverPose.Limb limb = WeaverPose.LIMBS[i];
            pieces.add(new Piece(limb.name(), "胴", 6016 + i * 2,
                    Appearance.limb(CHITIN, 0.12, limb.upper() / 16, 0.12)));
            pieces.add(new Piece(limb.name() + "先", limb.name(), 6017 + i * 2,
                    Appearance.limb(CHITIN, 0.10, limb.lower() / 16, 0.10)));
        }
        return List.copyOf(pieces);
    }

    /** 立ち姿をそのまま基準の姿勢にした骨格。 */
    public static Rig rig() {
        Map<String, Skeleton.Mat4> stance = standing(0).solve();
        List<Rig.Part> parts = new ArrayList<>();
        for (Piece piece : PIECES) {
            Rig.Part part = new Rig.Part(piece.name(), piece.parent(),
                    PilgrimPose.local(piece.parent(), piece.name(), stance), piece.modelId());
            Appearance look = STRUCK.contains(piece.name()) ? piece.look() : piece.look().asDecoration();
            part = part.looks(authoredModels ? look.authoredAs(MODEL_ITEM, 2 * size(piece.name())) : look);
            if (piece.name().equals("頭")) {
                part = part.weakPoint(HEAD_MULTIPLIER, Rig.Gate.ON_EXPOSURE);
            } else if (piece.name().equals("ドレス")) {
                part = part.segments(3);
            }
            parts.add(part);
        }
        return new Rig(parts, HEIGHT, WIDTH);
    }

    /** 立ち姿での、部位ごとの姿勢。床を 0 とした、彫刻の座標である。 */
    static Map<String, Skeleton.Mat4> stance() {
        return standing(0).solve();
    }

    // ------------------------------------------------------------ 立ち姿と、歩み

    private static final int IDLE_TICKS = 80;
    /** 歩みの1巡。蜘蛛の脚は左右4本ずつを、互い違いに運ぶ。 */
    static final int WALK_TICKS = 16;
    /** 1巡のうち、脚が床に着いているtick数。 */
    static final int GRIP_TICKS = 10;

    /** 0 から始まり、1巡で 0 へ戻る揺れ。 */
    private static double wag(double turn, double late) {
        return Math.sin(turn - late) + Math.sin(late);
    }

    static WeaverPose standing(int tick) {
        double turn = 2 * Math.PI * tick / IDLE_TICKS;
        double breath = Math.sin(turn);
        WeaverPose pose = new WeaverPose();
        // 両足は動かさず、胸だけが息をする
        pose.rise = 0.12 * breath;
        pose.nod += 1.4 * breath;
        pose.glance += 1.6 * wag(turn, 0.8);
        pose.right = pose.right.plus(PilgrimPose.v(0, 0.22 * breath, 0));
        pose.left = pose.left.plus(PilgrimPose.v(0, 0.12 * breath, 0));
        for (int i = 0; i < 2; i++) {
            pose.swing[i] = 0.8 * wag(turn, 0.7 + i * 0.6);
            pose.drift[i] = 0.7 * wag(turn, 1.0 + i * 0.5);
        }
        // 金の衣は、風が無くても上へたなびき続ける
        for (int i = 0; i < 3; i++) {
            pose.wave[i] = (2.2 + 0.8 * i) * wag(turn, 0.5 + i * 0.9);
            pose.veer[i] = (1.8 + 0.7 * i) * wag(turn, 1.2 + i * 0.7);
        }
        // 前の1対だけが、宙の糸を探る
        for (int i = 0; i < 2; i++) {
            double phase = i * 1.9;
            pose.tips[i] = PilgrimPose.v(2.0 * wag(turn, phase), 2.8 * wag(turn, phase * 0.7 + 0.4),
                    2.4 * wag(turn * 2, phase));
        }
        return pose;
    }

    public static Animation idle() {
        return PilgrimPose.record(rig(), "待機", IDLE_TICKS, true, tick -> standing(tick).solve());
    }

    /** 蜘蛛の脚で歩く。本人の両足は床から離れ、そろえて引きずられる。 */
    public static Animation glide(int form) {
        return PilgrimPose.record(rig(), "移動", WALK_TICKS, true, tick -> walking(tick, speed(form)).solve());
    }

    static WeaverPose walking(int tick, double speed) {
        double turn = 2 * Math.PI * tick / WALK_TICKS;
        WeaverPose pose = standing(0);
        pose.rise = 3.2 + 0.35 * Math.sin(2 * turn);
        pose.lean = 7;
        pose.nod -= 5;
        pose.twist = 1.6 * Math.sin(turn);
        pose.roll = 0.9 * Math.sin(turn + 0.5);
        pose.gown = -9 + 1.0 * Math.sin(2 * turn - 0.6);
        pose.knee[0] = 14 + 1.5 * Math.sin(turn - 0.6);
        pose.knee[1] = 20 + 1.5 * Math.sin(turn + 1.6);
        for (int i = 0; i < 2; i++) {
            pose.swing[i] = -15 + 2.0 * Math.sin(2 * turn - 1.0 - i * 0.6);
            pose.drift[i] = 1.6 * Math.sin(turn - 0.9 - i * 0.5);
        }
        for (int i = 0; i < 3; i++) {
            pose.wave[i] = -12 - 2 * i + 2.4 * Math.sin(turn - 0.8 - i * 0.7);
            pose.veer[i] = 2.0 * Math.sin(turn - 1.1 - i * 0.9);
        }
        double step = speed * 16 / 20;
        double[] phases = {0.25, 0.75, 0, 0.5, 0.5, 0, 0, 0.5};
        for (int i = 0; i < WeaverPose.LIMBS.length; i++) {
            double at = (tick + phases[i] * WALK_TICKS) % WALK_TICKS;
            double reach = step * GRIP_TICKS / 2;
            double z;
            double lift = 0;
            if (at < GRIP_TICKS) {
                z = reach - step * at;
            } else {
                double t = (at - GRIP_TICKS) / (WALK_TICKS - GRIP_TICKS);
                z = -reach + 2 * reach * (t * t * (3 - 2 * t));
                lift = 7 * Math.sin(Math.PI * t);
            }
            pose.tips[i] = WeaverPose.LIMBS[i].raised()
                    ? PilgrimPose.v(0, 3 * Math.sin(turn + i * 2), 4 * Math.sin(turn + i * 2.4))
                    : PilgrimPose.v(0, lift, z);
        }
        return pose;
    }

    // ------------------------------------------------------------ 技の身振り

    /** 技の身振り。武器は持たず、手と蜘蛛の脚だけで糸を操る。 */
    public static Animation gesture(Eminence skill) {
        return PilgrimPose.record(rig(), skill.title(), skill.length(), false, tick -> pose(skill, tick).solve());
    }

    /** 蜘蛛の脚で歩きながらの身振り。技は止まらずに出るので、歩みと重ねる。 */
    public static Animation gesture(Eminence skill, int form) {
        return PilgrimPose.record(rig(), skill.title() + "・歩み", skill.length(), false,
                tick -> pose(skill, tick, walking(tick, speed(form))).solve());
    }

    private static double ease(double t) {
        double k = Math.max(0, Math.min(1, t));
        return k * k * (3 - 2 * k);
    }

    private static Vec3 v(double x, double y, double z) {
        return PilgrimPose.v(x, y, z);
    }

    /** 3つの構えのあいだを、{@code ready}・{@code cast} の重みでつなぐ。 */
    private static Vec3 through(Vec3 rest, Vec3 raised, Vec3 thrown, double ready, double cast) {
        return rest.lerp(raised, ready).lerp(thrown, cast);
    }

    static WeaverPose pose(Eminence skill, int tick) {
        return pose(skill, tick, standing(0));
    }

    /** {@code pose} に、技の身振りを重ねる。 */
    private static WeaverPose pose(Eminence skill, int tick, WeaverPose pose) {
        double lean = pose.lean;
        int release = skill.release();
        double hold = skill == Eminence.SPOTLIGHT ? release + Eminence.COVER_TICKS : release + 2;
        double back = 1 - ease((tick - hold - 2) / (skill.length() - hold - 2.0));
        double ready = ease(tick / (release * 0.7)) * back;
        double cast = ease((tick - release + 5) / (skill == Eminence.DAYLIGHT ? 7.0 : 6.0)) * back;
        double held = ready * (1 - cast);
        Vec3 right = pose.right;
        Vec3 left = pose.left;
        switch (skill) {
            case SUNLIGHT -> {
                // 右手を天へ掲げ、糸ごと引き下ろす
                pose.right = through(right, v(-7, 64.5, 2.5), v(-9, 38, 12), ready, cast);
                pose.left = through(left, v(6.5, 41, 8), v(9, 36, 6), ready, cast);
                pose.nod += -20 * held + 6 * cast;
                pose.lean = -4 * held + 7 * cast;
                forelegs(pose, v(3, 13, -4).times(held).plus(v(4, -9, 5).times(cast)));
                golds(pose, -7 * held + 5 * cast);
            }
            case DAYLIGHT -> {
                // 左手で床の糸をすくい上げる
                pose.right = through(right, v(-7.5, 36, 9), v(-8.5, 61, 6), ready, cast);
                pose.left = through(left, v(7.5, 31, 10), v(7, 64, 3.5), ready, cast);
                pose.nod += 9 * held - 20 * cast;
                pose.lean = 8 * held - 4 * cast;
                forelegs(pose, v(2, -13, 5).times(held).plus(v(3, 14, -4).times(cast)));
                golds(pose, 5 * held - 8 * cast);
            }
            case TWILIGHT -> {
                // 胸の前で交えた手を、左右へ張る
                pose.right = through(right, v(2.6, 46, 8.5), v(-17.5, 45, 8), ready, cast);
                pose.left = through(left, v(-2.6, 43.5, 9), v(17.5, 45, 8), ready, cast);
                pose.lean = 4 * held - 3 * cast;
                pose.nod += 5 * held - 4 * cast;
                forelegs(pose, v(-6, 4, 4).times(held).plus(v(6, 3, 3).times(cast)));
                golds(pose, -5 * cast);
            }
            case NIGHTLIGHT -> {
                // 合わせた手を、上と下へ引き離す
                pose.right = through(right, v(-1.8, 45, 9.5), v(-5, 65, 4), ready, cast);
                pose.left = through(left, v(1.8, 44, 9.5), v(6.5, 29.5, 8), ready, cast);
                pose.nod += 6 * held - 9 * cast;
                pose.roll = -3 * cast;
                forelegs(pose, v(-4, 2, 4).times(held).plus(v(0, 9, 0).times(cast)));
                golds(pose, -6 * cast);
            }
            case STARLIGHT -> {
                // 頬のそばから、指先で糸を弾く
                pose.right = through(right, v(-7.5, 53, 2.5), v(-4, 50, 17.5), ready, cast);
                pose.left = through(left, v(5, 42, 9), v(8, 38, 5), ready, cast);
                pose.twist = 9 * held - 9 * cast;
                pose.lean = -2 * held + 5 * cast;
                forelegs(pose, v(2, 7, -3).times(held).plus(v(-2, -2, 8).times(cast)));
                golds(pose, -4 * held + 5 * cast);
            }
            case MOONLIGHT -> {
                // 両手で水をすくうように、月を捧げ上げる
                pose.right = through(right, v(-3.4, 37, 12), v(-8.5, 56, 12), ready, cast);
                pose.left = through(left, v(3.4, 37, 12), v(9.5, 55, 12), ready, cast);
                pose.nod += 12 * held - 14 * cast;
                pose.lean = 5 * held - 4 * cast;
                forelegs(pose, v(-3, -6, 4).times(held).plus(v(2, 10, 0).times(cast)));
                golds(pose, 3 * held - 7 * cast);
            }
            case SPOTLIGHT -> {
                // 自分の肩を抱く。覆いが解けると、腕を開いて糸を振り払う
                double open = ease((tick - hold + 1) / 3.0) * back;
                pose.right = right.lerp(v(3.4, 46.2, 7.6), ready).lerp(v(-15, 47, 7), open);
                pose.left = left.lerp(v(-3.4, 43.4, 8.6), ready).lerp(v(15, 45, 7), open);
                pose.nod += 14 * ready * (1 - open) - 8 * open;
                pose.lean = 5 * ready * (1 - open) - 3 * open;
                forelegs(pose, v(-9, 2, 2).times(ready * (1 - open)).plus(v(5, 5, 0).times(open)));
                golds(pose, 8 * ready * (1 - open) - 6 * open);
            }
        }
        pose.lean += lean;
        return pose;
    }

    /** 宙に浮かせた前の1対の先を動かす。+X は外側である。 */
    private static void forelegs(WeaverPose pose, Vec3 shift) {
        for (int i = 0; i < 2; i++) {
            pose.tips[i] = pose.tips[i].plus(v(i == 0 ? -shift.x() : shift.x(), shift.y(), shift.z()));
        }
    }

    private static void golds(WeaverPose pose, double degrees) {
        for (int i = 0; i < 3; i++) {
            pose.wave[i] += degrees * (1 + 0.25 * i);
        }
    }

    private static final int BARED_TICKS = 40;

    /** 弱点の露わになった姿。自分の糸に絡まり、前へうなだれる。 */
    public static Animation bared() {
        return PilgrimPose.record(rig(), "露わ", BARED_TICKS, true, tick -> baring(tick).solve());
    }

    static WeaverPose baring(int tick) {
        double turn = 2 * Math.PI * tick / BARED_TICKS;
        WeaverPose pose = standing(0);
        pose.lean = 21 + 1.2 * Math.sin(turn);
        pose.nod = 12 + 2.5 * Math.sin(turn - 0.6);
        pose.glance = -4;
        pose.tilt = 14;
        pose.roll = -3;
        pose.gown = 14;
        pose.right = v(-7.5, 32 + 0.6 * Math.sin(turn), 9.5);
        pose.left = v(6.0, 32 + 0.6 * Math.sin(turn + 0.8), 10.5);
        forelegs(pose, v(-6, -20 + 1.5 * Math.sin(turn), 6));
        golds(pose, 13 + 2 * Math.sin(turn - 0.5));
        return pose;
    }
}
