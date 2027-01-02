package jp.mcserver.core.raid;

import static jp.mcserver.core.raid.AttireBaker.Channel.DYE;
import static jp.mcserver.core.raid.AttireBaker.Channel.OWN;
import static jp.mcserver.core.raid.AttireBaker.Channel.PLATE;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.imageio.ImageIO;
import jp.mcserver.core.raid.AttireBaker.Band;
import jp.mcserver.core.raid.AttireBaker.Placed;
import jp.mcserver.core.raid.AttireBaker.Solid;
import jp.mcserver.core.raid.AttireBaker.Tone;
import jp.mcserver.core.raid.Sculpture.Finish;

/**
 * 装い（{@link Attire}）のリソースパックを書き出す。{@link ModelPack} から呼ばれる。
 *
 * <p>バニラの絵は含めない。品の絵は、バニラのモデルの名前を指して印を重ねる。
 */
final class AttirePack {

    private AttirePack() {
    }

    public static void main(String[] args) throws IOException {
        write(Path.of(args[0]), args.length > 1 ? args[1] : "");
    }

    /** @param only この識別子の装いだけを書き出す。空ならすべて */
    static void write(Path root, String only) throws IOException {
        // 立ち姿は描いたモデル用の骨格から取る。前の工程の設定に左右されないよう、ここで揃える
        KnightDefinition.useAuthoredModels(true);
        HollowGuardDefinition.useAuthoredModels(true);
        MadKingDefinition.useAuthoredModels(true);
        PilgrimDefinition.useAuthoredModels(true);
        WeaverDefinition.useAuthoredModels(true);
        AttendantDefinition.useAuthoredModels(true);
        for (Attire attire : Attire.values()) {
            if (!only.isEmpty() && !only.equals(attire.id())) {
                continue;
            }
            AttireBaker baker = switch (attire) {
                case KNIGHT -> knight();
                case HOLLOW_GUARD -> guard();
                case MAD_KING -> king();
                case PILGRIM -> pilgrim();
                case WEAVER -> weaver();
                case ATTENDANT -> attendant();
            };
            baker.write(root);
            BardingPack.of(attire).write(root);
            describe(root.resolve("assets/raid"), attire);
        }
    }

    // ------------------------------------------------------------------ 体の箱

    /** 胴と右腕（左腕は同じ絵を裏返して使う）。 */
    private static void chest(AttireBaker baker, double[] fill, Band[] body, Band[] arm) {
        chest(baker, filled(fill, body), filled(fill, arm));
    }

    private static void chest(AttireBaker baker, Band[] body, Band[] arm) {
        baker.wrap("humanoid", 16, 16, 8, 12, 4, body);
        baker.wrap("humanoid", 40, 16, 4, 12, 4, arm);
    }

    /** 腰と右脚は脚の絵へ、足元は靴の絵へ入れる。 */
    private static void lower(AttireBaker baker, double[] fill, Band[] waist, Band[] leg, Band[] boot) {
        lower(baker, filled(fill, waist), filled(fill, leg), filled(fill, boot));
    }

    private static void lower(AttireBaker baker, Band[] waist, Band[] leg, Band[] boot) {
        baker.wrap("humanoid_leggings", 16, 16, 8, 12, 4, waist);
        baker.wrap("humanoid_leggings", 0, 16, 4, 12, 4, leg);
        baker.wrap("humanoid", 0, 16, 4, 12, 4, boot);
    }

    private static Band band(double from, double to, List<Placed> parts, double x, double top,
                             double bottom, double z, double halfX, double halfZ) {
        return new Band(from, to, parts, new Vec3(x, top, z), new Vec3(x, bottom, z), halfX, halfZ, null);
    }

    /** 装甲の隙間の奥の色。 */
    private static final double[] JOINT = {38, 36, 43, 255, 0, 0, 1};
    /** 布の影と、裏地の影。明るさの基準を持たない素材の番号を使う。 */
    private static final double[] SHADE = {60, 60, 60, 255, 1, 5000, 0.36};
    private static final double[] LINING = {60, 60, 60, 255, 2, 5001, 0.62};

    /** 隙間を埋める色を決めた写し方。 */
    private static Band filled(double[] fill, Band band) {
        return new Band(band.from(), band.to(), band.parts(), band.top(), band.bottom(),
                band.halfX(), band.halfZ(), fill);
    }

    private static Band[] filled(double[] fill, Band[] bands) {
        return java.util.Arrays.stream(bands).map(band -> filled(fill, band)).toArray(Band[]::new);
    }

