package jp.mcserver.core.raid;

import java.util.ArrayList;
import java.util.List;

/**
 * 部位1つぶんの彫刻。凸な塊（点の集まりの凸包）を足し合わせて形を作る（`raid_model_spec.md` §8）。
 *
 * <p>長さの単位は<b>1ブロック16単位</b>、原点は部位の原点（中心または付け根）である。
 * +Z が正面、+Y が上、+X が個体の左。右側の部位は x が負になる。
 *
 * <p><b>箱ではなく凸包で作る。</b>Minecraft のモデルは直方体しか持てないが、厚みの無い面を
 * 任意の角度で置き、面の輪郭を絵の透明部分で切り抜けば、どんな平らな多角形も描ける
 * （{@link SculptureBaker}）。そのため斜めの装甲・円錐のトゲ・角錐の槍を段差なしで作れる。
 */
final class Sculpture {

    /** 素材。色と模様の付け方が変わる（{@link SculptureBaker}）。 */
    enum Finish {
        /** 象牙色の装甲。石目と細かなひびを持つ。 */
        IVORY,
        /** 黒い機械骨格。 */
        FRAME,
        /** 継ぎ目の帯。骨格より明るい灰色。 */
        BAND,
        /** 足元の石。 */
        STONE,
        /** 破れた外套。 */
        CLOTH,
        /** 青紫に光る目。影の影響を受けない。 */
        EYE,
        /** 虚刃の衛士の腹や剣の芯。暗い紫の結晶。 */
        VOID,
        /** 剣の光る縁。 */
        EDGE,
        /** 浮遊剣の芯（半透明）。 */
        GHOST,
        /** 浮遊剣の縁（半透明）。 */
        GHOST_EDGE,
        /** 盾を割る斧の縁。金色に光る。 */
        GOLD,
        /** 王の黒い甲冑。折れ目に金の細い縁が走り、ところどころ金のひびが入る。 */
        OBSIDIAN,
        /** 金の縁を持たない黒い鋼。指・棘・細い部品に使う。 */
        STEEL,
        /** 王の胸甲。中央の裂け目へ近づくほど、ひびが光る。 */
        CUIRASS,
        /** くすんだ金。王冠・茨・縁取り。 */
        BRONZE,
        /** 外套と長衣。黒に近い紫。 */
        SHROUD,
        /** 裂けて穴の開いた布。下へ行くほど穴が増える。 */
        TATTER,
        /** 王の肌。血の気が無く、片頬にひびが入る。模様は頭の中の位置で決まる。 */
        SKIN,
        /** 王の目。色の抜けた青。 */
        EYEBALL,
        /** 黒髪。 */
        HAIR,
        /** 胸と光輪の、金色の光。 */
        AURUM,
        /** 王笏の、青紫の光。 */
        AMETHYST,
        /** 巡礼者の羽織の表。黒い絹に金の刺繍が載る（{@link Vestment}）。ここから下は巡礼者の素材である。 */
        ROBE,
        /** 羽織の裏。濡れたように光る翡翠色の繻子。 */
        JADE,
        /** 裳。黒地に赤銅色の花唐草。 */
        BROCADE,
        /** 合わせの着物と帯。黒い地紋が入る。 */
        SILK,
        /** 編笠の黒い編み目と、縁の雷文。 */
        WICKER,
        /** 鈴の古い真鍮。 */
        BRASS,
        /** 杖の柄。艶の出た古木。 */
        STAVE,
        /** 首飾りや留め具の、磨かれた金。 */
        GILT,
        /** 首飾りの宝石。 */
        GEM,
        /** 血の気の無い肌。 */
        PALE,
        /** 笠の影に沈んだ顔。 */
        SHADED,
        /** 黒い革の長靴。 */
        LEATHER,
        /** 亡者の、顔の無い面。ここから下は葬列の亡者の素材で、くすんだ色しか使わない（{@link Mourning}）。 */
        VISAGE,
        /** 亡者の、干からびた肌。 */
        WITHER,
        /** 骨のように褪せた麻。下ほど泥を吸う。 */
        LINEN,
        /** 読めない文字を織り込んだ帯。 */
        SCRIPT,
        /** 黒く朽ちた切れ端。 */
        FRAY,
        /** 濡れたように黒い前垂れ。 */
        TAR,
        /** 泥に固まった裾。 */
        MIRE,
        /** 縄と数珠。 */
        CORD,
        /** 織女の顔。青白い肌・紅を引いた目元・縫われた口。ここから下は織女の素材である（{@link Loomwork}）。 */
        MASK,
        /** 織女の首と手。 */
        FLESH,
        /** 伏せた目。 */
        GLANCE,
        /** 黒髪。先へ行くほど赤く焼ける。 */
        TRESS,
        /** 蜘蛛の胴と脚の、黒く硬い殻。 */
        CHITIN,
        /** 艶のある黒い靴。 */
        LACQUER,
        /** 金の糸と金具。 */
        THREAD,
        /** 上へたなびく、織りかけの金の衣。布の上の位置の番号は、端までの距離を指す。 */
        GAUZE,
        /** 黒い宮廷装束。 */
        COURT,
        /** 装束の赤い裏地。 */
        CRIMSON,
        /** 三つの国の旗。布の上の位置の番号が、0 で赤、1 で白、2 で黒の国を指す。 */
        STANDARD,
        /** 冠の紫の布。 */
        VIOLET,
        /** 赤い石。 */
        RUBY,
        /** 珠。 */
        PEARL,
        /** 冠に挿した赤い花。 */
        PETAL,
        /** 糸をたどる星と、体を覆う糸。自ら光る。 */
        STARRY,
        /** 糸をたどる月。自ら光る。 */
        LUNAR,
        /** 近衛の板金。使い込まれた明るい鋼。ここから下は近衛の素材である（{@link Armory}）。 */
        PLATED,
        /** 唐草を彫り込んだ鋼。 */
        ENGRAVED,
        /** くすんだ真鍮の縁。 */
        LATTEN,
        /** 唐草を彫り込んだ真鍮。 */
        CHASED,
        /** 鎖帷子。 */
        MAIL,
        /** 黒い革の小札と帯。 */
        LAMELLAR,
        /** 赤い組紐。 */
        PLAIT,
        /** 赤い帯。 */
        SASH,
        /** 裾の裂けた黒い外套。下の端だけが褪せている。 */
        MANTLE,
        /** 外套の、褪せていない上の部分。 */
        PALL,
        /** 煙のように裂けた、紫がかった黒い布。下へ行くほど穴が増える。 */
        SMOKE,
        /** 布地のままの頭巾。 */
        COWL,
        /** 頭巾の奥の、何も映さない暗がり。 */
        GLOOM,
        /** 磨いた刃。縁だけが青白い。 */
        BLADE,
        /** 古びて欠けた黒い鉄。斧・槌・大剣の頭に使う。 */
        IRONED,
        /** 大剣の樋に刻まれた文字。奥で赤く光る。 */
        RUNE;

