package jp.mcserver.core.raid;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.BiFunction;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;

/**
 * リソースパックのモデルを生成する（`raid_model_spec.md` §8）。
 *
 * <p>形は彫刻（{@link KnightSculpture}・{@link HollowGuardSculpture}）、焼き付けは
 * {@link SculptureBaker} が持つ。ここは骨格の部位と彫刻を結び、置き場所と
 * {@code custom_model_data} の振り分け（{@code assets/minecraft/items/paper.json}）を決める。
 *
 * <p><b>種目を増やすときは {@link Species} を1つ足す。</b>
 *
 * <p>実行: {@code java -cp out jp.mcserver.core.raid.ModelPack [出力先]}
 */
public final class ModelPack {

    private ModelPack() {
    }

    /** 較正用の立方体（`raid_model_spec.md` §7）。種目を問わず共通の1個で足りる。 */
    private static final int CALIBRATION_MODEL_ID = 9000;

    /**
     * 種目1つぶんの設定。
     *
     * @param id       モデル・テクスチャの置き場所に使う名前（英数字、日本語をパスに出さない）
     * @param boss     骨格・段階の定義
     * @param names    部位名（日本語） → モデルのファイル名
     * @param sculptor 部位名と段階の番号（0から）から彫刻を引く
     * @param density  部位名から、1単位あたりの画素数を引く
     * @param size     部位名から、彫刻に対する表示の大きさを引く
     */
    private record Species(String id, RaidSpecies boss, Map<String, String> names,
                           BiFunction<String, Integer, Sculpture> sculptor,
                           ToIntFunction<String> density,
                           ToDoubleFunction<String> size) {
    }

    public static void main(String[] args) throws IOException {
        Path root = Path.of(args.length > 0 ? args[0] : "../resourcepack");
        Path items = root.resolve("assets/minecraft/items");
        Files.createDirectories(items);

        // 描いたモデル用の骨格で組む（角や穂先が独立した部位にならない）
        KnightDefinition.useAuthoredModels(true);
        HollowGuardDefinition.useAuthoredModels(true);
        MadKingDefinition.useAuthoredModels(true);
        if (args.length > 1 && args[1].equals(PilgrimDefinition.ID)) {
            // 作りかけの見た目を早く確かめるための近道。この種目だけを書き出す
            Map<Integer, String> only = new TreeMap<>();
            if (args.length < 3) {
                pilgrim(root, only);
            }
            shades(root, only);
            Files.writeString(items.resolve("paper.json"), dispatch(only), StandardCharsets.UTF_8);
            return;
        }
        if (args.length > 1 && args[1].equals(WeaverDefinition.ID)) {
            Map<Integer, String> only = new TreeMap<>();
            if (args.length < 3) {
                weaver(root, only);
            }
            sky(root, only);
            Files.writeString(items.resolve("paper.json"), dispatch(only), StandardCharsets.UTF_8);
            return;
        }
        if (args.length > 1 && args[1].equals(AttendantDefinition.ID)) {
            Map<Integer, String> only = new TreeMap<>();
            attendant(root, only);
            Files.writeString(items.resolve("paper.json"), dispatch(only), StandardCharsets.UTF_8);
            return;
        }
        PilgrimDefinition.useAuthoredModels(true);
        WeaverDefinition.useAuthoredModels(true);
        AttendantDefinition.useAuthoredModels(true);
        if (args.length > 1 && args[1].equals("attire")) {
            // 装いだけを書き出す。3つ目に個体の識別子を渡すと、その1体ぶんだけになる
            AttirePack.write(root, args.length > 2 ? args[2] : "");
            return;
        }
        List<Species> roster = List.of(
                new Species("knight", KnightDefinition.boss(), knightNames(),
                        (part, form) -> KnightSculpture.of(part, form == 1),
                        part -> SculptureBaker.DENSITY, part -> 1),
                new Species("hollow_guard", HollowGuardDefinition.boss(), hollowGuardNames(),
                        (part, form) -> HollowGuardSculpture.of(part),
                        part -> SculptureBaker.DENSITY, part -> 1),
                new Species("mad_king", MadKingDefinition.boss(), madKingNames(),
                        (part, form) -> MadKingSculpture.of(part),
                        MadKingSculpture::density, MadKingDefinition::size));

        // threshold の昇順に並べる必要があるため、ID を鍵にした木で全種目ぶん集める
        Map<Integer, String> dispatch = new TreeMap<>();
        dispatch.put(CALIBRATION_MODEL_ID, "knight/calibration");

        for (Species species : roster) {
            generate(root, species, dispatch);
        }
        phantoms(root, dispatch);
        props(root, dispatch);
        pilgrim(root, dispatch);
        shades(root, dispatch);
        weaver(root, dispatch);
        sky(root, dispatch);
        attendant(root, dispatch);
        AttirePack.write(root, "");
        // 布の裂け目は型紙を作った順番で変わる。ほかの絵を変えないよう最後に焼く
        ArenaPack.write(root, dispatch);

        Files.writeString(items.resolve("paper.json"), dispatch(dispatch),
                StandardCharsets.UTF_8);
        System.out.println();
        System.out.println("振り分け合計 " + dispatch.size() + " 件（"
                + roster.size() + " 種目 + 較正用1件）を書き出した: "
                + items.resolve("paper.json").toAbsolutePath().normalize());
        List<AtlasCheck.Sprite> sprites = AtlasCheck.sprites(root);
        AtlasCheck.Result atlas = AtlasCheck.arrange(sprites, 1, AtlasCheck.MAX_SIZE);
        System.out.println("道具の絵 " + sprites.size() + " 枚を並べた大きさ "
                + atlas.width() + "x" + atlas.height());
        List<String> problems = AtlasCheck.problems(sprites);
        if (!problems.isEmpty()) {
            throw new IllegalStateException("クライアントで消える絵がある: " + problems);
        }
    }