    private static Placed plain(Sculpture shape) {
        return new Placed(shape, Vec3.ZERO, Vec3.ZERO, 1);
    }

    private static Placed at(Sculpture shape, double x, double y, double z) {
        return new Placed(shape, new Vec3(x, y, z), Vec3.ZERO, 1);
    }

    /**
     * 兜の鉢。個体の頭は前しか作り込んでいないので、横・後ろ・上をここで塞ぐ。
     * 長さは体の画素で書き、{@code k} で割って個体の単位へ合わせる。
     */
    private static Placed bowl(double k, Finish plate) {
        Sculpture shape = KnightSculpture.build(s -> {
            s.box(Finish.FRAME, -4.62, -4.3, -4.62, 4.62, 4.62, 4.62);
            // 左右と後ろの板。間の溝から暗い骨格がのぞく
            s.both(() -> {
                s.hull(plate, p(3.2, 5.0, 4.3), p(5.2, 4.6, 2.4), p(5.2, -3.4, 2.4), p(3.4, -4.2, 4.3),
                        p(3.5, 4.4, 5.1), p(5.1, 4.2, 4.0), p(5.1, -3.0, 4.0), p(3.7, -3.8, 5.1));
                s.hull(plate, p(4.5, 5.0, 2.6), p(4.5, 0.4, 3.2), p(4.5, 0.4, -4.4), p(4.5, 5.0, -4.4),
                        p(5.2, 4.2, 2.2), p(5.4, 0.8, 2.8), p(5.4, 0.8, -4.4), p(5.2, 4.2, -4.4));
                s.hull(plate, p(4.4, -0.2, 1.6), p(4.4, -3.6, 0.6), p(4.4, -3.6, -4.4), p(4.4, -0.2, -4.4),
                        p(5.2, -0.6, 1.2), p(5.0, -3.3, 0.3), p(5.0, -3.3, -4.4), p(5.2, -0.6, -4.4));
                s.hull(plate, p(0.7, 5.0, -4.3), p(5.2, 4.2, -4.3), p(5.4, 0.8, -4.3), p(0.7, 0.4, -4.3),
                        p(0.9, 4.6, -5.4), p(4.6, 3.8, -5.1), p(4.8, 1.0, -5.1), p(0.9, 0.8, -5.4));
                s.hull(plate, p(0.7, -0.2, -4.3), p(5.2, -0.4, -4.3), p(5.0, -3.4, -4.3), p(0.7, -4.6, -4.3),
                        p(0.9, -0.5, -5.2), p(4.6, -0.7, -5.0), p(4.4, -3.1, -5.0), p(0.9, -4.1, -5.6));
            });
            // 頭頂の板と、前から後ろへ通る稜
            s.hull(plate, p(-4.7, 4.5, -4.6), p(4.7, 4.5, -4.6), p(4.7, 4.5, 3.6), p(-4.7, 4.5, 3.6),
                    p(-3.6, 5.7, -3.6), p(3.6, 5.7, -3.6), p(3.6, 5.7, 2.6), p(-3.6, 5.7, 2.6));
            s.hull(plate, p(-0.9, 5.5, 3.0), p(0.9, 5.5, 3.0), p(0.9, 5.5, -4.4), p(-0.9, 5.5, -4.4),
                    p(-0.5, 7.0, 2.0), p(0.5, 7.0, 2.0), p(0.5, 6.6, -4.6), p(-0.5, 6.6, -4.6),
                    p(0.6, 0.9, -5.9), p(-0.6, 0.9, -5.9), p(0.7, 0.9, -4.6), p(-0.7, 0.9, -4.6));
        });
        return new Placed(shape, Vec3.ZERO, Vec3.ZERO, 1 / k);
    }

    private static double[] p(double x, double y, double z) {
        return Sculpture.p(x, y, z);
    }

    private static boolean gold(double[] c) {
        return c[0] > 62 && c[0] > c[2] * 1.32 && c[1] > c[2] * 1.05;
    }

    private static final Tone NONE = new Tone(OWN, 0);

