package jp.mcserver.core.raid;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * 闘技場（格闘ゲーム）のファイターの体。
 *
 * <p>{@link jp.mcserver.core.arena.Poses} が出す姿勢（手・腰・足の置き場所と武器の向き）から、
 * レイドの個体のモデルを置く場所を毎コマ求める。
 *
 * <p>{@link DuelRig} との違いは2つ。<b>体格を原作に合わせて縮める</b>ことと、
 * <b>武器を原作の位置から動かさない</b>こと。闘技場では武器の姿勢そのものが当たり判定なので、
 * 見た目の切っ先がずれると「当たっていないのに当たった」になる。
 *
 * <p>左を向くときは、体を回さずに鏡写しにする。横から見た形が左右で同じになり、
 * 武器を持つ手がいつもカメラの側へ来る。
 */
public final class ArenaFigure {

    /** 置き場所1つ。軸は長さ1で、拡縮は部品の軸に沿って掛ける。 */
    public record Placed(String part, Vec3 at, Vec3 x, Vec3 y, Vec3 z, Vec3 scale) {
    }

    /** 表示に使う部品。model はリソースパックの番号。 */
    public record Piece(String name, int model) {
    }

    /** 原作の体格。 */
    private static final double WAIST = 0.13;
    private static final double SHOULDER_Y = 0.54;
    private static final double SHOULDER_X = 0.42;
    private static final double ARM = 0.87;

    /** 体ごと回るときの中心の高さ。 */
    private static final double PIVOT = 1.1;

    private static final Vec3 UP = new Vec3(0, 1, 0);
    private static final Vec3 FORWARD = new Vec3(0, 0, 1);

    private final Rig rig;
    private final double size;
    private final double leg;
    private final double weaponLength;
    private final double secondGrip;
    private final String weapon;
    private final double armLength;
    private final double legLength;

    private double cape = 14;
    private double capeV;
    private double hem = 24;
    private double hemV;

    private ArenaFigure(Rig rig, double size, String weapon, double weaponLength,
                        double secondGrip) {
        this.rig = rig;
        this.size = size;
        this.weapon = weapon;
        this.weaponLength = weaponLength;
        this.secondGrip = secondGrip;
        this.armLength = -at("右前腕").y() - at(weapon).y();
        this.legLength = -at("右すね").y() * 2;
        // 腰の高さは、肩を原作の高さに合わせた残りで決まる。足がちょうど地面へ届く長さにする
        double hip = 1 + WAIST + SHOULDER_Y - size * (at("右腕").y() - at("右足").y());
        this.leg = hip / legLength * 1.02;
    }

    /** 白槍の騎士。騎士の第一形態の体を使う。 */
    public static ArenaFigure lance(double weaponLength) {
        return new ArenaFigure(authored(KnightDefinition::knightRig), 0.76, "槍", weaponLength,
                0.42);
    }

    /** 幻影剣の騎士。虚刃の衛士の体を使う。 */
    public static ArenaFigure sword(double weaponLength) {
        return new ArenaFigure(authored(HollowGuardDefinition::rig), 0.90, "剣", weaponLength,
                0.16);
    }

    /** 描いたモデルの骨格を取り出す。設定は元へ戻す。 */
    private static Rig authored(Supplier<Rig> source) {
        boolean knight = KnightDefinition.authoredModels();
        boolean guard = HollowGuardDefinition.authoredModels();
        KnightDefinition.useAuthoredModels(true);
        HollowGuardDefinition.useAuthoredModels(true);
        try {
            return source.get();
        } finally {
            KnightDefinition.useAuthoredModels(knight);
            HollowGuardDefinition.useAuthoredModels(guard);
        }
    }

    /** 表示する部品の一覧。 */
    public List<Piece> pieces() {
        List<Piece> pieces = new ArrayList<>();
        for (String name : rig.partNames()) {
            // 周囲に浮かぶ剣の群れは、対戦では相手と重なって読みにくいので出さない
            if (rig.part(name).drawn() && !name.equals("剣陣")) {
                pieces.add(new Piece(name, rig.part(name).modelId()));
            }
        }
        return pieces;
    }

