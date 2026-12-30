package jp.mcserver.core.raid;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 綻びの織女の体型と、立ち姿・移動の検証（`raid_species.md` §5）。 */
public final class WeaverTests {

    /** 立っている姿の面の数の上限（§5「見た目」）。 */
    private static final int FACE_LIMIT = 20_000;
    private static final int PARTS = 15 + WeaverPose.LIMBS.length * 2;

    private WeaverTests() {
    }

    public static void run(BiConsumer<String, Boolean> check) {
        shape(check);
        loops(check);
        steps(check);
        pack(check);
        gestures(check);
        looms(check);
        rites(check);
        species(check);
    }

    private static void shape(BiConsumer<String, Boolean> check) {
        WeaverDefinition.useAuthoredModels(true);
        Rig rig = WeaverDefinition.rig();
        WeaverDefinition.useAuthoredModels(false);
        Map<String, Skeleton.Mat4> stance = WeaverDefinition.stance();
        Set<Integer> ids = new HashSet<>();
        boolean fits = true;
        double top = 0;
        double low = 99;
        double wide = 0;
        for (String name : rig.partNames()) {
            Rig.Part part = rig.part(name);
            fits &= ids.add(part.modelId()) && part.modelId() >= 6001 && part.modelId() <= 6000 + PARTS;
            Skeleton.Mat4 at = stance.get(name);
            double size = WeaverDefinition.size(name);
            for (Sculpture.Solid solid : WeaverSculpture.of(name).solids()) {
                for (Sculpture.Face face : solid.faces()) {
                    for (double[] p : face.corners()) {
                        double y = at.position().y() + size * (at.axis(0).y() * p[0] + at.axis(1).y() * p[1] + at.axis(2).y() * p[2]);
                        double x = at.position().x() + size * (at.axis(0).x() * p[0] + at.axis(1).x() * p[1] + at.axis(2).x() * p[2]);
                        if (name.equals("頭")) {
                            top = Math.max(top, y);
                        }
                        if (name.endsWith("足")) {
                            low = Math.min(low, y);
                        }
                        if (name.startsWith("第")) {
                            wide = Math.max(wide, Math.abs(x));
                        }
                    }
                }
            }
        }
        check.accept("織女のモデル番号は 6001〜6031 で重ならない", fits && ids.size() == PARTS);
        check.accept("織女の冠の先は、床からおよそ3.9ブロックの高さにある（" + String.format("%.2f", top / 16) + "）",
                Math.abs(top / 16 - WeaverDefinition.HEIGHT) < 0.25);
        check.accept("織女の靴は、両足とも床に着いている（" + String.format("%.2f", low / 16) + "）",
                Math.abs(low) < 0.35);
        check.accept("織女の蜘蛛の脚は、広げておよそ4.1ブロック（" + String.format("%.2f", wide * 2 / 16) + "）",
                Math.abs(wide * 2 / 16 - 4.1) < 0.3);
    }

    /** 床に着いた蜘蛛の脚は、体が進むのと同じ速さで後ろへ流れ、立ち姿では動かない。 */
    private static void steps(BiConsumer<String, Boolean> check) {
        double slid = 0;
        double sunk = 0;
        for (int form = -1; form < 3; form++) {
            Animation animation = form < 0 ? WeaverDefinition.idle() : WeaverDefinition.glide(form);
            double expected = form < 0 ? 0 : WeaverDefinition.speed(form) * 16 / 20;
            for (int tick = 0; tick < animation.durationTicks(); tick++) {
                for (WeaverPose.Limb limb : WeaverPose.LIMBS) {
                    if (limb.raised()) {
                        continue;
                    }
                    Vec3 now = tip(animation, tick, limb);
                    Vec3 next = tip(animation, (tick + 1) % animation.durationTicks(), limb);
                    sunk = Math.min(sunk, now.y());
                    if (now.y() < 0.2 && next.y() < 0.2) {
                        slid = Math.max(slid, now.minus(next).minus(PilgrimPose.v(0, 0, expected)).length());
                    }
                }
            }
        }
        check.accept("織女の蜘蛛の脚は、床を滑らない（ずれ " + String.format("%.3f", slid / 16) + "）", slid / 16 < 0.03);
        check.accept("織女の蜘蛛の脚は、床を突き抜けない（" + String.format("%.3f", sunk / 16) + "）", sunk / 16 > -0.03);
    }