    /** 個体の素材ごとの塗り分け。防具と馬鎧で同じものを使う。 */
    static AttireBaker.Palette palette(Attire attire) {
        return switch (attire) {
            case KNIGHT, HOLLOW_GUARD -> (finish, color) -> ivory(finish);
            case MAD_KING -> (finish, color) -> switch (finish) {
                case OBSIDIAN, CUIRASS, STEEL -> gold(color) ? new Tone(DYE, 1) : new Tone(PLATE, 0.62);
                case BRONZE -> new Tone(PLATE, 1);
                case SHROUD, TATTER -> gold(color) ? new Tone(PLATE, 1) : new Tone(DYE, 0.8);
                case AURUM, AMETHYST -> new Tone(DYE, 1);
                case FRAME -> new Tone(OWN, 1);
                default -> NONE;
            };
            case PILGRIM -> (finish, color) -> switch (finish) {
                case ROBE, SILK -> gold(color) ? new Tone(DYE, 1) : new Tone(PLATE, 0.52);
                case BROCADE -> color[0] > 60 && color[0] > color[2] * 1.25
                        ? new Tone(DYE, 0.95) : new Tone(PLATE, 0.45);
                case WICKER -> gold(color) ? new Tone(DYE, 1) : new Tone(PLATE, 0.60);
                case JADE, GEM -> new Tone(DYE, 0.9);
                case GILT, BRASS -> new Tone(PLATE, 1);
                case LEATHER -> new Tone(PLATE, 0.55);
                case STAVE -> new Tone(OWN, 1);
                default -> NONE;
            };
            case ATTENDANT -> (finish, color) -> switch (finish) {
                case PLATED, ENGRAVED, IRONED, BLADE -> new Tone(PLATE, 1);
                case MAIL -> new Tone(PLATE, 0.55);
                case LAMELLAR, MANTLE, PALL -> new Tone(PLATE, 0.50);
                case PLAIT, SASH, EYE -> new Tone(DYE, 1);
                case LATTEN, CHASED, GLOOM, FRAME -> new Tone(OWN, 1);
                default -> NONE;
            };
            case WEAVER -> (finish, color) -> switch (finish) {
                case COURT -> new Tone(PLATE, 0.50);
                case CHITIN -> new Tone(PLATE, 0.52);
                case LACQUER -> new Tone(PLATE, 0.50);
                case THREAD -> new Tone(PLATE, 1);
                case CRIMSON, PETAL, RUBY -> new Tone(DYE, 0.92);
                case VIOLET -> new Tone(DYE, 0.6);
                case GAUZE -> new Tone(DYE, 1);
                case PEARL -> new Tone(OWN, 1);
                // 肌のところは、体に沿う下地で覆う（着ている人の服や肌を透かさない）
                case FLESH -> new Tone(PLATE, 0.40);
                default -> NONE;
            };
        };
    }

    // ------------------------------------------------------------------ 反骨裂きの騎士・虚刃の衛士

    private static Tone ivory(Finish finish) {
        return switch (finish) {
            case IVORY -> new Tone(PLATE, 1);
            case STONE -> new Tone(PLATE, 0.7);
            case BAND -> new Tone(PLATE, 0.6);
            case CLOTH -> new Tone(DYE, 0.85);
            case VOID, GHOST -> new Tone(DYE, 0.8);
            case EYE, EDGE, GHOST_EDGE -> new Tone(DYE, 1);
            default -> new Tone(OWN, 1);
        };
    }

    private static AttireBaker knight() {
        AttireBaker baker = new AttireBaker(Attire.KNIGHT.id(), palette(Attire.KNIGHT));
        double k = 1.32;
        baker.add(new Solid("helm", List.of(
                new Placed(KnightSculpture.of("頭", false), new Vec3(0, 0.1, 1.2), Vec3.ZERO, 1),
                bowl(k, Finish.IVORY)), Vec3.ZERO, k, true, 4));
        baker.add(new Solid("shoulders", List.of(
                at(KnightSculpture.of("左肩", false), 8.6, 9.2, 0),
                at(KnightSculpture.of("右肩", false), -8.6, 9.2, 0)),
                new Vec3(0, 9.6, 0), 0.68, false, 3));
        baker.add(new Solid("cape", List.of(
                plain(KnightSculpture.of("外套", false)),
                at(KnightSculpture.of("外套裾", false), 0, -12.8, 0)),
                Vec3.ZERO, 0.42, false, 3));
        body(baker, KnightSculpture.of("胴", false), 9.6, -10.6, 6.0, 4.2,
                KnightSculpture.of("右腕", false), 1.6, -9.0, KnightSculpture.of("右前腕", false),
                KnightSculpture.of("右足", false), 1.4, -9.0, KnightSculpture.of("右すね", false));
        return baker;
    }