    /** 武器のモデルの番号。飛び道具にも使う。 */
    public int weaponModel() {
        return rig.part(weapon).modelId();
    }

    /** 武器のモデルを、長さ length にする倍率。 */
    public double weaponScale(double length) {
        return rig.part(weapon).appearance().modelScale() * length
                / rig.part(weapon).hitLook().scale().y();
    }

    /** 布の揺れを止め、次の姿勢から始め直す。瞬間移動のあとに呼ぶ。 */
    public void reset() {
        cape = 14;
        hem = 24;
        capeV = 0;
        hemV = 0;
    }

    /**
     * 布を1コマ進める。
     *
     * @param ahead 前へ進む速さ（1コマあたり）
     * @param up    上へ進む速さ
     * @param lean  前傾（度）
     */
    public void sway(double ahead, double up, double lean, double time) {
        double vx = Math.max(-0.4, Math.min(0.4, ahead));
        double vy = Math.max(-0.4, Math.min(0.4, up));
        double wave = Math.sin(time * 2.3);
        double flow = Math.max(-10, Math.min(48, vx * 230)) + Math.max(-10, Math.min(48, -vy * 190));
        capeV = (capeV + (14 + lean * 0.4 + wave * 1.6 + flow * 0.6 - cape) * 0.07) * 0.8;
        cape = Math.max(4, Math.min(88, cape + capeV));
        hemV = (hemV + (22 + wave * 2.6 + flow * 0.8 + (cape - 20) * 0.3 - hem) * 0.05) * 0.84;
        hem = Math.max(6, Math.min(105, hem + hemV));
    }