    private static Vec3 tip(Animation animation, int tick, WeaverPose.Limb limb) {
        WeaverDefinition.useAuthoredModels(true);
        Rig rig = WeaverDefinition.rig();
        WeaverDefinition.useAuthoredModels(false);
        Skeleton.Placement at = Skeleton.placements(rig, animation, tick).stream()
                .filter(each -> each.part().equals(limb.name() + "先")).findFirst().orElseThrow();
        Vec3 turn = at.rotationDeg();
        return PilgrimPose.point(PilgrimPose.placed(PilgrimPose.turned(turn.x(), turn.y(), turn.z()),
                at.translation().times(16)), PilgrimPose.v(0, -limb.lower(), 0));
    }

    /** 繰り返しの終わりと始まりで、姿が飛ばない。 */
    private static void loops(BiConsumer<String, Boolean> check) {
        Rig rig = WeaverDefinition.rig();
        for (Animation animation : List.of(WeaverDefinition.idle(), WeaverDefinition.glide(0), WeaverDefinition.bared())) {
            double gap = 0;
            double widest = 0;
            for (int tick = 0; tick < animation.durationTicks(); tick++) {
                List<Skeleton.Placement> a = Skeleton.placements(rig, animation, tick);
                List<Skeleton.Placement> b = Skeleton.placements(rig, animation, (tick + 1) % animation.durationTicks());
                gap = 0;
                for (int i = 0; i < a.size(); i++) {
                    gap = Math.max(gap, a.get(i).translation().minus(b.get(i).translation()).length());
                }
                widest = Math.max(widest, gap);
            }
            check.accept("織女の" + animation.name() + "は継ぎ目で飛ばない（"
                    + String.format("%.3f / 最大 %.3f", gap, widest) + "）", gap <= widest && widest < 0.6);
        }
    }

    private static final Pattern CORNER = Pattern.compile("\"(?:from|to)\": ?\\[([^\\]]+)\\]");

    private static void pack(BiConsumer<String, Boolean> check) {
        Path pack = Files.isDirectory(Path.of("../resourcepack")) ? Path.of("../resourcepack") : Path.of("resourcepack");
        try {
            Path folder = pack.resolve("assets/minecraft/models/" + WeaverDefinition.ID);
            int faces = 0;
            int files = 0;
            boolean inside = true;
            try (var list = Files.list(folder)) {
                for (Path file : list.toList()) {
                    if (file.getFileName().toString().startsWith("sky_")) {
                        continue;   // 技に使う飾りは、体の面の数に含めない
                    }
                    String text = Files.readString(file);
                    files++;
                    faces += text.split("\"uv\"", -1).length - 1;
                    Matcher corner = CORNER.matcher(text);
                    while (corner.find()) {
                        for (String value : corner.group(1).split(",")) {
                            double at = Double.parseDouble(value.trim());
                            inside &= at >= -16 && at <= 32;
                        }
                    }
                }
            }
            check.accept("織女のモデルは" + PARTS + "個ある（" + files + "）", files == PARTS);
            check.accept("織女の面は " + FACE_LIMIT + " 枚まで（" + faces + "）", faces > 5_000 && faces <= FACE_LIMIT);
            check.accept("織女のモデルは、クライアントが読める座標（−16〜32）に収まる", inside);
            String dispatch = Files.readString(pack.resolve("assets/minecraft/items/paper.json"));
            Rig rig = WeaverDefinition.rig();
            for (WeaverProps.Prop prop : WeaverProps.Prop.values()) {
                int count = Files.readString(folder.resolve(prop.file + ".json")).split("\"uv\"", -1).length - 1;
                int limit = prop == WeaverProps.Prop.COCOON ? 1200 : prop == WeaverProps.Prop.MOON ? 300 : 80;
                check.accept("織女の" + prop + "の面は " + limit + " 枚まで（" + count + "）", count > 0 && count <= limit);
                check.accept("織女の" + prop + "には、配布のモデルがある",
                        dispatch.contains("\"threshold\": " + prop.id + ","));
            }
            check.accept("織女の部位には、すべて配布のモデルがある", rig.partNames().stream().map(rig::part)
                    .allMatch(part -> dispatch.contains("\"threshold\": " + part.modelId() + ",")));
        } catch (IOException e) {
            check.accept("織女のモデルが読める（" + e + "）", false);
        }
    }

