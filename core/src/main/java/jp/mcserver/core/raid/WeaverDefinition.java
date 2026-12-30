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

    /** 裾の先から冠の先までの高さと、腕をたたんだ幅（ブロック）。 */
    public static final double HEIGHT = 4.2;
    public static final double WIDTH = 2.2;
    /** 吊られているときの、裾の先の床からの高さ（ブロック）。 */
    public static final double HOVER = 1.0;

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
                new Piece("織り枠", "胴", 6003, Appearance.box("GOLD_BLOCK", 2.30, 2.30, 0.10)),
                new Piece("右腕", "胴", 6004, Appearance.limb(CLOTH, 0.30, 0.60, 0.30)),
                new Piece("右前腕", "右腕", 6005, Appearance.limb(PALE, 0.16, 0.70, 0.16)),
                new Piece("左腕", "胴", 6006, Appearance.limb(CLOTH, 0.30, 0.60, 0.30)),
                new Piece("左前腕", "左腕", 6007, Appearance.limb(CLOTH, 0.30, 0.70, 0.30)),
                new Piece("黒旗", "胴", 6008, Appearance.limb(CLOTH, 0.90, 2.10, 0.20)),
                new Piece("赤旗", "胴", 6009, Appearance.limb("RED_WOOL", 0.70, 2.10, 0.50)),
                new Piece("白旗", "胴", 6010, Appearance.limb("WHITE_WOOL", 0.70, 2.10, 0.50))));
        for (int i = 0; i < WeaverPose.LIMBS.length; i++) {
            WeaverPose.Limb limb = WeaverPose.LIMBS[i];
            pieces.add(new Piece(limb.name(), "胴", 6011 + i * 2,
                    Appearance.limb(CHITIN, 0.20, limb.upper() / 16, 0.20)));
            pieces.add(new Piece(limb.name() + "先", limb.name(), 6012 + i * 2,
                    Appearance.limb(CHITIN, 0.16, limb.lower() / 16, 0.16)));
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
        return new Rig(parts, HEIGHT + HOVER, WIDTH);
    }

    /** 立ち姿での、部位ごとの姿勢。裾の先を 0 とした、彫刻の座標である。 */
    static Map<String, Skeleton.Mat4> stance() {
        WeaverPose pose = standing(0);
        pose.hover = 0;
        return pose.solve();
    }

    // ------------------------------------------------------------ 立ち姿と、渡る姿

    private static final int IDLE_TICKS = 80;
    private static final int GLIDE_TICKS = 40;

    private static WeaverPose standing(int tick) {
        double turn = 2 * Math.PI * tick / IDLE_TICKS;
        double breath = Math.sin(turn);
        WeaverPose pose = new WeaverPose();
        // 糸に吊られた体が、ゆっくり上下しながら左右へ揺れる
        pose.rise = 0.7 * breath;
        pose.sway = 0.8 * (Math.sin(turn + 0.6) - Math.sin(0.6));
        pose.roll = 0.7 * Math.sin(turn);
        pose.nod += 1.2 * breath;
        pose.right = pose.right.plus(PilgrimPose.v(0, 0.25 * breath, 0));
        pose.left = pose.left.plus(PilgrimPose.v(0, 0.35 * breath, 0));
        pose.frame = 0.8 * Math.sin(turn);
        for (int i = 0; i < 3; i++) {
            pose.swing[i] = 1.6 * (Math.sin(turn - 0.7 - i * 0.5) + Math.sin(0.7 + i * 0.5));
            pose.drift[i] = 1.2 * (Math.sin(turn - 1.0 - i * 0.3) + Math.sin(1.0 + i * 0.3));
        }
        // 六本の腕は、ばらばらに糸を探る。下の段ほど小さく動く
        double[] reach = {2.6, 1.6, 2.2, 2.2, 1.6, 3.2};
        for (int i = 0; i < 6; i++) {
            double phase = i * 1.9;
            double rate = i % 2 == 0 ? 1 : 2;
            pose.tips[i] = PilgrimPose.v(reach[i] * 0.6 * (Math.sin(turn * rate + phase) - Math.sin(phase)),
                    reach[i] * (Math.sin(turn + phase * 0.7) - Math.sin(phase * 0.7)),
                    reach[i] * 0.8 * (Math.cos(turn * rate + phase) - Math.cos(phase)));
        }
        return pose;
    }

    static Animation idle() {
        return PilgrimPose.record(rig(), "待機", IDLE_TICKS, true, tick -> standing(tick).solve());
    }

    /** 糸の上を渡る。上の4本で糸を手繰り、旗布が後ろへ流れる。 */
    static Animation glide() {
        return PilgrimPose.record(rig(), "移動", GLIDE_TICKS, true, tick -> gliding(tick).solve());
    }

    private static WeaverPose gliding(int tick) {
        double turn = 2 * Math.PI * tick / GLIDE_TICKS;
        WeaverPose pose = standing(0);
        pose.lean = 11;
        pose.nod -= 7;
        pose.rise = 0.9 * Math.sin(2 * turn);
        pose.twist = 2.5 * Math.sin(turn);
        for (int i = 0; i < 3; i++) {
            pose.swing[i] = -21 + 3.0 * Math.sin(2 * turn - 0.8 - i * 0.6);
            pose.drift[i] = 2.5 * Math.sin(turn - 0.9 - i * 0.4);
        }
        // 糸を掴んで引き、放して前へ送る。左右と上下で半分ずつずらす
        double[] phases = {0, 0.5, 0.75, 0.5, 0, 0.25};
        for (int i = 0; i < 6; i++) {
            double t = ((double) tick / GLIDE_TICKS + phases[i]) % 1;
            double pull = t < 0.6 ? t / 0.6 : 1 - (t - 0.6) / 0.4;
            double lift = t < 0.6 ? 0 : Math.sin(Math.PI * (t - 0.6) / 0.4);
            double size = i == 1 || i == 4 ? 0.45 : 1;
            double side = WeaverPose.LIMBS[i].tip().x() > 0 ? 1 : -1;
            pose.tips[i] = PilgrimPose.v(-side * 3 * size, (5 + 7 * lift) * size, (9 - 15 * pull) * size);
        }
        return pose;
    }
}