    /**
     * 姿勢から置き場所を求める。
     *
     * @param p    姿勢（{@link jp.mcserver.core.arena.Poses}）
     * @param face 向き。1 なら右（+x）、-1 なら左
     * @return 足元を原点とする置き場所。x は右、y は上、z はカメラの側
     */
    public List<Placed> solve(float[] p, int face) {
        Map<String, Skeleton.Mat4> parts = new LinkedHashMap<>();
        Map<String, Vec3> scales = new LinkedHashMap<>();
        double lean = Math.toRadians(p[2]);
        double twist = Math.toRadians(-p[3]);
        Skeleton.Mat4 pelvis = placed(new Skeleton.Mat4().rotateXYZ(lean * 0.35, 0, 0)
                .rotateXYZ(0, twist * 0.5, 0), new Vec3(0, p[1], p[0]));
        Skeleton.Mat4 facing = new Skeleton.Mat4().rotateXYZ(lean * 1.35, 0, 0)
                .rotateXYZ(0, twist * 0.5 + twist, 0);
        Skeleton.Mat4 chest = placed(facing, point(pelvis, new Vec3(0, WAIST, 0)));

        // 胴は、肩の高さが原作と重なるように置く
        Vec3 neckLine = point(chest, new Vec3(0, SHOULDER_Y, 0));
        Skeleton.Mat4 torso = placed(facing, neckLine.minus(rotate(facing,
                new Vec3(0, at("右腕").y() * size, 0))));
        put(parts, scales, rig.root().name(), torso, size);
        put(parts, scales, "頭", placed(new Skeleton.Mat4()
                .rotateXYZ(lean * 0.6 + Math.toRadians(p[4]), 0, 0)
                .rotateXYZ(0, twist * 0.35, 0), point(torso, at("頭").times(size))), size);
        for (String shoulder : List.of("右肩", "左肩")) {
            if (rig.partNames().contains(shoulder)) {
                put(parts, scales, shoulder, placed(facing,
                        point(torso, at(shoulder).times(size))), size);
            }
        }

        // 武器。原作の握りと向きをそのまま使う
        double wa = Math.toRadians(p[8]);
        double wz = Math.toRadians(p[9]);
        Vec3 grip = new Vec3(-p[7], p[6], p[5]);
        Vec3 blade = new Vec3(-Math.cos(wa) * Math.sin(wz), Math.sin(wa),
                Math.cos(wa) * Math.cos(wz)).unit();
        Vec3 up = blade.times(-1);
        Vec3 thin = new Vec3(-1, 0, 0).perpendicularTo(up, FORWARD);
        parts.put(weapon, Skeleton.Mat4.of(up.cross(thin), up, thin, grip));
        double length = weaponLength / rig.part(weapon).hitLook().scale().y();
        double thick = Math.max(length, size * 0.8);
        scales.put(weapon, new Vec3(thick, length, thick));

        Vec3 left = new Vec3(-p[12], p[11], p[10])
                .lerp(grip.minus(blade.times(secondGrip)), Math.max(0, Math.min(1, p[13])));
        arm(parts, scales, "右腕", "右前腕", chest, -SHOULDER_X, torso, grip, blade);
        arm(parts, scales, "左腕", "左前腕", chest, SHOULDER_X, torso, left, FORWARD);
        foot(parts, scales, "右足", "右すね", torso, p[14], p[15]);
        foot(parts, scales, "左足", "左すね", torso, p[16], p[17]);
        cape(parts, scales, torso);

        Skeleton.Mat4 turn = new Skeleton.Mat4().translate(0, PIVOT, 0)
                .rotateXYZ(Math.toRadians(p[19]), 0, 0)
                .rotateXYZ(0, Math.toRadians(p[18]), 0).translate(0, -PIVOT, 0);
        List<Placed> out = new ArrayList<>(parts.size());
        for (Map.Entry<String, Skeleton.Mat4> entry : parts.entrySet()) {
            Skeleton.Mat4 m = new Skeleton.Mat4(turn).mul(entry.getValue());
            String name = entry.getKey();
            Vec3 x = world(m.axis(0), face);
            if (face < 0) {
                // 鏡写しのままでは表示できない。横の軸を返し、左右の部品を入れ替えて同じ形にする
                x = x.times(-1);
                name = swapped(name);
            }
            double model = rig.part(name).appearance().modelScale();
            out.add(new Placed(name, world(m.position(), face), x, world(m.axis(1), face),
                    world(m.axis(2), face), scales.get(entry.getKey()).times(model)));
        }
        return out;
    }

    private static String swapped(String name) {
        return name.startsWith("右") ? "左" + name.substring(1)
                : name.startsWith("左") ? "右" + name.substring(1) : name;
    }

    /** 体の座標（前が z）から、闘技場の座標（前が x）へ。 */
    private static Vec3 world(Vec3 v, int face) {
        return new Vec3(v.z() * face, v.y(), -v.x());
    }

    private void arm(Map<String, Skeleton.Mat4> parts, Map<String, Vec3> scales, String upper,
                     String lower, Skeleton.Mat4 chest, double side, Skeleton.Mat4 torso,
                     Vec3 hand, Vec3 front) {
        // 付け根はモデルの肩に置く。届かないぶんは腕を少し伸ばして繋ぐ
        Vec3 from = point(torso, at(upper).times(size))
                .lerp(point(chest, new Vec3(side, SHOULDER_Y, 0)), 0.5);
        double length = ARM / armLength;
        double reach = hand.minus(from).length();
        double stretch = Math.max(1, reach / (ARM * 0.995));
        limb(parts, scales, upper, lower, from, hand, ARM / 2 * stretch,
                new Vec3(Math.signum(side) * 0.35, -0.6, -0.75), FORWARD, front,
                length * stretch);
    }