        boolean glows() {
            return this == STARRY || this == LUNAR || this == EYE || this == EDGE || this == GHOST || this == GHOST_EDGE
                    || this == GOLD || this == AMETHYST || this == AURUM
                    || this == EYEBALL;
        }

        boolean translucent() {
            return this == GHOST || this == GHOST_EDGE;
        }
    }

    /** 凸な塊。面はそれぞれ外向きの法線を持つ。 */
    record Solid(Finish finish, List<Face> faces, double[] center, double radius,
                 List<Face> buried, List<Face> trimmed) {

        /** 見えないので描かないが、隣の塊へ続いているわけではない面か。その手前の辺は縁として光る。 */
        boolean trimmed(Face face) {
            return trimmed.stream().anyMatch(other -> other == face);
        }

        /** 隣の塊とぴったり接していて、どこからも見えない面か。 */
        boolean buried(Face face) {
            for (Face other : buried) {
                if (other == face) {
                    return true;
                }
            }
            return false;
        }

        /** 点が塊の内側にあるか。{@code margin} だけ内側へ入っていることを求める。 */
        boolean contains(double[] p, double margin) {
            if (distance(center, p) > radius) {
                return false; // 間引いて閉じなくなった塊は、面だけで調べると果てしなく広い
            }
            for (Face face : faces) {
                if (dot(face.normal, p) - face.offset > -margin) {
                    return false;
                }
            }
            return true;
        }
    }

    /**
     * 平らな凸多角形。頂点は外から見て反時計回り。
     *
     * @param normals 頂点ごとの、曲面としての法線。滑らかな陰影に使う。平らな面なら null
     * @param cloth   頂点ごとの、布の上の位置（{@link Weave}）。模様を持たない面なら null
     */
    record Face(Finish finish, double[] normal, double offset, List<double[]> corners,
                List<double[]> normals, List<double[]> cloth) {

        Face(Finish finish, double[] normal, double offset, List<double[]> corners,
             List<double[]> normals) {
            this(finish, normal, offset, corners, normals, null);
        }
    }

    /**
     * 布の表と裏。
     *
     * @param lining 裏の素材
     * @param cloth  格子点ごとの、布の上の位置。{@code {型紙の番号, 横, 裾からの高さ, 襞の深さ}}
     */
    record Weave(Finish lining, double[][][] cloth) {
    }

    private final List<Solid> solids = new ArrayList<>();
    /** 仕上げの幅・高さ・奥行きの倍率。模様は掛ける前の位置で描く。 */
    private double[] build = {1, 1, 1};
    private double[] matrix = {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0};
    /** 置いたあとの点を動かす変形。同じ体から、姿勢の違う個体を作る。 */
    private java.util.function.UnaryOperator<double[]> bend = q -> q;
    private Dye dye = new Dye(1, 1, 1, 0);
    private boolean lean;

    /** 見えない面を作らない。布の縁の厚みと管の端の蓋を省き、管も1マス1枚の曲面として描く。近くで見せる手や顔には使わない。 */
    Sculpture lean() {
        lean = true;
        return this;
    }

    private static final ThreadLocal<Double> CELL = ThreadLocal.withInitial(() -> 0.0);

    /** 粗く作るときの、マスの大きさの目安（単位）。0 なら書いたとおりに作る。 */
    private final double coarse = CELL.get();

    {
        lean = coarse > 0;
    }

    /**
     * 遠くからしか見ない体を、面を減らして作る。形の書き方は変えずに、格子と管の節を
     * {@code cell} ほどの間隔まで間引き、落とした稜線を角に戻し、それより小さい飾りを省く。
     */
    static Sculpture afar(double cell, java.util.function.Supplier<Sculpture> shape) {
        double before = CELL.get();
        CELL.set(cell);
        try {
            return shape.get();
        } finally {
            CELL.set(before);
        }
    }

    /** 近い点どうしを、その真ん中の1点にまとめる。 */
    private static List<double[]> weld(List<double[]> points, double reach) {
        List<List<double[]>> groups = new ArrayList<>();
        for (double[] p : points) {
            List<double[]> home = null;
            for (List<double[]> group : groups) {
                if (group.stream().allMatch(q -> distance(p, q) < reach)) {
                    home = group;
                    break;
                }
            }
            if (home == null) {
                home = new ArrayList<>();
                groups.add(home);
            }
            home.add(p);
        }
        List<double[]> welded = new ArrayList<>();
        for (List<double[]> group : groups) {
            double[] middle = new double[3];
            for (double[] p : group) {
                for (int i = 0; i < 3; i++) {
                    middle[i] += p[i] / group.size();
                }
            }
            welded.add(middle);
        }
        return welded;
    }

    /** 面の頂点を、重なりを除いて集める。 */
    private static List<double[]> corners(List<Face> faces) {
        List<double[]> all = new ArrayList<>();
        for (Face face : faces) {
            for (double[] q : face.corners()) {
                if (all.stream().noneMatch(p -> distance(p, q) < 1e-4)) {
                    all.add(q);
                }
            }
        }
        return all;
    }

