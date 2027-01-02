package jp.mcserver.core.raid;

import static jp.mcserver.core.raid.Sculpture.p;
import static jp.mcserver.core.raid.Sculpture.Finish.BAND;
import static jp.mcserver.core.raid.Sculpture.Finish.CLOTH;
import static jp.mcserver.core.raid.Sculpture.Finish.EDGE;
import static jp.mcserver.core.raid.Sculpture.Finish.EYE;
import static jp.mcserver.core.raid.Sculpture.Finish.FRAME;
import static jp.mcserver.core.raid.Sculpture.Finish.GHOST;
import static jp.mcserver.core.raid.Sculpture.Finish.GHOST_EDGE;
import static jp.mcserver.core.raid.Sculpture.Finish.GOLD;
import static jp.mcserver.core.raid.Sculpture.Finish.IVORY;
import static jp.mcserver.core.raid.Sculpture.Finish.STONE;
import static jp.mcserver.core.raid.Sculpture.Finish.VOID;

/**
 * 虚刃の衛士の彫刻（`raid_species.md` §2）。
 *
 * <p>騎士と同じ象牙色の装甲だが、<b>角張った塊で組む</b>。面取りを小さく、板を厚くして、
 * 背の低い重い体つきにしてある。腹と剣の芯には暗い紫の結晶が覗く。
 */
final class HollowGuardSculpture {

    private HollowGuardSculpture() {
    }

    /** 部位名から彫刻を引く。 */
    static Sculpture of(String part) {
        return switch (part) {
            case "胴" -> KnightSculpture.build(s -> s.scaled(0.9, 1, 0.92, () -> torso(s)));
            case "頭" -> KnightSculpture.build(s -> s.at(0, -4.8, 0, () -> s.scaled(0.86, 0.86,
                    0.86, () -> s.at(0, 4.8, 0, () -> head(s)))));
            case "左腕", "右腕" -> KnightSculpture.sided(part,
                    s -> s.scaled(0.94, 1, 0.94, () -> upperArm(s)));
            case "左前腕", "右前腕" -> KnightSculpture.sided(part,
                    s -> s.scaled(0.92, 1, 0.92, () -> forearm(s)));
            case "左足", "右足" -> KnightSculpture.sided(part,
                    s -> s.scaled(0.9, 1, 0.92, () -> thigh(s)));
            case "左すね", "右すね" -> KnightSculpture.sided(part,
                    s -> s.scaled(0.92, 1, 0.94, () -> shin(s)));
            case "剣" -> KnightSculpture.build(HollowGuardSculpture::greatsword);
            case "外套" -> KnightSculpture.build(s -> cape(s, false));
            case "外套裾" -> KnightSculpture.build(s -> cape(s, true));
            case "剣陣" -> KnightSculpture.build(HollowGuardSculpture::array);
            default -> throw new IllegalArgumentException("彫刻の無い部位である: " + part);
        };
    }

