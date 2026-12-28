package jp.mcserver.core.raid;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.BiConsumer;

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
        judgement(check);
        routes(check);
        procession(check);
        species(check);
    }

    /** 身振りのあいだ、右手は杖から離れず、杖は床へ届いて床を突き抜けない。 */
    private static void gestures(BiConsumer<String, Boolean> check) {
        Rig rig = PilgrimDefinition.rig();
        for (Toll toll : Toll.values()) {
            for (Animation animation : List.of(PilgrimDefinition.answer(toll), PilgrimDefinition.call(toll))) {
                double apart = 0;
                double lowest = 99;
                double atHead = 0;
                double widest = 0;
                for (int tick = 0; tick < animation.durationTicks(); tick++) {
                    Map<String, Skeleton.Mat4> pose = PilgrimDefinition.gesture(toll, tick,
                            animation.name().startsWith("呼び"));
                    Skeleton.Mat4 staff = pose.get("鈴杖");
                    Vec3 hand = PilgrimPose.point(pose.get("右前腕"), new Vec3(0, -PilgrimPose.FOREARM, 0));
                    apart = Math.max(apart, hand.minus(staff.position()).length());
                    double tip = PilgrimPose.point(staff, new Vec3(0, -PilgrimPose.SHAFT, 0)).y();
                    lowest = Math.min(lowest, tip);
                    if (tick == Toll.BEAT_TICKS / 2) {
                        atHead = tip;
                    }
                    widest = Math.max(widest, moved(rig, animation, tick, tick + 1));
                }
                check.accept(animation.name() + "の右手は杖から離れない（" + String.format("%.2f", apart) + "）", apart < 0.6);
                check.accept(animation.name() + "の杖は床を突き抜けない（" + String.format("%.2f", lowest) + "）", lowest >= 0);
                check.accept(animation.name() + "は1tickで飛ばない（" + String.format("%.2f", widest) + "ブロック）", widest < 0.8);
                if (animation.name().startsWith("返し") && (toll == Toll.HIGH || toll == Toll.LOW)) {
                    check.accept(animation.name() + "は拍の頭で床を突く（" + String.format("%.2f", atHead) + "）",
                            atHead < 3.5 && atHead <= lowest + 0.01);
                }
            }
        }
    }

    /** 並びの公平さと、拍の進み。 */
    private static void litany(BiConsumer<String, Boolean> check) {
        for (Litany.Movement movement : Litany.Movement.values()) {
            for (boolean enraged : new boolean[] {false, true}) {
                Litany litany = new Litany(new Random(movement.ordinal() * 7L + 1));
                if (movement != Litany.Movement.DISTANT) {
                    litany.nameThem(movement);
                }
                boolean run = true;
                boolean count = true;
                boolean kinds = true;
                boolean same = true;
                boolean fresh = true;
                boolean lengths = true;
                boolean ready = true;
                int seen = 0;
                List<Toll> last = List.of();
                List<Toll> called = null;
                Toll prepared = null;
                Litany.Part part = litany.part();
                int since = 0;
                for (int tick = 0; tick < 40000; tick++) {
                    litany.tick(enraged);
                    since++;
                    if (litany.part() != part) {
                        lengths &= tick < 80 || since % Toll.BEAT_TICKS == 0;
                        since = 0;
                        part = litany.part();
                        if (part != Litany.Part.REST) {
                            ready &= prepared == litany.tollAt(0) && litany.gesture() == prepared;
                        }
                        if (part == Litany.Part.CALL) {
                            called = litany.pattern();
                            seen++;
                            run &= Litany.fair(called);
                            fresh &= !called.equals(last);
                            last = called;
                            long asked = called.stream().filter(Toll::asks).count();
                            if (litany.naming()) {
                                count &= called.size() == Litany.NAMING_BEATS && asked == Litany.NAMING_TOLLS
                                        && called.containsAll(Litany.Movement.NO_RETURN.kinds());
                            } else {
                                count &= called.size() == Litany.BEATS
                                        && asked == (enraged ? Litany.BEATS : movement.tolls());
                                kinds &= called.stream().filter(Toll::asks).allMatch(movement.kinds()::contains);
                            }
                        } else if (part == Litany.Part.ANSWER) {
                            same &= litany.pattern().equals(called);
                        }
                    }
                    prepared = litany.gesture();
                }
                String name = movement + (enraged ? "（激昂）" : "");
                check.accept(name + " 同じ鈴は3拍続かず、直前と同じ並びも来ない（" + seen + "回）", run && fresh && seen > 100);
                check.accept(name + " 判定の数と、鈴の種類が段階のとおりである", count && kinds);
                check.accept(name + " 返しは呼びと同じ並びである", same);
                check.accept(name + " 区切りはすべて拍に揃い、身振りは半拍前から次に備える", lengths && ready);
            }
        }
        Litany litany = new Litany(new Random(3));
        litany.tick(false);
        litany.linger(100);
        int rest = 1;
        while (litany.part() == Litany.Part.REST) {
            litany.tick(false);
            rest++;
        }
        check.accept("間は、弱点の開いているあいだ延び、拍に揃ったまま終わる（" + (rest - 1) + "tick）", rest - 1 == 100);
    }

    private static void judgement(BiConsumer<String, Boolean> check) {
        check.accept("高い鈴は跳んでいれば、低い鈴はしゃがんでいれば合う",
                Toll.HIGH.obeyed(true, false, 1) && !Toll.HIGH.obeyed(false, true, 0)
                        && Toll.LOW.obeyed(false, true, 1) && !Toll.LOW.obeyed(true, false, 0));
        check.accept("止むは動いていなければ合う", Toll.STILL.obeyed(false, false, 0) && !Toll.STILL.obeyed(false, false, 0.2));
        check.accept("判定の幅は通信の遅れで広がるが、上限がある",
                Toll.windowAfter(0) == 3 && Toll.windowAfter(100) == 5 && Toll.windowAfter(900) == 7);
        // 跳躍は12tickで着地する。最も遅く跳んでも、次の「止む」に間に合う
        int landed = Toll.windowAfter(0) - 1 + 12;
        check.accept("最も遅く跳んでも、次の拍の判定が始まるまでに着地する", landed < Toll.BEAT_TICKS - Toll.WINDOW);
        check.accept("揃うのは2/3以上のときだけである", Litany.united(1, 1) && !Litany.united(1, 0) && !Litany.united(0, 0)
                && Litany.united(3, 2) && !Litany.united(2, 1) && Litany.united(10, 7) && !Litany.united(10, 6));
        check.accept("影は拍の頭でだけ送れる", Procession.onBeat(0, 0) && Procession.onBeat(4, 0) && !Procession.onBeat(5, 0)
                && Procession.onBeat(16, 0) && !Procession.onBeat(10, 200) && Procession.onBeat(6, 100));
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
        check.accept("亡者は1体1万面以下である（最大 " + most + "）", most <= 10000);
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
        for (int tick = 1; tick < 9; tick++) {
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
}