    /** 小さい面から順に、外しても形がほとんど膨らまないものを外し、隣の面を延ばして塞ぐ。落とした稜線は角に戻る。 */
    private List<Face> blunt(Finish finish, List<Face> faces) {
        List<Face> planes = new ArrayList<>(faces);
        List<Face> order = new ArrayList<>(faces);
        order.sort(java.util.Comparator.comparingDouble(Sculpture::area));
        List<Face> best = faces;
        for (Face small : order) {
            if (planes.size() <= 4) {
                break;
            }
            List<Face> rest = new ArrayList<>(planes);
            rest.remove(small);
            List<double[]> points = meet(rest);
            if (points.size() < 4 || points.stream().anyMatch(q -> faces.stream()
                    .anyMatch(f -> dot(f.normal(), q) - f.offset() > 0.15 * coarse))) {
                continue;
            }
            List<Face> next = hullFaces(finish, points);
            // 塞がらずに開いた形は、元に無い面が現れるので分かる
            if (next.size() >= 4 && next.size() < best.size() && next.stream().allMatch(f -> rest.stream()
                    .anyMatch(r -> dot(r.normal(), f.normal()) > 1 - 1e-5
                            && Math.abs(r.offset() - f.offset()) < 4e-3))) {
                planes = rest;
                best = next;
            }
        }
        return best;
    }

    private static double area(Face face) {
        double[] sum = new double[3];
        List<double[]> c = face.corners();
        for (int i = 1; i + 1 < c.size(); i++) {
            double[] part = cross(subtract(c.get(i), c.get(0)), subtract(c.get(i + 1), c.get(0)));
            for (int k = 0; k < 3; k++) {
                sum[k] += part[k];
            }
        }
        return Math.sqrt(dot(sum, sum)) / 2;
    }

    /** 3枚の面が交わる点のうち、どの面の外にも出ないもの。 */
    private static List<double[]> meet(List<Face> planes) {
        List<double[]> points = new ArrayList<>();
        for (int i = 0; i < planes.size(); i++) {
            for (int j = i + 1; j < planes.size(); j++) {
                double[] line = cross(planes.get(i).normal(), planes.get(j).normal());
                for (int k = j + 1; k < planes.size(); k++) {
                    Face a = planes.get(i);
                    Face b = planes.get(j);
                    Face c = planes.get(k);
                    double det = dot(line, c.normal());
                    if (Math.abs(det) < 1e-4) {
                        continue;
                    }
                    double[] bc = scale(cross(b.normal(), c.normal()), a.offset() / det);
                    double[] ca = scale(cross(c.normal(), a.normal()), b.offset() / det);
                    double[] ab = scale(line, c.offset() / det);
                    double[] q = p(bc[0] + ca[0] + ab[0], bc[1] + ca[1] + ab[1], bc[2] + ca[2] + ab[2]);
                    if (planes.stream().allMatch(f -> dot(f.normal(), q) - f.offset() < 1e-3)
                            && points.stream().noneMatch(o -> distance(o, q) < 1e-3)) {
                        points.add(q);
                    }
                }
            }
        }
        return points;
    }

    /** 間引いて残す番号。端は必ず残す。{@code gap} は隣り合う番号の間隔（いちばん広い所）。 */
    private int[] keep(int count, boolean closed, java.util.function.IntToDoubleFunction gap) {
        List<Integer> kept = new ArrayList<>(List.of(0));
        double since = 0;
        int end = closed ? count : count - 1;
        for (int i = 1; i < end; i++) {
            since += gap.applyAsDouble(i - 1);
            if (since + gap.applyAsDouble(i) / 2 >= coarse) {
                kept.add(i);
                since = 0;
            }
        }
        if (!closed) {
            kept.add(count - 1);
        } else {
            for (int i = 1; kept.size() < Math.min(4, count); i++) { // 一周する物は、つぶれない数を残す
                int want = i * count / 4;
                if (!kept.contains(want)) {
                    kept.add(want);
                }
            }
            kept.sort(null);
        }
        return kept.stream().mapToInt(Integer::intValue).toArray();
    }

    private static double[][] pick(double[][] row, int[] columns) {
        return java.util.Arrays.stream(columns).mapToObj(u -> row[u]).toArray(double[][]::new);
    }

    /** 個体ごとの色味の倍率と、染みの位置を決める番号。 */
    record Dye(double red, double green, double blue, long seed) {
    }

    Dye dye() {
        return dye;
    }

    Sculpture dyed(double red, double green, double blue, long seed) {
        dye = new Dye(red, green, blue, seed);
        return this;
    }

    /** 中で作った形の点を、最後に {@code warp} で動かす。 */
    Sculpture bent(java.util.function.UnaryOperator<double[]> warp, Runnable body) {
        java.util.function.UnaryOperator<double[]> saved = bend;
        bend = warp;
        body.run();
        bend = saved;
        return this;
    }

    private double[] place(double[] q) {
        return bend.apply(apply(matrix, q));
    }

    List<Solid> solids() {
        return solids;
    }

    // ------------------------------------------------------------------ 座標の入れ子

    /** 平行移動してから回転（度、X→Y→Z の順に右から掛ける）した座標の中で作る。 */
    Sculpture at(double x, double y, double z, double rx, double ry, double rz, Runnable body) {
        double[] saved = matrix;
        matrix = multiply(matrix, compose(x, y, z, rx, ry, rz));
        body.run();
        matrix = saved;
        return this;
    }

    /** 部位の姿勢を打ち消し、個体の足元を原点とした座標の中で作る。 */
    Sculpture within(Skeleton.Mat4 stance, Runnable body) {
        Skeleton.Mat4 m = stance.inverseRigid();
        double[] saved = matrix;
        double[] rows = new double[12];
        for (int column = 0; column < 4; column++) {
            Vec3 c = column < 3 ? m.axis(column) : m.position();
            rows[column] = c.x();
            rows[4 + column] = c.y();
            rows[8 + column] = c.z();
        }
        matrix = multiply(matrix, rows);
        body.run();
        matrix = saved;
        return this;
    }