    private static Sculpture torso(Sculpture s) {
        s.chamfer(FRAME, -2.0, 5.0, -1.9, 2.0, 9.0, 1.7, 0.4);
        s.chamfer(FRAME, -6.6, 0.4, -3.2, 6.6, 6.6, 3.0, 0.8);
        s.both(() -> s.chamfer(FRAME, 5.4, 2.4, -2.2, 9.4, 7.0, 2.2, 0.6));
        // 腹。紫の結晶が露出する
        s.chamfer(VOID, -4.0, -3.0, -2.4, 4.0, 1.2, 2.9, 0.5);
        s.both(() -> {
            s.chamfer(VOID, 0.2, -2.6, 2.2, 2.4, 0.0, 3.5, 0.3);
            s.chamfer(FRAME, 3.2, -3.2, -2.0, 4.9, 1.4, 2.3, 0.4);
        });
        s.chamfer(FRAME, -4.8, -6.4, -3.0, 4.8, -2.4, 3.0, 0.6);
        s.chamfer(FRAME, -3.0, -8.4, -2.4, 3.0, -5.6, 2.4, 0.6);
        // 胸甲。中央の厚い塊と、左右の一段引いた塊
        s.hull(IVORY, p(-2.7, 7.2, 2.6), p(2.7, 7.2, 2.6), p(-2.8, 5.8, 5.2), p(2.8, 5.8, 5.2),
                p(-2.8, 2.0, 5.8), p(2.8, 2.0, 5.8), p(-2.4, 0.6, 5.0), p(2.4, 0.6, 5.0),
                p(-2.8, 7.2, 1.0), p(2.8, 7.2, 1.0), p(-2.4, 0.6, 2.4), p(2.4, 0.6, 2.4));
        s.both(() -> {
            s.hull(IVORY, p(2.5, 6.8, 2.4), p(6.2, 6.4, 1.8), p(2.6, 5.6, 4.6), p(6.4, 5.0, 3.4),
                    p(2.6, 1.6, 5.0), p(6.6, 1.8, 3.6), p(2.4, -0.4, 4.2), p(5.6, 0.2, 3.0),
                    p(6.6, 1.8, 0.4), p(6.2, 6.4, 0.4), p(5.6, 0.2, 0.4), p(2.5, 2.0, 0.4));
            s.hull(IVORY, p(4.8, 0.8, 2.8), p(6.8, 1.6, 1.6), p(6.8, 1.6, -1.6), p(4.8, 0.8, -2.6),
                    p(4.6, -1.8, 2.4), p(5.8, -1.6, 1.4), p(5.8, -1.6, -1.4), p(4.6, -1.8, -2.2));
            s.chamfer(IVORY, 2.2, 6.0, -2.4, 5.2, 8.4, 1.8, 0.5);
            s.hull(IVORY, p(0.2, 6.8, -2.6), p(5.8, 6.4, -2.4), p(0.2, 5.4, -4.6), p(5.8, 5.0, -4.0),
                    p(0.2, 1.0, -4.4), p(5.0, 1.4, -3.8), p(0.2, -0.4, -2.8), p(4.4, 0.0, -2.6));
        });
        s.chamfer(IVORY, -1.6, 6.6, 1.2, 1.6, 8.6, 3.2, 0.4);
        // 腰の垂れ。正面の厚い板、その左右、外へ開く板、長い帯
        s.at(0, -5.4, 3.6, -5, 0, 0, () -> s.plate(IVORY, -0.8, 1.7, 0.6,
                -2.4, -2.9, 2.4, -2.9, 2.7, -1.6, 2.5, 3.0, -2.5, 3.0, -2.7, -1.6));
        s.both(() -> {
            s.at(4.5, -4.2, 3.2, -7, 22, 5, () -> s.plate(IVORY, -0.8, 1.3, 0.5,
                    -1.8, -1.9, 1.8, -1.9, 1.9, 1.9, -1.9, 1.9));
            s.at(6.2, -4.6, 0, 0, 90, 20, () -> s.plate(IVORY, -0.7, 1.3, 0.6,
                    -2.4, -2.6, 2.4, -2.6, 2.6, 2.2, -2.6, 2.2));
            s.at(3.9, -7.9, 3.4, -10, 20, 8, () -> s.plate(IVORY, -0.5, 1.0, 0.45,
                    -1.0, -3.0, 1.0, -3.0, 1.2, 2.8, -1.2, 2.8));
            s.at(6.7, -7.9, 1.2, -4, 66, 20, () -> s.plate(IVORY, -0.5, 1.0, 0.45,
                    -1.2, -2.6, 1.2, -2.6, 1.4, 2.2, -1.4, 2.2));
            s.at(2.4, -7.2, -3.1, 8, 180, 0, () -> s.plate(IVORY, -0.4, 1.0, 0.5,
                    -2.0, -4.4, 2.0, -4.4, 2.2, 3.0, -2.2, 3.0));
        });
        return s;
    }