    private static AttireBaker guard() {
        AttireBaker baker = new AttireBaker(Attire.HOLLOW_GUARD.id(), palette(Attire.HOLLOW_GUARD));
        double k = 1.30;
        baker.add(new Solid("helm", List.of(
                new Placed(HollowGuardSculpture.of("頭"), new Vec3(0, 0, 1.1), Vec3.ZERO, 1),
                bowl(k, Finish.IVORY)), Vec3.ZERO, k, true, 4));
        for (var kind : HollowGuardSculpture.Phantom.values()) {
            String name = "blade_" + kind.name().toLowerCase(Locale.ROOT);
            if (Attire.HOLLOW_GUARD.ornaments().stream().anyMatch(o -> o.model().equals(name))) {
                baker.add(new Solid(name, List.of(plain(HollowGuardSculpture.phantom(kind))),
                        Vec3.ZERO, 0.46, false, 3));
            }
        }
        body(baker, HollowGuardSculpture.of("胴"), 8.6, -9.0, 7.0, 4.2,
                HollowGuardSculpture.of("右腕"), 3.0, -9.0, HollowGuardSculpture.of("右前腕"),
                HollowGuardSculpture.of("右足"), 1.0, -8.6, HollowGuardSculpture.of("右すね"));
        return baker;
    }

    /** 装甲の個体に共通の、胴・腕・脚の写し方。 */
    private static void body(AttireBaker baker, Sculpture torso, double top, double bottom,
                             double halfX, double halfZ, Sculpture arm, double armTop,
                             double armBottom, Sculpture forearm, Sculpture thigh, double legTop,
                             double legBottom, Sculpture shin) {
        List<Placed> t = List.of(plain(torso));
        List<Placed> a = List.of(plain(arm));
        List<Placed> f = List.of(plain(forearm));
        List<Placed> l = List.of(plain(thigh));
        List<Placed> s = List.of(plain(shin));
        Band trunk = band(0, 12, t, 0, top, bottom, 0.3, halfX, halfZ);
        chest(baker, JOINT, new Band[] {trunk}, new Band[] {
                band(0, 5.5, a, -0.3, armTop, armBottom, 0, 2.5, 2.6),
                band(5.5, 12, f, -0.2, 1.0, -9.4, 0.1, 2.6, 2.7)});
        double belt = top + (bottom - top) * 7.5 / 12;
        lower(baker, JOINT, new Band[] {band(7.5, 12, t, 0, belt, bottom, 0.3, halfX, halfZ)},
                new Band[] {band(0, 6, l, -0.3, legTop, legBottom, 0.3, 3.0, 3.2),
                        band(6, 12, s, 0, -0.2, -7.6, 0.9, 3.0, 3.6)},
                new Band[] {band(6.5, 12, s, 0, -1.4, -9.2, 0.8, 3.4, 4.2)});
    }

    // ------------------------------------------------------------------ 覇権の狂王

    private static AttireBaker king() {
        AttireBaker baker = new AttireBaker(Attire.MAD_KING.id(), palette(Attire.MAD_KING));
        baker.add(new Solid("helm", List.of(plain(MadKingSculpture.of("王冠"))),
                new Vec3(0, -3.6, 0), 1.24, true, 5));
        double k = 0.72;
        baker.add(new Solid("shoulders", List.of(
                new Placed(MadKingSculpture.of("左肩"), new Vec3(8.4, 6.2, 0), Vec3.ZERO, 0.96),
                new Placed(MadKingSculpture.of("右肩"), new Vec3(-8.4, 6.2, 0), Vec3.ZERO, 0.96),
                // 立ち襟は、顔の横より前を描かない。前まで回すと、着ている本人の視界をふさぐ
                new Placed(MadKingSculpture.of("襟"), new Vec3(0, 6.4, -3.0), Vec3.ZERO, 1.34,
                        face -> face.corners().stream().allMatch(c -> c[2] < 1.6))),
                new Vec3(0, 8.4, 0), k, false, 3, 0.55));
        baker.add(new Solid("halo", List.of(plain(MadKingSculpture.of("光輪"))),
                Vec3.ZERO, 0.80, false, 3, 0.18));
        baker.add(new Solid("cape", List.of(plain(MadKingSculpture.of("外套")),
                at(MadKingSculpture.of("外套裾"), 0, -18.7, 0)),
                new Vec3(0, 0, 2.0), 0.42, false, 3));
        List<Placed> torso = List.of(plain(MadKingSculpture.of("胴")));
        List<Placed> arm = List.of(plain(MadKingSculpture.of("右腕")));
        List<Placed> forearm = List.of(plain(MadKingSculpture.of("右前腕")));
        List<Placed> thigh = List.of(plain(MadKingSculpture.of("右足")));
        List<Placed> shin = List.of(plain(MadKingSculpture.of("右すね")));
        chest(baker, JOINT, new Band[] {band(0, 12, torso, 0, 8.0, -8.6, 0.2, 5.0, 3.8)}, new Band[] {
                band(0, 5.5, arm, 0, -1.8, -9.4, 0, 2.2, 2.2),
                band(5.5, 12, forearm, -0.1, 0.6, -8.6, 0, 2.3, 2.4)});
        lower(baker, JOINT, new Band[] {band(7.5, 12, torso, 0, -3.4, -9.4, 0.2, 5.0, 3.8)},
                new Band[] {band(0, 6, thigh, 0, -1.8, -13.6, 0.1, 2.6, 2.8),
                        band(6, 12, shin, 0, 2.5, -11.0, 0.6, 2.6, 3.0)},
                new Band[] {band(6.5, 12, shin, 0, -2.0, -12.5, 0.8, 2.7, 3.4)});
        return baker;
    }

