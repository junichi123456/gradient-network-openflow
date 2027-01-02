package jp.mcserver.core.mob;

import java.util.EnumMap;
import java.util.Map;
import jp.mcserver.core.raid.Vec3;

/**
 * 番蜂の骨格と動き（`minecraft_server_spec.md` §1.5）。
 *
 * <p>長さの単位は<b>1ブロック16単位</b>。原点は足元、+Z が正面、+X が個体の左である。
 * 部位ごとに表示を1つ持つので、部位の数がそのまま重さになる。
 */
public final class GuardBeeBody {

    private GuardBeeBody() {
    }

    /** 表示を持つ部位。親は必ず自分より前に並べる。 */
    public enum Part {
        TORSO(null, 0, 18.5, -1.5),
        HEAD(TORSO, 0, 15.6, 4),
        JAW(HEAD, 0, -1, 1.3),
        ANTENNAE(HEAD, 0, 4, 2.9),
        ARM_LEFT(TORSO, 7.4, 12.2, 0),
        ARM_RIGHT(TORSO, -7.4, 12.2, 0),
        FOREARM_LEFT(ARM_LEFT, 1.2, -8.4, 0),
        FOREARM_RIGHT(ARM_RIGHT, -1.2, -8.4, 0),
        THIGH_LEFT(null, 3.5, 18, -1.2),
        THIGH_RIGHT(null, -3.5, 18, -1.2),
        SHIN_LEFT(THIGH_LEFT, 0.6, -7.4, 0.4),
        SHIN_RIGHT(THIGH_RIGHT, -0.6, -7.4, 0.4),
        ABDOMEN(null, 0, 17.6, -3.2),
        WING_LEFT(TORSO, 2.6, 12, -5),
        WING_RIGHT(TORSO, -2.6, 12, -5),
        HINDWING_LEFT(TORSO, 2.4, 9.6, -4.8),
        HINDWING_RIGHT(TORSO, -2.4, 9.6, -4.8);

        private final Part parent;
        private final Vec3 joint;

        Part(Part parent, double x, double y, double z) {
            this.parent = parent;
            this.joint = new Vec3(x, y, z);
        }

        /** 羽ばたく部位か。ほかの部位より短い間隔で動かす。 */
        public boolean wing() {
            return ordinal() >= WING_LEFT.ordinal();
        }

        /** アイテム定義の名前。 */
        public String model() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    /** 部位の置き場所。位置はブロック単位で、足元から測る。 */
    public record Placed(Vec3 offset, Turn turn) {
    }

    /**
     * 動きを決める値。
     *
     * @param time   生まれてからの時間（tick）
     * @param pace   進む速さ（0〜1。1で全速）
     * @param alert  獲物を追っているか（0〜1）
     * @param punch  拳を振り始めてからの時間（tick）。振っていなければ負
     * @param left   左の拳か
     * @param fallen 倒れてからの時間（tick）。生きていれば負
     */
    public record Motion(double time, double pace, double alert, double punch, boolean left,
                         double fallen) {
    }

    /** 羽ばたきの片道にかける時間（tick）。 */
    public static final int WING_BEAT = 2;

    /** すべての部位の置き場所。{@code yaw} は体の向き（度。Minecraft と同じ向き）。 */
    public static Map<Part, Placed> pose(Motion motion, double yaw) {
        Map<Part, Vec3> turns = turns(motion);
        double rise = Math.sin(motion.time() * 0.13) * 1.1;
        Turn body = Turn.about(0, 1, 0, -yaw);
        Vec3 root = new Vec3(0, rise, 0);
        if (motion.fallen() >= 0) {
            // 腹から力が抜け、前のめりに倒れる
            double t = ease(motion.fallen() / 14);
            body = body.then(Turn.about(1, 0, 0, 84 * t));
            root = new Vec3(0, rise * (1 - t) + 5 * t, 0);
        }
        Map<Part, Placed> placed = new EnumMap<>(Part.class);
        for (Part part : Part.values()) {
            Placed parent = part.parent == null ? new Placed(root, body) : placed.get(part.parent);
            placed.put(part, new Placed(parent.offset().plus(parent.turn().apply(part.joint)),
                    parent.turn().then(Turn.xyz(turns.get(part)))));
        }
        placed.replaceAll((part, at) -> new Placed(at.offset().times(1 / 16.0), at.turn()));
        return placed;
    }