    private static Sculpture head(Sculpture s) {
        s.chamfer(FRAME, -3.0, -4.6, -2.9, 3.0, 2.6, 2.7, 0.6);
        s.hull(FRAME, p(-2.4, 1.0, 2.4), p(2.4, 1.0, 2.4), p(-2.2, 0.6, 3.5), p(2.2, 0.6, 3.5),
                p(-1.8, -3.0, 3.7), p(1.8, -3.0, 3.7), p(-1.2, -4.4, 3.0), p(1.2, -4.4, 3.0),
                p(-2.4, -3.0, 1.8), p(2.4, -3.0, 1.8), p(-1.4, -4.4, 1.0), p(1.4, -4.4, 1.0));
        s.both(() -> {
            // 目。中央で繋がる太い帯
            s.hull(EYE, p(0, -0.1, 3.75), p(2.3, 0.55, 3.55), p(2.3, -0.35, 3.55), p(0, -0.75, 3.75),
                    p(0, -0.1, 3.0), p(2.3, 0.55, 3.0), p(2.3, -0.35, 3.0), p(0, -0.75, 3.0));
            s.hull(VOID, p(0.1, -1.4, 3.95), p(0.9, -1.4, 3.9), p(0.8, -3.4, 3.9), p(0.1, -3.6, 3.95),
                    p(0.1, -1.4, 3.0), p(0.9, -1.4, 3.0), p(0.8, -3.4, 3.0), p(0.1, -3.6, 3.0));
            // 眉庇と頬
            s.hull(IVORY, p(0, 0.5, 4.5), p(0, 2.6, 4.5), p(0, 0.5, 2.8), p(0, 2.8, 2.8),
                    p(3.1, 1.0, 3.9), p(3.1, 2.8, 3.7), p(3.9, 1.2, 1.6), p(3.9, 2.8, 1.6),
                    p(3.0, 1.0, 1.6), p(3.0, 2.8, 1.6));
            s.hull(IVORY, p(2.7, 1.4, 3.3), p(4.0, 1.4, 1.8), p(4.0, 1.4, -2.0), p(2.8, 1.4, -2.0),
                    p(2.1, -2.0, 4.0), p(3.9, -2.0, 2.4), p(3.9, -2.4, -1.6), p(2.8, -2.4, -1.6),
                    p(2.0, -3.6, 3.8), p(3.4, -3.6, 2.2), p(2.2, -3.6, 1.6), p(3.0, 1.4, 1.2));
            // 角の台座は横へ、角は真上へ
            s.chamfer(FRAME, 3.4, -0.6, -1.6, 4.6, 1.6, 1.2, 0.3);
            s.chamfer(IVORY, 3.5, 0.8, -1.9, 5.7, 3.4, 1.5, 0.45);
            s.hull(IVORY, p(5.0, 1.4, -1.4), p(5.0, 1.4, 1.2), p(5.0, 3.4, -1.4), p(5.0, 3.4, 1.2),
                    p(7.4, 3.4, -1.3), p(7.4, 3.4, 1.1), p(7.2, 5.2, -1.2), p(7.2, 5.2, 1.0),
                    p(5.4, 5.0, -1.2), p(5.4, 5.0, 1.0));
            s.cone(IVORY, 6, p(6.3, 4.8, -0.1), 1.25, p(6.7, 14.6, -0.7), 0);
        });
        s.hull(IVORY, p(-3.7, 2.2, 2.8), p(3.7, 2.2, 2.8), p(-3.7, 2.0, -3.4), p(3.7, 2.0, -3.4),
                p(-3.5, 4.0, 2.8), p(3.5, 4.0, 2.8), p(-3.5, 4.0, -3.2), p(3.5, 4.0, -3.2),
                p(-2.4, 5.2, 1.8), p(2.4, 5.2, 1.8), p(-2.4, 5.2, -2.4), p(2.4, 5.2, -2.4));
        s.chamfer(IVORY, -3.4, -2.8, -4.2, 3.4, 2.8, -2.6, 0.6);
        // 頭頂の角張った飾り。正面へ張り出す
        s.hull(IVORY, p(-1.2, 1.6, 5.1), p(1.2, 1.6, 5.1), p(-1.2, 5.2, 4.7), p(1.2, 5.2, 4.7),
                p(-1.2, 7.4, 2.8), p(1.2, 7.4, 2.8), p(-1.2, 7.4, -0.6), p(1.2, 7.4, -0.6),
                p(-1.2, 4.6, -2.6), p(1.2, 4.6, -2.6), p(-1.2, 1.6, 2.6), p(1.2, 1.6, 2.6));
        return s;
    }