    // ------------------------------------------------------------------ 不帰の巡礼者

    private static AttireBaker pilgrim() {
        AttireBaker baker = new AttireBaker(Attire.PILGRIM.id(), palette(Attire.PILGRIM));
        baker.add(new Solid("helm", List.of(plain(PilgrimSculpture.of("編笠"))),
                new Vec3(0, -0.9, 0), 1.45, true, 4));
        List<Placed> staff = new ArrayList<>(List.of(plain(PilgrimSculpture.of("鈴杖"))));
        // 鈴は、遠目の形だけを残して作り直す。杖は傾けて負うが、鈴は下へ垂れる
        staff.add(new Placed(chimes(5, 2.6, 1.0), new Vec3(0, 7.0, 0), new Vec3(0, 0, -30), 1));
        staff.add(new Placed(chimes(6, 3.6, 1.15), new Vec3(0, 14.5, 0), new Vec3(0, 0, -30), 1));
        baker.add(new Solid("staff", staff, new Vec3(0, 0, 0), 0.62, false, 3));
        Map<String, Skeleton.Placement> stance = stance(PilgrimDefinition.boss());
        List<Placed> robe = new ArrayList<>();
        for (String part : List.of("胴", "右身頃", "左身頃", "背身頃", "裳")) {
            robe.add(standing(PilgrimSculpture.of(part), stance.get(part)));
        }
        List<Placed> sleeve = List.of(standing(PilgrimSculpture.of("右袖"), stance.get("右袖")));
        List<Placed> boot = List.of(plain(PilgrimSculpture.of("右すね")));
        chest(baker, SHADE, new Band[] {band(0, 12, robe, 0, 40.6, 25.0, 0.2, 6.2, 4.6)},
                new Band[] {band(0, 12, sleeve, -8.4, 39.0, 18.0, 1.4, 3.6, 4.4)});
        lower(baker, SHADE, new Band[] {band(7.5, 12, robe, 0, 30.0, 25.0, 0.2, 6.2, 4.6)},
                new Band[] {band(0, 12, robe, -3.6, 26.0, 3.0, 0.4, 4.4, 6.0)},
                new Band[] {band(6.5, 12, boot, 0, -6.0, -13.7, 1.0, 1.7, 2.6)});
        return baker;
    }

    /** 輪に吊った、面の少ない鈴の束。 */
    private static Sculpture chimes(int count, double radius, double size) {
        return KnightSculpture.build(s -> {
            s.at(0, 0, 0, () -> s.hull(Finish.GILT, ring(6, radius + 0.3, 0.45, ring(6, radius + 0.3, -0.45))));
            for (int i = 0; i < count; i++) {
                double angle = i * 360.0 / count;
                s.at(0, 0, 0, 0, angle, 0, () -> s.at(radius, -0.3, 0, () -> {
                    s.hull(Finish.BRASS, ring(6, 0.75 * size, -0.6, ring(6, 1.05 * size, -2.6 * size)));
                    s.hull(Finish.BRASS, ring(6, 1.05 * size, -2.6 * size, ring(6, 1.6 * size, -3.6 * size)));
                }));
            }
        });
    }

    /** 水平な正多角形の頂点に、{@code more} の頂点を足す。 */
    private static double[][] ring(int sides, double radius, double y, double[]... more) {
        double[][] points = java.util.Arrays.copyOf(more, more.length + sides);
        for (int i = 0; i < sides; i++) {
            double a = Math.toRadians(i * 360.0 / sides);
            points[more.length + i] = p(Math.cos(a) * radius, y, Math.sin(a) * radius);
        }
        return points;
    }

