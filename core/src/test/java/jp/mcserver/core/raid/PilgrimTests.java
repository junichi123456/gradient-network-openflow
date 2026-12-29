package jp.mcserver.core.raid;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;

/** 不帰の巡礼者の体型と、立ち姿・歩みの検証（`raid_species.md` §4）。 */
public final class PilgrimTests {

    private PilgrimTests() {
    }

    public static void run(BiConsumer<String, Boolean> check) {
        proportions(check);
        models(check);
        loops(check);
        steps(check);
        gestures(check);
        litany(check);
        bells(check);
        wisps(check);
        rite(check);
        routes(check);
        procession(check);
        species(check);
        atlas(check);
    }

    /** 身振りのあいだ、右手は杖から離れず、杖は床を突き抜けない。冥響だけが、拍の頭で床を叩く。 */
    private static void gestures(BiConsumer<String, Boolean> check) {
        Rig rig = PilgrimDefinition.rig();
        for (Toll toll : Toll.values()) {
            for (PilgrimDefinition.Arm arm : PilgrimDefinition.Arm.values()) {
                Animation animation = PilgrimDefinition.gesture(toll, arm);
                double apart = 0;
                double lowest = 99;
                double atHead = 0;
                double widest = 0;
                for (int tick = 0; tick < animation.durationTicks(); tick++) {
                    Map<String, Skeleton.Mat4> pose = PilgrimDefinition.pose(toll, arm, tick).solve();
                    Skeleton.Mat4 staff = pose.get("鈴杖");
                    Vec3 hand = PilgrimPose.point(pose.get("右前腕"), new Vec3(0, -PilgrimPose.FOREARM, 0));
                    apart = Math.max(apart, hand.minus(staff.position()).length());
                    double tip = PilgrimPose.point(staff, new Vec3(0, -PilgrimPose.SHAFT, 0)).y();
                    lowest = Math.min(lowest, tip);
                    if (tick == PilgrimDefinition.HEAD) {
                        atHead = tip;
                    }
                    if (arm == PilgrimDefinition.Arm.DOWN || arm == PilgrimDefinition.Arm.HELD
                            || tick + 1 < animation.durationTicks()) {
                        widest = Math.max(widest, moved(rig, animation, tick, tick + 1));
                    }
                }
                check.accept(animation.name() + "の右手は杖から離れない（" + String.format("%.2f", apart) + "）", apart < 0.6);
                check.accept(animation.name() + "の杖は床を突き抜けない（" + String.format("%.2f", lowest) + "）", lowest >= 0);
                check.accept(animation.name() + "は1tickで飛ばない（" + String.format("%.2f", widest) + "ブロック）", widest < 0.8);
                if (toll == Toll.UNDERTONE) {
                    check.accept(animation.name() + "は拍の頭で床を叩く（" + String.format("%.2f", atHead) + "）",
                            atHead < 3 && atHead <= lowest + 0.4);
                } else {
                    check.accept(animation.name() + "では床を叩かない（" + String.format("%.2f", lowest) + "）", lowest > 3);
                }
            }
        }
    }

    /** 鈴の並び。 */
    private static void litany(BiConsumer<String, Boolean> check) {
        Litany litany = new Litany(new Random(11));
        Map<Toll, Integer> longest = new java.util.EnumMap<>(Toll.class);
        Map<Toll, Integer> shortest = new java.util.EnumMap<>(Toll.class);
        boolean apart = true;
        boolean told = true;
        boolean head = true;
        Toll before = null;
        Toll promised = null;
        int run = 0;
        int runs = 0;
        for (int tick = 0; tick < 200000; tick++) {
            litany.tick();
            head &= litany.sinceBeat() == tick % Toll.BEAT_TICKS;
            if (litany.sinceBeat() != 0) {
                promised = litany.next();
                continue;
            }
            Toll toll = litany.toll();
            told &= promised == null || promised == toll;
            if (toll == before) {
                run++;
                continue;
            }
            if (before != null) {
                longest.merge(before, run, Math::max);
                shortest.merge(before, run, Math::min);
                apart &= before == Toll.UNDERTONE || toll == Toll.UNDERTONE;
                runs++;
            }
            before = toll;
            run = 1;
        }
        check.accept("鈴は25tickごとに鳴り、次の鈴が前もって分かる", head && told && Toll.BEAT_TICKS == 25);
        check.accept("迎鈴は最大4拍、還鳴は最大3拍続く", longest.get(Toll.WELCOME) == 4 && longest.get(Toll.RETURN) == 3);
        check.accept("迎鈴と還鳴のあいだには、必ず冥響が2〜5拍入る（" + runs + "回）", apart && runs > 500
                && shortest.get(Toll.UNDERTONE) == 2 && longest.get(Toll.UNDERTONE) == 5);
    }

