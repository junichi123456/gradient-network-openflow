package jp.mcserver.core.raid;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.function.BiConsumer;

/** 鍛治型の外装（§12.4）の検証。 */
public final class AttireTests {

    private AttireTests() {
    }

    public static void run(BiConsumer<String, Boolean> t) {
        names(t);
        ornaments(t);
        body(t);
        pack(t);
    }

    private static void names(BiConsumer<String, Boolean> t) {
        t.accept("鉄の胸当ては、鉄の素材の胸と読める", Attire.garment("iron_chestplate")
                .filter(g -> g.plate() == Attire.Plate.IRON && g.piece() == Attire.Piece.CHEST).isPresent());
        t.accept("金の防具の名前は golden で始まる", Attire.garment("golden_boots")
                .filter(g -> g.plate() == Attire.Plate.GOLD && g.piece() == Attire.Piece.FEET).isPresent());
        t.accept("カメの甲羅は兜として読める", Attire.garment("turtle_helmet").isPresent());
        t.accept("カメの胸当ては無い", Attire.garment("turtle_chestplate").isEmpty());
        t.accept("剣と馬鎧とエリトラは防具として読まない", Attire.garment("iron_sword").isEmpty()
                && Attire.garment("iron_horse_armor").isEmpty() && Attire.garment("elytra").isEmpty());
        Set<String> models = new HashSet<>();
        int count = 0;
        for (Attire attire : Attire.values()) {
            for (Attire.Plate plate : Attire.Plate.values()) {
                for (Attire.Piece piece : Attire.Piece.values()) {
                    if (plate.makes(piece)) {
                        models.add(attire.itemModel(plate, piece));
                        count++;
                    }
                }
            }
        }
        t.accept("5体×29品の絵の名前が重ならない", count == 5 * 29 && models.size() == count);
        t.accept("外装の識別子は、ドロップ品の付け札と同じ", Attire.of(MadKingDefinition.ID).isPresent()
                && Attire.of(PilgrimDefinition.ID).isPresent() && Attire.of(WeaverDefinition.ID).isPresent()
                && Attire.of("hollow_guard").isPresent() && Attire.of("knight").isPresent()
                && Attire.of("zombie").isEmpty());
        t.accept("外装の名前に、部位の呼び名（騎士型）を出さない",
                Attire.KNIGHT.title().equals("反骨裂きの騎士") && Attire.WEAVER.title().equals("綻びの織女"));
    }

    private static void ornaments(BiConsumer<String, Boolean> t) {
        t.accept("衛士の飾りは浮遊する5本の剣", Attire.HOLLOW_GUARD.ornaments().size() == 5
                && Attire.HOLLOW_GUARD.ornaments().stream().allMatch(o -> o.model().startsWith("blade_")
                        && o.motion() == Attire.Motion.FLOAT));
        t.accept("織女の飾りは衣と左右の脚で、裾は含まない", Attire.WEAVER.ornaments().stream()
                .map(Attire.Ornament::model).toList().equals(java.util.List.of("robe", "legs_right", "legs_left")));
        boolean behind = true;
        boolean still = true;
        for (Attire attire : Attire.values()) {
            for (int i = 0; i < attire.ornaments().size(); i++) {
                Attire.Motion motion = attire.ornaments().get(i).motion();
                for (long tick = 0; tick < 200; tick += 7) {
                    Attire.Pose pose = attire.pose(i, tick, 0.28, false);
                    behind &= motion == Attire.Motion.STILL || pose.at().z() < 0;
                    still &= motion != Attire.Motion.STILL
                            || pose.equals(attire.pose(i, 0, 0, false));
                }
            }
        }
        t.accept("動く飾りは、いつも背中の側にある", behind);
        t.accept("固定の飾りは動かない", still);
        Attire.Pose walk = Attire.KNIGHT.pose(1, 0, 0, false);
        Attire.Pose run = Attire.KNIGHT.pose(1, 0, 0.28, false);
        Attire.Pose fly = Attire.KNIGHT.pose(1, 0, 5, false);
        t.accept("外套は走ると持ち上がり、速すぎても上がりすぎない", run.turnDeg().x() > walk.turnDeg().x() + 20
                && fly.turnDeg().equals(run.turnDeg()));
        Attire.Pose up = Attire.HOLLOW_GUARD.pose(0, 0, 0, false);
        Attire.Pose down = Attire.HOLLOW_GUARD.pose(0, 0, 0, true);
        t.accept("しゃがむと、背の飾りは体と一緒に前へ傾く", down.turnDeg().x() > up.turnDeg().x() + 20
                && down.at().y() > up.at().y() && down.at().z() > up.at().z());
        Attire.Ornament shoulders = Attire.KNIGHT.ornaments().get(0);
        t.accept("肩の飾りは、首を回すか見下ろすと本人から隠す", Attire.blocksView(shoulders, 40, 0)
                && Attire.blocksView(shoulders, 0, 25) && !Attire.blocksView(shoulders, 0, 5));
        Attire.Ornament blade = Attire.HOLLOW_GUARD.ornaments().get(0);
        t.accept("背の剣は首を回しても見せたままで、足元を見るときだけ隠す",
                !Attire.blocksView(blade, 50, 40) && Attire.blocksView(blade, 0, 60));
        double lowest = 9;
        double highest = -9;
        for (long tick = 0; tick < 80; tick++) {
            double y = Attire.HOLLOW_GUARD.pose(0, tick, 0, false).at().y() - 8;
            lowest = Math.min(lowest, y);
            highest = Math.max(highest, y);
        }
        t.accept("剣は上下に浮き沈みする", lowest < -1 && highest > 1 && highest < 1.5);
    }

