package jp.mcserver.core.raid;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;

/** 覇権の狂王の体型と、戦場の規則の検証（`raid_species.md` §3）。 */
public final class MadKingTests {

    private MadKingTests() {
    }

    public static void run(BiConsumer<String, Boolean> check) {
        proportions(check);
        cells(check);
        structures(check);
        army(check);
        decrees(check);
        relocation(check);
        drops(check);
    }

    /** 頭身。王冠の尖塔は数えない。構えの姿勢で膝を曲げていても7を下回らないこと。 */
    private static void proportions(BiConsumer<String, Boolean> check) {
        double head = MadKingDefinition.headLength();
        check.accept("狂王は直立で7頭身半ある", MadKingDefinition.crownOfHead() / head >= 7.5);
        double lowest = Double.MAX_VALUE;
        RaidSpecies.Phase phase = MadKingDefinition.phaseOne();
        for (int tick = 0; tick <= 40; tick++) {
            for (Skeleton.Placement at : Skeleton.placements(phase.rig().orElseThrow(),
                    phase.behavior().idleAnimation().orElseThrow(), tick)) {
                if (at.part().equals("王冠")) {
                    lowest = Math.min(lowest, at.translation().y() + 0.85 / 16
                            * MadKingDefinition.size("王冠"));
                }
            }
        }
        check.accept("狂王は構えていても7頭身を下回らない（" + String.format("%.2f", lowest / head) + "）",
                lowest / head >= 7);
    }

    private static void cells(BiConsumer<String, Boolean> check) {
        boolean covered = true;
        for (double x = -29.5; x < 30; x++) {
            for (double z = -29.5; z < 30; z++) {
                double r = Math.hypot(x, z);
                covered &= (RoyalField.cellAt(x, z) != null) == (r <= RoyalField.OUTER_RADIUS);
            }
        }
        check.accept("召し上げの区画は、床を隙間なく覆う", covered);

        // 床の板は、規則が見る区画とブロック単位でぴったり同じ形になる
        boolean same = true;
        for (RoyalField.Cell cell : RoyalField.Cell.values()) {
            Set<Long> painted = new HashSet<>();
            for (RoyalField.Strip strip : RoyalField.strips(cell, 1)) {
                for (int i = 0; i < Math.round(strip.length()); i++) {
                    same &= painted.add((long) Math.floor(strip.x()) * 1000
                            + (long) Math.floor(strip.z() + i));
                }
            }
            Set<Long> ruled = new HashSet<>();
            for (int x = -31; x <= 30; x++) {
                for (int z = -31; z <= 30; z++) {
                    if (RoyalField.cellAt(x + 0.5, z + 0.5) == cell) {
                        ruled.add(x * 1000L + z);
                    }
                }
            }
            same &= painted.equals(ruled);
        }
        check.accept("光る床の形と、焼かれる床の形が一致する", same);

        Random random = new Random(1);
        boolean fair = true;
        boolean fresh = true;
        for (String phase : List.of(MadKingDefinition.SIEGE, MadKingDefinition.COLLAPSE)) {
            Set<RoyalField.Cell> lost = MadKingDefinition.COLLAPSE.equals(phase)
                    ? RoyalField.outerRing() : EnumSet.noneOf(RoyalField.Cell.class);
            for (int i = 0; i < 400; i++) {
                Set<RoyalField.Cell> occupied = EnumSet.noneOf(RoyalField.Cell.class);
                for (RoyalField.Cell cell : RoyalField.Cell.values()) {
                    if (random.nextInt(4) == 0) {
                        occupied.add(cell);
                    }
                }
                Set<RoyalField.Cell> taken = RoyalField.choose(RoyalField.takenCount(phase,
                        random.nextBoolean()), lost, occupied, random);
                fair &= RoyalField.fair(taken, lost);
                fresh &= !taken.isEmpty() && taken.stream().noneMatch(lost::contains);
            }
        }
        check.accept("奪う床はいつも逃げ道を残す", fair);
        check.accept("奪う床は必ず選ばれ、失われた床とは重ならない", fresh);
        check.accept("第一形態では床を奪わない",
                RoyalField.takenCount(MadKingDefinition.AUDIENCE, false) == 0);
    }