    /** 種目1つぶんを生成する。 */
    private static void generate(Path root, Species species, Map<Integer, String> dispatch)
            throws IOException {
        Path models = root.resolve("assets/minecraft/models/" + species.id());
        Path textures = root.resolve("assets/minecraft/textures");

        // 段階をまたいで骨格が変わらない種目（虚刃の衛士）は、同じ部位IDが全段階に出てくる。
        // そのときは段階ごとのフォルダに分けず、種目直下へまとめて書く（見た目が1つしか無いため）
        boolean multiForm = hasFormChange(species.boss());

        Set<Integer> written = new HashSet<>();
        for (int index = 0; index < species.boss().phases().size(); index++) {
            RaidSpecies.Phase phase = species.boss().phases().get(index);
            Rig rig = phase.rig().orElseThrow();
            String form = multiForm ? "p" + (index + 1) : "";
            Path directory = models.resolve(form);
            String sheet = "item/" + species.id() + "/sculpt" + (multiForm ? "_" + form : "");
            SculptureBaker baker = new SculptureBaker(sheet);
            Map<String, Vec3> stance = stance(rig, phase);
            boolean any = false;
            for (String partName : rig.partNames()) {
                Rig.Part part = rig.part(partName);
                if (part.appearance() == null || !written.add(part.modelId())) {
                    continue;
                }
                any = true;
                String file = species.names().get(partName);
                if (file == null) {
                    throw new IllegalStateException("モデル名の無い部位である: " + partName);
                }
                baker.add(directory.resolve(file + ".json"),
                        partName + " / ID " + part.modelId(),
                        species.sculptor().apply(partName, index),
                        part.appearance().modelScale() / species.size().applyAsDouble(partName),
                        stance.get(partName),
                        species.density().applyAsInt(partName));
                dispatch.put(part.modelId(),
                        species.id() + "/" + (multiForm ? form + "/" : "") + file);
            }
            if (any) {
                baker.write(textures);
            }
        }
    }

    /** 葬列の亡者。1体が1つのモデルで、送られて消えていく絵を持つ。 */
    private static void shades(Path root, Map<Integer, String> dispatch) throws IOException {
        SculptureBaker baker = new SculptureBaker("item/" + PilgrimDefinition.ID + "/shades")
                .fading(0xFFBFE8D8);
        Path models = root.resolve("assets/minecraft/models");
        Files.createDirectories(models.resolve(PilgrimDefinition.ID));
        for (Procession.Shade shade : Procession.Shade.values()) {
            String file = PilgrimDefinition.ID + "/shade_" + shade.file();
            baker.add(models.resolve(file + ".json"), "葬列の亡者 / ID " + shade.model(),
                    PilgrimShades.of(shade), PilgrimDefinition.PROP_MODEL_SCALE, Vec3.ZERO,
                    PilgrimShades.DENSITY);
            dispatch.put(shade.model(), file);
            List<Integer> fades = shade.fades();
            for (int i = 0; i < fades.size(); i++) {
                String faded = file + "_fade" + (i + 1);
                dispatch.put(fades.get(i), faded);
                Files.writeString(models.resolve(faded + ".json"),
                        "{\n  \"__comment\": \"葬列の亡者 / ID " + fades.get(i)
                                + " / 自動生成（core の ModelPack）\",\n  \"parent\": \"" + file
                                + "\",\n  \"textures\": { \"skin\": \"item/" + PilgrimDefinition.ID
                                + "/shades_fade" + (i + 1) + "\" }\n}\n", StandardCharsets.UTF_8);
            }
        }
        baker.write(root.resolve("assets/minecraft/textures"), Procession.Shade.FADES);
    }

