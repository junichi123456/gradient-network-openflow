package jp.mcserver.core.raid;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;
import jp.mcserver.core.arena.FighterType;

/**
 * 闘技場で使う、面を減らしたモデルを書き出す（{@link ArenaFigure#light}）。
 *
 * <p>形の書き方はレイドと同じで、{@link Sculpture#afar} が間引く。レイドのモデルには触らない。
 * 絵の細かさも落とす。道具の絵を1枚に並べた大きさが倍の段へ上がると、軽くした分より
 * ビデオメモリの負担のほうが大きくなる（{@link AtlasCheck}）。
 */
public final class ArenaPack {

    private ArenaPack() {
    }

    private static final String FOLDER = "arena";

    /**
     * 1人ぶんの作り方。
     *
     * @param cell マスの大きさの目安（彫刻の単位）
     * @param size 部位の、彫刻に対する表示の大きさ
     */
    private record Look(String file, double cell, Function<String, Sculpture> of,
                        ToIntFunction<String> density, ToDoubleFunction<String> size,
                        Supplier<Map<String, Vec3>> stance) {
    }

    private static Look look(int chr) {
        return switch (chr) {
            case 0 -> new Look("lance", 3, part -> KnightSculpture.of(part, false),
                    part -> SculptureBaker.DENSITY, part -> 1, () -> stance(KnightDefinition.boss(), 0));
            case 1 -> new Look("sword", 3, HollowGuardSculpture::of,
                    part -> SculptureBaker.DENSITY, part -> 1, () -> stance(HollowGuardDefinition.boss(), 0));
            case 2 -> new Look("pilgrim", 3.2, PilgrimSculpture::of, PilgrimSculpture::density,
                    PilgrimDefinition::size, () -> stance(PilgrimDefinition.rig(), PilgrimDefinition.idle()));
            case 3 -> new Look("king", 3.7, MadKingSculpture::of, MadKingSculpture::density,
                    MadKingDefinition::size, () -> stance(MadKingDefinition.boss(), 0));
            case 4 -> new Look("centaur", 3, part -> KnightSculpture.of(part, true),
                    part -> SculptureBaker.DENSITY, part -> 1, () -> stance(KnightDefinition.boss(), 1));
            case 5 -> new Look("weaver", 3.5, WeaverSculpture::of, WeaverSculpture::density,
                    WeaverDefinition::size, () -> stance(WeaverDefinition.rig(), WeaverDefinition.idle()));
            case 6 -> new Look("attendant", 3, ArenaPack::attendant,
                    part -> AttendantSculpture.density(carved(part)), part -> 1, ArenaPack::attendantStance);
            default -> throw new IllegalArgumentException("知らないキャラ: " + chr);
        };
    }

    /** 近衛の武器は5種あり、闘技場では名前を分けてある。彫刻での部位の名前に戻す。 */
    private static String carved(String part) {
        return ArenaAttendant.armOf(part) == null ? part : part.endsWith("左") ? DuelRig.SECOND : "剣";
    }

    private static Sculpture attendant(String part) {
        FighterType.Arm arm = ArenaAttendant.armOf(part);
        return AttendantSculpture.of(carved(part), false,
                arm == null ? AttendantDefinition.Arm.TWIN : ArenaAttendant.source(arm));
    }

    private static Map<String, Vec3> attendantStance() {
        Map<String, Vec3> stance = new java.util.HashMap<>();
        for (FighterType.Arm arm : FighterType.Arm.values()) {
            AttendantDefinition.Arm source = ArenaAttendant.source(arm);
            Map<String, Vec3> held = stance(AttendantDefinition.rig(false, source),
                    AttendantDefinition.idle(false, source));
            held.forEach(stance::putIfAbsent);
            stance.put(ArenaAttendant.held(arm, false), held.get("剣"));
            if (arm.paired) {
                stance.put(ArenaAttendant.held(arm, true), held.get(DuelRig.SECOND));
            }
        }
        return stance;
    }

    private static Map<String, Vec3> stance(RaidSpecies boss, int form) {
        RaidSpecies.Phase phase = boss.phases().get(form);
        return ModelPack.stance(phase.rig().orElseThrow(), phase);
    }

    private static Map<String, Vec3> stance(Rig rig, Animation idle) {
        Map<String, Vec3> stance = new java.util.HashMap<>();
        Skeleton.placements(rig, idle, 0).forEach(at -> stance.put(at.part(), at.rotationDeg()));
        return stance;
    }

    /** 部位ごとの、マスの大きさ。 */
    private static double cell(Look look, String part) {
        if (part.startsWith("金衣")) {
            return 0;   // 裂けた布は、間引くと途切れる
        }
        // 顔と手、細かい飾りの付いた武器は、同じ大きさのマスでは形が残らないので細かくする
        double fine = part.equals("頭") || part.endsWith("前腕") || part.equals("光輪") ? 0.8
                : part.equals("王笏") || part.startsWith("鈴") ? 0.5 : 1;
        return look.cell * fine / look.size.applyAsDouble(part);
    }

    /** 絵の細かさ。元の4割にし、どの部位も粗すぎないようにする。 */
    private static int thin(int density) {
        return Math.max(5, Math.ceilDiv(density * 2, 5));
    }

    static void write(Path root, Map<Integer, String> dispatch) throws IOException {
        for (int chr = 0; chr < FighterType.ALL.length; chr++) {
            write(root, dispatch, chr);
        }
        props(root, dispatch);
    }