    private static void bells(BiConsumer<String, Boolean> check) {
        check.accept("迎鈴は1.5ブロック引き寄せ、還鳴は2ブロック引き離し、冥響は動かさない",
                Toll.WELCOME.shift(10, 1.6) == -1.5 && Toll.RETURN.shift(10, 1.6) == 2 && Toll.UNDERTONE.shift(10, 1.6) == 0);
        check.accept("迎鈴は彼の体の手前で止まる", Math.abs(Toll.WELCOME.shift(2.0, 1.6) + 0.4) < 1e-9
                && Toll.WELCOME.shift(1, 1.6) == 0);
    }

    private static void wisps(BiConsumer<String, Boolean> check) {
        // 正面へ放ち、真横へ歩いて逃げる人を追わせる
        Wisp soul = new Wisp(Wisp.Kind.SOUL, new Vec3(0, 1.5, 0), new Vec3(0, 1.5, 10));
        double x = 0;
        double sharpest = 0;
        boolean caught = false;
        while (!soul.spent()) {
            Vec3 heading = soul.heading();
            soul.step(new Vec3(x, 1.0, 10));
            x += 0.05;
            sharpest = Math.max(sharpest, Math.toDegrees(Math.acos(Math.min(1, heading.dot(soul.heading())))));
            caught |= soul.at().minus(new Vec3(x, 1.0, 10)).length() < 0.75;
        }
        check.accept("魂弾は追い、急には曲がらない（1tick最大 " + String.format("%.1f", sharpest) + "度）",
                caught && sharpest <= Wisp.Kind.SOUL.turn() + 1e-6);
        // 歩きは 0.216 ブロック/tick
        check.accept("魂弾は、歩いて離れれば追いつかれない", Wisp.Kind.SOUL.fastest() < 0.216);
        Wisp funeral = new Wisp(Wisp.Kind.FUNERAL, new Vec3(0, 1.5, 0), new Vec3(5, 1.0, 12));
        Vec3 first = funeral.heading();
        double last = 0;
        boolean faster = true;
        boolean straight = true;
        int reached = 0;
        while (!funeral.spent()) {
            double speed = funeral.speed();
            faster &= speed >= last;
            last = speed;
            funeral.step(new Vec3(-20, 1, 0));
            straight &= funeral.heading().equals(first);
            if (reached == 0 && funeral.at().minus(new Vec3(0, 1.5, 0)).length() >= 13) {
                reached = 1;
            }
        }
        check.accept("葬送はまっすぐ、だんだん速く飛ぶ（最後 " + String.format("%.2f", last) + "ブロック/tick）",
                faster && straight && reached == 1 && last == Wisp.Kind.FUNERAL.fastest());
        check.accept("弾のダメージと間隔は決めたとおりである", Wisp.Kind.SOUL.damage() == 30 && Wisp.Kind.SOUL.interval() == 10
                && Wisp.Kind.FUNERAL.damage() == 23 && Wisp.Kind.FUNERAL.interval() == 12 && Procession.TOUCH_DAMAGE == 30);
        check.accept("速い弾も、人をすり抜けない", Wisp.gap(new Vec3(0, 1, 0), new Vec3(1.6, 1, 0), new Vec3(0.8, 0, 0), 1.8) < 0.1
                && Wisp.gap(new Vec3(0, 3, 0), new Vec3(1, 3, 0), new Vec3(0.5, 0, 0), 1.8) > 1.1);
    }