    /** 不帰の巡礼者。見た目だけを先に作るため、段階を持たずに骨格から直接書き出す。 */
    private static void pilgrim(Path root, Map<Integer, String> dispatch) throws IOException {
        PilgrimDefinition.useAuthoredModels(true);
        Map<String, String> names = Map.ofEntries(Map.entry("胴", "torso"), Map.entry("頭", "head"),
                Map.entry("編笠", "hat"), Map.entry("右前腕", "forearm_right"),
                Map.entry("左前腕", "forearm_left"), Map.entry("右袖", "sleeve_right"),
                Map.entry("左袖", "sleeve_left"), Map.entry("右身頃", "coat_right"),
                Map.entry("左身頃", "coat_left"), Map.entry("背身頃", "coat_back"),
                Map.entry("裳", "skirt"), Map.entry("右すね", "boot_right"),
                Map.entry("左すね", "boot_left"), Map.entry("鈴杖", "staff"), Map.entry("鈴1", "bells1"),
                Map.entry("鈴2", "bells2"), Map.entry("鈴3", "bells3"), Map.entry("鈴4", "bells4"));
        Path models = root.resolve("assets/minecraft/models/" + PilgrimDefinition.ID);
        SculptureBaker baker = new SculptureBaker("item/" + PilgrimDefinition.ID + "/sculpt");
        Rig rig = PilgrimDefinition.rig();
        for (Skeleton.Placement at : Skeleton.placements(rig, PilgrimDefinition.idle(), 0)) {
            Rig.Part part = rig.part(at.part());
            if (part.appearance() == null) {
                continue;
            }
            String file = names.get(at.part());
            baker.add(models.resolve(file + ".json"), at.part() + " / ID " + part.modelId(),
                    PilgrimSculpture.of(at.part()),
                    part.appearance().modelScale() / PilgrimDefinition.size(at.part()),
                    at.rotationDeg(), PilgrimSculpture.density(at.part()));
            dispatch.put(part.modelId(), PilgrimDefinition.ID + "/" + file);
        }
        baker.write(root.resolve("assets/minecraft/textures"));
    }

    /** 綻びの織女。見た目だけを先に作るため、骨格から直接書き出す。 */
    private static void weaver(Path root, Map<Integer, String> dispatch) throws IOException {
        WeaverDefinition.useAuthoredModels(true);
        Map<String, String> names = new java.util.HashMap<>(Map.of("胴", "torso", "頭", "head", "蜘蛛の胴", "abdomen",
                "右腕", "arm_right", "右前腕", "forearm_right", "左腕", "arm_left", "左前腕", "forearm_left",
                "ドレス", "gown", "右足", "foot_right", "左足", "foot_left"));
        names.putAll(Map.of("裾右", "train_right", "裾左", "train_left", "金衣右", "gold_right",
                "金衣左", "gold_left", "金衣内", "gold_inner"));
        for (int i = 0; i < WeaverPose.LIMBS.length; i++) {
            String limb = WeaverPose.LIMBS[i].name();
            names.put(limb, "leg" + (i + 1));
            names.put(limb + "先", "leg" + (i + 1) + "_tip");
        }
        Path models = root.resolve("assets/minecraft/models/" + WeaverDefinition.ID);
        SculptureBaker baker = new SculptureBaker("item/" + WeaverDefinition.ID + "/sculpt");
        Rig rig = WeaverDefinition.rig();
        for (Skeleton.Placement at : Skeleton.placements(rig, WeaverDefinition.idle(), 0)) {
            Rig.Part part = rig.part(at.part());
            String file = names.get(at.part());
            baker.add(models.resolve(file + ".json"), at.part() + " / ID " + part.modelId(),
                    WeaverSculpture.of(at.part()),
                    part.appearance().modelScale() / WeaverDefinition.size(at.part()),
                    at.rotationDeg(), WeaverSculpture.density(at.part()));
            dispatch.put(part.modelId(), WeaverDefinition.ID + "/" + file);
        }
        baker.write(root.resolve("assets/minecraft/textures"));
    }