    private static Sculpture upperArm(Sculpture s) {
        // 肩当ては腕に付ける（肩を独立した部位にしていないため）
        s.chamfer(FRAME, -2.4, -2.6, -2.5, 2.8, 2.2, 2.5, 0.6);
        // 肩当て。腕を開いて構えたときに水平になるよう、あらかじめ起こしておく
        s.at(0, 0, 0, 0, 0, -22, () -> s.scaled(0.90, 0.92, 0.94, () -> {
            s.hull(IVORY, p(-3.6, 0.6, 3.8), p(-3.6, 0.6, -3.8), p(4.6, -0.8, 4.0),
                    p(4.6, -0.8, -4.0), p(-3.4, 3.8, 3.2), p(-3.4, 3.8, -3.2), p(3.6, 4.0, 3.2),
                    p(3.6, 4.0, -3.2), p(-2.0, -0.4, 4.0), p(-2.0, -0.4, -4.0), p(4.9, 1.0, 3.6),
                    p(4.9, 1.0, -3.6));
            s.at(3.2, -1.6, 0, 0, 0, 6, () -> s.chamfer(IVORY, -1.5, -2.0, -3.5, 1.5, 0.9, 3.5,
                    0.5));
            s.at(-0.6, -1.0, 3.4, 6, 0, 0, () -> s.plate(IVORY, -0.6, 0.8, 0.4,
                    -1.9, -1.5, 1.9, -1.8, 2.1, 1.2, -2.0, 1.2));
            s.cone(IVORY, 4, p(0.6, 3.4, -0.2), 1.9, p(0.9, 8.6, -0.4), 0);
        }));
        s.chamfer(FRAME, -2.0, -7.2, -2.0, 2.2, -1.8, 2.0, 0.5);
        s.chamfer(FRAME, -2.4, -9.4, -2.2, 2.4, -6.4, 2.2, 0.5);
        s.at(0.4, -4.8, 1.9, 0, 10, 4, () -> s.plate(IVORY, -0.4, 1.4, 0.5,
                -2.0, -1.8, 2.0, -1.8, 2.1, 1.8, -2.1, 1.8));
        s.at(2.1, -5.0, -0.4, 0, 90, 6, () -> s.plate(IVORY, -0.2, 1.3, 0.5,
                -1.9, -1.9, 1.9, -1.9, 2.0, 1.8, -2.0, 1.8));
        return s;
    }