    /** 技の間と数。 */
    private static void rite(BiConsumer<String, Boolean> check) {
        for (Litany.Movement movement : Litany.Movement.values()) {
            PilgrimRite rite = new PilgrimRite(new Random(5), movement);
            Map<Wisp.Kind, Set<Integer>> counts = new java.util.EnumMap<>(Wisp.Kind.class);
            int shots = 0;
            int lastShot = 0;
            int gap = Integer.MAX_VALUE;
            int widest = 0;
            boolean spaced = true;
            Wisp.Kind running = null;
            for (int tick = 1; tick < 60000; tick++) {
                Wisp.Kind before = rite.casting();
                Wisp.Kind shot = rite.tick(movement, false, true);
                if (before == null && rite.casting() != null) {
                    running = rite.casting();
                    shots = 0;
                }
                if (shot != null) {
                    spaced &= shot == running && (shots == 0 || tick - lastShot == shot.interval());
                    if (shots == 0 && lastShot > 0) {
                        gap = Math.min(gap, tick - lastShot);
                        widest = Math.max(widest, tick - lastShot);
                    }
                    shots++;
                    lastShot = tick;
                    if (rite.casting() == null) {
                        counts.computeIfAbsent(shot, k -> new HashSet<>()).add(shots);
                    }
                }
            }
            check.accept(movement + " 技の間は3〜6秒である（" + gap + "〜" + widest + "tick）", gap == PilgrimRite.delay(movement, false) && widest == gap && gap >= 60 && gap <= 120 && spaced);
            check.accept(movement + " 魂弾は2〜4発、葬送は5〜8発である（" + counts + "）",
                    counts.get(Wisp.Kind.SOUL).stream().allMatch(n -> n >= 2 && n <= 4)
                            && counts.get(Wisp.Kind.FUNERAL).stream().allMatch(n -> n >= 5 && n <= 8));
        }
        check.accept("巡礼者の歩みは狂王の57%（" + PilgrimDefinition.MOVE_SPEED + "）",
                Math.abs(PilgrimDefinition.MOVE_SPEED / MadKingDefinition.MOVE_SPEED - 0.57) < 1e-9);
    }

    private static void routes(BiConsumer<String, Boolean> check) {
        for (PilgrimRoute route : PilgrimRoute.values()) {
            double far = 0;
            double step = 0;
            double turn = 0;
            Procession.Step before = route.at(0);
            int steps = (int) (route.length() / 0.1);
            for (int i = 1; i <= steps; i++) {
                Procession.Step at = route.at(i * route.length() / steps);
                far = Math.max(far, Math.hypot(at.x(), at.z()));
                step = Math.max(step, Math.hypot(at.x() - before.x(), at.z() - before.z()));
                turn = Math.max(turn, Math.toDegrees(Math.acos(Math.min(1, at.dx() * before.dx() + at.dz() * before.dz()))));
                before = at;
            }
            check.accept(route + " は戦場の内側の、途切れない閉じた道である（最遠 " + String.format("%.1f", far) + " / 1周 "
                            + String.format("%.0f", route.length()) + "）",
                    far <= new Stage(0, 0).radius() - 6 && step < 0.12 && route.at(0).x() - route.at(route.length()).x() < 1e-6);
            check.accept(route + " は急に曲がらない（0.1ブロックで最大 " + String.format("%.1f", turn) + "度）", turn < 4);
            Procession.Step place = route.at(route.length() * 0.37);
            Procession.Step found = route.at(route.nearest(place.x(), place.z()));
            check.accept(route + " の最寄りの点が分かる", Math.hypot(found.x() - place.x(), found.z() - place.z()) < 0.2);
        }
    }

    private static void procession(BiConsumer<String, Boolean> check) {
        Procession.Trail trail = new Procession.Trail(30);
        PilgrimRoute route = PilgrimRoute.CIRCLE;
        for (int i = 0; i <= 900; i++) {
            Procession.Step at = route.at(i * 0.1);
            trail.push(at.x(), at.z());
        }
        double worst = 0;
        for (int i = 0; i < 12; i++) {
            Procession.Step shade = trail.back(Procession.behind(i));
            Procession.Step expected = route.at(90 - Procession.behind(i));
            worst = Math.max(worst, Math.hypot(shade.x() - expected.x(), shade.z() - expected.z()));
        }
        check.accept("亡者は、巡礼者の歩いた跡をたどる（ずれ " + String.format("%.3f", worst) + "）", worst < 0.05);
        for (Litany.Movement movement : Litany.Movement.values()) {
            double length = Procession.behind(Procession.size(movement) - 1);
            check.accept("葬列の長さは段階のとおりである（" + movement + " " + String.format("%.1f", length) + "）",
                    Math.abs(length - (8 + 6 * movement.ordinal())) < 1.2);
        }
        check.accept("列の線からの距離が分かる", Math.abs(Procession.distance(1, 3, new Procession.Step(0, 0, 0, 1),
                new Procession.Step(0, 6, 0, 1)) - 1) < 1e-9 && Math.abs(Procession.distance(0, 9,
                new Procession.Step(0, 0, 0, 1), new Procession.Step(0, 6, 0, 1)) - 3) < 1e-9);

        int most = 0;
        double tallest = 0;
        Set<Integer> ids = new HashSet<>();
        for (Procession.Shade shade : Procession.Shade.values()) {
            Sculpture shape = PilgrimShades.of(shade);
            for (Sculpture.Solid solid : shape.solids()) {
                for (Sculpture.Face face : solid.faces()) {
                    for (double[] p : face.corners()) {
                        tallest = Math.max(tallest, p[1] / 16);
                    }
                }
            }
            most = Math.max(most, SculptureBaker.visibleFaces(shape));
            ids.add(shade.model());
            ids.addAll(shade.fades());
        }
        check.accept("亡者は1体" + PilgrimShades.LIMIT + "面以下である（最大 " + most + "）", most <= PilgrimShades.LIMIT);
        check.accept("亡者は巡礼者より低い（最大 " + String.format("%.2f", tallest) + "ブロック）", tallest < PilgrimDefinition.HEIGHT);
        check.accept("亡者のモデル番号は重ならない", ids.size() == Procession.Shade.values().length * (1 + Procession.Shade.FADES));
    }