    /** 追憶の近衛。第一形態の体、第二形態からの体、5種の武器を、重複なく書き出す。 */
    private static void attendant(Path root, Map<Integer, String> dispatch) throws IOException {
        AttendantDefinition.useAuthoredModels(true);
        Map<String, String> names = Map.ofEntries(Map.entry("胴", "torso"), Map.entry("頭", "head"),
                Map.entry("右肩", "shoulder_right"), Map.entry("左肩", "shoulder_left"),
                Map.entry("右腕", "arm_right"), Map.entry("左腕", "arm_left"),
                Map.entry("右前腕", "forearm_right"), Map.entry("左前腕", "forearm_left"),
                Map.entry("右足", "thigh_right"), Map.entry("左足", "thigh_left"),
                Map.entry("右すね", "shin_right"), Map.entry("左すね", "shin_left"),
                Map.entry("外套", "cape"), Map.entry("外套裾", "cape_hem"));
        Path models = root.resolve("assets/minecraft/models/" + AttendantDefinition.ID);
        SculptureBaker royal = new SculptureBaker("item/" + AttendantDefinition.ID + "/royal").slim();
        SculptureBaker cloaked = new SculptureBaker("item/" + AttendantDefinition.ID + "/cloaked").slim();
        SculptureBaker arms = new SculptureBaker("item/" + AttendantDefinition.ID + "/arms").slim();
        Set<Integer> written = new HashSet<>();
        for (AttendantDefinition.Arm arm : AttendantDefinition.Arm.values()) {
            for (boolean hooded : arm == AttendantDefinition.Arm.TWIN ? new boolean[] {false, true} : new boolean[] {true}) {
                Rig rig = AttendantDefinition.rig(hooded, arm);
                for (Skeleton.Placement at : Skeleton.placements(rig, AttendantDefinition.idle(hooded, arm), 0)) {
                    Rig.Part part = rig.part(at.part());
                    if (!written.add(part.modelId())) {
                        continue;
                    }
                    boolean held = at.part().endsWith("剣");
                    String file = held ? arm.name().toLowerCase(java.util.Locale.ROOT)
                            + (at.part().equals("剣") ? "_right" : "_left")
                            : names.get(at.part()) + (part.modelId() > 7020 ? "_hooded" : "");
                    (held ? arms : hooded ? cloaked : royal).add(models.resolve(file + ".json"), at.part() + " / ID " + part.modelId(),
                            AttendantSculpture.of(at.part(), hooded, arm), part.appearance().modelScale(),
                            at.rotationDeg(), AttendantSculpture.density(at.part()));
                    dispatch.put(part.modelId(), AttendantDefinition.ID + "/" + file);
                }
            }
        }
        royal.write(root.resolve("assets/minecraft/textures"));
        cloaked.write(root.resolve("assets/minecraft/textures"));
        arms.write(root.resolve("assets/minecraft/textures"));
    }

    /** 織女が技に使う、星・月・体を覆う糸。 */
    private static void sky(Path root, Map<Integer, String> dispatch) throws IOException {
        Path models = root.resolve("assets/minecraft/models/" + WeaverDefinition.ID);
        SculptureBaker sky = new SculptureBaker("item/" + WeaverDefinition.ID + "/sky");
        for (WeaverProps.Prop prop : WeaverProps.Prop.values()) {
            sky.add(models.resolve(prop.file + ".json"), "飾り / ID " + prop.id, WeaverProps.of(prop),
                    MadKingDefinition.PROP_MODEL_SCALE, Vec3.ZERO, prop.density);
            dispatch.put(prop.id, WeaverDefinition.ID + "/" + prop.file);
        }
        sky.write(root.resolve("assets/minecraft/textures"));
    }

    /** 待機の最初の姿勢での、部位ごとの向き。陰影の補正に使う。 */
    static Map<String, Vec3> stance(Rig rig, RaidSpecies.Phase phase) {
        Map<String, Vec3> stance = new LinkedHashMap<>();
        for (Skeleton.Placement at : Skeleton.placements(rig,
                phase.behavior().idleAnimation().orElseThrow(), 0)) {
            stance.put(at.part(), at.rotationDeg());
        }
        return stance;
    }