    private static void structures(BiConsumer<String, Boolean> check) {
        Random random = new Random(2);
        boolean inside = true;
        boolean clear = true;
        int found = 0;
        for (int i = 0; i < 300; i++) {
            double px = random.nextDouble() * 40 - 20;
            double pz = random.nextDouble() * 40 - 20;
            List<Bulwark.Site> standing = new ArrayList<>();
            Set<RoyalField.Cell> closed = RoyalField.choose(2, Set.of(), Set.of(), random);
            for (Bulwark.Kind kind : List.of(Bulwark.Kind.WALL, Bulwark.Kind.PLATFORM,
                    Bulwark.Kind.WALL)) {
                Bulwark.Site site = Bulwark.choose(kind, standing, closed,
                        (x, z) -> Math.hypot(px - x, pz - z), 26, random);
                if (site == null) {
                    continue;
                }
                found++;
                standing.add(site);
                clear &= !Bulwark.blocked(site, closed);
                for (Bulwark.Cube cube : Bulwark.cubes(site)) {
                    inside &= Math.hypot(cube.x() + 0.5, cube.z() + 0.5) < RoyalField.OUTER_RADIUS
                            && cube.y() >= 0 && cube.y() < Bulwark.WALL_HEIGHT;
                }
            }
        }
        check.accept("城壁と高台は床の内側にだけ立つ", inside);
        check.accept("城壁と高台は、奪われる床の逃げ道をふさがない", clear);
        check.accept("城壁と高台の置き場所はたいてい見つかる（" + found + "/900）", found > 700);

        // 高台は、跳べば1段ずつ登れる
        Set<Integer> heights = Bulwark.cubes(new Bulwark.Site(Bulwark.Kind.PLATFORM, 0, 0, true))
                .stream().map(Bulwark.Cube::y).collect(Collectors.toSet());
        check.accept("高台は2段で、下の段から登れる", heights.equals(Set.of(0, 1))
                && Bulwark.STEP_RADIUS > Bulwark.PLATFORM_RADIUS);
        check.accept("高台の上には波が届かず、床には届く",
                !RoyalField.waveReaches(Bulwark.PLATFORM_HEIGHT) && RoyalField.waveReaches(0));
    }

    private static void army(BiConsumer<String, Boolean> check) {
        Random random = new Random(3);
        PhantomArmy.Kind last = null;
        boolean repeats = false;
        Set<PhantomArmy.Kind> seen = EnumSet.noneOf(PhantomArmy.Kind.class);
        for (int i = 0; i < 400; i++) {
            PhantomArmy.Kind kind = PhantomArmy.pick(last, MadKingDefinition.SIEGE, false, true,
                    random);
            repeats |= kind == last;
            seen.add(kind);
            last = kind;
        }
        check.accept("同じ軍勢は続けて来ない", !repeats);
        check.accept("第二形態では4種類の軍勢がすべて来る", seen.size() == 4);
        check.accept("王の軍勢は予告が1.5秒以上ある", PhantomArmy.Spears.WARNING_TICKS >= 30
                && PhantomArmy.Volley.WARNING_TICKS >= 30 && PhantomArmy.Cavalry.WARNING_TICKS >= 30
                && PhantomArmy.Stones.WARNING_TICKS >= 30);
        check.accept("王の歩みは遅く、歩いて逃げる相手にも追いつかない",
                MadKingDefinition.MOVE_SPEED <= 4.3 / 2);
        check.accept("魔法陣は2秒で消え、騎兵が走り出すまでに閉じる", PhantomArmy.CIRCLE_TICKS == 40
                && PhantomArmy.CIRCLE_TICKS <= PhantomArmy.Cavalry.WARNING_TICKS);
        check.accept("魔法陣は第二形態から出る", !PhantomArmy.circled(MadKingDefinition.AUDIENCE)
                && PhantomArmy.circled(MadKingDefinition.SIEGE)
                && PhantomArmy.circled(MadKingDefinition.COLLAPSE));
        check.accept("槍兵と弓兵は2秒かけて、順に崩れて消える", PhantomArmy.FADE_TICKS == 40
                && PhantomArmy.fadeStage(0, 4) == 0 && PhantomArmy.fadeStage(10, 4) == 1
                && PhantomArmy.fadeStage(39, 4) == 3 && PhantomArmy.fadeStage(40, 4) == 3);
        List<Integer> props = new ArrayList<>(List.of(MadKingDefinition.THRONE_MODEL,
                MadKingDefinition.SPEARMAN_MODEL, MadKingDefinition.ARCHER_MODEL,
                MadKingDefinition.ARROW_MODEL, MadKingDefinition.STONE_MODEL,
                MadKingDefinition.CIRCLE_MODEL));
        props.addAll(MadKingDefinition.RIDER_FRAMES);
        props.addAll(MadKingDefinition.SPEARMAN_FADES);
        props.addAll(MadKingDefinition.ARCHER_FADES);
        check.accept("飾りのモデル番号は重ならない", Set.copyOf(props).size() == props.size());
        check.accept("騎馬の列のあいだには、人の立てる隙間がある",
                PhantomArmy.Cavalry.SPACING - 2 * PhantomArmy.Cavalry.HALF_WIDTH >= 1.6);
    }