    private void foot(Map<String, Skeleton.Mat4> parts, Map<String, Vec3> scales, String thigh,
                      String shin, Skeleton.Mat4 torso, double forward, double lift) {
        Vec3 from = point(torso, at(thigh).times(size));
        double side = Math.signum(at(thigh).x());
        Vec3 sole = new Vec3(side * 0.22, lift, forward);
        double half = legLength * leg / 2;
        double stretch = Math.max(1, sole.minus(from).length() / (half * 2 * 0.995));
        // 倒れた姿勢などで大きく離れるときは、伸ばしすぎず手前で止める
        if (stretch > 1.12) {
            sole = from.plus(sole.minus(from).unit().times(half * 2 * 1.11));
            stretch = 1.12;
        }
        limb(parts, scales, thigh, shin, from, sole, half * stretch,
                new Vec3(side * 0.12, 0.25, 1), FORWARD, FORWARD, leg * stretch);
    }

    private void limb(Map<String, Skeleton.Mat4> parts, Map<String, Vec3> scales, String upper,
                      String lower, Vec3 from, Vec3 to, double half, Vec3 pole, Vec3 upperFront,
                      Vec3 lowerFront, double length) {
        Vec3 line = to.minus(from);
        double distance = Math.max(1e-3, line.length());
        double along = distance / 2;
        double off = Math.sqrt(Math.max(0, half * half - along * along));
        Vec3 axis = line.unit();
        Vec3 middle = from.plus(axis.times(along)).plus(pole.perpendicularTo(axis, UP).times(off));
        Vec3 y = from.minus(middle).unit();
        Vec3 z = upperFront.perpendicularTo(y, UP);
        parts.put(upper, Skeleton.Mat4.of(y.cross(z), y, z, from));
        Vec3 lowerY = middle.minus(to).unit();
        Vec3 lowerZ = lowerFront.perpendicularTo(lowerY, z);
        parts.put(lower, Skeleton.Mat4.of(lowerY.cross(lowerZ), lowerY, lowerZ, middle));
        Vec3 scale = new Vec3(size, length, size);
        scales.put(upper, scale);
        scales.put(lower, scale);
    }

    private void cape(Map<String, Skeleton.Mat4> parts, Map<String, Vec3> scales,
                      Skeleton.Mat4 torso) {
        Vec3 pin = point(torso, at("外套").times(size));
        double drop = -at("外套裾").y() * size;
        // 胴が前へ倒れても、布は真下へ垂れようとする
        Vec3 back = rotate(torso, FORWARD).times(-1);
        Vec3 flat = new Vec3(back.x(), 0, back.z()).unit();
        Vec3 first = hanging(flat, cape);
        Vec3 second = hanging(flat, hem);
        for (String name : List.of("外套", "外套裾")) {
            Vec3 down = name.equals("外套") ? first : second;
            Vec3 y = down.times(-1);
            Vec3 z = flat.times(-1).perpendicularTo(y, UP);
            parts.put(name, Skeleton.Mat4.of(y.cross(z), y, z, pin));
            scales.put(name, new Vec3(size, size, size));
            pin = pin.plus(down.times(drop));
        }
    }

    private static Vec3 hanging(Vec3 back, double degrees) {
        double a = Math.toRadians(degrees);
        return back.times(Math.sin(a)).plus(UP.times(-Math.cos(a)));
    }

    private static void put(Map<String, Skeleton.Mat4> parts, Map<String, Vec3> scales,
                            String name, Skeleton.Mat4 at, double scale) {
        parts.put(name, at);
        scales.put(name, new Vec3(scale, scale, scale));
    }

    private Vec3 at(String part) {
        return rig.part(part).base().translation();
    }

    private static Skeleton.Mat4 placed(Skeleton.Mat4 rotation, Vec3 position) {
        return Skeleton.Mat4.of(rotation.axis(0), rotation.axis(1), rotation.axis(2), position);
    }

    private static Vec3 rotate(Skeleton.Mat4 matrix, Vec3 v) {
        return matrix.axis(0).times(v.x()).plus(matrix.axis(1).times(v.y()))
                .plus(matrix.axis(2).times(v.z()));
    }

    private static Vec3 point(Skeleton.Mat4 matrix, Vec3 local) {
        return rotate(matrix, local).plus(matrix.position());
    }
}
