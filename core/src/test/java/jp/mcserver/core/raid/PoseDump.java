package jp.mcserver.core.raid;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * 姿勢をデータとして書き出す。サーバーを起動せずに見た目を確かめるための入力になる。
 *
 * <p>値は {@link Skeleton#placements} のもの、つまり表示エンティティへ送る変換そのものである。
 *
 * <p>実行: {@code java -cp out jp.mcserver.core.raid.PoseDump 出力先 [種目 段階 モーション tick]...}
 */
public final class PoseDump {

    private PoseDump() {
    }

    public static void main(String[] args) throws IOException {
        KnightDefinition.useAuthoredModels(true);
        HollowGuardDefinition.useAuthoredModels(true);
        MadKingDefinition.useAuthoredModels(true);
        List<String> poses = new ArrayList<>();
        PilgrimDefinition.useAuthoredModels(true);
        WeaverDefinition.useAuthoredModels(true);
        AttendantDefinition.useAuthoredModels(true);
        for (int i = 1; i + 3 < args.length; i += 4) {
            if (args[i].equals("pilgrim")) {
                Rig rig = PilgrimDefinition.rig();
                poses.add(json(rig, Skeleton.placements(rig, pilgrim(args[i + 2]), Integer.parseInt(args[i + 3]))));
                continue;
            }
            if (args[i].equals("weaver")) {
                Rig rig = WeaverDefinition.rig();
                poses.add(json(rig, Skeleton.placements(rig, weaver(args[i + 2]), Integer.parseInt(args[i + 3]))));
                continue;
            }
            if (args[i].equals("attendant")) {
                // 段階の番号の代わりに、武器の名前を受け取る。TWIN1 は第一形態の双直剣
                boolean hooded = !args[i + 1].equals("TWIN1");
                var arm = hooded ? AttendantDefinition.Arm.valueOf(args[i + 1]) : AttendantDefinition.Arm.TWIN;
                Rig rig = AttendantDefinition.rig(hooded, arm);
                String name = args[i + 2];
                Animation animation = args[i + 2].equals("walk") ? AttendantDefinition.walk(hooded, arm)
                        : args[i + 2].equals("idle") ? AttendantDefinition.idle(hooded, arm)
                        : args[i + 2].equals(AttendantDefinition.SHIFT) ? AttendantDefinition.shift(arm, hooded).animation()
                        : AttendantMotions.of(arm, hooded, 20).stream().filter(motion -> motion.name().equals(name))
                        .findFirst().orElseThrow().animation();
                poses.add(json(rig, Skeleton.placements(rig, animation, Integer.parseInt(args[i + 3]))));
                continue;
            }
            RaidSpecies boss = args[i].equals("knight")
                    ? KnightDefinition.boss() : args[i].equals("king")
                    ? MadKingDefinition.boss() : HollowGuardDefinition.boss();
            var phase = boss.phases().get(Integer.parseInt(args[i + 1]) - 1);
            Rig rig = phase.rig().orElseThrow();
            int tick = Integer.parseInt(args[i + 3]);
            String motion = args[i + 2];
            var placements = switch (motion) {
                case "rest" -> Skeleton.placements(rig, java.util.Map.of());
                case "idle" -> Skeleton.placements(rig,
                        phase.behavior().idleAnimation().orElseThrow(), tick);
                case "walk" -> Skeleton.placements(rig,
                        phase.behavior().walkAnimation().orElseThrow(), tick);
                case "遷都" -> Skeleton.placements(rig,
                        MadKingDefinition.relocation().animation(), tick);
                default -> Skeleton.placements(rig, phase.motion(motion).animation(), tick);
            };
            poses.add(json(rig, placements));
        }
        Files.writeString(Path.of(args[0]), "[" + String.join(",\n", poses) + "]",
                StandardCharsets.UTF_8);
    }

    /** 織女の動き。待機・移動・露わのほかは、技の名前（{@link Eminence}）で選ぶ。 */
    private static Animation weaver(String name) {
        return switch (name) {
            case "walk" -> WeaverDefinition.glide(0);
            case "idle" -> WeaverDefinition.idle();
            case "bared" -> WeaverDefinition.bared();
            default -> WeaverDefinition.gesture(Eminence.valueOf(name));
        };
    }

    /** 巡礼者の動き。{@code toll:WELCOME:HELD} の形で、鈴の身振りも選べる。 */
    private static Animation pilgrim(String name) {
        String[] words = name.split(":");
        return switch (words[0]) {
            case "walk" -> PilgrimDefinition.walk();
            case "bared" -> PilgrimDefinition.bared();
            case "toll" -> PilgrimDefinition.gesture(Toll.valueOf(words[1]), PilgrimDefinition.Arm.valueOf(words[2]));
            default -> PilgrimDefinition.idle();
        };
    }

    private static String json(Rig rig, List<Skeleton.Placement> placements) {
        List<String> parts = new ArrayList<>();
        for (Skeleton.Placement at : placements) {
            Rig.Part part = rig.part(at.part());
            if (part.appearance() == null) {
                continue;
            }
            parts.add(String.format(Locale.ROOT,
                    "{\"part\":\"%s\",\"id\":%d,\"scale\":%s,\"at\":[%f,%f,%f],\"turn\":[%f,%f,%f]}",
                    at.part(), part.modelId(), part.appearance().modelScale(),
                    at.translation().x(), at.translation().y(), at.translation().z(),
                    at.rotationDeg().x(), at.rotationDeg().y(), at.rotationDeg().z()));
        }
        return "[" + String.join(",\n", parts) + "]";
    }
}