    Sculpture at(double x, double y, double z, Runnable body) {
        return at(x, y, z, 0, 0, 0, body);
    }

    /** 軸ごとに伸び縮みさせた座標の中で作る。書いた形の比率だけを変えるときに使う。 */
    Sculpture scaled(double x, double y, double z, Runnable body) {
        double[] saved = matrix;
        matrix = multiply(matrix, new double[] {x, 0, 0, 0, 0, y, 0, 0, 0, 0, z, 0});
        body.run();
        matrix = saved;
        return this;
    }

    /**
     * 体つきを変える。全体を伸び縮みさせるが、模様は元の形の上に描いたものがそのまま付いてくる。
     */
    Sculpture built(double x, double y, double z, Runnable body) {
        build = new double[] {x, y, z};
        return scaled(x, y, z, body);
    }

    /** 模様を描くための、体つきを変える前の位置。 */
    double[] drawnAt(double[] p) {
        return new double[] {p[0] / build[0], p[1] / build[1], p[2] / build[2]};
    }

    /** 左右を入れ替えた座標の中で作る。左用に書いた形を右へ写す。 */
    Sculpture mirrored(Runnable body) {
        double[] saved = matrix;
        matrix = multiply(matrix, new double[] {-1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0});
        body.run();
        matrix = saved;
        return this;
    }

    /** 左（+X）側に書いた形を、左右の両方へ置く。 */
    Sculpture both(Runnable body) {
        body.run();
        return mirrored(body);
    }

    // ------------------------------------------------------------------ 形

    /** 点の集まりの凸包。 */
    Sculpture hull(Finish finish, double[]... points) {
        add(finish, points, null, List.of());
        return this;
    }

    /**
     * 凸包を1つ足す。
     *
     * @param normals 点ごとの曲面の法線（無い点は null）。どの点も持たないなら null
     * @param joints 隣の塊と共有する頂点の組。頂点がどれか1組に収まる面は、描かない面として印を付ける
     */
    private void add(Finish finish, double[][] points, double[][] normals,
                     List<double[][]> joints) {
        List<double[]> placed = new ArrayList<>();
        for (double[] p : points) {
            double[] q = place(p);
            boolean duplicate = false;
            for (double[] other : placed) {
                duplicate |= distance(other, q) < 1e-4;
            }
            if (!duplicate) {
                placed.add(q);
            }
        }
        List<Face> faces = hullFaces(finish, placed);
        if (coarse > 0 && joints.isEmpty() && normals == null) {
            List<double[]> welded = weld(placed, 0.35 * coarse);
            List<Face> fewer = welded.size() < 4 ? List.of() : blunt(finish, hullFaces(finish, welded));
            faces = blunt(finish, faces);
            if (fewer.size() >= 4 && fewer.size() < faces.size()) {
                faces = fewer;
            }
            placed = corners(faces);
        }
        double[] center = new double[3];
        for (double[] p : placed) {
            for (int i = 0; i < 3; i++) {
                center[i] += p[i] / placed.size();
            }
        }
        double radius = 0;
        for (double[] p : placed) {
            radius = Math.max(radius, distance(center, p));
        }
        if (coarse > 0 && joints.isEmpty() && radius < coarse / 5) {
            return; // 遠目には1画素ほどの飾り
        }
        List<Face> buried = new ArrayList<>();
        for (double[][] joint : joints) {
            List<double[]> shared = new ArrayList<>();
            for (double[] p : joint) {
                shared.add(place(p));
            }
            for (Face face : faces) {
                if (face.corners().stream().allMatch(corner -> shared.stream()
                        .anyMatch(p -> distance(p, corner) < 2e-3))) {
                    buried.add(face);
                }
            }
        }
        if (normals != null) {
            double[] turn = matrix.clone();
            turn[3] = 0;
            turn[7] = 0;
            turn[11] = 0;
            faces.replaceAll(face -> smooth(face, points, normals, turn, buried));
        }
        if (faces.size() >= 4) {
            solids.add(new Solid(finish, faces, center, radius, buried, new ArrayList<>()));
        }
    }

    /** 直前に足した布の1マスから、表（と裏）だけを残す。 */
    private void trim(double[][] points, boolean back) {
        Solid solid = solids.get(solids.size() - 1);
        for (Face face : solid.faces()) {
            boolean kept = false;
            for (int side = 0; side < (back ? 2 : 1); side++) {
                int at = side;
                kept |= face.corners().stream().allMatch(corner -> {
                    for (int i = 0; i < 4; i++) {
                        if (distance(points[i * 2 + at], corner) < 2e-3) {
                            return true;
                        }
                    }
                    return false;
                });
            }
            if (!kept && !solid.buried().contains(face)) {
                solid.buried().add(face);
                solid.trimmed().add(face);
            }
        }
    }

    /** 管を、輪切りをつないだ1枚の曲面として作る。 */
    private boolean faceted;

    private Sculpture hose(Finish finish, double[][][] rings, double[] middle, double thick, boolean closed) {
        int sides = rings[0].length;
        double[][][] grid = new double[closed ? rings.length + 1 : rings.length][][];
        double[] along = subtract(rings[1][0], rings[0][0]);
        double[] normal = cross(subtract(rings[0][1], rings[0][sides - 1]), along);
        boolean outward = dot(normal, subtract(rings[0][0], middle)) > 0;
        for (int i = 0; i < grid.length; i++) {
            double[][] ring = rings[i % rings.length];
            grid[i] = new double[sides][];
            for (int k = 0; k < sides; k++) {
                grid[i][k] = ring[outward ? k : (sides - k) % sides];
            }
        }
        // 角の少ない管は、長手の稜が縁として光る
        faceted = sides <= 10;
        shell(finish, grid, thick, true, false);
        faceted = false;
        return this;
    }

