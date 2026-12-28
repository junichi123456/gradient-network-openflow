package jp.mcserver.core.raid;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 不帰の巡礼者（`raid_species.md` §4）。
 *
 * <p>戦の死者の名を鈴に刻み、国へ送り届ける葬司だった者。自ら襲わず、走らない。
 * 攻撃はすべて鈴の拍（{@link Litany}）の上で起き、後ろには葬列（{@link Procession}）が続く。
 */
public final class PilgrimDefinition {

    private PilgrimDefinition() {
    }

    public static final String ID = "pilgrim";

    /** 笠の先までの高さと、肩幅（ブロック）。 */
    public static final double HEIGHT = 3.0;
    public static final double WIDTH = 1.2;

    /** 1拍の長さ（tick）。鈴も歩みもこれに揃える。 */
    public static final int BEAT_TICKS = Toll.BEAT_TICKS;

    /** 移動の速さ（ブロック/20tick）。最後まで変わらない。 */
    public static final double MOVE_SPEED = 2.0;

    /** 参加1名のときの体力。 */
    public static final long BASE_HEALTH = 650;

    public static final double PLAYER_HEIGHT = 1.8;
    public static final double ATTACK_RANGE_BLOCKS = 10.0;
    /** 1回の姿勢更新で回れる角度（度）。道に沿ってゆっくり向きを変える。 */
    public static final double MAX_TURN_DEGREES = 6.0;

    /** 弱点（笠の下の頭）の倍率と、杖の軽減。 */
    public static final double HEAD_MULTIPLIER = 2.5;
    public static final double STAFF_MULTIPLIER = 0.8;

    // ------------------------------------------------------------ 技と段階の名前

    public static final String ANSWER = "鈴の返し";
    public static final String NAMING = "名呼び";

    public static final String DISTANT = "第一形態「遠鈴」";
    public static final String PROCESSION = "第二形態「葬列」";
    public static final String NO_RETURN = "第三形態「不帰」";
    public static final int PROCESSION_THRESHOLD = 65;
    public static final int NO_RETURN_THRESHOLD = 30;

    // ------------------------------------------------------------ 数値

    /** 1回の返し・1回の名呼びで受ける上限（拍）。 */
    public static final int ANSWER_LIMIT = 2;
    public static final int NAMING_LIMIT = 3;
    public static final double NAMING_DAMAGE = 24;
    /** しくじった人を葬列へ引き寄せる距離（ブロック）。 */
    public static final double PULL_BLOCKS = 1.5;

    /** 弱点が開く長さ（tick）。返しか影送りと、名呼び。 */
    public static final int EXPOSURE_TICKS = 60;
    public static final int NAMING_EXPOSURE_TICKS = 100;

    /** 霧渡り。現れる場所に霧が出てから現れるまで（tick）と、人から離す距離（ブロック）。 */
    public static final int MIST_WARNING_TICKS = 40;
    public static final double MIST_CLEARANCE = 6;

    /** 1拍しくじったときのダメージ。 */
    public static double answerDamage(Litany.Movement movement) {
        return switch (movement) {
            case DISTANT -> 22;
            case PROCESSION -> 24;
            case NO_RETURN -> 26;
        };
    }

    /** 段階の名前から、鈴の使い方を引く。 */
    public static Litany.Movement movement(String phase) {
        return switch (phase) {
            case PROCESSION -> Litany.Movement.PROCESSION;
            case NO_RETURN -> Litany.Movement.NO_RETURN;
            default -> Litany.Movement.DISTANT;
        };
    }

    public static RaidSpecies boss() {
        return new RaidSpecies(ID, "不帰の巡礼者", BASE_HEALTH, rig(), List.of(
                phase(DISTANT, 100, "鈴の並びを覚え、返しの拍に合わせて動け"),
                phase(PROCESSION, PROCESSION_THRESHOLD, "低い鈴には頭を垂れよ。彼は霧を渡る"),
                phase(NO_RETURN, NO_RETURN_THRESHOLD, "鈴の音は消えた。杖と、足元の輪を見よ")));
    }