    private static Sculpture forearm(Sculpture s) {
        s.chamfer(FRAME, -1.9, -1.8, -1.9, 1.9, 1.4, 1.9, 0.5);
        s.chamfer(FRAME, -1.8, -5.4, -1.8, 1.8, -1.4, 1.8, 0.4);
        s.at(0.2, -2.4, 1.6, 3, 4, 0, () -> s.plate(IVORY, -0.6, 1.7, 0.6,
                -2.7, -2.3, 2.7, -2.3, 2.5, 2.4, -2.5, 2.4));
        s.at(1.7, -2.2, -0.2, 0, 90, 5, () -> s.plate(IVORY, -0.4, 1.7, 0.6,
                -2.5, -2.6, 2.5, -2.6, 2.4, 3.0, -2.4, 3.0));
        s.at(0, -2.4, -1.6, 0, 180, 0, () -> s.plate(IVORY, -0.4, 1.3, 0.5,
                -2.2, -2.0, 2.2, -2.0, 2.0, 2.2, -2.0, 2.2));
        s.at(-1.7, -2.0, 0, 0, -90, 0, () -> s.plate(IVORY, -0.3, 1.1, 0.5,
                -2.0, -1.6, 2.0, -1.6, 1.8, 1.8, -1.8, 1.8));
        s.chamfer(BAND, -2.0, -5.4, -2.0, 2.0, -4.6, 2.0, 0.3);
        s.chamfer(FRAME, -1.8, -8.8, -2.3, 2.6, -5.4, 2.3, 0.6);
        for (int i = 0; i < 4; i++) {
            double z = -2.35 + i * 1.2;
            s.chamfer(FRAME, -2.7, -8.0, z, -1.2, -6.2, z + 1.05, 0.3);
            s.chamfer(FRAME, -2.9, -9.8, z, -1.2, -7.8, z + 1.05, 0.35);
            s.chamfer(FRAME, -1.6, -10.3, z, 1.6, -9.0, z + 1.05, 0.35);
        }
        s.at(1.6, -8.4, 1.6, 0, 0, 20, () -> s.chamfer(FRAME, -0.8, -1.6, -0.6, 0.8, 1.2, 1.0, 0.3));
        return s;
    }

    private static Sculpture thigh(Sculpture s) {
        s.chamfer(FRAME, -2.4, -3.6, -2.5, 2.6, 2.2, 2.5, 0.6);
        s.chamfer(FRAME, -2.0, -8.8, -2.1, 2.2, -3.0, 2.0, 0.5);
        s.chamfer(FRAME, -1.4, -6.4, 1.4, 1.4, -4.6, 2.7, 0.4);
        s.at(1.0, -2.6, 2.2, 5, 16, 5, () -> s.plate(IVORY, -0.5, 1.5, 0.6,
                -2.1, -2.0, 2.1, -2.3, 2.3, 2.4, -2.3, 2.4));
        s.at(2.5, -3.2, -0.8, 0, 96, 10, () -> s.plate(IVORY, -0.4, 1.3, 0.5,
                -2.0, -2.4, 2.0, -2.4, 2.1, 2.6, -2.1, 2.6));
        s.at(0.2, -7.4, 1.8, 3, -4, 0, () -> s.plate(IVORY, -0.4, 1.5, 0.5,
                -2.2, -1.1, 2.2, -1.1, 2.3, 1.2, -2.3, 1.2));
        s.at(2.1, -7.0, -0.4, 0, 90, 0, () -> s.plate(IVORY, -0.2, 1.2, 0.5,
                -1.8, -1.3, 1.8, -1.3, 1.8, 1.2, -1.8, 1.2));
        s.at(0, -4.4, -2.2, 0, 180, 0, () -> s.plate(IVORY, -0.3, 1.1, 0.5,
                -1.9, -2.6, 1.9, -2.6, 2.1, 2.4, -2.1, 2.4));
        return s;
    }