    /** 直前に足した布の1マスの、表と裏の面へ、布の上の位置と裏の素材を持たせる。 */
    private void dress(double[][] points, double[][] cloth, Finish lining) {
        Solid solid = solids.get(solids.size() - 1);
        solid.faces().replaceAll(face -> {
            if (solid.buried(face)) {
                return face;
            }
            for (int side = 0; side < 2; side++) {
                List<double[]> found = new ArrayList<>();
                for (double[] corner : face.corners()) {
                    for (int i = 0; i < 4; i++) {
                        if (distance(place(points[i * 2 + side]), corner) < 2e-3) {
                            found.add(cloth[i]);
                            break;
                        }
                    }
                }
                if (found.size() == face.corners().size()) {
                    return new Face(side == 0 ? face.finish() : lining, face.normal(),
                            face.offset(), face.corners(), face.normals(), found);
                }
            }
            return face;
        });
    }

    /** 面の頂点すべてに曲面の法線があれば、それを持たせる。 */
    private Face smooth(Face face, double[][] points, double[][] normals, double[] turn,
                        List<Face> buried) {
        if (buried.contains(face)) {
            return face;
        }
        List<double[]> found = new ArrayList<>();
        for (double[] corner : face.corners()) {
            double[] best = null;
            for (int i = 0; i < points.length && best == null; i++) {
                if (normals[i] != null && distance(place(points[i]), corner) < 2e-3) {
                    best = normalize(apply(turn, normals[i]));
                }
            }
            if (best == null || dot(best, face.normal()) < 0.1) {
                return face;
            }
            found.add(best);
        }
        return new Face(face.finish(), face.normal(), face.offset(), face.corners(), found);
    }

    // ------------------------------------------------------------------ 曲面と帯

    /**
     * 厚みのある曲面。格子の1マスを1つの塊にし、マスどうしの継ぎ目は描かない。
     *
     * @param grid   表面の点。{@code grid[下から][横]}。横×上の外積が表を向く
     * @param thick  裏へ付ける厚み
     * @param closed 横方向に一周して繋がるか
     * @param back   裏面も見えるか
     */
    Sculpture shell(Finish finish, double[][][] grid, double thick, boolean closed, boolean back) {
        return shell(finish, grid, null, thick, closed, back);
    }

    /** 布の曲面。表と裏で素材が変わり、表には型紙の模様が載る。 */
    Sculpture shell(Finish finish, double[][][] grid, Weave weave, double thick, boolean closed,
                    boolean back) {
        // 先に置いてから作る。平らにならしたマスが、あとの変形で折れ直さないようにするため
        double[][][] world = new double[grid.length][grid[0].length][];
        for (int v = 0; v < grid.length; v++) {
            for (int u = 0; u < grid[0].length; u++) {
                world[v][u] = place(grid[v][u]);
            }
        }
        if (coarse > 0) {
            double[][][] fine = world;
            int wide = fine[0].length;
            int[] rows = keep(fine.length, false, v -> {
                double most = 0;
                for (int u = 0; u < wide; u++) {
                    most = Math.max(most, distance(fine[v][u], fine[v + 1][u]));
                }
                return most;
            });
            int[] columns = keep(wide, closed, u -> {
                double most = 0;
                for (double[][] row : fine) {
                    most = Math.max(most, distance(row[u], row[(u + 1) % wide]));
                }
                return most;
            });
            world = new double[rows.length][][];
            double[][][] cloth = weave == null ? null : new double[rows.length][][];
            for (int v = 0; v < rows.length; v++) {
                world[v] = pick(fine[rows[v]], columns);
                if (cloth != null) {
                    double[][] from = weave.cloth()[rows[v]];
                    cloth[v] = pick(from, closed
                            ? java.util.stream.IntStream.concat(java.util.Arrays.stream(columns),
                                    java.util.stream.IntStream.of(wide)).toArray() : columns);
                }
            }
            if (weave != null) {
                weave = new Weave(weave.lining(), cloth);
            }
        }
        double[] m = matrix;
        double size = m[0] * (m[5] * m[10] - m[6] * m[9]) - m[1] * (m[4] * m[10] - m[6] * m[8])
                + m[2] * (m[4] * m[9] - m[5] * m[8]);
        java.util.function.UnaryOperator<double[]> warp = bend;
        matrix = new double[] {1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1, 0};
        bend = q -> q;
        sew(finish, world, weave, thick * Math.cbrt(size), closed, back);
        matrix = m;
        bend = warp;
        return this;
    }

    /** 軽い作りのとき、これより小さい歪みのマスは、三角形2枚に割らず1枚の平面で描く（単位）。 */
    private static final double FLAT = 0.22;

    /**
     * 歪んだ四角の4点を、いちばん近い平面へ寄せる。
     *
     * <p>クライアントは表示体の面を1枚残らず毎フレーム積み直すため、面の数がそのまま重さになる。
     * 陰影は曲面の法線で絵へ焼き込むので、平らにしても見た目はほとんど変わらない。
     */
    private static void flatten(double[][] points, int side, double flat) {
        double[] a = points[side];
        double[] b = points[2 + side];
        double[] c = points[4 + side];
        double[] d = points[6 + side];
        double[] normal = cross(subtract(c, a), subtract(d, b));
        double length = Math.sqrt(dot(normal, normal));
        if (length < 1e-9) {
            return;
        }
        normal = scale(normal, 1 / length);
        double warp = (dot(a, normal) + dot(c, normal) - dot(b, normal) - dot(d, normal)) / 4;
        double span = Math.min(distance(a, c), distance(b, d));
        if (Math.abs(warp) > Math.min(flat, 0.2 * span)) {
            return;
        }
        for (int i = 0; i < 4; i++) {
            points[i * 2 + side] = subtract(points[i * 2 + side], scale(normal, i % 2 == 0 ? warp : -warp));
        }
    }