    /** 部位ごとの、親に対する回転（度）。 */
    private static Map<Part, Vec3> turns(Motion m) {
        Map<Part, Vec3> turns = new EnumMap<>(Part.class);
        double slow = Math.sin(m.time() * 0.13 + 0.8);
        double calm = Math.sin(m.time() * 0.07);
        double limp = m.fallen() < 0 ? 0 : ease(m.fallen() / 10);
        double alive = 1 - limp;
        double lean = 21 + 14 * m.pace() + 3 * m.alert() + 1.5 * slow;

        double[] hit = punch(m.punch());
        double back = hit[0];
        double out = hit[1];
        double side = m.left() ? 1 : -1;
        double twist = side * (-34 * back + 40 * out);   // 引いて溜め、反対へ振り抜く
        lean += 10 * out - 5 * back;

        turns.put(Part.TORSO, new Vec3(lean, -twist * alive, 0));
        turns.put(Part.HEAD, new Vec3(-lean + 6 + 2 * calm + 22 * limp, twist * 0.8 * alive, 2 * calm));
        turns.put(Part.JAW, new Vec3((16 + 6 * slow + 10 * m.alert() + 16 * Math.max(back, out))
                * alive + 6, 0, 0));
        turns.put(Part.ANTENNAE, new Vec3(-6 - 10 * m.pace() + 5 * slow - 14 * limp, 0, 4 * calm));

        for (int s = -1; s <= 1; s += 2) {
            boolean left = s > 0;
            double wind = m.left() == left ? back : 0;
            double hitting = m.left() == left ? out : 0;
            double guard = Math.max(m.alert(), 0.25 * m.pace());
            // 腕は負の角度で前へ上がる。構えでは肘を曲げて胸の前に置く
            double raise = -lean - 8 - 22 * guard + 4 * slow;
            double bend = -26 - 38 * guard - 4 * calm;
            double spread = 13 + 5 * guard;
            raise += 62 * wind - 58 * hitting;
            bend += -44 * wind + (-bend - 4) * hitting;
            spread += 14 * wind - 20 * hitting;
            raise = raise * alive - 20 * limp;
            turns.put(left ? Part.ARM_LEFT : Part.ARM_RIGHT, new Vec3(raise, 0, s * spread));
            turns.put(left ? Part.FOREARM_LEFT : Part.FOREARM_RIGHT,
                    new Vec3(bend * alive - 12 * limp, 0, -s * 9));

            double sway = Math.sin(m.time() * 0.13 + 1.4 + s * 0.7);
            turns.put(left ? Part.THIGH_LEFT : Part.THIGH_RIGHT, new Vec3(
                    (-30 + 34 * m.pace() + 4 * sway - 8 * out) * alive, 0, s * (7 + 2 * alive)));
            turns.put(left ? Part.SHIN_LEFT : Part.SHIN_RIGHT, new Vec3(
                    (34 + 14 * m.pace() + 6 * sway) * alive, 0, -s * 5));
            wings(turns, m, s, alive);
        }
        turns.put(Part.ABDOMEN, new Vec3(34 + 14 * m.pace() + 4 * slow - 10 * out, 4 * calm, 0));
        return turns;
    }

    private static void wings(Map<Part, Vec3> turns, Motion m, int s, double alive) {
        // 片道ごとに端から端まで動かす。描画側がその間をなめらかにつなぐ
        double beat = Math.cos(Math.PI * m.time() / WING_BEAT) * alive;
        double fold = 12 * (1 - alive);
        turns.put(s > 0 ? Part.WING_LEFT : Part.WING_RIGHT,
                new Vec3(-26, s * (48 + fold), s * (22 + 30 * beat - 30 * (1 - alive))));
        turns.put(s > 0 ? Part.HINDWING_LEFT : Part.HINDWING_RIGHT,
                new Vec3(-26, s * (56 + fold), s * (-10 + 24 * beat - 10 * (1 - alive))));
    }

    /** 拳の進み具合。{@code [引いた量, 突き出した量]} を 0〜1 で返す。 */
    private static double[] punch(double t) {
        if (t < 0 || t >= GuardBee.PUNCH_LENGTH) {
            return new double[] {0, 0};
        }
        double strike = GuardBee.PUNCH_HIT;
        if (t < strike - 2) {
            return new double[] {ease(t / (strike - 2)), 0};
        }
        if (t < strike) {
            double k = ease((t - strike + 2) / 2);
            return new double[] {1 - k, k};
        }
        double hold = strike + 3;
        return new double[] {0, t < hold ? 1 : 1 - ease((t - hold) / (GuardBee.PUNCH_LENGTH - hold))};
    }

    private static double ease(double t) {
        double k = Math.max(0, Math.min(1, t));
        return k * k * (3 - 2 * k);
    }}