    private static Sculpture shin(Sculpture s) {
        s.chamfer(FRAME, -2.0, -1.6, -2.1, 2.0, 1.4, 1.9, 0.5);
        s.chamfer(FRAME, -1.8, -6.4, -1.9, 1.8, -1.0, 1.8, 0.4);
        // すね当て。外側の板を一段高くし、下を絞って足首に骨格を覗かせる
        s.at(0, -2.7, 1.7, -3, 0, 0, () -> s.plate(IVORY, -0.4, 1.5, 0.55,
                -2.3, -1.3, 2.3, -1.3, 2.0, 1.4, -2.0, 1.4));
        s.both(() -> s.at(1.9, -2.6, -0.2, 0, 90, 4, () -> s.plate(IVORY, -0.3, 1.2, 0.5,
                -2.1, -2.0, 2.1, -2.0, 1.9, 1.8, -1.9, 1.8)));
        s.at(0, -2.8, -1.8, 0, 180, 0, () -> s.plate(IVORY, -0.3, 1.1, 0.5,
                -1.8, -1.8, 1.8, -1.8, 1.8, 1.8, -1.8, 1.8));
        // 足。甲から裾広がりに落ちる
        s.taper(IVORY, -8.0, -2.6, 2.6, 0.6, 5.6, -5.2, -1.9, 1.9, 0.6, 3.4);
        s.both(() -> s.taper(IVORY, -8.0, 1.6, 4.1, -2.6, 2.8, -5.0, 1.4, 2.9, -1.9, 1.9));
        s.taper(FRAME, -8.0, -2.4, 2.4, -3.6, 1.0, -5.4, -2.0, 2.0, -2.6, 1.0);
        s.taper(STONE, -8.0, -3.0, 3.0, 0.4, 6.0, -7.2, -2.9, 2.9, 0.4, 5.5);
        return s;
    }

    /**
     * 大剣。手元（原点）から −Y へ伸びる。刃の広い面は ±Z を向く。
     *
     * <p>象牙の縁が先端へ近づくにつれて光に置き換わり、刃の芯には暗い結晶が覗く。
     */
    private static Sculpture greatsword(Sculpture s) {
        s.chamfer(FRAME, -1.0, -3.4, -1.0, 1.0, 5.0, 1.0, 0.35);
        s.chamfer(BAND, -1.3, 4.6, -1.3, 1.3, 6.8, 1.3, 0.4);
        // 鍔
        s.chamfer(IVORY, -2.6, -6.4, -2.0, 2.6, -3.2, 2.0, 0.5);
        s.both(() -> {
            s.chamfer(IVORY, 2.2, -7.2, -1.6, 6.0, -4.0, 1.6, 0.5);
            s.chamfer(IVORY, 4.6, -9.6, -1.4, 6.6, -6.4, 1.4, 0.45);
        });
        // 芯
        s.box(VOID, -3.4, -41.0, -0.6, 3.4, -6.0, 0.6);
        // 縁。段々に刻み、先の3割は光る
        for (int i = 0; i < 9; i++) {
            double y1 = -6.6 - i * 3.9;
            double y0 = y1 - 4.0;
            double out = 5.1 - (i % 3 == 1 ? 0.45 : 0) - (i % 3 == 2 ? 0.2 : 0);
            double in = 2.7 + (i % 2 == 0 ? 0 : 0.5);
            Sculpture.Finish finish = i < 6 ? IVORY : EDGE;
            s.both(() -> s.hull(finish, p(in, y0, 1.15), p(in, y1, 1.15), p(in, y0, -1.15),
                    p(in, y1, -1.15), p(out - 0.9, y0, 0.95), p(out - 0.9, y1, 0.95),
                    p(out - 0.9, y0, -0.95), p(out - 0.9, y1, -0.95), p(out, y0, 0.25),
                    p(out, y1, 0.25), p(out, y0, -0.25), p(out, y1, -0.25)));
        }
        // 切っ先。段を付けて絞る
        double[][] steps = {{-41.7, -43.6, 4.3}, {-43.6, -45.4, 3.1}, {-45.4, -46.8, 1.9}};
        for (double[] step : steps) {
            s.box(EDGE, -step[2], step[1], -0.8, step[2], step[0], 0.8);
        }
        s.box(EDGE, -3.6, -41.8, -0.9, 3.6, -38.6, 0.9);
        s.hull(EDGE, p(-1.4, -46.8, 0.7), p(1.4, -46.8, 0.7), p(-1.4, -46.8, -0.7),
                p(1.4, -46.8, -0.7), p(0, -49.4, 0));
        return s;
    }