    // ------------------------------------------------------------ 技

    /** 身振りは立ち姿から始まり立ち姿で終わり、途中で飛ばず、手が体の届く所に収まる。 */
    private static void gestures(BiConsumer<String, Boolean> check) {
        Rig rig = WeaverDefinition.rig();
        for (Eminence skill : Eminence.values()) {
            Animation animation = WeaverDefinition.gesture(skill);
            double jump = 0;
            for (int tick = 0; tick < skill.length(); tick++) {
                jump = Math.max(jump, widest(rig, animation, tick, animation, tick + 1));
            }
            double ends = Math.max(widest(rig, animation, 0, WeaverDefinition.idle(), 0),
                    widest(rig, animation, skill.length(), WeaverDefinition.idle(), 0));
            check.accept("織女の" + skill.title() + "は1tickで飛ばない（" + String.format("%.2f", jump) + "）", jump < 0.65);
            check.accept("織女の" + skill.title() + "は立ち姿から始まり立ち姿で終わる", ends < 0.01);
            double worst = 0;
            for (int form = 0; form < 3; form++) {
                Animation stride = WeaverDefinition.gesture(skill, form);
                for (int tick = 0; tick < skill.length(); tick++) {
                    worst = Math.max(worst, widest(rig, stride, tick, stride, tick + 1));
                }
                worst = Math.max(worst, widest(rig, stride, 0, WeaverDefinition.glide(form), 0));
            }
            check.accept("織女の" + skill.title() + "は歩きながらでも1tickで飛ばない（"
                    + String.format("%.2f", worst) + "）", worst < 0.75);
        }
    }

    private static double widest(Rig rig, Animation a, int at, Animation b, int then) {
        List<Skeleton.Placement> from = Skeleton.placements(rig, a, at);
        List<Skeleton.Placement> to = Skeleton.placements(rig, b, then);
        double gap = 0;
        for (int i = 0; i < from.size(); i++) {
            gap = Math.max(gap, from.get(i).translation().minus(to.get(i).translation()).length());
        }
        return gap;
    }

    private static final Loom.Field FIELD = new Loom.Field(new Vec3(100, 64, -40), 30);

    private static Loom.Target target(java.util.Random random, double far) {
        double angle = random.nextDouble() * 2 * Math.PI;
        double turn = random.nextDouble() * 2 * Math.PI;
        double r = random.nextDouble() * far;
        return new Loom.Target(FIELD.center().plus(new Vec3(Math.cos(angle) * r, 0, Math.sin(angle) * r)),
                new Vec3(Math.cos(turn), 0, Math.sin(turn)));
    }

