package jp.mcserver.core.raid;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 綻びの織女（`raid_species.md` §5）。
 *
 * <p>消えていく三つの国を、国図へ縫い戻し続けた王宮の織り手。糸に吊られ、床に降りない。
 *
 * <p><b>いまは見た目（骨格・立ち姿・渡る姿）だけを持つ。</b>技と段階は、姿が決まってから足す。
 */
public final class WeaverDefinition {

    private WeaverDefinition() {
    }

    public static final String ID = "weaver";

    /** 床から冠の先までの高さと、蜘蛛の脚を除いた幅（ブロック）。 */
    public static final double HEIGHT = 3.9;
    public static final double WIDTH = 2.2;
    /** 移動の速さ（毎秒のブロック数）。脚の運びをこれに合わせ、床を滑らないようにする。 */
    public static final double MOVE_SPEED = 3.0;

    /** 弱点（頭）の倍率と、背の腕の軽減。 */
    public static final double HEAD_MULTIPLIER = 2.5;
    public static final double LIMB_MULTIPLIER = 0.8;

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
            part = part.looks(authoredModels
                    ? piece.look().authoredAs(MODEL_ITEM, 2 * size(piece.name()))
                    : piece.look());
            if (piece.name().equals("頭")) {
                part = part.weakPoint(HEAD_MULTIPLIER, Rig.Gate.ON_EXPOSURE);
            } else if (piece.name().startsWith("第")) {
                part = part.reducedDamage(LIMB_MULTIPLIER);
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

    private static WeaverPose standing(int tick) {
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

    static Animation idle() {
        return PilgrimPose.record(rig(), "待機", IDLE_TICKS, true, tick -> standing(tick).solve());
    }

    /** 蜘蛛の脚で歩く。本人の両足は床から離れ、そろえて引きずられる。 */
    static Animation glide() {
        return PilgrimPose.record(rig(), "移動", WALK_TICKS, true, tick -> walking(tick).solve());
    }

    private static WeaverPose walking(int tick) {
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
        double step = MOVE_SPEED * 16 / 20;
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
}