    private static void species(BiConsumer<String, Boolean> check) {
        RaidSpecies boss = PilgrimDefinition.boss();
        check.accept("巡礼者は体力650で、65%と30%で段階が変わる", boss.baseHealth() == 650
                && boss.phaseAt(66).name().equals(PilgrimDefinition.DISTANT)
                && boss.phaseAt(65).name().equals(PilgrimDefinition.PROCESSION)
                && boss.phaseAt(31).name().equals(PilgrimDefinition.PROCESSION)
                && boss.phaseAt(30).name().equals(PilgrimDefinition.NO_RETURN));
        check.accept("巡礼者はどの段階でも同じ速さで歩く", boss.phases().stream()
                .allMatch(phase -> phase.behavior().blocksPerSecond() == PilgrimDefinition.MOVE_SPEED));
        check.accept("巡礼者の弱点は頭と笠で、露出中だけ2.5倍になる", boss.rig().weakPoints().size() == 2
                && boss.rig().weakPoints().stream().allMatch(part -> part.gate() == Rig.Gate.ON_EXPOSURE
                && part.vulnerability() == 2.5) && boss.rig().part("鈴杖").vulnerability() == 0.8);
        check.accept("巡礼者のドロップは、呼び名と編笠を持つ", RaidDrop.title(PilgrimDefinition.ID).equals("不帰")
                && RaidDrop.bossName(PilgrimDefinition.ID).equals("不帰の巡礼者"));
        boolean hat = false;
        boolean head = false;
        Random random = new Random(5);
        for (int i = 0; i < 200; i++) {
            for (RaidDrop.Grant grant : RaidDrop.roll(random, PilgrimDefinition.ID)) {
                hat |= grant.displayName().equals("不帰の編笠");
                head |= grant.displayName().contains("頭");
            }
        }
        check.accept("巡礼者は頭の代わりに編笠を落とす", hat && !head);
    }

    private static void proportions(BiConsumer<String, Boolean> check) {
        double heads = PilgrimDefinition.CROWN / PilgrimDefinition.HEAD_LENGTH;
        check.accept("巡礼者は笠を除いて7頭身以上ある（" + String.format("%.2f", heads) + "）", heads >= 7);

        // 笠の先。彫刻の頂点から測るので、作り直しても食い違えば気づける
        double top = 0;
        Skeleton.Mat4 hat = PilgrimDefinition.stance().get("編笠");
        for (Sculpture.Solid solid : PilgrimSculpture.of("編笠").solids()) {
            for (Sculpture.Face face : solid.faces()) {
                for (double[] p : face.corners()) {
                    top = Math.max(top, hat.position().y() + hat.axis(0).y() * p[0]
                            + hat.axis(1).y() * p[1] + hat.axis(2).y() * p[2]);
                }
            }
        }
        check.accept("巡礼者の笠の先は、およそ3ブロックの高さにある（" + String.format("%.2f", top / 16) + "）",
                Math.abs(top / 16 - PilgrimDefinition.HEIGHT) < 0.15);
    }

    private static void models(BiConsumer<String, Boolean> check) {
        PilgrimDefinition.useAuthoredModels(true);
        Rig rig = PilgrimDefinition.rig();
        Set<Integer> ids = new HashSet<>();
        boolean unique = true;
        boolean sculpted = true;
        for (String name : rig.partNames()) {
            Rig.Part part = rig.part(name);
            if (part.appearance() == null) {
                continue;
            }
            unique &= ids.add(part.modelId()) && part.modelId() >= 5001 && part.modelId() <= 5018;
            sculpted &= !PilgrimSculpture.of(name).solids().isEmpty();
        }
        PilgrimDefinition.useAuthoredModels(false);
        check.accept("巡礼者のモデル番号は 5001〜5018 で重ならない", unique && ids.size() == 18);
        check.accept("巡礼者の部位は、すべて彫刻を持つ", sculpted);
    }