    private static void looms(BiConsumer<String, Boolean> check) {
        java.util.Random random = new java.util.Random(7);
        boolean counts = true;
        boolean shapes = true;
        boolean aimed = true;
        int threatened = 0;
        int people = 0;
        boolean capped = true;
        boolean refuge = true;
        boolean hopped = true;
        int hops = 0;
        int launches = 0;
        for (int round = 0; round < 1500; round++) {
            int form = round % 3;
            Loom loom = new Loom(random);
            List<Loom.Target> targets = java.util.stream.IntStream.range(0, 1 + round % 4)
                    .mapToObj(i -> target(random, 27)).toList();
            Vec3 weaver = target(random, 24).feet();
            for (Eminence skill : List.of(Eminence.SUNLIGHT, Eminence.TWILIGHT, Eminence.NIGHTLIGHT, Eminence.DAYLIGHT)) {
                List<Strand> laid = loom.lay(skill, form, FIELD, weaver, targets);
                counts &= laid.size() == skill.count(form);
                capped &= loom.strands().size() <= Loom.capacity(form);
                int[] near = new int[targets.size()];
                for (Strand strand : laid) {
                    Vec3 way = strand.to().minus(strand.from());
                    double level = Math.hypot(way.x(), way.z());
                    double tilt = Math.toDegrees(Math.atan2(level, Math.abs(way.y())));
                    shapes &= switch (skill) {
                        case SUNLIGHT -> way.y() < 0 && tilt > 19.9 && tilt < 55.1;
                        case DAYLIGHT -> way.y() > 0 && tilt > 19.9 && tilt < 55.1;
                        case TWILIGHT -> way.y() == 0 && level <= Loom.REACH
                                && strand.from().y() == FIELD.center().y() + Loom.LEVEL;
                        default -> level == 0 && Math.abs(way.y()) == Loom.SKY;
                    };
                    Vec3 foot = skill == Eminence.SUNLIGHT ? strand.to() : strand.from();
                    for (int i = 0; i < near.length; i++) {
                        near[i] += targets.get(i).feet().minus(foot).length() < 2.9 ? 1 : 0;
                    }
                }
                if (skill == Eminence.SUNLIGHT || skill == Eminence.DAYLIGHT) {
                    aimed &= java.util.Arrays.stream(near).allMatch(each -> each <= 1);
                    threatened += java.util.Arrays.stream(near).sum();
                    people += near.length;
                }
            }
            for (Luminary.Kind kind : Luminary.Kind.values()) {
                Eminence skill = kind == Luminary.Kind.STAR ? Eminence.STARLIGHT : Eminence.MOONLIGHT;
                List<Luminary> out = loom.launch(kind, skill.count(form), form > 0, FIELD, targets);
                launches += out.size();
                for (Luminary each : out) {
                    if (each.strands().size() > 1) {
                        hops++;
                        hopped &= kind == Luminary.Kind.STAR && each.strands().size() == 2
                                && each.path().get(1).minus(each.path().get(2)).length() <= Loom.CROSSING + 1e-9;
                    }
                }
            }
            for (Loom.Target each : targets) {
                refuge &= Loom.refuge(each.feet(), loom.running(), FIELD) != null;
            }
            Set<Integer> used = new HashSet<>();
            for (Luminary each : loom.running()) {
                for (int id : each.strands()) {
                    refuge &= used.add(id);
                }
            }
        }
        check.accept("織女の糸は、技ごとに決まった本数が張られる", counts);
        check.accept("織女の糸は、上から・下から・水平・垂直の向きどおりに張られる", shapes);
        check.accept("人の足元に立つ斜めの糸は、1回につき1人1本まで", aimed);
        double share = 100.0 * threatened / people;
        check.accept("人数が増えても、斜めの糸は7割以上の人を狙う（" + String.format("%.0f", share) + "%）", share >= 70);
        check.accept("織女の糸は、段階ごとの上限（8・12・16本）を超えない", capped);
        check.accept("星と月が走っても、6ブロック以内に必ず逃げ場がある。同じ糸は二度走らない", refuge);
        check.accept("星は交わる糸へ1回だけ乗り移る（" + hops + " / " + launches + "）", hopped && hops > 100);

        Loom loom = new Loom(random);
        Loom.Target alone = new Loom.Target(FIELD.center(), new Vec3(1, 0, 0));
        loom.lay(Eminence.NIGHTLIGHT, 1, FIELD, FIELD.center(), List.of(alone));
        Luminary star = loom.launch(Luminary.Kind.STAR, 1, false, FIELD, List.of()).get(0);
        int still = 0;
        while (star.at().equals(star.path().get(0))) {
            star.step();
            still++;
        }
        int ran = 1;
        while (!star.done()) {
            star.step();
            ran++;
        }
        check.accept("星は24tickの予告のあとに走り出す（" + (still - 1) + "）", still - 1 == 24);
        check.accept("星は毎秒30ブロックで走る（14ブロックを " + ran + "tick）", ran == 10);
        loom.tick();
        check.accept("星が走り終えた糸は消える", loom.strands().size() == 1 && loom.running().isEmpty());
        Luminary moon = loom.launch(Luminary.Kind.MOON, 1, false, FIELD, List.of()).get(0);
        int slow = 0;
        while (!moon.done()) {
            moon.step();
            slow++;
        }
        check.accept("月は毎秒4ブロックで進み、人の走り（5.6）より遅い（" + slow + "tick）",
                Math.abs(slow - 30 - 70) <= 1 && Luminary.Kind.MOON.speed() * 20 < 5.6);
        loom.tick();
        check.accept("月が渡り終えた糸も消える", loom.strands().isEmpty());

        // 予告が出てから、反応に10tickかかっても、走れば避けられる
        double run = 5.6 / 20;
        for (Luminary.Kind kind : Luminary.Kind.values()) {
            double need = (kind.radius() + Luminary.BODY_HALF) / run;
            check.accept("織女の" + kind + "は、予告のあいだに横へ避けられる（" + String.format("%.1f", need) + " / "
                    + (kind.warn() - 10) + "tick）", need <= kind.warn() - 10);
        }
    }