    /** 破れた外套。腰から下で一気に左右へ広がり、地面を這う。 */
    private static Sculpture cape(Sculpture s, boolean hem) {
        return hem
                ? KnightSculpture.fan(s, true, 0, 10, 50, new double[] {
                        25, 29, 21, 25, 18, 20, 15, 17, 15, 19, 18, 24, 22, 30, 26})
                : KnightSculpture.fan(s, false, 9.92, 14, 17, new double[7]);
    }

    // ------------------------------------------------------------------ 浮遊剣

    /**
     * 浮遊剣の種類。技の中で見分けられるよう、輪郭を変えてある。
     *
     * @param id    モデル識別子
     * @param file  モデルのファイル名
     */
    enum Phantom {
        /** 幅広の長剣。降り注ぐ刃。 */
        BROAD(3101, "blade_broad"),
        /** 細身の剣。空間斬撃。 */
        SLIM(3102, "blade_slim"),
        /** 段の付いた大剣。串刺し。 */
        GREAT(3103, "blade_great"),
        /** 鍔が反る剣。 */
        HOOKED(3104, "blade_hooked"),
        /** 短く太い剣。 */
        SHORT(3105, "blade_short"),
        /** 金の斧。盾を割る。 */
        AXE(3106, "blade_axe");

        final int id;
        final String file;

        Phantom(int id, String file) {
            this.id = id;
            this.file = file;
        }
    }

    /**
     * 浮遊剣1本。切っ先を −Y へ向け、<b>全長 48 単位</b>で中心を原点に置く。
     * 縮尺の分母を 3 にして描くため、表示の倍率がそのまま全長（ブロック）になる。
     */
    static Sculpture phantom(Phantom kind) {
        Sculpture s = new Sculpture();
        switch (kind) {
            case BROAD -> blade(s, 4.2, 30, 7.2, false);
            case SLIM -> blade(s, 2.7, 32, 5.4, false);
            case GREAT -> blade(s, 5.4, 32, 8.4, false);
            case HOOKED -> blade(s, 3.6, 30, 7.8, true);
            case SHORT -> blade(s, 5.0, 26, 7.0, true);
            case AXE -> axe(s);
            default -> throw new IllegalStateException("未知の剣: " + kind);
        }
        return s;
    }

    /**
     * @param half   刃の半分の幅
     * @param length 刃の長さ（切っ先を除く）
     * @param guard  鍔の半分の幅
     * @param hook   鍔の先を刃の側へ折るか
     */
    private static void blade(Sculpture s, double half, double length, double guard,
                              boolean hook) {
        double point = Math.max(5.2, half * 1.7);
        double root = -24 + point + length;
        double edge = half * 0.34;
        // 芯と縁。縁は長さの違う塊を継いで、画素が欠けたように見せる
        s.box(GHOST, -(half - edge), -24 + point, -0.7, half - edge, root, 0.7);
        int pieces = 5;
        for (int i = 0; i < pieces; i++) {
            double y0 = -24 + point + length * i / pieces;
            double y1 = -24 + point + length * (i + 1) / pieces;
            double out = half + (i % 2 == 0 ? 0.35 : 0);
            s.both(() -> s.box(GHOST_EDGE, half - edge, y0, -1.0, out, y1, 1.0));
        }
        // 切っ先。段を一つ挟んで、一点へ尖らせる
        s.box(GHOST_EDGE, -half * 0.88, -24 + point * 0.74, -0.95, half * 0.88, -24 + point, 0.95);
        s.hull(GHOST_EDGE, p(-half * 0.7, -24 + point * 0.74, 0.85), p(half * 0.7, -24 + point * 0.74, 0.85),
                p(-half * 0.7, -24 + point * 0.74, -0.85), p(half * 0.7, -24 + point * 0.74, -0.85),
                p(0, -24, 0.3), p(0, -24, -0.3));
        // 鍔・柄・柄頭
        s.box(GHOST_EDGE, -guard, root, -1.5, guard, root + 2.6, 1.5);
        s.both(() -> {
            s.box(GHOST_EDGE, guard - 1.4, root + 2.6, -1.3, guard + 0.6, root + 3.8, 1.3);
            if (hook) {
                s.box(GHOST_EDGE, guard - 1.2, root - 3.0, -1.3, guard + 0.8, root, 1.3);
            }
        });
        double end = root + 2.6;
        s.box(GHOST, -1.0, end, -0.9, 1.0, 21.4, 0.9);
        s.box(GHOST_EDGE, -1.5, (end + 21.4) / 2 - 0.8, -1.2, 1.5, (end + 21.4) / 2 + 0.8, 1.2);
        s.box(GHOST_EDGE, -1.9, 20.6, -1.4, 1.9, 24, 1.4);
    }