    /**
     * 段階。進み方は {@link Litany} が決めるため、技の一覧は名前と長さを示すためだけに持つ。
     */
    private static RaidSpecies.Phase phase(String name, int threshold, String gimmick) {
        return new RaidSpecies.Phase(name, threshold, List.of(MotionSpec.simple(answer(Toll.HIGH, ANSWER)),
                MotionSpec.simple(answer(Toll.LOW, NAMING))), gimmick, null,
                new RaidSpecies.Behavior(Litany.REST_BEATS * BEAT_TICKS, BEAT_TICKS, MOVE_SPEED, idle(),
                        walk()), rig());
    }

    /** 描いたモデルを載せるアイテム。 */
    public static final String MODEL_ITEM = "PAPER";

    /** 骨格に属さない描いたもの（葬列の亡者）を、描いた大きさへ戻す倍率。 */
    public static final double PROP_MODEL_SCALE = 4.0;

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
            if (piece.name().equals("頭") || piece.name().equals("編笠")) {
                part = part.weakPoint(HEAD_MULTIPLIER, Rig.Gate.ON_EXPOSURE);
            } else if (piece.name().startsWith("鈴")) {
                part = part.reducedDamage(STAFF_MULTIPLIER);
            }
            if (piece.name().equals("編笠")) {
                // 笠の広さのまま受けると、下にいる人の打撃をすべて吸ってしまう
                part = part.hitShape(Appearance.box(CLOTH, 0.5, 0.2, 0.5));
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
        return PilgrimPose.bake(rig(), "歩行", BEAT_TICKS, true, PilgrimDefinition::walking);
    }