    /** 実際の流れで回し、2つの拍・連続の割合・弱点の開き方を確かめる。 */
    private static void rites(BiConsumer<String, Boolean> check) {
        for (int form = 0; form < 3; form++) {
            java.util.Random random = new java.util.Random(11 + form);
            WeaverRite rite = new WeaverRite(random);
            Loom loom = new Loom(random);
            rite.restart(WeaverDefinition.PHASE_REST_TICKS);
            Loom.Target target = new Loom.Target(FIELD.center().plus(new Vec3(5, 0, 0)), new Vec3(0, 0, 1));
            Set<Eminence> seen = new HashSet<>();
            int[] chains = new int[WeaverRite.CHAIN_LIMIT + 1];
            int lastLay = -1;
            int lastRun = -1;
            int chain = 0;
            int late = 0;
            int runs = 0;
            int empty = 0;
            int lures = 0;
            int exhausted = 0;
            boolean laying = true;
            boolean spaced = true;
            boolean released = true;
            boolean mixed = false;
            Map<Eminence, Integer> begun = new java.util.EnumMap<>(Eminence.class);
            int total = 60_000;
            for (int tick = 0; tick < total; tick++) {
                loom.running().forEach(Luminary::step);
                loom.tick();
                List<Eminence> now = new java.util.ArrayList<>();
                for (WeaverRite.Beat beat : rite.tick(form, true, loom.idle().size(), !loom.running().isEmpty())) {
                    Eminence skill = beat.skill();
                    if (beat.released()) {
                        // 月の構えは連続の間隔より長いので、発動の時刻が上書きされる。糸を張る技だけで確かめる
                        released &= skill.role() != Eminence.Role.LAY || tick - begun.get(skill) == skill.release();
                        if (skill.role() == Eminence.Role.LAY) {
                            loom.lay(skill, form, FIELD, FIELD.center(), List.of(target));
                        }
                        continue;
                    }
                    begun.put(skill, tick);
                    seen.add(skill);
                    switch (skill.role()) {
                        case LAY -> {
                            laying &= lastLay < 0 || tick - lastLay == 60;
                            lastLay = tick;
                        }
                        case RUN -> {
                            int gap = tick - lastRun;
                            if (lastRun >= 0 && gap >= WeaverRite.RUN_TICKS) {
                                chains[chain]++;
                                chain = 0;
                                late += gap > WeaverRite.RUN_TICKS ? 1 : 0;
                            } else if (lastRun >= 0) {
                                late += gap > WeaverRite.CHAIN_TICKS ? 1 : 0;
                                spaced &= gap >= WeaverRite.CHAIN_TICKS;
                            }
                            chain++;
                            runs++;
                            lastRun = tick;
                            now.add(skill);
                        }
                        case LURE -> lures++;
                    }
                }
                for (Eminence skill : now) {
                    empty += loom.launch(skill == Eminence.STARLIGHT ? Luminary.Kind.STAR : Luminary.Kind.MOON,
                            skill.count(form), form > 0, FIELD, List.of(target)).isEmpty() ? 1 : 0;
                }
                mixed |= loom.running().stream().map(Luminary::kind).distinct().count() == 2;
                exhausted += rite.exhausted() ? 1 : 0;
            }
            int rounds = java.util.Arrays.stream(chains).sum();
            String name = "織女の第" + (form + 1) + "形態は、";
            check.accept(name + "糸を張る技がちょうど3秒ごとに出る", laying && released);
            check.accept(name + "攻撃技が5秒ごと、連続は1.4秒ごとに出る（糸を待って遅れたのは " + late + " / " + runs + "）",
                    spaced && late * 20 <= runs);
            check.accept(name + "攻撃技の連続は最大4回で、割合が60%の判定どおり（1〜4回: " + percent(chains, rounds) + "）",
                    chains[0] == 0 && near(chains[1], rounds, 0.4) && near(chains[2], rounds, 0.24)
                            && near(chains[3], rounds, 0.144) && near(chains[4], rounds, 0.216));
            check.accept(name + "4回連続を出し切るたびに、1回だけ手が止まる（" + exhausted + " / " + chains[4] + "）",
                    Math.abs(exhausted - chains[4]) <= 1);
            double every = total / 20.0 / lures;
            check.accept(name + "スポットライトが出る（" + String.format("%.0f", every) + "秒ごと）", every > 15 && every < 35);
            check.accept(name + "星も月も出ない空振りが少ない（" + empty + " / " + runs + "）", empty * 50 <= runs);
            check.accept(name + "決まった技だけを使う（" + seen.size() + "）", seen.size() == (form == 0 ? 4 : 7)
                    && (form > 0 || !seen.contains(Eminence.MOONLIGHT)));
            check.accept(name + (form == 0 ? "星だけが走る" : "星と月が同時に走ることがある"), mixed == form > 0);
        }
    }

