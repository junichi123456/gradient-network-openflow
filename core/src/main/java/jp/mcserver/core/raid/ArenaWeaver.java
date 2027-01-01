package jp.mcserver.core.raid;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import jp.mcserver.core.arena.Fighter;
import jp.mcserver.core.arena.FighterType;
import jp.mcserver.core.arena.State;

/**
 * 綻びの織女。
 *
 * <p>レイドの個体の動き（立ち姿・歩み・技の身振り）を土台にし、腰・傾き・腕・蜘蛛の脚の先だけを
 * 闘技場の姿勢で上書きする。技の身振りは、構えの頂点が発動のコマに重なるよう伸び縮みさせる。
 *
 * <p>左右で腕の形が違うので、左を向くときは左右を入れ替えた姿勢で組み直す。
 */
final class ArenaWeaver extends ArenaFigure {

    private static final double SIZE = 0.62;
    private static final double UNIT = SIZE / 16;
    private static final double WAIST = WeaverPose.GOWN.y() * UNIT;
    private static final double HIP = 1.36;
    /** 姿勢を切り替えるのにかけるコマ数。 */
    private static final double BLEND = 7;
    /** 月が溜まるコマ数。 */
    private static final int MOON = jp.mcserver.core.arena.Duel.MOON_AT;

    /** 宙にいるときの脚先（付け根から、前・上・外）。前の対から後ろの対へ。 */
    private static final double[] HANG_Z = {0.62, 0.2, -0.35, -0.7};
    private static final double[] HANG_Y = {-0.15, -0.72, -0.95, -0.55};
    private static final double[] HANG_X = {0.72, 1.0, 0.85, 0.55};

    private WeaverPose base = WeaverDefinition.standing(0);
    private WeaverPose from = base;
    private String clip = "";
    private double blend = 1;
    private double train;
    private double trainV;
    private double gold;
    private double goldV;

    ArenaWeaver(FighterType type) {
        super(authored(WeaverDefinition::rig), type);
    }

    /** 体は小さく、カメラは遠いので、面を減らしたモデルを使う。 */
    @Override
    public List<Piece> pieces() {
        return super.pieces().stream().map(p -> new Piece(p.name(), p.model() + WeaverDefinition.AFAR)).toList();
    }

    @Override
    public void reset() {
        super.reset();
        train = trainV = gold = goldV = 0;
        blend = 1;
    }

    // ------------------------------------------------------------ 土台の動き

    private static WeaverPose at(IntFunction<WeaverPose> clip, double tick) {
        int whole = (int) Math.floor(tick);
        return WeaverPose.mix(clip.apply(whole), clip.apply(whole + 1), tick - whole);
    }

    private static double wrap(double value, double size) {
        return ((value % size) + size) % size;
    }

    @Override
    public void step(Fighter f, float[] p, double time) {
        super.step(f, p, time);
        String now;
        WeaverPose next;
        Eminence skill = f.state == State.ATTACK ? skill(f) : null;
        if (f.state == State.WALK) {
            now = "歩み";
            next = gait(f.walk / 1.35, 1.35);
        } else if (f.state == State.RUN) {
            now = "走り";
            next = gait(f.walk / 2.0, 2.0);
        } else if (f.state == State.ROLL || f.state == State.STEP) {
            now = "走り";
            next = gait(f.sf * 0.7 / WeaverDefinition.WALK_TICKS, 2.0);
        } else if (f.state == State.BREAK || f.state == State.LOSE) {
            now = "露わ";
            next = at(WeaverDefinition::baring, 14 + 4 * Math.sin(time * 1.6));
        } else if (skill == Eminence.SPOTLIGHT && f.sf > 40) {
            now = "露わ";
            next = at(WeaverDefinition::baring, (f.sf - 40.0) / Math.max(1, f.move.dur - 40) * 39);
        } else if (skill != null) {
            now = skill.name();
            next = at(tick -> WeaverDefinition.pose(skill, tick), cue(f, skill));
        } else {
            now = "待機";
            next = at(WeaverDefinition::standing, wrap(time * 20, 80));
        }
        if (!now.equals(clip)) {
            from = base;
            blend = clip.isEmpty() ? 1 : 0;
            clip = now;
        }
        blend = Math.min(1, blend + 1 / BLEND);
        base = blend < 1 ? WeaverPose.mix(from, next, blend * blend * (3 - 2 * blend)) : next;

        double want = Math.max(-10, Math.min(10, ahead * 50)) + Math.sin(time * 1.7) * 1.2 - p[2] * 0.25;
        trainV = (trainV + (want - train) * 0.07) * 0.82;
        train = Math.max(-26, Math.min(30, train + trainV));
        want = Math.max(-22, Math.min(26, ahead * 110)) + Math.sin(time * 1.3 + 1) * 2.5;
        goldV = (goldV + (want - gold) * 0.05) * 0.86;
        gold = Math.max(-34, Math.min(38, gold + goldV));
    }