    private static void axe(Sculpture s) {
        s.box(GHOST, -1.0, -22, -0.9, 1.0, 24, 0.9);
        s.box(GOLD, -1.6, 21.4, -1.3, 1.6, 24, 1.3);
        s.box(GOLD, -1.8, -21, -1.4, 1.8, -6, 1.4);
        s.box(GHOST, 1.8, -19, -0.9, 6.4, -8, 0.9);
        s.box(GOLD, 6.4, -22, -1.0, 9.0, -5, 1.0);
        s.box(GOLD, 9.0, -20, -0.8, 10.8, -7, 0.8);
        s.box(GHOST, -5.0, -16, -0.9, -1.8, -11, 0.9);
        s.box(GOLD, -7.0, -17.6, -0.9, -5.0, -9.4, 0.9);
    }

    /**
     * 剣陣。周囲に浮かぶ剣の群れを1つにまとめたもの。
     *
     * <p>手が届く範囲（足元から2ブロック）には切っ先を下ろさない。戦っている相手の視界を塞がないため。
     */
    private static Sculpture array(Sculpture s) {
        // 方角（正面0度、左が正）・距離・切っ先の高さ・全長（いずれもブロック）・傾き
        double[][] swords = {
                {44, 3.7, 2.4, 3.0, -9}, {-50, 3.7, 2.6, 2.5, 10}, {-104, 3.9, 2.1, 1.9, 7},
                {118, 3.9, 2.0, 1.7, -6}, {150, 3.6, 2.9, 2.1, -4}, {-146, 3.6, 2.3, 1.9, 5},
                {180, 4.2, 3.2, 1.6, 2}, {92, 5.0, 2.4, 1.6, -5}, {-90, 5.2, 1.9, 1.6, 6},
                {164, 5.4, 3.8, 1.3, -6}, {-162, 5.4, 3.9, 1.3, 4}};
        Phantom[] kinds = {Phantom.GREAT, Phantom.BROAD, Phantom.HOOKED, Phantom.SLIM};
        for (int i = 0; i < swords.length; i++) {
            double[] at = swords[i];
            double angle = Math.toRadians(at[0]);
            double x = Math.sin(angle) * at[1] * 16;
            double z = Math.cos(angle) * at[1] * 16;
            double y = (at[2] + at[3] / 2 - 1.45) * 16;
            double size = at[3] * 16 / 48;
            Sculpture one = phantom(kinds[i % kinds.length]);
            double turn = at[0] * 0.35;
            s.at(x, y, z, 0, turn, at[4], () -> {
                for (Sculpture.Solid solid : one.solids()) {
                    java.util.Map<String, double[]> points = new java.util.LinkedHashMap<>();
                    for (Sculpture.Face face : solid.faces()) {
                        for (double[] c : face.corners()) {
                            points.put(java.util.Arrays.toString(c), Sculpture.scale(c, size));
                        }
                    }
                    s.hull(solid.finish(), points.values().toArray(double[][]::new));
                }
            });
        }
        return s;
    }
}
