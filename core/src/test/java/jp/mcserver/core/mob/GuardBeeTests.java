package jp.mcserver.core.mob;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.BiConsumer;
import jp.mcserver.core.mob.GuardBee.Refusal;
import jp.mcserver.core.mob.GuardBeeBody.Motion;
import jp.mcserver.core.mob.GuardBeeBody.Part;
import jp.mcserver.core.mob.GuardBeeBody.Placed;
import jp.mcserver.core.mob.GuardBeeMind.Act;
import jp.mcserver.core.mob.PixelModel.Box;
import jp.mcserver.core.raid.Vec3;

/** 番蜂の検証（`minecraft_server_spec.md` §1.5）。 */
public final class GuardBeeTests {

    private GuardBeeTests() {
    }

    public static void run(BiConsumer<String, Boolean> check) {
        numbers((name, passed) -> check.accept("番蜂: " + name, passed));
        spawning((name, passed) -> check.accept("番蜂: " + name, passed));
        loot((name, passed) -> check.accept("番蜂: " + name, passed));
        flight((name, passed) -> check.accept("番蜂: " + name, passed));
        mind((name, passed) -> check.accept("番蜂: " + name, passed));
        body((name, passed) -> check.accept("番蜂: " + name, passed));
    }

    private static void numbers(BiConsumer<String, Boolean> check) {
        check.accept("身長2.3・幅0.95・体力150", GuardBee.HEIGHT == 2.3 && GuardBee.WIDTH == 0.95
                && GuardBee.HEALTH == 150);
        // プレイヤーの歩き（属性0.1、入力は係数1で毎秒4.3ブロック）と同じ式で、クリーパーは毎秒約2.75ブロック
        check.accept("速さはクリーパーと同じ（毎秒2.75ブロック）",
                Math.abs(GuardBee.SPEED * 20 - 2.75) < 0.02);
        check.accept("攻撃力と間隔はウィザースケルトンと同じ", GuardBee.DAMAGE == 8 && GuardBee.PUNCH_INTERVAL == 20);
    }

    private static void spawning(BiConsumer<String, Boolean> check) {
        check.accept("夜だけ", GuardBee.night(13_000) && GuardBee.night(18_000) && GuardBee.night(22_999)
                && !GuardBee.night(12_999) && !GuardBee.night(23_000) && !GuardBee.night(6_000)
                && GuardBee.night(24_000 * 5 + 18_000));
        check.accept("条件が揃えば湧く", GuardBee.refusal(18_000, 7, false, 30, 0) == Refusal.NONE);
        check.accept("昼は湧かない", GuardBee.refusal(6_000, 0, false, 30, 0) == Refusal.DAY);
        check.accept("明るさ8では湧かない", GuardBee.refusal(18_000, 8, false, 30, 0) == Refusal.BRIGHT);
        check.accept("同じ巣から2体めは湧かない", GuardBee.refusal(18_000, 4, true, 30, 0) == Refusal.TAKEN);
        check.accept("プレイヤーの目の前と、遠すぎる所には湧かない",
                GuardBee.refusal(18_000, 4, false, 23, 0) == Refusal.NEAR
                        && GuardBee.refusal(18_000, 4, false, 97, 0) == Refusal.FAR);
        check.accept("近くに5体いれば湧かない", GuardBee.refusal(18_000, 4, false, 30, 5) == Refusal.CROWDED);
    }