    /** 歩み。1巡で進む距離に速さを合わせ、床の脚先が滑らないようにする。 */
    private static WeaverPose gait(double turns, double distance) {
        int size = WeaverDefinition.WALK_TICKS;
        double speed = distance / SIZE * 20 / size;
        return at(tick -> WeaverDefinition.walking(tick % size, speed), wrap(turns, 1) * size);
    }

    private static Eminence skill(Fighter f) {
        return switch (f.move.id) {
            case "nspecial" -> f.charge >= MOON ? Eminence.MOONLIGHT : Eminence.STARLIGHT;
            case "sspecial" -> Eminence.TWILIGHT;
            case "uspecial" -> Eminence.NIGHTLIGHT;
            case "dspecial" -> Eminence.SPOTLIGHT;
            case "usmash" -> Eminence.DAYLIGHT;
            case "dsmash" -> Eminence.SUNLIGHT;
            default -> null;
        };
    }

    /** いまのコマに当たる、身振りの tick。 */
    private static double cue(Fighter f, Eminence skill) {
        double fire = f.move.spawnKind != null ? f.move.spawnF : 8;
        double peak = skill.release();
        return f.sf < fire ? f.sf / fire * peak : peak + (f.sf - fire) / Math.max(1, f.move.dur - fire)
                * (skill.length() - peak);
    }

    // ------------------------------------------------------------ 組み立て