    private Sculpture sew(Finish finish, double[][][] grid, Weave weave, double thick, boolean closed,
                          boolean back) {
        int rows = grid.length;
        int columns = grid[0].length;
        double[][][] inner = new double[rows][columns][];
        double[][][] normals = new double[rows][columns][];
        for (int v = 0; v < rows; v++) {
            for (int u = 0; u < columns; u++) {
                double[] left = grid[v][closed ? (u + columns - 1) % columns : Math.max(0, u - 1)];
                double[] right = grid[v][closed ? (u + 1) % columns
                        : Math.min(columns - 1, u + 1)];
                double[] normal = cross(subtract(right, left), subtract(
                        grid[Math.min(rows - 1, v + 1)][u], grid[Math.max(0, v - 1)][u]));
                double length = Math.sqrt(dot(normal, normal));
                inner[v][u] = length < 1e-9 ? grid[v][u]
                        : subtract(grid[v][u], scale(normal, thick / length));
                normals[v][u] = length < 1e-9 ? null : scale(normal, 1 / length);
            }
        }
        int cells = closed ? columns : columns - 1;
        for (int v = 0; v + 1 < rows; v++) {
            for (int u = 0; u < cells; u++) {
                int w = (u + 1) % columns;
                double[][] points = {grid[v][u], inner[v][u], grid[v][w], inner[v][w],
                        grid[v + 1][w], inner[v + 1][w], grid[v + 1][u], inner[v + 1][u]};
                if (lean) {
                    double flat = coarse > 0 ? 3 * FLAT : FLAT;
                    flatten(points, 0, flat);
                    flatten(points, 1, flat);
                }
                double[][] a = {points[0], points[1]};
                double[][] b = {points[2], points[3]};
                double[][] c = {points[4], points[5]};
                double[][] d = {points[6], points[7]};
                List<double[][]> joints = new ArrayList<>();
                if (v > 0) {
                    joints.add(new double[][] {a[0], a[1], b[0], b[1]});
                }
                if (v + 2 < rows) {
                    joints.add(new double[][] {c[0], c[1], d[0], d[1]});
                }
                if (!faceted && (closed || u > 0)) {
                    joints.add(new double[][] {a[0], a[1], d[0], d[1]});
                }
                if (!faceted && (closed || u + 1 < cells)) {
                    joints.add(new double[][] {b[0], b[1], c[0], c[1]});
                }
                if (!back) {
                    joints.add(new double[][] {a[1], b[1], c[1], d[1]});
                }
                double[][] shades = {normals[v][u], null, normals[v][w], null,
                        normals[v + 1][w], null, normals[v + 1][u], null};
                double[][] cloth = null;
                if (weave != null) {
                    // 一周する布は、継ぎ目のマスだけ横の位置を1周ぶん先へ送る
                    double[][] low = weave.cloth()[v];
                    double[][] high = weave.cloth()[v + 1];
                    int next = closed && w == 0 ? columns : w;
                    cloth = new double[][] {low[u], low[next], high[next], high[u]};
                    for (int i = 0; i < 4; i++) {
                        shades[i * 2 + 1] = shades[i * 2] == null ? null : scale(shades[i * 2], -1);
                    }
                }
                int before = solids.size();
                add(finish, points, shades, joints);
                if (lean && solids.size() > before) {
                    trim(points, back);
                }
                if (weave != null && solids.size() > before) {
                    dress(points, cloth, weave.lining());
                }
            }
        }
        return this;
    }

    /**
     * 断面を繋いだ帯。
     *
     * @param sections 断面ごとの頂点。どの断面も同じ数の点を持つ
     * @param closed   終わりが始まりへ繋がるか
     * @param floor    断面の最初と最後の点が作る面（土台に貼り付く側）を描かないか
     */
    Sculpture ribbon(Finish finish, double[][][] sections, boolean closed, boolean floor) {
        return ribbon(finish, sections, null, closed, floor);
    }

    /** @param path 断面の中心。渡すと、管として滑らかな陰影を付ける */
    private Sculpture ribbon(Finish finish, double[][][] sections, double[][] path, boolean closed,
                             boolean floor) {
        if (coarse > 0) {
            double[][][] fine = sections;
            int[] kept = keep(fine.length, closed, i -> {
                double most = 0;
                for (int k = 0; k < fine[i].length; k++) {
                    most = Math.max(most, distance(place(fine[i][k]), place(fine[(i + 1) % fine.length][k])));
                }
                return most;
            });
            sections = java.util.Arrays.stream(kept).mapToObj(i -> fine[i]).toArray(double[][][]::new);
            path = path == null ? null : pick(path, kept);
        }
        int count = closed ? sections.length : sections.length - 1;
        for (int i = 0; i < count; i++) {
            double[][] a = sections[i];
            double[][] b = sections[(i + 1) % sections.length];
            double[][] all = new double[a.length + b.length][];
            System.arraycopy(a, 0, all, 0, a.length);
            System.arraycopy(b, 0, all, a.length, b.length);
            List<double[][]> joints = new ArrayList<>();
            if (closed || i > 0) {
                joints.add(a);
            }
            if (closed || i + 1 < count) {
                joints.add(b);
            }
            if (floor) {
                joints.add(new double[][] {a[0], a[a.length - 1], b[0], b[b.length - 1]});
            }
            double[][] normals = null;
            if (path != null) {
                normals = new double[all.length][];
                for (int k = 0; k < all.length; k++) {
                    double[] out = subtract(all[k], path[k < a.length ? i : (i + 1) % path.length]);
                    normals[k] = dot(out, out) < 1e-5
                            ? subtract(a[k % a.length], path[i]) : out;
                }
            }
            add(finish, all, normals, joints);
        }
        return this;
    }

