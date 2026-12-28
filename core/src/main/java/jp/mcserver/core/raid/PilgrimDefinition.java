package jp.mcserver.core.raid;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 不帰の巡礼者（`raid_species.md` §4）。
 *
 * <p>戦の死者の名を鈴に刻み、国へ送り届ける葬司だった者。今は<b>見た目（骨格・立ち姿・歩き）
 * だけ</b>を持つ。技と段階は、姿が決まってから足す。
 */
public final class PilgrimDefinition {

    private PilgrimDefinition() {
    }

    public static final String ID = "pilgrim";

    /** 笠の先までの高さと、肩幅（ブロック）。 */
    public static final double HEIGHT = 3.0;
    public static final double WIDTH = 1.2;

    /** 1拍の長さ（tick）。鈴も歩みもこれに揃える。 */
    public static final int BEAT_TICKS = 20;

    /** 移動の速さ（ブロック/20tick）。最後まで変わらない。 */
    public static final double MOVE_SPEED = 2.0;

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
    private static final String LINING = "GREEN_CONCRETE";
    private static final String BRASS = "GOLD_BLOCK";
    private static final String PALE = "SMOOTH_QUARTZ";

    /** 部位ごとの、彫刻に対する大きさ。頭だけは狂王の顔と同じ作りを縮めて使う。 */
    static double size(String part) {
        return part.equals("頭") ? 0.64 : 1;
    }

    /** 直立したときの頭頂の高さと、顎の先から頭頂までの長さ（単位）。笠は含めない。 */
    static final double CROWN = 46.5;
    static final double HEAD_LENGTH = CROWN - (43.35 - 4.75 * 0.64);

    /** 部位の名前・親・モデル番号・仮の見た目。モデルを持たない部位は番号が 0。 */
    private record Piece(String name, String parent, int modelId, Appearance look) {
    }

    private static final List<Piece> PIECES = List.of(
            new Piece("胴", null, 5001, Appearance.box(CLOTH, 0.70, 0.85, 0.45)),
            new Piece("頭", "胴", 5002, Appearance.box(PALE, 0.38, 0.38, 0.38)),
            new Piece("編笠", "頭", 5003, Appearance.box(CLOTH, 1.09, 0.20, 1.09)),
            new Piece("右腕", "胴", 0, null),
            new Piece("左腕", "胴", 0, null),
            new Piece("右前腕", "右腕", 5004, Appearance.limb(PALE, 0.16, 0.50, 0.16)),
            new Piece("左前腕", "左腕", 5005, Appearance.limb(PALE, 0.16, 0.50, 0.16)),
            new Piece("右袖", "胴", 5006, Appearance.limb(LINING, 0.50, 1.50, 0.40)),
            new Piece("左袖", "胴", 5007, Appearance.limb(LINING, 0.50, 1.50, 0.40)),
            new Piece("右身頃", "胴", 5008, Appearance.limb(CLOTH, 0.60, 2.10, 0.20)),
            new Piece("左身頃", "胴", 5009, Appearance.limb(CLOTH, 0.60, 2.10, 0.20)),
            new Piece("背身頃", "胴", 5010, Appearance.limb(CLOTH, 1.20, 2.10, 0.20)),
            new Piece("裳", "胴", 5011, Appearance.limb(CLOTH, 0.70, 1.70, 0.60)),
            new Piece("右足", "裳", 0, null),
            new Piece("左足", "裳", 0, null),
            new Piece("右すね", "右足", 5012, Appearance.limb(CLOTH, 0.22, 0.75, 0.22)),
            new Piece("左すね", "左足", 5013, Appearance.limb(CLOTH, 0.22, 0.75, 0.22)),
            new Piece("鈴杖", "胴", 5014, Appearance.box(BRASS, 0.10, 2.50, 0.10)),
            new Piece("鈴1", "鈴杖", 5015, Appearance.limb(BRASS, 0.30, 0.20, 0.30)),
            new Piece("鈴2", "鈴杖", 5016, Appearance.limb(BRASS, 0.40, 0.20, 0.40)),
            new Piece("鈴3", "鈴杖", 5017, Appearance.limb(BRASS, 0.45, 0.20, 0.45)),
            new Piece("鈴4", "鈴杖", 5018, Appearance.limb(BRASS, 0.45, 0.20, 0.45)));