    @Override
    public List<Placed> solve(float[] p, int face) {
        double lean = Math.toRadians(p[2]);
        double twist = Math.toRadians(-p[3]) * face;
        double hx = p[0];
        double hy = p[1];
        double air = Math.max(0, Math.min(1, p[8]));
        double squash = Math.max(0.2, Math.min(1, (WAIST + hy) / WAIST));
        double lift = Math.max(-0.12, Math.min(0.3, -rising * 1.1)) * air;
        Skeleton.Mat4 up = new Skeleton.Mat4().translate(0, hy + HIP, hx).rotateXYZ(lean, twist, 0)
                .translate(0, -HIP, 0);

        Map<String, Skeleton.Mat4> still = new LinkedHashMap<>();
        (face > 0 ? base : base.mirrored()).solve()
                .forEach((name, m) -> still.put(name, placed(m, m.position().times(UNIT))));
        Map<String, Skeleton.Mat4> parts = new LinkedHashMap<>();
        Map<String, Vec3> scales = new LinkedHashMap<>();
        int golds = 0;
        for (Map.Entry<String, Skeleton.Mat4> entry : still.entrySet()) {
            String name = entry.getKey();
            Skeleton.Mat4 m = entry.getValue();
            double tall = SIZE;
            if (name.equals("ドレス") || name.endsWith("足") || name.startsWith("裾")) {
                // 裾は、進む速さと落ちる速さに遅れてなびく。しゃがむと縦に縮む
                double late = name.equals("ドレス") ? 0.3 : name.endsWith("足") ? 0.55 : 0.85;
                double swing = lean * 0.3 + Math.toRadians(train * late)
                        + lift * (name.startsWith("裾") ? 1.6 : 0.6);
                Skeleton.Mat4 low = new Skeleton.Mat4().translate(0, WAIST, 0)
                        .rotateXYZ(0, twist * 0.45, 0).rotateXYZ(swing, 0, 0).translate(0, -WAIST, 0).mul(m);
                Vec3 at = low.position();
                put(parts, scales, name, placed(low, new Vec3(at.x(), at.y() * squash + Math.max(0, hy),
                        at.z() + hx)), SIZE);
                tall = SIZE * squash;
            } else if (name.startsWith("金衣")) {
                double wave = gold * (0.8 + 0.15 * golds) + Math.sin(time * 2.1 + 12 + golds) * 1.5;
                double veer = Math.sin(time * 1.5 + (12 + golds) * 2) * 0.04 * face;
                golds++;
                put(parts, scales, name, hinged(up, m, new Skeleton.Mat4()
                        .rotateXYZ(Math.toRadians(-wave), 0, 0).rotateXYZ(0, 0, veer)), SIZE);
            } else if (name.equals("頭")) {
                put(parts, scales, name, hinged(up, m, new Skeleton.Mat4()
                        .rotateXYZ(Math.toRadians(p[4]) - lean * 0.35, -twist * 0.35, 0)), SIZE);
            } else {
                put(parts, scales, name, new Skeleton.Mat4(up).mul(m), SIZE);
            }
            scales.put(name, new Vec3(SIZE, tall, SIZE));
        }

        double hands = Math.max(0, Math.min(1, p[13]));
        if (hands > 0.01) {
            // カメラの側の手が G、奥の手が L に従う
            Vec3 near = new Vec3(-p[7] * face, p[6], p[5]);
            Vec3 far = new Vec3(-p[12] * face, p[11], p[10]);
            hand(parts, scales, "右", face > 0 ? near : far, hands);
            hand(parts, scales, "左", face > 0 ? far : near, hands);
        }
        for (int k = 0; k < WeaverPose.LIMBS.length; k++) {
            leg(parts, scales, still, p, k, face, air);
        }
        return turned(parts, scales, p, face);
    }

    /** 付け根の位置を保ったまま、{@code turn} だけ向きを足す。 */
    private static Skeleton.Mat4 hinged(Skeleton.Mat4 up, Skeleton.Mat4 m, Skeleton.Mat4 turn) {
        return new Skeleton.Mat4(up).mul(placed(new Skeleton.Mat4(turn).mul(placed(m, Vec3.ZERO)),
                m.position()));
    }

    private void hand(Map<String, Skeleton.Mat4> parts, Map<String, Vec3> scales, String side,
                      Vec3 goal, double weight) {
        String lower = side + "前腕";
        Vec3 end = new Vec3(0, -WeaverPose.FOREARM * UNIT, 0);
        double out = side.equals("左") ? 0.5 : -0.5;
        reach(parts, scales, side + "腕", lower, end, point(parts.get(lower), end).lerp(goal, weight),
                new Vec3(out, -0.6, -0.4).times(weight), 1.1, 1);
    }

