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
    private static final int FACE_LIMIT = 15_000;

    private WeaverTests() {
    }

    public static void run(BiConsumer<String, Boolean> check) {
        shape(check);
        loops(check);
        pack(check);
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
            fits &= ids.add(part.modelId()) && part.modelId() >= 6001 && part.modelId() <= 6022;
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
                        if (name.endsWith("旗")) {
                            low = Math.min(low, y);
                        }
                        if (name.startsWith("第")) {
                            wide = Math.max(wide, Math.abs(x));
                        }
                    }
                }
            }
        }
        check.accept("織女のモデル番号は 6001〜6022 で重ならない", fits && ids.size() == 22);
        check.accept("織女の冠の先は、裾からおよそ4.2ブロックの高さにある（" + String.format("%.2f", top / 16) + "）",
                Math.abs(top / 16 - WeaverDefinition.HEIGHT) < 0.25);
        check.accept("織女の裾は、浮いている高さの中に収まる（" + String.format("%.2f", low / 16) + "）",
                low / 16 > -WeaverDefinition.HOVER * 0.5);
        check.accept("織女の立ち姿の幅は、およそ4.4ブロック（" + String.format("%.2f", wide * 2 / 16) + "）",
                Math.abs(wide * 2 / 16 - 4.4) < 0.3);
    }

    /** 繰り返しの終わりと始まりで、姿が飛ばない。 */
    private static void loops(BiConsumer<String, Boolean> check) {
        Rig rig = WeaverDefinition.rig();
        for (Animation animation : List.of(WeaverDefinition.idle(), WeaverDefinition.glide())) {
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
                    + String.format("%.3f / 最大 %.3f", gap, widest) + "）", gap <= widest && widest < 0.35);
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
            check.accept("織女のモデルは22個ある（" + files + "）", files == 22);
            check.accept("織女の面は " + FACE_LIMIT + " 枚まで（" + faces + "）", faces > 5_000 && faces <= FACE_LIMIT);
            check.accept("織女のモデルは、クライアントが読める座標（−16〜32）に収まる", inside);
            String dispatch = Files.readString(pack.resolve("assets/minecraft/items/paper.json"));
            Rig rig = WeaverDefinition.rig();
            check.accept("織女の部位には、すべて配布のモデルがある", rig.partNames().stream().map(rig::part)
                    .allMatch(part -> dispatch.contains("\"threshold\": " + part.modelId() + ",")));
        } catch (IOException e) {
            check.accept("織女のモデルが読める（" + e + "）", false);
        }
    }
}