    /** 折れ線に沿う管。半径は節ごとに決める。 */
    Sculpture tube(Finish finish, int sides, double[] radii, double[]... path) {
        if (coarse > 0) {
            double most = java.util.Arrays.stream(radii).max().orElse(0);
            double[][] fine = path;
            int[] kept = keep(path.length, false, i -> distance(fine[i], fine[i + 1]));
            path = pick(fine, kept);
            double[] all = radii;
            radii = java.util.Arrays.stream(kept).mapToDouble(i -> all[i]).toArray();
            sides = Math.min(sides, most < coarse / 3 ? 3 : most < coarse ? 4 : 6);
        }
        if (lean) {
            return hose(finish, rings(sides, radii, path, false), path[0],
                    0.3 * java.util.Arrays.stream(radii).max().orElse(1), false);
        }
        return ribbon(finish, rings(sides, radii, path, false), path, false, false);
    }

    /** 閉じた輪になる管。 */
    Sculpture loop(Finish finish, int sides, double radius, double[]... path) {
        if (coarse > 0) {
            double[][] fine = path;
            path = pick(fine, keep(path.length, true,
                    i -> distance(fine[i], fine[(i + 1) % fine.length])));
            sides = Math.min(sides, radius < coarse / 3 ? 3 : 4);
        }
        double[] radii = new double[path.length];
        java.util.Arrays.fill(radii, radius);
        if (lean) {
            return hose(finish, rings(sides, radii, path, true), path[0], 0.3 * radius, true);
        }
        return ribbon(finish, rings(sides, radii, path, true), path, true, false);
    }

    private static double[][][] rings(int sides, double[] radii, double[][] path, boolean closed) {
        int n = path.length;
        double[][][] sections = new double[n][sides][];
        double[] guide = null;
        for (int i = 0; i < n; i++) {
            double[] ahead = path[closed ? (i + 1) % n : Math.min(n - 1, i + 1)];
            double[] behind = path[closed ? (i + n - 1) % n : Math.max(0, i - 1)];
            double[] axis = normalize(subtract(ahead, behind));
            if (guide == null) {
                guide = Math.abs(axis[1]) > 0.9 ? p(0, 0, 1) : p(0, 1, 0);
                if (closed) {
                    // 輪は、輪の面の法線を基準にすると捩れない
                    guide = normalize(cross(subtract(path[1], path[0]),
                            subtract(path[n / 2], path[0])));
                }
            }
            double[] side = normalize(subtract(guide, scale(axis, dot(guide, axis))));
            if (!closed) {
                guide = side;
            }
            double[] other = cross(axis, side);
            for (int k = 0; k < sides; k++) {
                double angle = Math.PI * 2 * (k + 0.5) / sides;
                double r = Math.max(radii[i], 1e-3);
                sections[i][k] = p(
                        path[i][0] + (side[0] * Math.cos(angle) + other[0] * Math.sin(angle)) * r,
                        path[i][1] + (side[1] * Math.cos(angle) + other[1] * Math.sin(angle)) * r,
                        path[i][2] + (side[2] * Math.cos(angle) + other[2] * Math.sin(angle)) * r);
            }
        }
        return sections;
    }

    /** 直方体。 */
    Sculpture box(Finish finish, double x0, double y0, double z0,
                  double x1, double y1, double z1) {
        return taper(finish, y0, x0, x1, z0, z1, y1, x0, x1, z0, z1);
    }

    /** 下面と上面の大きさが違う台。 */
    Sculpture taper(Finish finish, double y0, double ax0, double ax1, double az0, double az1,
                    double y1, double bx0, double bx1, double bz0, double bz1) {
        return hull(finish,
                p(ax0, y0, az0), p(ax1, y0, az0), p(ax1, y0, az1), p(ax0, y0, az1),
                p(bx0, y1, bz0), p(bx1, y1, bz0), p(bx1, y1, bz1), p(bx0, y1, bz1));
    }

    /** 稜線を落とした直方体。 */
    Sculpture chamfer(Finish finish, double x0, double y0, double z0,
                      double x1, double y1, double z1, double c) {
        List<double[]> points = new ArrayList<>();
        double[][] ends = {{x0, x1}, {y0, y1}, {z0, z1}};
        for (int corner = 0; corner < 8; corner++) {
            double[] at = {ends[0][corner & 1], ends[1][corner >> 1 & 1], ends[2][corner >> 2]};
            for (int keep = 0; keep < 3; keep++) {
                double[] q = new double[3];
                for (int axis = 0; axis < 3; axis++) {
                    double inward = at[axis] == ends[axis][0] ? c : -c;
                    q[axis] = axis == keep ? at[axis] : at[axis] + inward;
                }
                points.add(q);
            }
        }
        return hull(finish, points.toArray(double[][]::new));
    }

    /**
     * 正面（+Z）を向く装甲板。輪郭を押し出し、表の縁だけを斜めに落とす。
     *
     * @param back  裏面の z
     * @param front 表面の z
     * @param bevel 縁を落とす幅
     * @param xy    輪郭の頂点（x, y の並び。凸であること）
     */
    Sculpture plate(Finish finish, double back, double front, double bevel, double... xy) {
        List<double[]> points = new ArrayList<>();
        double cx = 0;
        double cy = 0;
        int count = xy.length / 2;
        for (int i = 0; i < count; i++) {
            cx += xy[i * 2] / count;
            cy += xy[i * 2 + 1] / count;
        }
        double shoulder = front - Math.signum(front - back)
                * Math.min(bevel * 0.8, Math.abs(front - back) * 0.6);
        for (int i = 0; i < count; i++) {
            double x = xy[i * 2];
            double y = xy[i * 2 + 1];
            double reach = Math.hypot(x - cx, y - cy);
            double keep = Math.max(0.2, 1 - bevel * 1.25 / reach);
            points.add(p(x, y, back));
            points.add(p(x, y, shoulder));
            points.add(p(cx + (x - cx) * keep, cy + (y - cy) * keep, front));
        }
        return hull(finish, points.toArray(double[][]::new));
    }