    /** 蜘蛛の脚1本。床を踏み、宙では垂れ、前の2対は技で相手を突く。 */
    private void leg(Map<String, Skeleton.Mat4> parts, Map<String, Vec3> scales,
                     Map<String, Skeleton.Mat4> still, float[] p, int k, int face, double air) {
        WeaverPose.Limb limb = WeaverPose.LIMBS[k];
        int pair = k / 2;
        double out = k % 2 == 0 ? -1 : 1;
        boolean near = k % 2 == 0 == face > 0;
        Vec3 end = new Vec3(0, -limb.lower() * UNIT, 0);
        Vec3 foot = point(still.get(limb.name() + "先"), end);
        // 床に着いた脚は体に付いていかない。宙で探る前の脚は付いていく
        foot = foot.plus(new Vec3(0, foot.y() > 0.5 ? p[1] : 0, p[0] * 0.55));
        Vec3 socket = parts.get(limb.name()).position();
        foot = foot.lerp(socket.plus(new Vec3(out * HANG_X[pair],
                HANG_Y[pair] + Math.max(-0.35, Math.min(0.7, -rising * 2.4))
                        + Math.sin(time * 3.1 + k * 1.9) * 0.05,
                HANG_Z[pair] - Math.max(-0.5, Math.min(0.5, ahead * 2.2)))), air);
        double pole = 0.5 * air;
        double strike = pair == 0 ? p[20] : pair == 1 ? p[9] : 0;
        strike = Math.max(0, Math.min(1, strike));
        if (strike > 0) {
            int x = (pair == 0 ? 14 : 21) + (near ? 0 : 2);
            foot = foot.lerp(new Vec3(out * (pair == 0 ? 0.2 : 0.42), p[x + 1], p[x]), strike);
            pole += strike * 0.55;
        }
        // 打つ脚は、遠目でも分かるように少し太くする
        reach(parts, scales, limb.name(), limb.name() + "先", end, foot,
                new Vec3(out * 0.25 * pole, pole, 0), 1.35, 1 + 0.7 * strike);
    }

    /** 2節の手足の先を goal に届かせる。元の曲がる向きを保つ。 */
    private static void reach(Map<String, Skeleton.Mat4> parts, Map<String, Vec3> scales, String upper,
                              String lower, Vec3 end, Vec3 goal, Vec3 pole, double max, double thick) {
        Skeleton.Mat4 a = parts.get(upper);
        Skeleton.Mat4 b = parts.get(lower);
        Vec3 first = b.position().minus(a.position());
        Vec3 second = point(b, end).minus(b.position());
        double l1 = first.length();
        double l2 = second.length();
        Vec3 line = goal.minus(a.position());
        double distance = Math.max(0.05, line.length());
        double stretch = Math.max(1, distance / ((l1 + l2) * 0.995));
        double s1 = l1 * stretch;
        double s2 = l2 * stretch;
        double along = (s1 * s1 - s2 * s2 + distance * distance) / (2 * distance);
        double off = Math.sqrt(Math.max(0, s1 * s1 - along * along));
        Vec3 axis = line.unit();
        Vec3 elbow = a.position().plus(axis.times(along))
                .plus(first.unit().times(0.7).plus(pole).perpendicularTo(axis, UP).times(off));
        Vec3 n1 = elbow.minus(a.position()).unit();
        Vec3 n2 = goal.minus(elbow).unit();
        double k = Math.min(max, stretch);
        parts.put(upper, turn(a, first.unit(), n1, a.position()));
        parts.put(lower, turn(b, second.unit(), n2, a.position().plus(n1.times(l1 * k))));
        for (String name : List.of(upper, lower)) {
            scales.put(name, new Vec3(SIZE * thick, SIZE * k, SIZE * thick));
        }
    }

    /** {@code from} を {@code to} へ向ける最小の回転を掛ける。 */
    private static Skeleton.Mat4 turn(Skeleton.Mat4 m, Vec3 from, Vec3 to, Vec3 position) {
        Vec3 axis = from.cross(to);
        double c = from.dot(to);
        Vec3[] out = new Vec3[3];
        for (int i = 0; i < 3; i++) {
            Vec3 v = m.axis(i);
            if (c < -0.9999) {
                Vec3 flip = new Vec3(1, 0, 0).perpendicularTo(from, UP);
                out[i] = flip.times(2 * flip.dot(v)).minus(v);
            } else {
                out[i] = v.times(c).plus(axis.cross(v)).plus(axis.times(axis.dot(v) / (1 + c)));
            }
        }
        return Skeleton.Mat4.of(out[0], out[1], out[2], position);
    }
}
