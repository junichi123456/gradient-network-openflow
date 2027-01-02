package jp.mcserver.core.raid;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import jp.mcserver.core.arena.Fighter;
import jp.mcserver.core.arena.FighterType;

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
public abstract class ArenaFigure {

    /** 置き場所1つ。軸は長さ1で、拡縮は部品の軸に沿って掛ける。 */
    public record Placed(String part, Vec3 at, Vec3 x, Vec3 y, Vec3 z, Vec3 scale) {
    }

    /** 面を減らしたモデルの番号。レイドと同じモデルの番号に足す。 */
    private static final int AFAR = 10_000;

    /** 巡礼者の技で歩く亡者。 */
    public static final List<Procession.Shade> SHADES = List.of(Procession.Shade.PLAIN,
            Procession.Shade.HOODED, Procession.Shade.CRACKED, Procession.Shade.SMALL);

    /** 技で出る物のうち、面を減らしたモデルがある物。 */
    static final List<Integer> PROPS = props();

    private static List<Integer> props() {
        List<Integer> props = new ArrayList<>(List.of(MadKingDefinition.THRONE_MODEL,
                MadKingDefinition.ARCHER_MODEL, MadKingDefinition.ARROW_MODEL,
                WeaverDefinition.STAR_MODEL, WeaverDefinition.MOON_MODEL, WeaverDefinition.COCOON_MODEL));
        props.addAll(MadKingDefinition.RIDER_FRAMES);
        for (Procession.Shade shade : SHADES) {
            props.add(shade.model());
        }
        return List.copyOf(props);
    }

    /** 面を減らしたモデルがある番号。はじめて使うときに集める。 */
    private static final class Light {
        static final java.util.Set<Integer> MODELS = new java.util.HashSet<>(PROPS);

        static {
            for (int chr = 0; chr < FighterType.ALL.length; chr++) {
                of(chr).pieces().forEach(piece -> MODELS.add(piece.model()));
            }
        }
    }

    /**
     * 闘技場で使うモデルの番号。カメラはいつも遠く、体も小さいので、レイドと同じ面の数は要らない。
     * クライアントは面を毎フレーム1枚ずつ積み直すため、面の数がそのまま重さになる。
     *
     * @return 面を減らしたモデルの番号。無い物は、渡した番号のまま
     */
    public static int light(int model) {
        return Light.MODELS.contains(model) ? model + AFAR : model;
    }

    /** 表示に使う部品。model はレイドのモデルの番号。 */
    public record Piece(String name, int model) {
    }

    static final Vec3 UP = new Vec3(0, 1, 0);
    static final Vec3 FORWARD = new Vec3(0, 0, 1);

    /** 体ごと回るときの中心の高さ。 */
    private static final double PIVOT = 1.1;

    final Rig rig;
    final FighterType type;

    /** 外套の上と裾の揺れ（度）。 */
    double cape;
    double hem;
    private double capeV;
    private double hemV;
    /** 前と上へ進む速さ（1コマあたり）。 */
    double ahead;
    double rising;
    double time;

    ArenaFigure(Rig rig, FighterType type) {
        this.rig = rig;
        this.type = type;
        rest();
    }

    /** そのキャラの体。 */
    public static ArenaFigure of(int chr) {
        FighterType type = FighterType.ALL[chr];
        return switch (chr) {
            case 0 -> ArenaKnight.lance(type);
            case 1 -> ArenaKnight.sword(type);
            case 2 -> new ArenaPilgrim(type);
            case 3 -> ArenaKnight.king(type);
            case 4 -> new ArenaCentaur(type);
            case 5 -> new ArenaWeaver(type);
            case 6 -> new ArenaAttendant(type);
            default -> throw new IllegalArgumentException("知らないキャラ: " + chr);
        };
    }

    /** 描いたモデルの骨格を取り出す。設定は元へ戻す。 */
    static Rig authored(Supplier<Rig> source) {
        boolean[] before = {KnightDefinition.authoredModels(), HollowGuardDefinition.authoredModels(),
                MadKingDefinition.authoredModels(), PilgrimDefinition.authoredModels(),
                WeaverDefinition.authoredModels(), AttendantDefinition.authoredModels()};
        use(true, true, true, true, true, true);
        try {
            return source.get();
        } finally {
            use(before);
        }
    }

    private static void use(boolean... authored) {
        KnightDefinition.useAuthoredModels(authored[0]);
        HollowGuardDefinition.useAuthoredModels(authored[1]);
        MadKingDefinition.useAuthoredModels(authored[2]);
        PilgrimDefinition.useAuthoredModels(authored[3]);
        WeaverDefinition.useAuthoredModels(authored[4]);
        AttendantDefinition.useAuthoredModels(authored[5]);
    }

    /** 表示する部品の一覧。 */
    public List<Piece> pieces() {
        List<Piece> pieces = new ArrayList<>();
        for (String name : rig.partNames()) {
            if (rig.part(name).drawn()) {
                pieces.add(new Piece(name, rig.part(name).modelId()));
            }
        }
        return pieces;
    }

    /** 武器のモデルの番号。飛び道具にも使う。無ければ 0。 */
    public int weaponModel() {
        return 0;
    }