    static void write(Path root, Map<Integer, String> dispatch, int chr) throws IOException {
        Look look = look(chr);
        ArenaFigure figure = ArenaFigure.of(chr);
        Map<String, Vec3> stance = look.stance.get();
        SculptureBaker baker = new SculptureBaker("item/" + FOLDER + "/" + look.file)
                // 横1024で足すと、まとめた絵が倍に広がる。近衛は余っている縦長の隙間へ入る幅にする
                .narrow(chr == FighterType.ATTENDANT ? 768 : 1024);
        for (ArenaFigure.Piece piece : figure.pieces()) {
            if (ArenaFigure.PROPS.contains(piece.model())) {
                continue;   // 玉座は飾りの側で作る
            }
            String part = piece.name();
            add(root, dispatch, baker, piece.model(), part,
                    Sculpture.afar(cell(look, part), () -> look.of.apply(part)),
                    figure.modelScale(part) / look.size.applyAsDouble(part),
                    stance.get(part), thin(look.density.applyAsInt(part)));
        }
        baker.write(root.resolve("assets/minecraft/textures"));
    }

    private static void add(Path root, Map<Integer, String> dispatch, SculptureBaker baker, int model,
                            String name, Sculpture shape, double scale, Vec3 rotation, int density) {
        int id = ArenaFigure.light(model);
        String file = FOLDER + "/" + model;
        baker.add(root.resolve("assets/minecraft/models/" + file + ".json"),
                "闘技場の" + name + " / ID " + id, shape, scale, rotation, density);
        dispatch.put(id, file);
    }

    /** 兵・亡者・玉座・星・月など、技で出る物。同時に何体も並ぶので、体より粗くする。 */
    static void props(Path root, Map<Integer, String> dispatch) throws IOException {
        SculptureBaker baker = new SculptureBaker("item/" + FOLDER + "/props").narrow();
        List<Integer> used = ArenaFigure.PROPS;
        Arrays.stream(MadKingProps.Prop.values()).filter(prop -> used.contains(prop.id))
                .forEach(prop -> add(root, dispatch, baker, prop.id, prop.file,
                        Sculpture.afar(4, () -> MadKingProps.of(prop)),
                        MadKingDefinition.PROP_MODEL_SCALE, Vec3.ZERO, 5));
        Arrays.stream(WeaverProps.Prop.values()).filter(prop -> used.contains(prop.id))
                .forEach(prop -> add(root, dispatch, baker, prop.id, prop.file,
                        Sculpture.afar(4, () -> WeaverProps.of(prop)),
                        MadKingDefinition.PROP_MODEL_SCALE, Vec3.ZERO, 4));
        for (Procession.Shade shade : ArenaFigure.SHADES) {
            add(root, dispatch, baker, shade.model(), "亡者", Sculpture.afar(4.5, () -> PilgrimShades.of(shade)),
                    PilgrimDefinition.PROP_MODEL_SCALE, Vec3.ZERO, 5);
        }
        baker.write(root.resolve("assets/minecraft/textures"));
    }

    /** 1人に使える面の数（狂王は玉座を含む）。レイドの体は最大でおよそ2万枚ある。 */
    private static final int FACE_LIMIT = 7_000;
    private static final int PROP_LIMIT = 600;

    /** 書き出してあるパックを調べる。 */
    public static void check(java.util.function.BiConsumer<String, Boolean> check) {
        Path pack = java.nio.file.Files.isDirectory(Path.of("../resourcepack"))
                ? Path.of("../resourcepack") : Path.of("resourcepack");
        try {
            String dispatch = java.nio.file.Files.readString(
                    pack.resolve("assets/minecraft/items/paper.json"));
            for (int chr = 0; chr < FighterType.ALL.length; chr++) {
                int faces = 0;
                boolean listed = true;
                for (ArenaFigure.Piece piece : ArenaFigure.of(chr).pieces()) {
                    faces += faces(pack, piece.model());
                    listed &= listed(dispatch, piece.model());
                }
                String who = "闘技場の" + FighterType.ALL[chr].name;
                check.accept(who + "の面は " + FACE_LIMIT + " 枚まで（" + faces + "）",
                        faces > 500 && faces <= FACE_LIMIT);
                check.accept(who + "の部位には、すべて面を減らしたモデルがある", listed);
            }
            for (int prop : ArenaFigure.PROPS) {
                int faces = faces(pack, prop);
                check.accept("闘技場の飾り " + prop + " の面は " + PROP_LIMIT + " 枚まで（" + faces + "）",
                        faces > 0 && faces <= PROP_LIMIT && listed(dispatch, prop));
            }
            AtlasCheck.Result atlas = AtlasCheck.arrange(AtlasCheck.sprites(pack), 1, AtlasCheck.MAX_SIZE);
            check.accept("道具の絵をまとめても 8192 四方に収まる（" + atlas.width() + "x"
                    + atlas.height() + "）", atlas.width() <= 8192 && atlas.height() <= 8192);
        } catch (IOException e) {
            check.accept("闘技場のモデルが読める（" + e + "）", false);
        }
    }

    private static int faces(Path pack, int model) throws IOException {
        return java.nio.file.Files.readString(pack.resolve("assets/minecraft/models/" + FOLDER + "/"
                + model + ".json")).split("\"uv\"", -1).length - 1;
    }

    private static boolean listed(String dispatch, int model) {
        int id = ArenaFigure.light(model);
        return id != model && dispatch.contains("\"threshold\": " + id + ",");
    }
}