    private static void loot(BiConsumer<String, Boolean> check) {
        check.accept("コーラスフラワーと、葉・苗木は落とさない", !GuardBee.drops("chorus_flower")
                && !GuardBee.drops("cherry_leaves") && !GuardBee.drops("flowering_azalea_leaves")
                && !GuardBee.drops("mangrove_propagule"));
        check.accept("ほかの花は落とす", GuardBee.drops("dandelion") && GuardBee.drops("wither_rose")
                && GuardBee.drops("torchflower") && GuardBee.drops("spore_blossom") && GuardBee.drops("pitcher_plant"));
        Random random = new Random(7);
        List<String> flowers = List.of("a", "b", "c", "d", "e");
        Map<Integer, Integer> counts = new HashMap<>();
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 3000; i++) {
            List<String> dropped = GuardBee.loot(flowers, random::nextInt);
            counts.merge(dropped.size(), 1, Integer::sum);
            seen.addAll(dropped);
        }
        check.accept("1〜3個が同じくらいの割合で出る", counts.keySet().equals(Set.of(1, 2, 3))
                && counts.values().stream().allMatch(n -> n > 900 && n < 1100));
        check.accept("どの花も出る", seen.size() == flowers.size());
        check.accept("花が無くても落ちない", GuardBee.loot(List.of(), random::nextInt).isEmpty());
    }

    private static void flight(BiConsumer<String, Boolean> check) {
        FlightPath.Space sky = (x, y, z) -> y >= 0;
        Vec3 from = new Vec3(0.5, 0.2, 0.5);
        Vec3 to = new Vec3(8.5, 0.2, 0.5);
        check.accept("空いていればまっすぐ飛ぶ", FlightPath.find(sky, from, to).equals(List.of(to)));

        // 高さ4の壁。上を越えるか、横から回る
        FlightPath.Space wall = (x, y, z) -> y >= 0 && !(x == 4 && y < 4 && Math.abs(z) < 9);
        List<Vec3> over = FlightPath.find(wall, from, to);
        check.accept("壁は回り道をする", over.size() > 3 && near(over.get(over.size() - 1), to, 1));
        check.accept("道筋の途中で体が埋まらない", walks(wall, from, over));

        // 高さ2の穴は、身長2.3では通れない
        FlightPath.Space low = (x, y, z) -> y >= 0 && (x != 4 || y < 2 && z == 0);
        List<Vec3> blocked = FlightPath.find(low, from, to);
        check.accept("高さ2の隙間は通れない", blocked.stream().noneMatch(p -> p.x() > 4));
        FlightPath.Space door = (x, y, z) -> y >= 0 && (x != 4 || y < 3 && z == 0);
        List<Vec3> through = FlightPath.find(door, from, new Vec3(8.5, 0.2, 2.5));
        check.accept("高さ3・幅1の隙間は通れる", !through.isEmpty()
                && near(through.get(through.size() - 1), new Vec3(8.5, 0.2, 2.5), 1) && walks(door, from, through));
        long began = System.nanoTime();
        FlightPath.find((x, y, z) -> y >= 0 && Math.abs(x) < 20 && Math.abs(z) < 20 && y < 20, from,
                new Vec3(60, 0.2, 0));
        check.accept("届かない相手を探しても重くならない", System.nanoTime() - began < 200_000_000L);

        Vec3 velocity = Vec3.ZERO;
        Vec3 at = from;
        double fastest = 0;
        for (int i = 0; i < 200; i++) {
            velocity = FlightPath.steer(velocity.times(0.91), at, to, GuardBee.SPEED);
            fastest = Math.max(fastest, velocity.length());
            at = at.plus(velocity);
        }
        check.accept("目的地に着いて止まり、決めた速さを超えない", near(at, to, 0.05)
                && fastest <= GuardBee.SPEED + 1e-9 && fastest > GuardBee.SPEED * 0.99);
    }

    private static boolean near(Vec3 a, Vec3 b, double reach) {
        return a.minus(b).length() < reach;
    }

    private static boolean walks(FlightPath.Space space, Vec3 from, List<Vec3> path) {
        Vec3 at = from;
        for (Vec3 next : path) {
            if (!FlightPath.clear(space, at, next)) {
                return false;
            }
            at = next;
        }
        return true;
    }

    private static void mind(BiConsumer<String, Boolean> check) {
        GuardBeeMind mind = new GuardBeeMind();
        int swings = 0;
        int strikes = 0;
        int first = -1;
        for (int i = 0; i < 200; i++) {
            Act act = mind.tick(true, true, 1.2, 0);
            if (act == Act.SWING) {
                swings++;
                first = first < 0 ? i : first;
            }
            strikes += act == Act.STRIKE ? 1 : 0;
        }
        check.accept("1秒に1回殴る", swings == 10 && strikes == 10 && first == 0);

        GuardBeeMind dodged = new GuardBeeMind();
        dodged.tick(true, true, 1.5, 0);
        boolean hit = false;
        for (int i = 0; i < GuardBee.PUNCH_LENGTH; i++) {
            hit |= dodged.tick(true, true, 3, 0) == Act.STRIKE;
        }
        check.accept("振りかぶりを見て離れれば当たらない", !hit);

        GuardBeeMind lost = new GuardBeeMind();
        int given = -1;
        for (int i = 0; i < 400 && given < 0; i++) {
            given = lost.tick(true, false, 10, 0) == Act.GIVE_UP ? i : -1;
        }
        check.accept("10秒見えなければ諦める", given == GuardBeeMind.PATIENCE);
        check.accept("遠くへ逃げられたら諦める", new GuardBeeMind().tick(true, true, 29, 0) == Act.GIVE_UP);
        check.accept("壁越しには殴らない", new GuardBeeMind().tick(true, false, 1, 0) == Act.CHASE);
        check.accept("頭上の高い所には届かない", new GuardBeeMind().tick(true, true, 1, 3) == Act.CHASE);
    }

    private static void body(BiConsumer<String, Boolean> check) {
        GuardBeePack pack = new GuardBeePack();
        double[] tall = span(pack, new Motion(1, 0, 0, -1, true, -1));
        check.accept("触角と羽を除いた背の高さが2.3ブロック", Math.abs(tall[1] - tall[0] - 2.3) < 0.15);
        check.accept("足の裏が原点の高さにある", Math.abs(tall[0]) < 0.12);
        check.accept("一般のモブとして軽い（部位17・面1000以下・絵256）", Part.values().length == 17
                && pack.patches.size() <= 1000 && pack.image.getWidth() <= 256);

        double furthest = -9;
        for (int t = 0; t < GuardBee.PUNCH_LENGTH; t++) {
            furthest = Math.max(furthest, fist(t));
        }
        check.accept("拳は当たる瞬間に前へ伸び切っている", fist(GuardBee.PUNCH_HIT) > furthest - 0.05
                && fist(GuardBee.PUNCH_HIT) > 1.1 && fist(GuardBee.PUNCH_HIT - 2) < 0.3);
        Placed left = GuardBeeBody.pose(new Motion(0, 1, 1, -1, true, -1), 0).get(Part.SHIN_LEFT);
        Placed turned = GuardBeeBody.pose(new Motion(0, 1, 1, -1, true, -1), 90).get(Part.SHIN_LEFT);
        check.accept("向き90度で西（−X）を向く", Math.abs(turned.offset().x() + left.offset().z()) < 1e-9
                && Math.abs(turned.offset().z() - left.offset().x()) < 1e-9);
        boolean smooth = true;
        for (int t = 0; t < 200; t++) {
            Map<Part, Placed> a = GuardBeeBody.pose(new Motion(t, 0.5, 1, t % 20 < 17 ? t % 20 : -1, true, -1), 0);
            Map<Part, Placed> b = GuardBeeBody.pose(new Motion(t + 1, 0.5, 1,
                    (t + 1) % 20 < 17 ? (t + 1) % 20 : -1, true, -1), 0);
            for (Part part : Part.values()) {
                smooth &= a.get(part).offset().minus(b.get(part).offset()).length() < 1.1;
            }
        }
        check.accept("動きが途中で飛ばない", smooth);
    }

    /** 振り始めて {@code t} tickの、拳の前への出方（ブロック）。 */
    private static double fist(int t) {
        Placed arm = GuardBeeBody.pose(new Motion(4, 0, 1, t, true, -1), 0).get(Part.FOREARM_LEFT);
        return arm.offset().plus(arm.turn().apply(new Vec3(0, -0.7, 0))).z();
    }

    /** 触角と羽を除いた体の、下の端と上の端（ブロック）。 */
    private static double[] span(GuardBeePack pack, Motion motion) {
        Map<Part, Placed> pose = GuardBeeBody.pose(motion, 0);
        double rise = Math.sin(motion.time() * 0.13) * 1.1 / 16;
        double low = 9;
        double high = -9;
        for (Map.Entry<Part, PixelModel> entry : pack.models.entrySet()) {
            if (entry.getKey().wing() || entry.getKey() == Part.ANTENNAE || entry.getKey() == Part.ABDOMEN) {
                continue;
            }
            Placed at = pose.get(entry.getKey());
            for (Box box : entry.getValue().boxes) {
                if (box.flat()) {
                    continue;
                }
                for (int i = 0; i < 8; i++) {
                    Vec3 corner = new Vec3(((i & 1) - 0.5) * box.size().x(), ((i >> 1 & 1) - 0.5) * box.size().y(),
                            ((i >> 2 & 1) - 0.5) * box.size().z());
                    double y = at.offset().plus(at.turn().apply(box.place(corner)).times(1 / 16.0)).y() - rise;
                    low = Math.min(low, y);
                    high = Math.max(high, y);
                }
            }
        }
        return new double[] {low, high};
    }
}