    /** 立ち姿をそのまま基準の姿勢にした骨格。<b>笠を除いて7頭身半。</b> */
    public static Rig rig() {
        Map<String, Skeleton.Mat4> stance = stance();
        List<Rig.Part> parts = new ArrayList<>();
        for (Piece piece : PIECES) {
            Rig.Part part = new Rig.Part(piece.name(), piece.parent(),
                    PilgrimPose.local(piece.parent(), piece.name(), stance), piece.modelId());
            if (piece.look() != null) {
                part = part.looks(authoredModels
                        ? piece.look().authoredAs(MODEL_ITEM, 2 * size(piece.name()))
                        : piece.look());
            }
            parts.add(part);
        }
        return new Rig(parts, HEIGHT, WIDTH);
    }

    /** 立ち姿での、部位ごとの姿勢（足元が原点、1ブロック16単位）。 */
    static Map<String, Skeleton.Mat4> stance() {
        return standing(0).solve();
    }

    // ------------------------------------------------------------ 立ち姿と歩き

    /** 立ち姿の繰り返し。鈴が2拍で1往復する。 */
    private static final int IDLE_TICKS = BEAT_TICKS * 4;

    private static PilgrimPose standing(int tick) {
        double beat = Math.PI * tick / BEAT_TICKS;
        double breath = Math.sin(beat / 2);
        PilgrimPose pose = new PilgrimPose();
        pose.rise = 0.12 * breath;
        pose.coatRight = 0.8 * breath;
        pose.coatLeft = -0.7 * breath;
        pose.coatBack = -0.8 * Math.sin(beat / 2 + 0.6);
        pose.sleeves = 0.9 * Math.sin(beat / 2 + 0.9) - 0.9 * Math.sin(0.9);
        for (int i = 0; i < pose.ringPitch.length; i++) {
            pose.ringRoll[i] = 7 * Math.sin(beat - i * 0.35) + 7 * Math.sin(i * 0.35);
            pose.ringPitch[i] = 3 * Math.sin(beat - i * 0.35 + 1.2) - 3 * Math.sin(1.2 - i * 0.35);
        }
        return pose;
    }

    static Animation idle() {
        return PilgrimPose.bake(rig(), "待機", IDLE_TICKS, true, PilgrimDefinition::standing);
    }

    /** 歩み。1拍で2歩、拍の頭に左足が着く。急がず、体はほとんど上下しない。 */
    static Animation walk() {
        return PilgrimPose.bake(rig(), "歩行", BEAT_TICKS, true, tick -> {
            double phase = 2 * Math.PI * tick / BEAT_TICKS;
            PilgrimPose pose = new PilgrimPose();
            pose.lean = 3;
            pose.rise = -0.5 + 0.35 * Math.cos(2 * phase + Math.PI);
            pose.sway = 0.35 * Math.cos(phase);
            pose.twist = 2.5 * Math.cos(phase);
            pose.leftFoot = foot(1.9, phase);
            pose.rightFoot = foot(-1.9, phase + Math.PI);
            pose.coatRight = -2.0 - 2.4 * Math.cos(phase - 0.6);
            pose.coatLeft = -2.0 + 2.4 * Math.cos(phase - 0.6);
            pose.coatBack = -5.0 + 1.4 * Math.cos(2 * phase - 0.8);
            pose.skirt = -1.2 + 1.0 * Math.cos(2 * phase);
            pose.sleeves = -4 + 2.0 * Math.cos(phase - 1.0);
            pose.right = pose.right.plus(PilgrimPose.v(0, 0.5 * Math.cos(phase - 0.3), 0));
            pose.left = pose.left.plus(PilgrimPose.v(0, 0, -1.2 * Math.cos(phase)));
            for (int i = 0; i < pose.ringPitch.length; i++) {
                pose.ringRoll[i] = 9 * Math.sin(phase - i * 0.4);
                pose.ringPitch[i] = 13 * Math.cos(phase - i * 0.4 - 0.5);
            }
            return pose;
        });
    }

    /** 半拍は地面を踏んで後ろへ流れ、半拍は前へ運ぶ。踏んでいるあいだは移動と同じ速さで動く。 */
    private static Vec3 foot(double x, double phase) {
        double turn = ((phase / (2 * Math.PI)) % 1 + 1) % 1;
        double half = MOVE_SPEED * 16 / 4;
        if (turn < 0.5) {
            return PilgrimPose.v(x, 1.9, half * (1 - turn * 4));
        }
        double t = (turn - 0.5) * 2;
        return PilgrimPose.v(x, 1.9 + 1.7 * Math.sin(Math.PI * t),
                half * (-1 + 2 * t * t * (3 - 2 * t)));
    }
}