    private static void decrees(BiConsumer<String, Boolean> check) {
        check.accept("ひざまずけ は、しゃがめば従ったことになる",
                RoyalDecree.KNEEL.obeyed(true, 20) && !RoyalDecree.KNEEL.obeyed(false, 0));
        check.accept("来たれ・去れ は、距離で決まる",
                RoyalDecree.COME.obeyed(false, 5) && !RoyalDecree.COME.obeyed(false, 20)
                        && RoyalDecree.LEAVE.obeyed(false, 20) && !RoyalDecree.LEAVE.obeyed(false, 5));
        Random random = new Random(4);
        RoyalDecree last = null;
        boolean repeats = false;
        for (int i = 0; i < 100; i++) {
            RoyalDecree next = RoyalDecree.pick(last, random);
            repeats |= next == last;
            last = next;
        }
        check.accept("同じ勅命は続けて出ない", !repeats);
    }

    /** 遷都。高台がせり上がってから波が来るまでに、どこからでも登れること。 */
    private static void relocation(BiConsumer<String, Boolean> check) {
        double farthest = 0;
        for (double x = -29; x <= 29; x++) {
            for (double z = -29; z <= 29; z++) {
                if (Math.hypot(x, z) > 29) {
                    continue;
                }
                double near = Double.MAX_VALUE;
                for (int i = 0; i < RoyalField.Relocation.PLATFORMS; i++) {
                    double[] at = RoyalField.Relocation.platform(i, 0);
                    near = Math.min(near, Math.hypot(at[0] - x, at[1] - z));
                }
                farthest = Math.max(farthest, near - Bulwark.STEP_RADIUS);
            }
        }
        // 走る速さは毎秒5.6ブロック。登る跳躍に10tickみておく
        double ticks = farthest / 5.6 * 20 + 10;
        check.accept("遷都の波は、一番遠くからでも高台へ間に合う（必要 " + Math.round(ticks) + "tick）",
                ticks < RoyalField.Relocation.WAVE_TICK - RoyalField.Relocation.STRIKE_TICK
                        + RoyalField.Relocation.PLATFORM_DISTANCE);
    }

    private static void drops(BiConsumer<String, Boolean> check) {
        List<RaidDrop.Grant> king = RaidDrop.roll(new Random(5), MadKingDefinition.ID);
        List<RaidDrop.Grant> knight = RaidDrop.roll(new Random(5), "knight");
        check.accept("ドロップの中身は、どの個体も同じ決まりである", king.stream()
                .map(RaidDrop.Grant::id).toList().equals(knight.stream().map(RaidDrop.Grant::id)
                        .toList()));
        check.accept("狂王のドロップに、騎士の名前が混ざらない", king.stream()
                .noneMatch(grant -> grant.displayName().contains("反骨裂き"))
                && king.stream().anyMatch(grant -> grant.displayName().contains("狂王")));
        check.accept("騎士のドロップの名前は変わらない", knight.stream()
                .anyMatch(grant -> grant.displayName().contains("反骨裂き")));
    }
}