    /** 浮遊剣。骨格に属さない独立した表示なので、別にまとめて書き出す。 */
    private static void phantoms(Path root, Map<Integer, String> dispatch) throws IOException {
        SculptureBaker baker = new SculptureBaker("item/hollow_guard/phantom");
        for (HollowGuardSculpture.Phantom kind : HollowGuardSculpture.Phantom.values()) {
            baker.add(root.resolve("assets/minecraft/models/hollow_guard/" + kind.file + ".json"),
                    "浮遊剣 / ID " + kind.id, HollowGuardSculpture.phantom(kind),
                    HollowGuardDefinition.PHANTOM_MODEL_SCALE, Vec3.ZERO);
            dispatch.put(kind.id, "hollow_guard/" + kind.file);
        }
        baker.write(root.resolve("assets/minecraft/textures"));
    }

    /** 狂王の飾り（玉座・幻の兵・矢・石）。これも骨格に属さない。 */
    private static void props(Path root, Map<Integer, String> dispatch) throws IOException {
        SculptureBaker props = new SculptureBaker("item/mad_king/props");
        SculptureBaker soldiers = new SculptureBaker("item/mad_king/soldiers");
        Path models = root.resolve("assets/minecraft/models/mad_king");
        int stages = 0;
        for (MadKingProps.Prop prop : MadKingProps.Prop.values()) {
            List<Integer> fades = MadKingProps.fades(prop);
            stages = Math.max(stages, fades.size());
            (fades.isEmpty() ? props : soldiers).add(root.resolve("assets/minecraft/models/mad_king/" + prop.file + ".json"),
                    "飾り / ID " + prop.id, MadKingProps.of(prop),
                    MadKingDefinition.PROP_MODEL_SCALE, Vec3.ZERO, prop.density);
            dispatch.put(prop.id, "mad_king/" + prop.file);
            for (int i = 0; i < fades.size(); i++) {
                String file = "mad_king/" + prop.file + "_fade" + (i + 1);
                dispatch.put(fades.get(i), file);
                Files.createDirectories(models);
                Files.writeString(root.resolve("assets/minecraft/models/" + file + ".json"),
                        "{\n  \"__comment\": \"飾り / ID " + fades.get(i)
                                + " / 自動生成（core の ModelPack）\",\n  \"parent\": \"mad_king/"
                                + prop.file + "\",\n  \"textures\": { \"skin\": \"item/mad_king/soldiers_fade"
                                + (i + 1) + "\" }\n}\n", StandardCharsets.UTF_8);
            }
        }
        Path textures = root.resolve("assets/minecraft/textures");
        props.write(textures);
        soldiers.write(textures, stages);
        circle(models, textures);
        dispatch.put(MadKingDefinition.CIRCLE_MODEL, "mad_king/circle");
    }

    /** 兵の足元の魔法陣。床に寝かせた板1枚で、上からも下からも見える。 */
    private static void circle(Path models, Path textures) throws IOException {
        javax.imageio.ImageIO.write(MadKingProps.circle(), "png",
                textures.resolve("item/mad_king/circle.png").toFile());
        String face = "{ \"uv\": [0, 0, 16, 16], \"texture\": \"#skin\" }";
        Files.writeString(models.resolve("circle.json"),
                "{\n  \"__comment\": \"飾り / ID " + MadKingDefinition.CIRCLE_MODEL
                        + " / 自動生成（core の ModelPack）\",\n"
                        + "  \"textures\": { \"skin\": \"item/mad_king/circle\", \"particle\": \"#skin\" },\n"
                        + "  \"elements\": [\n    { \"from\": [0, 8, 0], \"to\": [16, 8, 16], \"shade\": false,"
                        + " \"faces\": { \"up\": " + face + ", \"down\": " + face + " } }\n  ]\n}\n",
                StandardCharsets.UTF_8);
    }

    /**
     * 段階をまたいで骨格（部位IDの集合）が変わるか。
     *
     * <p>変わらない種目（第一形態の部位IDが後の段階にもそのまま出てくる）は、見た目が
     * 1つしか無いということなので、段階ごとのフォルダ分けをしない。
     */
    private static boolean hasFormChange(RaidSpecies boss) {
        Set<Integer> firstForm = idsOf(boss.phases().get(0).rig().orElseThrow());
        for (int i = 1; i < boss.phases().size(); i++) {
            if (!firstForm.containsAll(idsOf(boss.phases().get(i).rig().orElseThrow()))) {
                return true;
            }
        }
        return false;
    }

    private static Set<Integer> idsOf(Rig rig) {
        Set<Integer> ids = new HashSet<>();
        for (String partName : rig.partNames()) {
            Rig.Part part = rig.part(partName);
            if (part.appearance() != null) {
                ids.add(part.modelId());
            }
        }
        return ids;
    }