    // ------------------------------------------------------------------ 綻びの織女

    private static AttireBaker weaver() {
        AttireBaker baker = new AttireBaker(Attire.WEAVER.id(), palette(Attire.WEAVER));
        baker.add(new Solid("helm", List.of(new Placed(WeaverSculpture.of("頭"), Vec3.ZERO,
                Vec3.ZERO, 1, face -> switch (face.finish()) {
                    case CHITIN, CRIMSON, LACQUER, THREAD, VIOLET, RUBY, PETAL, PEARL ->
                            face.corners().stream().allMatch(c -> c[1] > 2.2);
                    default -> false;
                })), new Vec3(0, 0.6, -0.9), 1.16, true, 5, 0.14));
        Map<String, Skeleton.Placement> stance = new HashMap<>();
        for (var placement : Skeleton.placements(WeaverDefinition.rig(), WeaverDefinition.idle(), 0)) {
            stance.put(placement.part(), placement);
        }
        double k = 0.47;
        List<Placed> right = new ArrayList<>();
        List<Placed> left = new ArrayList<>();
        for (int i = 0; i < WeaverPose.LIMBS.length; i++) {
            String limb = WeaverPose.LIMBS[i].name();
            for (String part : List.of(limb, limb + "先")) {
                (i % 2 == 0 ? right : left).add(standing(WeaverSculpture.of(part), stance.get(part)));
            }
        }
        Vec3 hip = new Vec3(0, 38, -6.5);
        baker.add(new Solid("legs_right", right, hip, k, false, 3, 0.05));
        baker.add(new Solid("legs_left", left, hip, k, false, 3, 0.05));
        List<Placed> robe = new ArrayList<>();
        for (String part : List.of("蜘蛛の胴", "金衣右", "金衣左", "金衣内")) {
            robe.add(standing(WeaverSculpture.of(part), stance.get(part)));
        }
        baker.add(new Solid("robe", robe, new Vec3(0, 41.4, -7.5), k, false, 3));

        List<Placed> gown = List.of(standing(WeaverSculpture.of("胴"), stance.get("胴")),
                standing(WeaverSculpture.of("ドレス"), stance.get("ドレス")));
        List<Placed> arm = List.of(plain(WeaverSculpture.of("右腕")));
        List<Placed> hem = List.of(gown.get(1), standing(WeaverSculpture.of("右足"), stance.get("右足")));
        chest(baker, filled(LINING, new Band[] {band(0, 12, gown, 0, 51.6, 31.5, 0.3, 4.9, 3.6)}),
                filled(SHADE, new Band[] {band(0, 12, arm, 0.6, 1.0, -21.0, -0.6, 2.8, 3.2)}));
        lower(baker, LINING, new Band[] {band(7.5, 12, gown, 0, 38.0, 31.0, 0.3, 4.9, 3.6)},
                new Band[] {band(0, 12, gown, -2.6, 32.0, 4.0, 0.6, 3.2, 4.4)},
                new Band[] {band(6.5, 12, hem, -2.6, 17.0, 0.6, 0.6, 3.2, 4.4)});
        return baker;
    }

    // ------------------------------------------------------------------ 追憶の近衛

    private static AttireBaker attendant() {
        AttireBaker baker = new AttireBaker(Attire.ATTENDANT.id(), palette(Attire.ATTENDANT));
        double k = 1.46;
        baker.add(new Solid("helm", List.of(new Placed(royal("頭"), new Vec3(0, -0.2, 0.9), Vec3.ZERO, 1),
                bowl(k, Finish.PLATED)), Vec3.ZERO, k, true, 4));
        baker.add(new Solid("shoulders", List.of(at(royal("左肩"), 7.5, 6.4, 0), at(royal("右肩"), -7.5, 6.4, 0)),
                new Vec3(0, 8.0, 0), 0.80, false, 3, 0.20));
        double length = AttendantDefinition.WAIST_CLOAK * 16;
        baker.add(new Solid("cape", List.of(plain(royal("外套")), at(royal("外套裾"), 0, -length, 0)),
                Vec3.ZERO, 0.66, false, 3, 0.20));
        List<Placed> torso = List.of(plain(royal("胴")));
        List<Placed> arm = List.of(plain(royal("右腕")));
        List<Placed> forearm = List.of(plain(royal("右前腕")));
        List<Placed> thigh = List.of(plain(royal("右足")));
        List<Placed> shin = List.of(plain(royal("右すね")));
        chest(baker, JOINT, new Band[] {band(0, 12, torso, 0, 8.2, -9.2, 0.1, 4.7, 3.1)}, new Band[] {
                band(0, 5.5, arm, 0, -0.6, -8.4, 0, 1.8, 1.9),
                band(5.5, 12, forearm, 0, 0.8, -8.8, 0.1, 1.9, 2.0)});
        lower(baker, JOINT, new Band[] {band(7.5, 12, torso, 0, -2.7, -9.2, 0.1, 4.7, 3.1)},
                new Band[] {band(0, 6, thigh, 0, -0.8, -11.4, 0.2, 2.2, 2.3),
                        band(6, 12, shin, 0, 0.6, -9.0, 0.5, 2.1, 2.5)},
                new Band[] {band(6.5, 12, shin, 0, -1.4, -10.6, 0.7, 2.3, 2.9)});
        return baker;
    }

