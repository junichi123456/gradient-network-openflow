package jp.mcserver.core.raid;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;

/** 追憶の近衛の検証（`raid_species.md` §6）。 */
public final class AttendantTests {

    private AttendantTests() {
    }

    public static void run(BiConsumer<String, Boolean> check) {
        AttendantDefinition.useAuthoredModels(true);
        try {
            moves(check);
            phases(check);
            weakPoint(check);
            shift(check);
        } finally {
            AttendantDefinition.useAuthoredModels(false);
        }
        RaidSpecies vanilla = AttendantDefinition.boss();
        check.accept("近衛: 描いたモデルが無くても組める", vanilla.phases().size() == 3);
        scenes(check);
    }

    /** どの場所のどの形態でも、動きが共通の検査を通る。 */
    private static void moves(BiConsumer<String, Boolean> check) {
        Map<RaidSpecies, Double> bosses = new LinkedHashMap<>();
        for (MemoryScene scene : MemoryScene.values()) {
            bosses.put(new RaidSpecies("memory", scene.title(), 1, AttendantDefinition.rig(false, scene.arm()),
                    List.of(AttendantDefinition.stage(1, scene), AttendantDefinition.stage(2, scene),
                            AttendantDefinition.stage(3, scene))), AttendantDefinition.WEAPON_REACH);
        }
        DuelPortTests.moves((name, passed) -> check.accept("近衛: " + name, passed), bosses);
    }

    private static void phases(BiConsumer<String, Boolean> check) {
        RaidSpecies boss = AttendantDefinition.boss();
        check.accept("近衛: 残り80%で第二形態、60%で第三形態へ移る",
                boss.phaseAt(100) == boss.phases().get(0) && boss.phaseAt(81) == boss.phases().get(0)
                        && boss.phaseAt(80) == boss.phases().get(1) && boss.phaseAt(61) == boss.phases().get(1)
                        && boss.phaseAt(60) == boss.phases().get(2) && boss.phaseAt(0) == boss.phases().get(2));
        Set<AttendantDefinition.Arm> arms = new HashSet<>();
        AttendantDefinition.route(3).forEach(scene -> arms.add(scene.arm()));
        check.accept("近衛: 第三形態は5か所を巡り、武器は5種とも違う", arms.size() == 5
                && AttendantDefinition.route(3).size() == MemoryScene.values().length);
        check.accept("近衛: 第一形態は王宮だけ、第二形態は花屋と王宮を行き来する",
                AttendantDefinition.route(1).equals(List.of(MemoryScene.PALACE))
                        && Set.copyOf(AttendantDefinition.route(2)).equals(Set.of(MemoryScene.PALACE, MemoryScene.FLORIST)));
        for (MemoryScene scene : MemoryScene.values()) {
            RaidSpecies.Phase stage = AttendantDefinition.stage(3, scene);
            boolean combo = stage.motions().stream().filter(motion -> AttendantDefinition.COMBOS.contains(motion.name()))
                    .count() == 1;
            boolean far = stage.motions().stream().anyMatch(motion -> motion.usage().maxRange() >= 12);
            check.accept("近衛: " + scene.title() + "の武器は、連撃を1つと、離れた相手に届く技を持つ", combo && far);
        }
        Set<Integer> ids = new HashSet<>();
        for (MemoryScene scene : MemoryScene.values()) {
            for (int form = 1; form <= 3; form++) {
                Rig rig = AttendantDefinition.stage(form, scene).rig().orElseThrow();
                rig.partNames().forEach(name -> ids.add(rig.part(name).modelId()));
            }
        }
        check.accept("近衛: モデルの番号は7001〜7047に収まる", ids.stream().allMatch(id -> id > 7000 && id < 7048));
    }