    /** 錐台。底と先の半径を決め、間を {@code sides} 角形でつなぐ。先の半径 0 で角錐になる。 */
    Sculpture cone(Finish finish, int sides, double[] base, double baseRadius,
                   double[] tip, double tipRadius) {
        if (coarse > 0) {
            sides = Math.min(sides, Math.max(baseRadius, tipRadius) < coarse / 2 ? 4 : 6);
        }
        double[] axis = normalize(subtract(tip, base));
        double[] side = normalize(cross(axis, Math.abs(axis[1]) > 0.9 ? p(0, 0, 1) : p(0, 1, 0)));
        double[] other = cross(axis, side);
        List<double[]> points = new ArrayList<>();
        for (int i = 0; i < sides; i++) {
            double angle = Math.PI * 2 * (i + 0.5) / sides;
            for (int end = 0; end < 2; end++) {
                double[] from = end == 0 ? base : tip;
                double radius = end == 0 ? baseRadius : tipRadius;
                points.add(p(
                        from[0] + (side[0] * Math.cos(angle) + other[0] * Math.sin(angle)) * radius,
                        from[1] + (side[1] * Math.cos(angle) + other[1] * Math.sin(angle)) * radius,
                        from[2] + (side[2] * Math.cos(angle) + other[2] * Math.sin(angle)) * radius));
            }
        }
        return hull(finish, points.toArray(double[][]::new));
    }

    static double[] p(double x, double y, double z) {
        return new double[] {x, y, z};
    }

    // ------------------------------------------------------------------ 凸包

    private static List<Face> hullFaces(Finish finish, List<double[]> points) {
        List<Face> faces = new ArrayList<>();
        int n = points.size();
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                for (int k = j + 1; k < n; k++) {
                    double[] normal = cross(subtract(points.get(j), points.get(i)),
                            subtract(points.get(k), points.get(i)));
                    double length = Math.sqrt(dot(normal, normal));
                    if (length < 1e-6) {
                        continue;
                    }
                    normal = scale(normal, 1 / length);
                    double offset = dot(normal, points.get(i));
                    int above = 0;
                    int below = 0;
                    for (double[] q : points) {
                        double d = dot(normal, q) - offset;
                        above += d > 1e-3 ? 1 : 0;
                        below += d < -1e-3 ? 1 : 0;
                    }
                    if (above > 0 && below > 0) {
                        continue;
                    }
                    if (above > 0) {
                        normal = scale(normal, -1);
                        offset = -offset;
                    }
                    addFace(faces, finish, points, normal, offset);
                }
            }
        }
        return faces;
    }

    private static void addFace(List<Face> faces, Finish finish, List<double[]> points,
                                double[] normal, double offset) {
        for (Face face : faces) {
            if (dot(face.normal, normal) > 1 - 1e-6 && Math.abs(face.offset - offset) < 2e-3) {
                return;
            }
        }
        List<double[]> on = new ArrayList<>();
        double[] middle = new double[3];
        for (double[] q : points) {
            if (Math.abs(dot(normal, q) - offset) < 2e-3) {
                on.add(q);
                for (int i = 0; i < 3; i++) {
                    middle[i] += q[i];
                }
            }
        }
        middle = scale(middle, 1.0 / on.size());
        double[] v = up(normal);
        double[] u = cross(v, normal);
        double[] origin = middle;
        on.sort((a, b) -> Double.compare(
                Math.atan2(dot(subtract(a, origin), v), dot(subtract(a, origin), u)),
                Math.atan2(dot(subtract(b, origin), v), dot(subtract(b, origin), u))));
        faces.add(new Face(finish, normal, offset, on, null));
    }

    /** 面の中で上に当たる向き。石目を水平に揃えるため、できるだけ +Y に寄せる。 */
    static double[] up(double[] normal) {
        double[] guide = Math.abs(normal[1]) > 0.95 ? p(0, 0, -Math.signum(normal[1])) : p(0, 1, 0);
        return normalize(subtract(guide, scale(normal, dot(guide, normal))));
    }

    // ------------------------------------------------------------------ 計算

    static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    static double[] cross(double[] a, double[] b) {
        return p(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]);
    }

    static double[] subtract(double[] a, double[] b) {
        return p(a[0] - b[0], a[1] - b[1], a[2] - b[2]);
    }

    static double[] scale(double[] a, double k) {
        return p(a[0] * k, a[1] * k, a[2] * k);
    }

    static double[] normalize(double[] a) {
        return scale(a, 1 / Math.sqrt(dot(a, a)));
    }

    static double distance(double[] a, double[] b) {
        double[] d = subtract(a, b);
        return Math.sqrt(dot(d, d));
    }

    /** 平行移動と XYZ 順の回転を合成した 3×4 行列（行優先）。骨格（{@link Skeleton}）と同じ規約。 */
    static double[] compose(double x, double y, double z, double rx, double ry, double rz) {
        double a = Math.toRadians(rx);
        double b = Math.toRadians(ry);
        double c = Math.toRadians(rz);
        double[] m = {1, 0, 0, x, 0, 1, 0, y, 0, 0, 1, z};
        m = multiply(m, new double[] {1, 0, 0, 0,
                0, Math.cos(a), -Math.sin(a), 0, 0, Math.sin(a), Math.cos(a), 0});
        m = multiply(m, new double[] {Math.cos(b), 0, Math.sin(b), 0,
                0, 1, 0, 0, -Math.sin(b), 0, Math.cos(b), 0});
        return multiply(m, new double[] {Math.cos(c), -Math.sin(c), 0, 0,
                Math.sin(c), Math.cos(c), 0, 0, 0, 0, 1, 0});
    }

    static double[] multiply(double[] a, double[] b) {
        double[] r = new double[12];
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 4; column++) {
                r[row * 4 + column] = a[row * 4] * b[column] + a[row * 4 + 1] * b[4 + column]
                        + a[row * 4 + 2] * b[8 + column] + (column == 3 ? a[row * 4 + 3] : 0);
            }
        }
        return r;
    }

    static double[] apply(double[] m, double[] q) {
        return p(m[0] * q[0] + m[1] * q[1] + m[2] * q[2] + m[3],
                m[4] * q[0] + m[5] * q[1] + m[6] * q[2] + m[7],
                m[8] * q[0] + m[9] * q[1] + m[10] * q[2] + m[11]);
    }
}