    private static PilgrimPose walking(int tick) {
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
        // 足が最も前へ出る瞬間に、裾も前へ出る
        pose.skirt = -4.5 - 3.0 * Math.cos(2 * phase);
        pose.sleeves = -4 + 2.0 * Math.cos(phase - 1.0);
        pose.right = pose.right.plus(PilgrimPose.v(0, 0.5 * Math.cos(phase - 0.3), 0));
        pose.left = pose.left.plus(PilgrimPose.v(0, 0, -1.2 * Math.cos(phase)));
        for (int i = 0; i < pose.ringPitch.length; i++) {
            pose.ringRoll[i] = 9 * Math.sin(phase - i * 0.4);
            pose.ringPitch[i] = 13 * Math.cos(phase - i * 0.4 - 0.5);
        }
        return pose;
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

    // ------------------------------------------------------------ 鈴の身振り
    //
    // 1つの身振りは1拍ぶんで、<b>拍の頭が真ん中（10tickめ）</b>に来る。始まりと終わりは
    // 同じ構えなので、どの鈴の次にどの鈴が来てもつながる。

    private static final int HEAD = BEAT_TICKS / 2;
    /** 呼びの身振りの大きさ。返しを 1 とする。 */
    private static final double CALL_STRENGTH = 0.45;

    /** 返しの身振り。立ち止まり、杖で地面を突く瞬間が拍の頭になる。 */
    public static Animation answer(Toll toll) {
        return answer(toll, "返し " + toll.action());
    }

    private static Animation answer(Toll toll, String name) {
        return PilgrimPose.bake(rig(), name, BEAT_TICKS, true, tick -> ringing(standing(0), toll, tick, 1));
    }

    /** 呼びの身振り。歩きながら、同じ鈴を小さく鳴らす。 */
    public static Animation call(Toll toll) {
        return PilgrimPose.bake(rig(), "呼び " + toll.action(), BEAT_TICKS, true,
                tick -> ringing(walking((tick + HEAD) % BEAT_TICKS), toll, tick, CALL_STRENGTH));
    }

    /** 身振りの1tickの姿勢（世界座標、単位）。 */
    static Map<String, Skeleton.Mat4> gesture(Toll toll, int tick, boolean calling) {
        return (calling ? ringing(walking((tick + HEAD) % BEAT_TICKS), toll, tick, CALL_STRENGTH)
                : ringing(standing(0), toll, tick, 1)).solve();
    }

    /** 弱点の露わになった姿。笠が持ち上がり、天を仰いで立ち尽くす。 */
    public static Animation bared() {
        return PilgrimPose.bake(rig(), "露わ", IDLE_TICKS, true, tick -> {
            PilgrimPose pose = standing(tick);
            pose.lean = -3;
            pose.nod = -16;
            pose.hatPitch = -52;
            pose.hatRoll = 4;
            pose.right = pose.right.plus(PilgrimPose.v(-0.6, -5.5, 0.4));
            pose.left = pose.left.plus(PilgrimPose.v(1.6, 1.5, 2.4));
            for (int i = 0; i < pose.ringPitch.length; i++) {
                pose.ringPitch[i] *= 0.4;
                pose.ringRoll[i] *= 0.4;
            }
            return pose;
        });
    }

    /**
     * 鈴の身振りを足す。
     *
     * @param tick     0 から {@link #BEAT_TICKS}。{@link #HEAD} が拍の頭
     * @param strength 1 で杖が床に届く。歩きながらの呼びでは小さくする
     */
    private static PilgrimPose ringing(PilgrimPose pose, Toll toll, int tick, double strength) {
        double u = tick - HEAD;
        // 始まりと終わりで 0、まん中で 1 になる重み
        double weight = Math.pow(Math.cos(Math.PI * u / BEAT_TICKS), 2);
        double strike = u < 0 ? Math.pow(1 + u / HEAD, 3) : Math.pow(1 - u / HEAD, 1.6);
        double wind = u < 0 ? Math.sin(Math.PI * (1 + u / HEAD)) : 0;
        double after = u >= 0 ? u : u + BEAT_TICKS;
        double fade = Math.exp(-after / 5.0) * (1 - after / BEAT_TICKS);
        switch (toll) {
            case HIGH -> {
                // 高く掲げてから、鋭く突く
                lift(pose, strength * 7.5 * wind);
                plant(pose, strength * strike);
                pose.lean += strength * (4 * strike - 3 * wind);
                pose.hatPitch -= strength * 6 * wind;
                pose.skirt -= 3 * strike;
                pose.left = pose.left.plus(PilgrimPose.v(0.8 * wind, 2.2 * wind, 1.5 * strike).times(strength));
                ring(pose, strength * 34 * fade, after, 2.4);
            }
            case LOW -> {
                // 杖を立てたまま、深く頭を垂れる
                plant(pose, strength * weight);
                pose.lean += strength * 13 * weight;
                pose.nod += strength * 12 * weight;
                // 前へ傾いたぶん裾が後ろへ逃げ、脚が出てしまうので引き戻す
                pose.skirt -= 7 * weight;
                pose.left = pose.left.plus(PilgrimPose.v(-1.5, 1.5, 2.5).times(strength * weight));
                ring(pose, strength * 20 * fade, after, 1.1);
            }
            case STILL -> {
                // 突く手前で止める。鈴は傾いたまま、宙で凍る
                double hold = Math.min(1, 1.9 * weight);
                lift(pose, strength * 4.5 * hold);
                pose.right = pose.right.plus(PilgrimPose.v(0, 0, 3.0 * strength * hold));
                pose.lean += strength * 2 * hold;
                for (int i = 0; i < pose.ringPitch.length; i++) {
                    pose.ringPitch[i] = pose.ringPitch[i] * (1 - hold) + 26 * strength * hold;
                    pose.ringRoll[i] = pose.ringRoll[i] * (1 - hold) + (i % 2 == 0 ? 14 : -14) * strength * hold;
                }
            }
            case EMPTY -> {
                plant(pose, strength * 0.3 * weight);
                ring(pose, strength * 7 * fade, after, 1.8);
            }
        }
        return pose;
    }

    /** 杖で床を突く。1 で石突きが床に届く。腕だけでは届かないので、膝を緩めて腰も落とす。 */
    private static void plant(PilgrimPose pose, double amount) {
        pose.right = pose.right.plus(PilgrimPose.v(0.6, -12, -3.2).times(amount));
        pose.rise -= 2 * amount;
        pose.sleeves -= 4 * amount;
    }

    private static void lift(PilgrimPose pose, double height) {
        pose.right = pose.right.plus(PilgrimPose.v(0, height, 0));
        pose.sleeves += height * 0.6;
    }

    /** 突いた拍で跳ね、次の拍までに収まる。 */
    private static void ring(PilgrimPose pose, double swing, double after, double speed) {
        for (int i = 0; i < pose.ringPitch.length; i++) {
            double phase = after * speed - i * 0.5;
            pose.ringPitch[i] += swing * Math.sin(phase);
            pose.ringRoll[i] += 0.7 * swing * Math.cos(phase * 0.9 + i);
        }
    }
}