    /** 第一形態（王宮の鎧）の部位。 */
    private static Sculpture royal(String part) {
        return AttendantSculpture.of(part, false, AttendantDefinition.Arm.TWIN);
    }

    private static Map<String, Skeleton.Placement> stance(RaidSpecies boss) {
        var phase = boss.phases().get(0);
        Map<String, Skeleton.Placement> found = new HashMap<>();
        for (var placement : Skeleton.placements(phase.rig().orElseThrow(),
                phase.behavior().idleAnimation().orElseThrow(), 0)) {
            found.put(placement.part(), placement);
        }
        return found;
    }

    /** 個体の立ち姿のままに置く。 */
    private static Placed standing(Sculpture shape, Skeleton.Placement placement) {
        return new Placed(shape, placement.translation().times(16), placement.rotationDeg(), 1);
    }

    // ------------------------------------------------------------------ 品の説明書き

    private static void describe(Path base, Attire attire) throws IOException {
        for (Attire.Plate plate : Attire.Plate.values()) {
            if (plate.makes(Attire.Piece.CHEST)) {
                String own = "{ \"texture\": \"raid:" + attire.asset(plate) + "\" }";
                String dye = "{ \"texture\": \"raid:" + attire.id() + "_dye\", \"dyeable\": { \"color_when_undyed\": "
                        + (0xFF000000 | Attire.PLAIN) + " } }";
                text(base.resolve("equipment/" + attire.asset(plate) + ".json"),
                        "{ \"layers\": {\n  \"humanoid\": [" + own + ", " + dye + "],\n  \"humanoid_leggings\": ["
                                + own + ", " + dye + "]\n} }\n");
            }
            if (plate.makes(Attire.Piece.BODY)) {
                String asset = attire.asset(plate, Attire.Piece.BODY);
                text(base.resolve("equipment/" + asset + ".json"), "{ \"layers\": {\n  \"horse_body\": [{ \"texture\": \"raid:"
                        + asset + "\" }, { \"texture\": \"raid:" + attire.id() + "_horse_dye\", \"dyeable\": { \"color_when_undyed\": "
                        + (0xFF000000 | Attire.PLAIN) + " } }]\n} }\n");
            }
            for (Attire.Piece piece : Attire.Piece.values()) {
                if (plate.makes(piece)) {
                    text(base.resolve("items/" + attire.itemModel(plate, piece) + ".json"),
                            "{ \"model\": " + item(attire, plate, piece) + " }\n");
                }
            }
        }
        for (Attire.Ornament ornament : attire.ornaments()) {
            text(base.resolve("items/" + attire.ornamentModel(ornament) + ".json"),
                    "{ \"model\": " + solid(attire.id(), ornament.model()) + " }\n");
        }
        text(base.resolve("items/attire/" + attire.id() + "_horse/plates.json"),
                "{ \"model\": " + solid(attire.id() + "_horse", "plates") + " }\n");
        text(base.resolve("items/" + attire.templateModel() + ".json"), "{ \"model\": "
                + marked("{ \"type\": \"minecraft:model\", \"model\": \"raid:attire/template\" }",
                attire, "{ \"type\": \"minecraft:constant\", \"value\": " + 0xFFD25A + " }") + " }\n");
        text(base.resolve("models/attire/" + attire.id() + "/mark.json"),
                "{ \"parent\": \"minecraft:item/generated\", \"textures\": { \"layer0\": \"raid:item/attire/"
                        + attire.id() + "_mark\" } }\n");
        text(base.resolve("models/attire/horse_armor.json"),
                "{ \"parent\": \"minecraft:item/generated\", \"textures\": { \"layer0\": \"raid:item/attire/horse_armor\" } }\n");
        text(base.resolve("models/attire/template.json"),
                "{ \"parent\": \"minecraft:item/generated\", \"textures\": { \"layer0\": \"raid:item/attire/template\" } }\n");
        mark(base.resolve("textures/item/attire/" + attire.id() + "_mark.png"), MARKS.get(attire));
    }