    /** 繰り返しの終わりと始まりで、姿が飛ばない。 */
    private static void loops(BiConsumer<String, Boolean> check) {
        Rig rig = PilgrimDefinition.rig();
        for (Animation animation : List.of(PilgrimDefinition.idle(), PilgrimDefinition.walk(),
                PilgrimDefinition.bared())) {
            double gap = 0;
            double widest = 0;
            for (int tick = 0; tick < animation.durationTicks(); tick++) {
                double moved = moved(rig, animation, tick, tick + 1);
                widest = Math.max(widest, moved);
                if (tick == animation.durationTicks() - 1) {
                    gap = moved;
                }
            }
            check.accept("巡礼者の" + animation.name() + "は継ぎ目で飛ばない（"
                            + String.format("%.3f / 最大 %.3f", gap, widest) + "）",
                    gap <= widest && widest < 0.35);
        }
    }

    private static double moved(Rig rig, Animation animation, int from, int to) {
        List<Skeleton.Placement> a = Skeleton.placements(rig, animation, from);
        List<Skeleton.Placement> b = Skeleton.placements(rig, animation, to % animation.durationTicks());
        double most = 0;
        for (int i = 0; i < a.size(); i++) {
            most = Math.max(most, a.get(i).translation().minus(b.get(i).translation()).length());
        }
        return most;
    }

    /** 踏んでいる足は、体が進むのと同じ速さで後ろへ流れる（地面を滑らない）。 */
    private static void steps(BiConsumer<String, Boolean> check) {
        Rig rig = PilgrimDefinition.rig();
        Animation walk = PilgrimDefinition.walk();
        double expected = PilgrimDefinition.MOVE_SPEED / 20;
        double worst = 0;
        for (int tick = 1; tick < Toll.BEAT_TICKS / 2 - 1; tick++) {
            double slid = ankle(rig, walk, tick).z() - ankle(rig, walk, tick + 1).z();
            worst = Math.max(worst, Math.abs(slid - expected));
        }
        check.accept("巡礼者の踏み足は地面を滑らない（ずれ " + String.format("%.4f", worst) + "）",
                worst < 0.01);
    }

    private static Vec3 ankle(Rig rig, Animation walk, int tick) {
        // 仮の見た目のすねは、足首の側の角が表示の原点になる
        return Skeleton.placements(rig, walk, tick).stream()
                .filter(at -> at.part().equals("左すね")).findFirst().orElseThrow().translation();
    }

    /** 絵がクライアントで捨てられないこと。以前、巡礼者の絵だけが市松模様になった。 */
    private static void atlas(BiConsumer<String, Boolean> check) {
        List<AtlasCheck.Sprite> before = List.of(
                new AtlasCheck.Sprite("props", 2048, 1984),
                new AtlasCheck.Sprite("pilgrim", 4096, 1728),
                new AtlasCheck.Sprite("king", 4096, 1440));
        check.accept("絵の並び: 横に広い絵が捨てられる条件を検査で見つけられる",
                AtlasCheck.arrange(before, 1, AtlasCheck.MAX_SIZE).lost()
                        .equals(List.of("pilgrim")));
        Path pack = Files.isDirectory(Path.of("../resourcepack"))
                ? Path.of("../resourcepack") : Path.of("resourcepack");
        try {
            List<AtlasCheck.Sprite> sprites = AtlasCheck.sprites(pack);
            check.accept("絵の並び: 配布する絵がすべて読める", sprites.size() >= 15);
            check.accept("絵の並び: 配布する絵が1枚も捨てられない",
                    AtlasCheck.problems(sprites).isEmpty());
            check.accept("絵の並び: 横幅は2048まで",
                    sprites.stream().allMatch(sprite -> sprite.width() <= 2048));
            String dispatch = Files.readString(pack.resolve("assets/minecraft/items/paper.json"));
            Rig rig = PilgrimDefinition.rig();
            check.accept("描く部位: 関節だけの腕と脚は描かない", rig.partNames().stream()
                    .filter(name -> !rig.part(name).drawn()).collect(Collectors.toSet())
                    .equals(Set.of("右腕", "左腕", "右足", "左足")));
            check.accept("描く部位: 描く部位にはすべて配布のモデルがある", rig.partNames().stream()
                    .map(rig::part).filter(Rig.Part::drawn).allMatch(part ->
                            dispatch.contains("\"threshold\": " + part.modelId() + ",")));
        } catch (IOException e) {
            check.accept("絵の並び: 配布する絵がすべて読める（" + e + "）", false);
        }
    }
}
