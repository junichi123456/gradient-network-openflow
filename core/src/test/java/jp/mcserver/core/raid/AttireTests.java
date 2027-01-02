package jp.mcserver.core.raid;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 鍛治型の外装（§12.4）の検証。 */
public final class AttireTests {

    private AttireTests() {
    }

    public static void run(BiConsumer<String, Boolean> t) {
        names(t);
        ornaments(t);
        body(t);
        pack(t);
        reach(t);
        tack(t);
    }

    private static void names(BiConsumer<String, Boolean> t) {
        t.accept("鉄の胸当ては、鉄の素材の胸と読める", Attire.garment("iron_chestplate")
                .filter(g -> g.plate() == Attire.Plate.IRON && g.piece() == Attire.Piece.CHEST).isPresent());
        t.accept("金の防具の名前は golden で始まる", Attire.garment("golden_boots")
                .filter(g -> g.plate() == Attire.Plate.GOLD && g.piece() == Attire.Piece.FEET).isPresent());
        t.accept("カメの甲羅は兜として読める", Attire.garment("turtle_helmet").isPresent());
        t.accept("カメの胸当ては無い", Attire.garment("turtle_chestplate").isEmpty());
        t.accept("馬鎧は、革・銅・鉄・金・ダイヤ・ネザライトの6つを読む", java.util.Arrays.stream(Attire.Plate.values())
                .filter(plate -> Attire.garment(plate.prefix() + "_horse_armor")
                        .filter(g -> g.piece() == Attire.Piece.BODY).isPresent()).count() == 6
                && Attire.garment("chainmail_horse_armor").isEmpty() && Attire.garment("turtle_horse_armor").isEmpty());
        t.accept("剣とエリトラは防具として読まない", Attire.garment("iron_sword").isEmpty()
                && Attire.garment("elytra").isEmpty());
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
        t.accept("6体×35品の絵の名前が重ならない", count == 6 * 35 && models.size() == count);
        t.accept("外装の識別子は、ドロップ品の付け札と同じ", Attire.of(MadKingDefinition.ID).isPresent()
                && Attire.of(PilgrimDefinition.ID).isPresent() && Attire.of(WeaverDefinition.ID).isPresent()
                && Attire.of(AttendantDefinition.ID).isPresent()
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
        for (String icon : new String[] {"horse_armor", "template"}) {
            need(missing, raid.resolve("models/attire/" + icon + ".json"));
            need(missing, raid.resolve("textures/item/attire/" + icon + ".png"));
        }
        for (Attire attire : Attire.values()) {
            need(missing, raid.resolve("items/" + attire.templateModel() + ".json"));
            need(missing, raid.resolve("models/attire/" + attire.id() + "/helm.json"));
            need(missing, raid.resolve("textures/item/attire/" + attire.id() + ".png"));
            for (Attire.Ornament ornament : attire.ornaments()) {
                need(missing, raid.resolve("items/" + attire.ornamentModel(ornament) + ".json"));
                need(missing, raid.resolve("models/" + attire.ornamentModel(ornament) + ".json"));
            }
            for (Attire.Ornament ornament : attire.tack()) {
                need(missing, raid.resolve("items/" + attire.tackModel(ornament) + ".json"));
                need(missing, raid.resolve("models/" + attire.tackModel(ornament) + ".json"));
            }
            need(missing, raid.resolve("textures/entity/equipment/horse_body/" + attire.id() + "_horse_dye.png"));
            for (String layer : new String[] {"humanoid", "humanoid_leggings"}) {
                need(missing, raid.resolve("textures/entity/equipment/" + layer + "/" + attire.id() + "_dye.png"));
            }
            for (Attire.Plate plate : Attire.Plate.values()) {
                for (Attire.Piece piece : Attire.Piece.values()) {
                    if (plate.makes(piece)) {
                        need(missing, raid.resolve("items/" + attire.itemModel(plate, piece) + ".json"));
                    }
                }
                if (plate.makes(Attire.Piece.BODY)) {
                    String asset = attire.asset(plate, Attire.Piece.BODY);
                    need(missing, raid.resolve("equipment/" + asset + ".json"));
                    need(missing, raid.resolve("textures/entity/equipment/horse_body/" + asset + ".png"));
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

    /** 描画側は、箱からこれだけ外までを画面の内とみなす（ブロック）。 */
    private static final double SLACK = 0.5;

    /** 見逃してよいはみ出し（ブロック）。画面の端で、飾りの先がこれだけ早く消える。 */
    private static final double PARDON = 0.21;

    /** 飾りが、画面の外かを見分ける箱に収まるか。大きくはみ出すと、画面の端で急に消えて見える。 */
    private static void reach(BiConsumer<String, Boolean> t) {
        List<String> over = new ArrayList<>();
        for (Attire attire : Attire.values()) {
            for (int i = 0; i < attire.ornaments().size(); i++) {
                Attire.Ornament ornament = attire.ornaments().get(i);
                List<Vec3> corners = corners(Path.of("..", "resourcepack", "assets", "raid", "models",
                        attire.ornamentModel(ornament) + ".json"));
                double low = Math.min(0, ornament.reach()) - SLACK;
                double high = Math.max(0, ornament.reach()) + SLACK;
                double worst = corners.isEmpty() ? 99 : 0;
                for (int k = 0; k < 4 * 40; k++) {
                    double neck = k % 2 == 1 ? 1.094 - 1.5 : -Attire.MOUNT;
                    Attire.Pose pose = attire.pose(i, k / 4 * 13L, k % 4 < 2 ? 0 : 0.28, k % 2 == 1);
                    Skeleton.Mat4 placed = Skeleton.local(new Transform(pose.at().times(Attire.PIXEL)
                            .plus(new Vec3(0, neck, 0)), pose.turnDeg(), Vec3.ONE), Transform.IDENTITY);
                    for (Vec3 corner : corners) {
                        Vec3 at = placed.position().plus(placed.axis(0).times(corner.x()))
                                .plus(placed.axis(1).times(corner.y())).plus(placed.axis(2).times(corner.z()));
                        worst = Math.max(worst, Math.max(Math.max(low - at.y(), at.y() - high),
                                Math.hypot(at.x(), at.z()) - Attire.REACH_WIDTH / 2 - SLACK));
                    }
                }
                if (worst > PARDON) {
                    over.add(String.format("%s/%s %.2f", attire.id(), ornament.model(), worst));
                }
            }
        }
        t.accept("飾りは、画面の外かを見分ける箱に収まる" + (over.isEmpty() ? "" : " はみ出し: " + over),
                over.isEmpty());
    }

    /** 馬鎧の飾り。 */
    private static void tack(BiConsumer<String, Boolean> t) {
        List<String> over = new ArrayList<>();
        Set<String> seat = new HashSet<>();
        boolean steady = true;
        for (Attire attire : Attire.values()) {
            for (int i = 0; i < attire.tack().size(); i++) {
                Attire.Ornament ornament = attire.tack().get(i);
                List<Vec3> corners = corners(Path.of("..", "resourcepack", "assets", "raid", "models",
                        attire.tackModel(ornament) + ".json"));
                double pixel = Attire.horsePixel(false);
                double rise = Attire.horseSeat(false);
                double worst = corners.isEmpty() ? 99 : 0;
                for (int k = 0; k < 2 * 20; k++) {
                    Attire.Pose pose = attire.poseTack(i, k / 2 * 13L, k % 2 == 1);
                    Skeleton.Mat4 placed = Skeleton.local(new Transform(pose.at().times(pixel), pose.turnDeg(),
                            Vec3.ONE), Transform.IDENTITY);
                    for (Vec3 corner : corners) {
                        Vec3 c = corner.times(pixel / Attire.PIXEL);
                        Vec3 at = placed.position().plus(placed.axis(0).times(c.x())).plus(placed.axis(1).times(c.y()))
                                .plus(placed.axis(2).times(c.z()));
                        double y = at.y() - rise;
                        // 後ろ脚で立つのは一瞬なので、箱は立っている姿で確かめる
                        if (k % 2 == 0) {
                            worst = Math.max(worst, Math.max(
                                    Math.max(Math.min(0, Attire.tackReach(ornament)) - SLACK - y,
                                            y - Math.max(0, Attire.tackReach(ornament)) - SLACK),
                                    Math.hypot(at.x(), at.z()) - Attire.TACK_WIDTH / 2 - SLACK));
                            // 鞍に座る人の腰と脚（鞍の上、左右 0.35、前後 0.25）
                            if (y > 0.05 && y < 1 && Math.abs(at.x()) < 0.35 && Math.abs(at.z()) < 0.25) {
                                seat.add(attire.id() + "/" + ornament.model());
                            }
                        }
                    }
                }
                if (worst > PARDON) {
                    over.add(String.format("%s/%s %.2f", attire.id(), ornament.model(), worst));
                }
                steady &= ornament.motion() != Attire.Motion.STILL
                        || attire.poseTack(i, 0, false).equals(attire.poseTack(i, 77, false));
            }
        }
        t.accept("馬鎧の飾りは、画面の外かを見分ける箱に収まる" + (over.isEmpty() ? "" : " はみ出し: " + over), over.isEmpty());
        t.accept("馬鎧の飾りは、鞍に座る人に刺さらない" + (seat.isEmpty() ? "" : " " + seat), seat.isEmpty());
        t.accept("馬鎧の板は動かない", steady);
        Attire.Pose rest = Attire.MAD_KING.poseTack(1, 0, false);
        Attire.Pose rear = Attire.MAD_KING.poseTack(1, 0, true);
        t.accept("後ろ脚で立つと、首まわりの輪は持ち上がって後ろへ下がる", rear.at().y() > rest.at().y() + 5
                && rear.at().z() < rest.at().z() && rear.turnDeg().x() == rest.turnDeg().x() - 45);
        t.accept("立ち上がったとき騎手の目の前へ来るのは、首まわりの輪だけ", java.util.Arrays.stream(Attire.values())
                .flatMap(a -> a.tack().stream()).filter(Attire::blocksRider).map(Attire.Ornament::model).toList()
                .equals(List.of("halo")));
        BodyYaw ride = new BodyYaw(0, 0, 0);
        t.accept("馬に乗ると、体は馬の向きを向く", ride.ride(30, 0, 0, 0) == 0 && Math.abs(ride.ride(-170, 0, 0, 170) - 170) < 1e-9);
    }

    private static final Pattern ELEMENT = Pattern.compile("\"from\": \\[([^\\]]+)\\], \"to\": \\[([^\\]]+)\\]"
            + ".*?\"origin\": \\[([^\\]]+)\\], \"x\": ([-\\d.]+), \"y\": ([-\\d.]+), \"z\": ([-\\d.]+)");

    /** モデルの面の角（ブロック。飾りの原点から）。 */
    private static List<Vec3> corners(Path model) {
        List<Vec3> corners = new ArrayList<>();
        try {
            Matcher found = ELEMENT.matcher(Files.readString(model));
            while (found.find()) {
                Vec3 from = vector(found.group(1));
                Vec3 to = vector(found.group(2));
                Vec3 origin = vector(found.group(3));
                // モデルの傾きは X→Y→Z の順に掛ける
                double[] turn = {Math.toRadians(Double.parseDouble(found.group(4))),
                        Math.toRadians(Double.parseDouble(found.group(5))),
                        Math.toRadians(Double.parseDouble(found.group(6)))};
                for (int i = 0; i < 8; i++) {
                    double x = ((i & 1) == 0 ? from.x() : to.x()) - origin.x();
                    double y = ((i & 2) == 0 ? from.y() : to.y()) - origin.y();
                    double z = ((i & 4) == 0 ? from.z() : to.z()) - origin.z();
                    double y1 = y * Math.cos(turn[0]) - z * Math.sin(turn[0]);
                    double z1 = y * Math.sin(turn[0]) + z * Math.cos(turn[0]);
                    double x2 = x * Math.cos(turn[1]) + z1 * Math.sin(turn[1]);
                    double z2 = -x * Math.sin(turn[1]) + z1 * Math.cos(turn[1]);
                    corners.add(new Vec3(x2 * Math.cos(turn[2]) - y1 * Math.sin(turn[2]) + origin.x() - 8,
                            x2 * Math.sin(turn[2]) + y1 * Math.cos(turn[2]) + origin.y() - 8,
                            z2 + origin.z() - 8).times(Attire.DISPLAY_SCALE / 16));
                }
            }
        } catch (java.io.IOException missing) {
            return corners;
        }
        return corners;
    }

    private static Vec3 vector(String text) {
        String[] parts = text.split(",");
        return new Vec3(Double.parseDouble(parts[0].trim()), Double.parseDouble(parts[1].trim()),
                Double.parseDouble(parts[2].trim()));
    }

    private static void need(Set<String> missing, Path file) {
        if (!Files.exists(file)) {
            missing.add(file.toString());
        }
    }
}