    private static final String DYED = "{ \"type\": \"minecraft:dye\", \"default\": " + Attire.PLAIN + " }";

    /** 立体。色の番号は 0 が染料、1 が素材である。 */
    private static String solid(String id, String model) {
        return "{ \"type\": \"minecraft:model\", \"model\": \"raid:attire/" + id + "/" + model
                + "\", \"tints\": [" + DYED
                + ", { \"type\": \"minecraft:custom_model_data\", \"index\": 0, \"default\": 16777215 }] }";
    }

    private static String item(Attire attire, Attire.Plate plate, Attire.Piece piece) {
        String tint = plate == Attire.Plate.LEATHER
                ? ", \"tints\": [{ \"type\": \"minecraft:constant\", \"value\": " + plate.tint() + " }]" : "";
        String icon = marked("{ \"type\": \"minecraft:model\", \"model\": \"minecraft:item/" + plate.prefix()
                + "_" + piece.suffix() + "\"" + tint + " }", attire, DYED);
        if (piece == Attire.Piece.BODY) {
            // 馬鎧の絵は、渡された1枚をそのまま使う（素材にも個体にもよらない）
            return "{ \"type\": \"minecraft:model\", \"model\": \"raid:attire/horse_armor\" }";
        }
        return piece != Attire.Piece.HEAD ? icon
                : "{ \"type\": \"minecraft:select\", \"property\": \"minecraft:display_context\", \"cases\": [\n"
                + "  { \"when\": \"head\", \"model\": " + solid(attire.id(), "helm") + " }],\n  \"fallback\": " + icon + " }";
    }

    /** バニラの品の絵に、個体の印を重ねる。 */
    private static String marked(String icon, Attire attire, String tint) {
        return "{ \"type\": \"minecraft:composite\", \"models\": [" + icon
                + ",\n  { \"type\": \"minecraft:model\", \"model\": \"raid:attire/" + attire.id()
                + "/mark\", \"tints\": [" + tint + "] }] }";
    }

    private static void text(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, text, StandardCharsets.UTF_8);
    }

    /** 品の右下に入れる印。 */
    private static final Map<Attire, String[]> MARKS = Map.of(
            Attire.KNIGHT, new String[] {"#.....#", "##...##", ".#####.", ".#.#.#.", ".#####.", "..###..", "...#..."},
            Attire.HOLLOW_GUARD, new String[] {"...#...", "..###..", "..###..", "..###..", ".#####.", "...#...", "...#..."},
            Attire.MAD_KING, new String[] {".......", "#..#..#", "##.#.##", "#######", "#.###.#", "#######", "......."},
            Attire.PILGRIM, new String[] {"...#...", "..###..", ".#####.", "#######", "..#.#..", "..###..", "......."},
            Attire.WEAVER, new String[] {"#.....#", ".#.#.#.", "..###..", "#######", "..###..", ".#.#.#.", "#.....#"},
            Attire.ATTENDANT, new String[] {"#.....#", "##...##", ".#.#.#.", "..###..", "..###..", ".#...#.", "#.....#"});

    private static void mark(Path file, String[] rows) throws IOException {
        BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        boolean[][] on = new boolean[16][16];
        for (int y = 0; y < rows.length; y++) {
            for (int x = 0; x < rows[y].length(); x++) {
                on[y + 8][x + 8] = rows[y].charAt(x) == '#';
            }
        }
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                boolean near = false;
                for (int i = -1; i <= 1; i++) {
                    for (int j = -1; j <= 1; j++) {
                        near |= y + i >= 0 && y + i < 16 && x + j >= 0 && x + j < 16 && on[y + i][x + j];
                    }
                }
                if (near) {
                    image.setRGB(x, y, on[y][x] ? 0xFFFFFFFF : 0xFF141018);
                }
            }
        }
        Files.createDirectories(file.getParent());
        ImageIO.write(image, "png", file.toFile());
    }
}
