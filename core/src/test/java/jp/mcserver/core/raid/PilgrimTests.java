package jp.mcserver.core.raid;

import java.util.HashSet;
import java.util.List;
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
        for (Animation animation : List.of(PilgrimDefinition.idle(), PilgrimDefinition.walk())) {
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