    // ------------------------------------------------------------------ 振り分け

    /** 1.21.4 のアイテム定義。`overrides` は削除されており、これが唯一の書き方である。 */
    private static String dispatch(Map<Integer, String> entries) {
        StringBuilder json = new StringBuilder();
        json.append("{\n");
        json.append("  \"__comment\": \"自動生成（core の ModelPack）。"
                + "手で書き換えず、生成し直すこと\",\n");
        json.append("  \"model\": {\n");
        json.append("    \"type\": \"minecraft:range_dispatch\",\n");
        json.append("    \"property\": \"minecraft:custom_model_data\",\n");
        json.append("    \"index\": 0,\n");
        json.append("    \"fallback\": { \"type\": \"minecraft:model\","
                + " \"model\": \"minecraft:item/paper\" },\n");
        json.append("    \"entries\": [\n");
        List<String> rendered = new ArrayList<>();
        entries.forEach((threshold, model) -> rendered.add(
                "      { \"threshold\": " + threshold
                        + ", \"model\": { \"type\": \"minecraft:model\", \"model\": \""
                        + model + "\" } }"));
        json.append(String.join(",\n", rendered)).append("\n");
        json.append("    ]\n");
        json.append("  }\n");
        json.append("}\n");
        return json.toString();
    }

    // ------------------------------------------------------------------ 対応表（騎士型）

    private static Map<String, String> knightNames() {
        return Map.ofEntries(
                Map.entry("胴", "torso"), Map.entry("人胴", "torso"), Map.entry("頭", "head"),
                Map.entry("右肩", "shoulder_right"), Map.entry("左肩", "shoulder_left"),
                Map.entry("右腕", "arm_right"), Map.entry("左腕", "arm_left"),
                Map.entry("右前腕", "forearm_right"), Map.entry("左前腕", "forearm_left"),
                Map.entry("右足", "leg_right"), Map.entry("左足", "leg_left"),
                Map.entry("右すね", "shin_right"), Map.entry("左すね", "shin_left"),
                Map.entry("槍", "spear"), Map.entry("外套", "cape"), Map.entry("外套裾", "cape_hem"),
                Map.entry("馬胴", "horse_body"), Map.entry("尾", "tail"),
                Map.entry("右前足", "foreleg_right"), Map.entry("左前足", "foreleg_left"),
                Map.entry("右前脛", "forecannon_right"), Map.entry("左前脛", "forecannon_left"),
                Map.entry("右後足", "hindleg_right"), Map.entry("左後足", "hindleg_left"),
                Map.entry("右後脛", "hindcannon_right"), Map.entry("左後脛", "hindcannon_left"));
    }

    // ------------------------------------------------------------------ 対応表（虚刃の衛士）

    private static Map<String, String> hollowGuardNames() {
        return Map.ofEntries(
                Map.entry("胴", "torso"), Map.entry("頭", "head"),
                Map.entry("右腕", "arm_right"), Map.entry("左腕", "arm_left"),
                Map.entry("右前腕", "forearm_right"), Map.entry("左前腕", "forearm_left"),
                Map.entry("右足", "leg_right"), Map.entry("左足", "leg_left"),
                Map.entry("右すね", "shin_right"), Map.entry("左すね", "shin_left"),
                Map.entry("剣", "sword"), Map.entry("外套", "cape"), Map.entry("外套裾", "cape_hem"),
                Map.entry("剣陣", "blade_array"));
    }

    // ------------------------------------------------------------------ 対応表（覇権の狂王）

    private static Map<String, String> madKingNames() {
        return Map.ofEntries(
                Map.entry("胴", "torso"), Map.entry("頭", "head"), Map.entry("王冠", "crown"),
                Map.entry("襟", "collar"), Map.entry("光輪", "halo"),
                Map.entry("右肩", "shoulder_right"), Map.entry("左肩", "shoulder_left"),
                Map.entry("右腕", "arm_right"), Map.entry("左腕", "arm_left"),
                Map.entry("右前腕", "forearm_right"), Map.entry("左前腕", "forearm_left"),
                Map.entry("右足", "leg_right"), Map.entry("左足", "leg_left"),
                Map.entry("右すね", "shin_right"), Map.entry("左すね", "shin_left"),
                Map.entry("王笏", "sceptre"), Map.entry("外套", "cape"),
                Map.entry("外套裾", "cape_hem"));
    }
}