    /** 武器のモデルを、長さ length にする倍率。 */
    public double weaponScale(double length) {
        return 0;
    }

    private void rest() {
        cape = 14;
        hem = 24;
        capeV = 0;
        hemV = 0;
    }

    /** 布の揺れを止め、次の姿勢から始め直す。瞬間移動のあとに呼ぶ。 */
    public void reset() {
        rest();
    }

    /**
     * 布や飾りを1コマ進める。
     *
     * @param p    いまの姿勢
     * @param time 始まってからの秒数
     */
    public void step(Fighter f, float[] p, double time) {
        sway((f.x - f.px) * f.face, f.y - f.py, p[2], time);
    }

    /**
     * @param ahead 前へ進む速さ（1コマあたり）
     * @param up    上へ進む速さ
     * @param lean  前傾（度）
     */
    private void sway(double ahead, double up, double lean, double time) {
        double vx = Math.max(-0.4, Math.min(0.4, ahead));
        double vy = Math.max(-0.4, Math.min(0.4, up));
        this.ahead = vx;
        this.rising = vy;
        this.time = time;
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
    public abstract List<Placed> solve(float[] p, int face);

    // ------------------------------------------------------------ 闘技場の座標へ

    /** 体ごとの回転（宙返り・向き直り）。 */
    static Skeleton.Mat4 whole(float[] p, int side) {
        return new Skeleton.Mat4().translate(0, PIVOT, 0).rotateXYZ(Math.toRadians(p[19]), 0, 0)
                .rotateXYZ(0, Math.toRadians(p[18] * side), 0).translate(0, -PIVOT, 0);
    }

    /**
     * 右向きに組んだ体を、向きに合わせて鏡写しにする。左右でモデルの形がそろっている体に使う。
     */
    List<Placed> mirrored(Map<String, Skeleton.Mat4> parts, Map<String, Vec3> scales, float[] p,
                          int face) {
        Skeleton.Mat4 turn = whole(p, 1);
        List<Placed> out = new ArrayList<>(parts.size());
        for (Map.Entry<String, Skeleton.Mat4> entry : parts.entrySet()) {
            Skeleton.Mat4 m = new Skeleton.Mat4(turn).mul(entry.getValue());
            String name = entry.getKey();
            Vec3 x = world(m.axis(0), face);
            Vec3 z = world(m.axis(2), face);
            if (face < 0 && keen(name)) {
                // 刃が片側にある武器は、厚みの軸のほうを返して、刃を振る向きに残す
                z = z.times(-1);
            } else if (face < 0) {
                // 鏡写しのままでは表示できない。横の軸を返し、左右の部品を入れ替えて同じ形にする
                x = x.times(-1);
                name = swapped(name);
            }
            out.add(new Placed(name, world(m.position(), face).times(type.sc), x,
                    world(m.axis(1), face), z,
                    scales.get(entry.getKey()).times(modelScale(name) * type.sc)));
        }
        return out;
    }

    /**
     * はじめから左右を入れ替えて組んだ体を、そのまま回して向ける。
     * 左右でモデルの形が違い、鏡写しにできない体に使う。
     */
    List<Placed> turned(Map<String, Skeleton.Mat4> parts, Map<String, Vec3> scales, float[] p,
                        int face) {
        Skeleton.Mat4 turn = whole(p, face);
        List<Placed> out = new ArrayList<>(parts.size());
        for (Map.Entry<String, Skeleton.Mat4> entry : parts.entrySet()) {
            Skeleton.Mat4 m = new Skeleton.Mat4(turn).mul(entry.getValue());
            out.add(new Placed(entry.getKey(), faced(m.position(), face).times(type.sc),
                    faced(m.axis(0), face), faced(m.axis(1), face), faced(m.axis(2), face),
                    scales.get(entry.getKey()).times(modelScale(entry.getKey()) * type.sc)));
        }
        return out;
    }

    /** 刃が片側にだけある部品か。 */
    boolean keen(String name) {
        return false;
    }

    /** モデルを描いたときの縮尺を戻す倍率。 */
    double modelScale(String name) {
        return rig.partNames().contains(name) ? rig.part(name).appearance().modelScale()
                : MadKingDefinition.PROP_MODEL_SCALE;
    }

    private static String swapped(String name) {
        return name.startsWith("右") ? "左" + name.substring(1)
                : name.startsWith("左") ? "右" + name.substring(1) : name;
    }

    /** 体の座標（前が z）から、闘技場の座標（前が x）へ。左向きは鏡に映す。 */
    private static Vec3 world(Vec3 v, int face) {
        return new Vec3(v.z() * face, v.y(), -v.x());
    }

    /** 同じく、左向きは半回転で作る。 */
    private static Vec3 faced(Vec3 v, int face) {
        return new Vec3(v.z() * face, v.y(), -v.x() * face);
    }

    // ------------------------------------------------------------ 組み立ての部品

    /** 武器の置き場所。原作の握りと向きをそのまま使う。モデルは -Y が切っ先である。 */
    static Skeleton.Mat4 weapon(float[] p) {
        return weapon(blade(p[8], p[9]), new Vec3(-1, 0, 0), new Vec3(-p[7], p[6], p[5]));
    }

    /** 切っ先の向き。 */
    static Vec3 blade(double wa, double wz) {
        double a = Math.toRadians(wa);
        double z = Math.toRadians(wz);
        return new Vec3(-Math.cos(a) * Math.sin(z), Math.sin(a), Math.cos(a) * Math.cos(z)).unit();
    }

    /** @param thin 刃の厚みの向き */
    static Skeleton.Mat4 weapon(Vec3 blade, Vec3 thin, Vec3 grip) {
        Vec3 up = blade.times(-1);
        Vec3 flat = thin.perpendicularTo(up, FORWARD);
        return Skeleton.Mat4.of(up.cross(flat), up, flat, grip);
    }

    /** 頭や胴に付いたまま動く飾り（王冠・襟・光輪など）を、骨格の位置へ置く。 */
    void attach(Map<String, Skeleton.Mat4> parts, Map<String, Vec3> scales, double size) {
        for (String name : rig.partNames()) {
            Rig.Part part = rig.part(name);
            if (parts.containsKey(name) || part.isRoot() || !part.drawn() || !parts.containsKey(part.parent())) {
                continue;
            }
            Skeleton.Mat4 parent = parts.get(part.parent());
            Skeleton.Mat4 local = Skeleton.local(part.base(), Transform.IDENTITY);
            put(parts, scales, name, placed(new Skeleton.Mat4(parent).mul(local),
                    point(parent, local.position().times(size))), size);
        }
    }

    /**
     * 付け根から先まで、2節の手足を置く。届かないぶんは少し伸ばして繋ぐ。
     *
     * @param a 付け根の側の長さ
     * @param b 先の側の長さ
     */
    static void limb(Map<String, Skeleton.Mat4> parts, Map<String, Vec3> scales, String upper,
                     String lower, Vec3 from, Vec3 to, double a, double b, Vec3 pole,
                     Vec3 upperFront, Vec3 lowerFront, double size) {
        Vec3 line = to.minus(from);
        double distance = Math.max(0.05, line.length());
        double stretch = Math.max(1, distance / ((a + b) * 0.995));
        double first = a * stretch;
        double second = b * stretch;
        double along = (first * first - second * second + distance * distance) / (2 * distance);
        double off = Math.sqrt(Math.max(0, first * first - along * along));
        Vec3 axis = line.unit();
        Vec3 middle = from.plus(axis.times(along)).plus(pole.perpendicularTo(axis, UP).times(off));
        Vec3 y = from.minus(middle).unit();
        Vec3 z = upperFront.perpendicularTo(y, UP);
        parts.put(upper, Skeleton.Mat4.of(y.cross(z), y, z, from));
        Vec3 lowerY = middle.minus(to).unit();
        Vec3 lowerZ = lowerFront.perpendicularTo(lowerY, z);
        parts.put(lower, Skeleton.Mat4.of(lowerY.cross(lowerZ), lowerY, lowerZ, middle));
        scales.put(upper, new Vec3(size, size * stretch, size));
        scales.put(lower, new Vec3(size, size * stretch, size));
    }

    /** 外套。胴が前へ倒れても、布は真下へ垂れようとする。 */
    void cape(Map<String, Skeleton.Mat4> parts, Map<String, Vec3> scales, Skeleton.Mat4 torso,
              Vec3 at, double size) {
        Vec3 pin = point(torso, at.times(size));
        double drop = -at("外套裾").y() * size;
        Vec3 back = rotate(torso, FORWARD).times(-1);
        Vec3 flat = new Vec3(back.x(), 0, back.z()).unit();
        for (String name : List.of("外套", "外套裾")) {
            Vec3 down = hanging(flat, name.equals("外套") ? cape : hem);
            Vec3 y = down.times(-1);
            Vec3 z = flat.times(-1).perpendicularTo(y, UP);
            put(parts, scales, name, Skeleton.Mat4.of(y.cross(z), y, z, pin), size);
            pin = pin.plus(down.times(drop));
        }
    }

    private static Vec3 hanging(Vec3 back, double degrees) {
        double a = Math.toRadians(degrees);
        return back.times(Math.sin(a)).plus(UP.times(-Math.cos(a)));
    }

    static void put(Map<String, Skeleton.Mat4> parts, Map<String, Vec3> scales, String name,
                    Skeleton.Mat4 at, double scale) {
        parts.put(name, at);
        scales.put(name, new Vec3(scale, scale, scale));
    }

    /** 骨格の中での、親から見た位置。 */
    Vec3 at(String part) {
        return rig.part(part).base().translation();
    }

    static Skeleton.Mat4 placed(Skeleton.Mat4 rotation, Vec3 position) {
        return PilgrimPose.placed(rotation, position);
    }

    static Vec3 rotate(Skeleton.Mat4 matrix, Vec3 v) {
        return point(matrix, v).minus(matrix.position());
    }

    static Vec3 point(Skeleton.Mat4 matrix, Vec3 local) {
        return PilgrimPose.point(matrix, local);
    }
}