    private static void weakPoint(BiConsumer<String, Boolean> check) {
        for (MemoryScene scene : MemoryScene.values()) {
            MotionSpec combo = AttendantDefinition.stage(3, scene).motions().stream()
                    .filter(motion -> AttendantDefinition.COMBOS.contains(motion.name())).findFirst().orElseThrow();
            int length = combo.animation().durationTicks();
            check.accept("近衛: " + combo.name() + "は、近くで最後まで避けきると頭が開く",
                    AttendantDefinition.weathered(combo, false, length)
                            && !AttendantDefinition.weathered(combo, true, length)
                            && !AttendantDefinition.weathered(combo, false, length / 3));
            double chased = 0;
            boolean still = true;
            for (int tick = 0; tick <= length; tick++) {
                if (AttendantDefinition.closing(combo, tick)) {
                    chased += AttendantDefinition.CHASE_BLOCKS_PER_TICK;
                    still &= !AttendantDefinition.committed(combo, tick);
                }
            }
            double hits = combo.damageWindows().stream().mapToDouble(window -> window.damage().max()).sum();
            check.accept(String.format("近衛: %sは%.1fブロック追い、全部当たると%.0f", combo.name(), chased, hits),
                    still && chased > 3 && chased < 20 && hits >= 45 && hits <= 75);
        }
        check.accept("近衛: 詰め寄る速さは、人の歩き（0.216）より遅い", AttendantDefinition.CHASE_BLOCKS_PER_TICK < 0.216);
        check.accept("近衛: 連撃でない技では、詰め寄らず頭も開かない", AttendantDefinition.stage(1, MemoryScene.PALACE).motions().stream()
                .filter(motion -> !AttendantDefinition.COMBOS.contains(motion.name()))
                .noneMatch(motion -> AttendantDefinition.closing(motion, 10)
                        || AttendantDefinition.weathered(motion, false, 999)));
    }

    private static void shift(BiConsumer<String, Boolean> check) {
        boolean fits = true;
        for (MemoryScene scene : MemoryScene.values()) {
            MotionSpec shift = AttendantDefinition.shift(scene.arm(), true);
            shift.validateAgainst(AttendantDefinition.rig(true, scene.arm()));
            fits &= shift.damageWindows().isEmpty() && shift.animation().durationTicks() > AttendantDefinition.SHIFT_CUT;
        }
        check.accept("近衛: 次元送りは攻撃を伴わず、2秒以上前から予告される", fits && AttendantDefinition.SHIFT_CUT >= 40);
    }

    // ------------------------------------------------------------ 景色

    private static void scenes(BiConsumer<String, Boolean> check) {
        for (MemoryScene scene : MemoryScene.values()) {
            Map<MemoryScene.Cell, String> blocks = scene.blocks();
            boolean inside = true;
            String blocking = "";
            String unfit = "";
            Set<String> open = new HashSet<>();
            for (var entry : blocks.entrySet()) {
                MemoryScene.Cell at = entry.getKey();
                inside &= Math.hypot(at.x(), at.z()) <= MemoryScene.REACH && at.y() >= 0 && at.y() <= MemoryScene.TOP;
                int ring = Math.max(Math.abs(at.x()), Math.abs(at.z()));
                if (ring <= scene.clear() && at.y() >= 1 && at.y() <= 4 && !MemoryScene.passable(entry.getValue())) {
                    blocking += " " + at.x() + "," + at.y() + "," + at.z() + entry.getValue();
                }
                String name = entry.getValue().replaceAll("\\[.*", "");
                if (List.of("chest", "barrel", "flower_pot", "decorated_pot", "lectern", "campfire", "composter",
                        "chiseled_bookshelf", "sand", "gravel_block", "water", "lava", "fire").contains(name)) {
                    unfit += " " + name;
                }
                if (at.y() == 0) {
                    open.add(at.x() + " " + at.z());
                }
            }
            boolean floored = true;
            for (int x = -scene.half(); x <= scene.half(); x++) {
                for (int z = -scene.half(); z <= scene.half(); z++) {
                    floored &= Math.hypot(x, z) > MemoryScene.REACH || open.contains(x + " " + z);
                }
            }
            check.accept("近衛: " + scene.title() + "は会場の火と天井の内側に収まる（" + blocks.size() + "個）",
                    inside && blocks.size() > 2000 && blocks.size() < 16000);
            check.accept("近衛: " + scene.title() + "の中央にぶつかる物が無い"
                    + blocking.substring(0, Math.min(200, blocking.length())), blocking.isEmpty());
            check.accept("近衛: " + scene.title() + "の床に穴が無く、出し入れできる物も無い" + unfit,
                    floored && unfit.isEmpty());
        }
    }
}