    private static boolean near(int count, int total, double share) {
        return Math.abs((double) count / total - share) < 0.06;
    }

    private static String percent(int[] chains, int rounds) {
        StringBuilder text = new StringBuilder();
        for (int i = 1; i < chains.length; i++) {
            text.append(i == 1 ? "" : "・").append(Math.round(100.0 * chains[i] / rounds)).append('%');
        }
        return text.toString();
    }

    private static void species(BiConsumer<String, Boolean> check) {
        RaidSpecies boss = WeaverDefinition.boss();
        check.accept("織女の段階は 100・66・33%", boss.phases().stream().map(RaidSpecies.Phase::healthThreshold)
                .toList().equals(List.of(100, 66, 33)));
        check.accept("織女の第一形態の技は4つ、第二形態からは7つ", boss.phases().get(0).motions().size() == 4
                && boss.phases().get(1).motions().size() == 7);
        Rig rig = WeaverDefinition.rig();
        check.accept("織女の弱点は頭だけで、露出中だけ2.5倍になる", rig.partNames().stream().map(rig::part)
                .filter(Rig.Part::isWeakPoint).allMatch(part -> part.name().equals("頭")
                        && part.gate() == Rig.Gate.ON_EXPOSURE && part.vulnerability() == 2.5));
        check.accept("織女の蜘蛛の脚と布には、当たり判定が無い", rig.partNames().stream().map(rig::part)
                .filter(part -> !part.decoration()).map(Rig.Part::name).collect(java.util.stream.Collectors.toSet())
                .equals(WeaverDefinition.STRUCK));
        check.accept("織女のドロップは「綻び」の名で渡される", RaidDrop.title(WeaverDefinition.ID).equals("綻び")
                && RaidDrop.bossName(WeaverDefinition.ID).equals("綻びの織女"));
    }
}