    private static void body(BiConsumer<String, Boolean> t) {
        BodyYaw turned = new BodyYaw(0, 0, 0);
        double body = turned.tick(40, 0, 0, false);
        t.accept("立ち止まって首を40度回しても、体は回らない", body == 0);
        body = turned.tick(90, 0, 0, false);
        t.accept("50度を超えたぶんだけ、体が引かれて回る", Math.abs(body - 40) < 1e-9);

        BodyYaw walk = new BodyYaw(0, 0, 0);
        double z = 0;
        for (int i = 0; i < 40; i++) {
            z -= 0.2;
            body = walk.tick(180, 0, z, false);
        }
        t.accept("北へ歩けば、体は北を向く", Math.abs(BodyYaw.wrap(body - 180)) < 1);
        for (int i = 0; i < 40; i++) {
            z += 0.2;
            body = walk.tick(180, 0, z, false);
        }
        t.accept("北を見たまま後ずさりしても、体は南を向かない", Math.abs(BodyYaw.wrap(body - 180)) < 1);
        BodyYaw swing = new BodyYaw(0, 0, 0);
        for (int i = 0; i < 20; i++) {
            body = swing.tick(45, 0, 0, true);
        }
        t.accept("腕を振ると、体は頭の向きへ揃う", Math.abs(body - 45) < 1);
        t.accept("角度は−180以上180未満に収まる", BodyYaw.wrap(180) == -180 && BodyYaw.wrap(-181) == 179
                && BodyYaw.wrap(720) == 0);
    }

    /** 品と飾りが指す絵が、リソースパックにすべてあるか。無いと紫と黒の市松模様になる。 */
    private static void pack(BiConsumer<String, Boolean> t) {
        Path raid = Path.of("..", "resourcepack", "assets", "raid");
        Set<String> missing = new HashSet<>();
        for (Attire attire : Attire.values()) {
            need(missing, raid.resolve("items/" + attire.templateModel() + ".json"));
            need(missing, raid.resolve("models/attire/" + attire.id() + "/helm.json"));
            need(missing, raid.resolve("textures/item/attire/" + attire.id() + ".png"));
            for (Attire.Ornament ornament : attire.ornaments()) {
                need(missing, raid.resolve("items/" + attire.ornamentModel(ornament) + ".json"));
                need(missing, raid.resolve("models/" + attire.ornamentModel(ornament) + ".json"));
            }
            for (String layer : new String[] {"humanoid", "humanoid_leggings"}) {
                need(missing, raid.resolve("textures/entity/equipment/" + layer + "/" + attire.id() + "_dye.png"));
            }
            for (Attire.Plate plate : Attire.Plate.values()) {
                for (Attire.Piece piece : Attire.Piece.values()) {
                    if (plate.makes(piece)) {
                        need(missing, raid.resolve("items/" + attire.itemModel(plate, piece) + ".json"));
                    }
                }
                if (plate.makes(Attire.Piece.CHEST)) {
                    need(missing, raid.resolve("equipment/" + attire.asset(plate) + ".json"));
                    need(missing, raid.resolve("textures/entity/equipment/humanoid/" + attire.asset(plate) + ".png"));
                    need(missing, raid.resolve("textures/entity/equipment/humanoid_leggings/"
                            + attire.asset(plate) + ".png"));
                }
            }
        }
        t.accept("外装の絵がリソースパックに揃っている" + (missing.isEmpty() ? "" : " 不足: " + missing),
                missing.isEmpty());
    }

    private static void need(Set<String> missing, Path file) {
        if (!Files.exists(file)) {
            missing.add(file.toString());
        }
    }
}
