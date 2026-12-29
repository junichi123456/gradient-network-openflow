package jp.mcserver.plugin;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import jp.mcserver.core.raid.Animation;
import jp.mcserver.core.raid.Appearance;
import jp.mcserver.core.raid.Rig;
import jp.mcserver.core.raid.Skeleton;
import jp.mcserver.core.raid.Transform;
import jp.mcserver.core.raid.Vec3;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.BlockDisplay;
import org.bukkit.entity.Display;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.Transformation;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 骨格（{@link Rig}）を表示エンティティとして具現化する（§12.6 方式A）。
 *
 * <p>部位ごとに表示エンティティを1体持ち、当たり判定を持つ部位には {@link Interaction} を重ねる。
 * 親子の変換合成はここで行う（コア層は構造の妥当性のみを扱う）。
 *
 * <p>当たり判定は<b>軸に沿った直方体しか取れず、回転もできない</b>。槍のように細長く傾く部位は、
 * 部位の長辺に沿って複数の判定を並べて表す（{@link Rig.Part#hitboxSegments()}）。
 * 判定を1つで済ませると、3.4ブロックの槍が他の部位と同じ大きさの箱になってしまう。
 *
 * <p>表示も同じ理由で1部位＝1実体とは限らない。表示できるのは直方体だけなので、
 * 円錐は<b>断面を絞りながら積んだ輪切り</b>で表す（{@link Appearance#taper()}）。
 */
final class BossRig {

    /** 変換の更新間隔（tick）。補間時間と揃える（§12.6）。 */
    static final int UPDATE_INTERVAL = 2;

    /**
     * ItemDisplay の描画のずれを戻す回転（ラジアン）。
     *
     * <p><b>ItemDisplay はモデルを Y軸まわりに180度回して描く。</b>実機で較正して確かめた
     * （`raid_model_spec.md` §7）。BlockDisplay にはこのずれが無いため、両者を混ぜて使うと
     * 前後左右が食い違う。ここで戻しておけば、描く側は「+Z が正面」のまま描ける。
     *
     * <p><b>掛けるのは描いたモデルだけ。</b>バニラのアイテムを見た目に使う部位は平面の
     * スプライトであり、基準回転を実機の見え方に合わせて決めてある。そちらへ掛けると逆になる。
     */
    static final double ITEM_DISPLAY_YAW_DEGREES = 180.0;

    private static final float ITEM_DISPLAY_YAW =
            (float) Math.toRadians(ITEM_DISPLAY_YAW_DEGREES);

    /**
     * 描いたモデルに掛ける傾き（Z軸まわり、度）。
     *
     * <p><b>0 である。</b>かつて −45 を入れていたが、あれは
     * 「原点の位置に召喚時のプレイヤーの向きが残り、表示だけが余計に回っていた」
     * ことへの対症であった（{@link #upright} を見ること）。原因を直したので不要になった。
     *
     * <p>合成の計算からも余分だと分かる。描画結果は
     * {@code 左回転 · 拡大 · （Minecraft の固有の向き） · モデル頂点} の順に決まり、
     * 固有の向きが Y軸180度なら {@code 左回転 = 世界回転 · Ry(180)} で打ち消せる。
     * ここに傾きを足すと、打ち消しの外に残って部位ごとの局所Z軸を傾けるだけになる。
     *
     * <p>残してあるのは、別の系統のずれが出たときに切り分けるためである
     * （{@code /raid calibrate} の3つめと4つめがこの値を使う）。
     */
    static final double MODEL_TILT_DEGREES = 0.0;

    private static final float MODEL_TILT = (float) Math.toRadians(MODEL_TILT_DEGREES);

    /** 当たり判定の最小の辺（ブロック）。細すぎると狙って当てられない。 */
    private static final double MIN_HITBOX = 0.42;

    /** 弱点が露出しているときの発光色。 */
    private static final Color EXPOSED_COLOR = Color.fromRGB(0xFF, 0x30, 0x30);

    private final Rig rig;
    private final Map<String, List<Display>> displays = new LinkedHashMap<>();
    private final Map<String, List<Interaction>> hitboxes = new LinkedHashMap<>();
    private final Map<String, List<Vector3f>> segmentCenters = new LinkedHashMap<>();
    /** いま表示に設定してある補間の時間（tick）。 */
    private int interpolation = UPDATE_INTERVAL;

    /** 直近に表示へ送った変換。実機の見え方と手元の計算を突き合わせるために覚えておく。 */
    private final Map<String, String> sent = new LinkedHashMap<>();
    private final Map<String, Vector3f> centers = new LinkedHashMap<>();
    private Location origin;

    BossRig(Rig rig, Location origin) {
        this.rig = rig;
        this.origin = upright(origin);
    }

    /**
     * 向きを落とした位置。
     *
     * <p><b>表示エンティティは自身のエンティティ向き（yaw / pitch）でも回転する。</b>
     * {@code Location} は向きを持ち、{@code clone()} も {@code add()} もそれを保つため、
     * 召喚時に渡された位置（プレイヤーの位置）の向きが原点に残り続ける。すると
     * <b>表示だけが召喚時の向きぶん余計に回り、当たり判定はそのままになる</b>。
     * 判定は軸に沿った箱で、向きの影響を受けないからである。
     *
     * <p>これが「描画が判定と 90 度／180 度ずれる」「下を向いている」の原因であった。
     * ずれ量は召喚したときにプレイヤーが向いていた方角そのものなので、
     * 向き0で召喚したときだけ一致し、再現しないことがあった。
     *
     * <p>向きはすべて {@link Transformation} の回転で表す。位置に持たせてはならない。
     * 較正の道具（{@link Calibration} / {@link Axes}）も同じ罠を踏まないよう、これを通す。
     */
    static Location upright(Location at) {
        Location placed = at.clone();
        placed.setYaw(0);
        placed.setPitch(0);
        return placed;
    }

    Rig rig() {
        return rig;
    }

    Location origin() {
        return origin.clone();
    }

    /**
     * 描いたモデルに掛ける補正。
     *
     * <p><b>較正（{@link Calibration}）と本番で同じ式を使う。</b>別々に書くと、
     * 較正で読み取った結論が本番へ移らない。
     *
     * <p>順序が結果を変える。傾き → 180度 の順に掛ける。描画側は最後にモデルを
     * Y軸まわりに180度回す（実機で較正した。{@code raid_model_spec.md} §7）。
     * こちらの180度がそれを打ち消すため、傾きを先に掛けておけば、残るのは
     * 純粋な「局所Z軸まわりの傾き」になる。逆の順序にすると符号が反転する。
     *
     * @param into 世界の回転を含む行列。ここへ掛ける
     */
    static Matrix4f compensate(Matrix4f into) {
        return into.rotateZ(MODEL_TILT).rotateY(ITEM_DISPLAY_YAW);
    }

    /** 傾きだけ（180度の打ち消しを含まない）。較正で切り分けるために出す。 */
    static Matrix4f tiltOnly(Matrix4f into) {
        return into.rotateZ(MODEL_TILT);
    }

    /** 180度の打ち消しだけ（傾きを含まない）。較正で切り分けるために出す。 */
    static Matrix4f yawOnly(Matrix4f into) {
        return into.rotateY(ITEM_DISPLAY_YAW);
    }

    /** 部位ぶんの表示エンティティと当たり判定を生成する。 */
    void spawn() {
        World world = origin.getWorld();
        for (String name : rig.partNames()) {
            Rig.Part part = rig.part(name);
            Appearance look = part.appearance();

            List<Display> slices = new ArrayList<>();
            // 関節だけの部位に表示を作ると、モデルを引けずバニラの紙が出てしまう
            int sliceCount = !part.drawn() ? 0 : look == null ? 1 : look.slices();
            for (int i = 0; i < sliceCount; i++) {
                Display display;
                if (look != null && look.block()) {
                    display = world.spawn(origin, BlockDisplay.class,
                            entity -> entity.setBlock(
                                    material(look.material()).createBlockData()));
                } else {
                    display = world.spawn(origin, ItemDisplay.class, entity -> {
                        entity.setItemStack(item(part));
                        // 較正（raid_model_spec.md §7）と同じ扱いにする。
                        // ここが違うと較正の結果が本番のモデルへ移らない
                        entity.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                    });
                }
                display.setInterpolationDuration(UPDATE_INTERVAL);
                // 原点の移動は毎tickなので、補間も1tickに合わせる。
                // ここを更新間隔に合わせると、毎tickの移動で補間がやり直され続けて震える
                display.setTeleportDuration(1);
                display.setPersistent(false);
                display.setBrightness(new Display.Brightness(15, 15));
                display.setViewRange(2.0f);
                slices.add(display);
            }
            displays.put(name, slices);

            if (part.decoration()) {
                continue;
            }
            float side = hitboxSide(part);
            List<Interaction> segments = new ArrayList<>();
            for (int i = 0; i < part.hitboxSegments(); i++) {
                segments.add(world.spawn(origin, Interaction.class, entity -> {
                    entity.setInteractionWidth(side);
                    entity.setInteractionHeight(side);
                    entity.setResponsive(true);
                    entity.setPersistent(false);
                }));
            }
            hitboxes.put(name, segments);
        }
        pose(Transform.IDENTITY, 0);
    }

    /** 生成した実体をすべて除去する。討伐・失敗・停止のいずれでも呼ぶ。 */
    void despawn() {
        displays.values().forEach(list -> list.forEach(Display::remove));
        hitboxes.values().forEach(list -> list.forEach(Interaction::remove));
        displays.clear();
        hitboxes.clear();
        segmentCenters.clear();
        centers.clear();
    }

    /**
     * その部位が占めている点の並び（ワールド座標）。
     *
     * <p>当たり判定を並べたのと同じ位置である。<b>攻撃が当たるかの判定にも使う。</b>
     * 槍のように長い部位では、足元からの距離ではなく<b>武器そのものからの距離</b>で
     * 測らなければ、間合いが武器の長さぶん短くなる。
     */
    List<Location> hitPointsOf(String name) {
        List<Vector3f> points = segmentCenters.get(name);
        if (points == null || points.isEmpty()) {
            return List.of(centerOf(name));
        }
        List<Location> located = new ArrayList<>(points.size());
        for (Vector3f point : points) {
            located.add(origin.clone().add(point.x(), point.y(), point.z()));
        }
        return located;
    }

    /**
     * 直前の1tickで部位が通った点（{@link Skeleton#swept}）。
     *
     * <p>速い振りは1tickで武器の幅より大きく動く。いまの位置だけで当たりを見ると、
     * 正面の相手を通り抜けてしまう。
     */
    List<Location> sweptPointsOf(String name, Animation animation, int tick,
                                 double bodyYawDegrees) {
        double yaw = Math.toRadians(-bodyYawDegrees);
        double cos = Math.cos(yaw);
        double sin = Math.sin(yaw);
        List<Location> located = new ArrayList<>();
        for (Vec3 point : Skeleton.swept(rig, animation, name, tick)) {
            located.add(origin.clone().add(point.x() * cos + point.z() * sin, point.y(),
                    point.z() * cos - point.x() * sin));
        }
        return located;
    }

    /**
     * 直近に表示へ送った変換と、当たり判定の位置を並べて返す。
     *
     * <p>画面写真から角度を読み取るのは当てにならない。<b>数値で突き合わせる</b>ための出力である。
     * 位置は原点からの相対で出す。
     */
    List<String> describe() {
        List<String> lines = new ArrayList<>();
        lines.add(String.format("原点 (%.2f, %.2f, %.2f) 向き yaw %.1f / pitch %.1f",
                origin.getX(), origin.getY(), origin.getZ(),
                origin.getYaw(), origin.getPitch()));
        // 表示エンティティ自身の向きも出す。ここが0以外だと、送った変換に加えて
        // クライアント側で回され、判定とずれる（upright の説明）。0以外は異常である
        lines.add(String.format("表示エンティティの向き %s（0以外なら異常）", displayRotations()));
        for (Map.Entry<String, String> entry : sent.entrySet()) {
            StringBuilder line = new StringBuilder(entry.getValue());
            List<Vector3f> points = segmentCenters.get(entry.getKey());
            if (points != null && !points.isEmpty()) {
                Vector3f first = points.get(0);
                Vector3f last = points.get(points.size() - 1);
                line.append(String.format(" 判定 先端(%6.2f,%6.2f,%6.2f) 付根(%6.2f,%6.2f,%6.2f)",
                        first.x(), first.y(), first.z(), last.x(), last.y(), last.z()));
            }
            lines.add(line.toString());
        }
        return lines;
    }

    /**
     * 表示エンティティ自身の向きの範囲。
     *
     * <p>すべて0であるべきである。回転は {@link Transformation} だけで表し、
     * エンティティの向きには持たせない（{@link #upright} の説明）。
     */
    private String displayRotations() {
        float maxYaw = 0;
        float maxPitch = 0;
        for (List<Display> list : displays.values()) {
            for (Display display : list) {
                maxYaw = Math.max(maxYaw, Math.abs(display.getLocation().getYaw()));
                maxPitch = Math.max(maxPitch, Math.abs(display.getLocation().getPitch()));
            }
        }
        return String.format("yaw 最大 %.1f / pitch 最大 %.1f", maxYaw, maxPitch);
    }

    /** 部位の中心のワールド座標。演出の発生点に使う。 */
    Location centerOf(String name) {
        Vector3f center = centers.get(name);
        if (center == null) {
            return origin();
        }
        return origin.clone().add(center.x(), center.y(), center.z());
    }

    /** 当たり判定の実体が、どの部位に対応するかを返す。 */
    String partOfHitbox(UUID entityId) {
        for (Map.Entry<String, List<Interaction>> entry : hitboxes.entrySet()) {
            for (Interaction hitbox : entry.getValue()) {
                if (hitbox.getUniqueId().equals(entityId)) {
                    return entry.getKey();
                }
            }
        }
        return null;
    }

    /** 弱点の発光を切り替える。露出していることを見た目で伝える（§12.6）。 */
    void setExposed(boolean exposed) {
        for (Rig.Part part : rig.weakPoints()) {
            for (Display display : displays.getOrDefault(part.name(), List.of())) {
                display.setGlowing(exposed);
                display.setGlowColorOverride(exposed ? EXPOSED_COLOR : null);
            }
        }
    }

    /** 個体を移動させる。表示エンティティは補間で追従する。 */
    void moveTo(Location location) {
        // 向きを落とす。持たせると表示だけが余計に回る（upright の説明）
        this.origin = upright(location);
        displays.values().forEach(list -> list.forEach(display -> display.teleport(origin)));
        // 姿勢の更新は更新間隔ごとだが、当たり判定は毎tick追従させる。
        // ここで一括して原点へ寄せてしまうと、更新の谷にあたるtickで全部位の判定が重なる
        syncHitboxes();
    }

    /** 直前に求めた部位ごとの判定位置を、現在の原点へ追従させる。 */
    private void syncHitboxes() {
        for (Map.Entry<String, List<Interaction>> entry : hitboxes.entrySet()) {
            List<Vector3f> points = segmentCenters.get(entry.getKey());
            if (points == null) {
                continue;
            }
            float side = hitboxSide(rig.part(entry.getKey()));
            List<Interaction> segments = entry.getValue();
            for (int i = 0; i < segments.size() && i < points.size(); i++) {
                Vector3f point = points.get(i);
                segments.get(i).teleport(origin.clone().add(point.x(),
                        point.y() - side / 2, point.z()));
            }
        }
    }

    /**
     * 姿勢を適用する。
     *
     * @param bodyYawDegrees 胴体の向き（度）
     */
    void pose(Transform rootPose, double bodyYawDegrees) {
        applyMotion(Map.of(rig.root().name(), rootPose), bodyYawDegrees);
    }

    /** 部位の基準の回転（度）。 */
    Vec3 baseRotation(String name) {
        return rig.part(name).base().rotationDeg();
    }

    /** 特定の部位の姿勢を差し替える（モーションのサンプリング結果を反映する）。 */
    void applyMotion(Map<String, Transform> sampled, double bodyYawDegrees) {
        applyMotion(sampled, bodyYawDegrees, UPDATE_INTERVAL);
    }

    /** @param interpolationTicks 描画側がこの姿勢へ移るのにかける時間（tick） */
    void applyMotion(Map<String, Transform> sampled, double bodyYawDegrees,
                     int interpolationTicks) {
        if (interpolationTicks != interpolation) {
            interpolation = interpolationTicks;
            displays.values().forEach(list -> list.forEach(
                    display -> display.setInterpolationDuration(interpolationTicks)));
        }
        Matrix4f base = new Matrix4f().rotateY((float) Math.toRadians(-bodyYawDegrees));
        walk(rig.root().name(), base, sampled);
        syncHitboxes();
    }

    private void walk(String partName, Matrix4f parent, Map<String, Transform> sampled) {
        Rig.Part part = rig.part(partName);
        Transform local = sampled.getOrDefault(partName, Transform.IDENTITY);
        Matrix4f world = new Matrix4f(parent).mul(toMatrix(part.base(), local));

        List<Display> slices = displays.get(partName);
        if (slices != null && !slices.isEmpty()) {
            Appearance look = part.appearance();
            for (int i = 0; i < slices.size(); i++) {
                Appearance piece = look == null ? null : look.slice(i);
                // 描いたモデルは寸法をモデル側が持つ。拡大せずそのまま出す
                boolean authored = piece != null && piece.authored();
                float modelScale = authored ? (float) piece.modelScale() : 1;
                Vector3f pieceSize = authored
                        ? new Vector3f(modelScale, modelScale, modelScale)
                        : scale(piece);
                Vector3f pieceOffset = authored ? new Vector3f(0, 0, 0) : offset(piece);

                Display display = slices.get(i);

                // 拡大率を掛けない行列を作る。
                //
                // 回転を取り出す元の行列に拡大率を入れてはいけない。
                // getNormalizedRotation は行列が正規直交であることを前提としており、
                // 部位ごとに違う拡大率（腕なら 0.40 × 1.10 × 0.40）が入っていると
                // まったく別の回転が返る。槍（基準回転 −90度）では +134度になっていた。
                // 拡大率は Transformation の scale として別に渡せばよい。
                Matrix4f placed = new Matrix4f(world).translate(pieceOffset);
                if (authored && display instanceof ItemDisplay) {
                    // 順序が結果を変える。傾き → 180度 の順に掛ける。
                    //
                    // 描画側は最後にモデルを Y軸まわりに180度回す（実機で較正した。
                    // raid_model_spec.md §7）。こちらの180度がそれを打ち消すため、
                    // 傾きを先に掛けておけば、残るのは純粋な「局所Z軸まわりの傾き」になる。
                    // 逆の順序にすると、打ち消しの過程で傾きの符号が反転する。
                    //
                    // 掛けるのは描いたモデルだけである。バニラのアイテムを見た目に使う部位
                    // （穂先・頭飾り）は平面のスプライトであり、基準回転を実機の見え方に
                    // 合わせて決めてある。補正を掛けると向きが逆になる
                    compensate(placed);
                }
                Vector3f translation = placed.getTranslation(new Vector3f());
                Quaternionf rotation = placed.getNormalizedRotation(new Quaternionf());
                display.setInterpolationDelay(0);
                display.setTransformation(
                        new Transformation(translation, rotation, pieceSize, new Quaternionf()));

                if (i == 0) {
                    Vector3f euler = rotation.getEulerAnglesXYZ(new Vector3f());
                    sent.put(partName, String.format(
                            "%-5s %s 位置(%6.2f,%6.2f,%6.2f) 回転(%7.1f,%7.1f,%7.1f) 寸法(%.2f,%.2f,%.2f)",
                            partName, display instanceof ItemDisplay ? "アイテム" : "ブロック",
                            translation.x(), translation.y(), translation.z(),
                            Math.toDegrees(euler.x()), Math.toDegrees(euler.y()),
                            Math.toDegrees(euler.z()),
                            pieceSize.x(), pieceSize.y(), pieceSize.z()));
                }
            }

            Vector3f size = scaleOf(part);
            Vector3f offset = offsetOf(part);
            centers.put(partName, new Matrix4f(world)
                    .translate(offset.x() + size.x() / 2, offset.y() + size.y() / 2,
                            offset.z() + size.z() / 2)
                    .getTranslation(new Vector3f()));
            segmentCenters.put(partName, segmentPoints(part, world, size, offset));
        }

        for (String name : rig.partNames()) {
            Rig.Part child = rig.part(name);
            if (!child.isRoot() && child.parent().equals(partName)) {
                walk(name, world, sampled);
            }
        }
    }

    /** 部位の長辺に沿って、判定を並べる位置を求める。 */
    private static List<Vector3f> segmentPoints(Rig.Part part, Matrix4f world,
                                                Vector3f size, Vector3f offset) {
        int count = part.hitboxSegments();
        int axis = longestAxis(size);
        List<Vector3f> points = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            float ratio = (i + 0.5f) / count;
            float x = offset.x() + size.x() * (axis == 0 ? ratio : 0.5f);
            float y = offset.y() + size.y() * (axis == 1 ? ratio : 0.5f);
            float z = offset.z() + size.z() * (axis == 2 ? ratio : 0.5f);
            points.add(new Matrix4f(world).translate(x, y, z).getTranslation(new Vector3f()));
        }
        return points;
    }

    /**
     * 判定1つぶんの一辺。
     *
     * <p><b>立方体にする。</b>当たり判定は軸に沿った箱しか取れず回転もできないため、
     * 部位が傾くと「局所座標の高さ」と「world座標の高さ」がずれる。
     * 槍のように横倒しになる部位では、縦に半分ぶん沈んだ位置に置かれてしまう。
     * 立方体なら向きが変わっても包み込む形が変わらず、中心に置くだけで済む。
     *
     * <p><b>細い部位の判定が見た目より太くなることは、意図して通している（§12.6）。</b>
     * 腕（太さ 0.40・長さ 1.10）の判定は 1.10 角になる。<b>直さない。</b>
     * 部位の判定は<b>プレイヤーが殴る先</b>であり、太いぶん当てやすくなるだけで、
     * 個体の攻撃が届く範囲には効かない（そちらは判定区間と
     * {@link KnightDefinition#WEAPON_REACH} で別に測っている）。
     * 縦横比から分割数を決めれば寸法は一致するが、判定は毎tick追従するため、
     * 分割数はそのまま毎秒の位置更新に効く。得るものに対して通信量が高い。
     */
    private static float hitboxSide(Rig.Part part) {
        Vector3f size = segmentSize(part);
        return (float) Math.max(MIN_HITBOX,
                Math.max(size.x(), Math.max(size.y(), size.z())));
    }

    /** 判定1つぶんの寸法。長辺だけを分割数で割る。 */
    private static Vector3f segmentSize(Rig.Part part) {
        Vector3f size = scaleOf(part);
        int count = part.hitboxSegments();
        if (count <= 1) {
            return size;
        }
        int axis = longestAxis(size);
        return new Vector3f(
                axis == 0 ? size.x() / count : size.x(),
                axis == 1 ? size.y() / count : size.y(),
                axis == 2 ? size.z() / count : size.z());
    }

    private static int longestAxis(Vector3f size) {
        if (size.y() >= size.x() && size.y() >= size.z()) {
            return 1;
        }
        return size.x() >= size.z() ? 0 : 2;
    }

    private static Vector3f scaleOf(Rig.Part part) {
        return scale(part.hitLook());
    }

    private static Vector3f offsetOf(Rig.Part part) {
        return offset(part.hitLook());
    }

    private static Vector3f scale(Appearance look) {
        if (look == null) {
            return new Vector3f(1, 1, 1);
        }
        return new Vector3f((float) look.scale().x(), (float) look.scale().y(),
                (float) look.scale().z());
    }

    private static Vector3f offset(Appearance look) {
        if (look == null) {
            return new Vector3f(0, 0, 0);
        }
        return new Vector3f((float) look.offset().x(), (float) look.offset().y(),
                (float) look.offset().z());
    }

    /** 静止時の変換にモーションの変換を重ねた行列。 */
    private static Matrix4f toMatrix(Transform base, Transform motion) {
        Matrix4f matrix = new Matrix4f();
        matrix.translate((float) (base.translation().x() + motion.translation().x()),
                (float) (base.translation().y() + motion.translation().y()),
                (float) (base.translation().z() + motion.translation().z()));
        matrix.rotateXYZ(
                (float) Math.toRadians(base.rotationDeg().x() + motion.rotationDeg().x()),
                (float) Math.toRadians(base.rotationDeg().y() + motion.rotationDeg().y()),
                (float) Math.toRadians(base.rotationDeg().z() + motion.rotationDeg().z()));
        return matrix;
    }

    /** 素材名を解決する。未知の名前でも落ちないよう既定へ倒す。 */
    private static Material material(String name) {
        Material material = Material.matchMaterial(name);
        return material == null ? Material.WHITE_CONCRETE : material;
    }

    /** アイテム表示の中身。見た目の指定が無ければリソースパック用の紙を出す。 */
    private static ItemStack item(Rig.Part part) {
        Appearance look = part.appearance();
        if (look == null) {
            ItemStack stack = new ItemStack(Material.PAPER);
            ItemMeta meta = stack.getItemMeta();
            meta.setCustomModelData(part.modelId());
            stack.setItemMeta(meta);
            return stack;
        }
        if (look.authored()) {
            // 描いたモデルは、部位ごとのモデル識別子で引く
            ItemStack stack = new ItemStack(material(look.material()));
            ItemMeta meta = stack.getItemMeta();
            meta.setCustomModelData(part.modelId());
            stack.setItemMeta(meta);
            return stack;
        }
        return new ItemStack(material(look.material()));
    }
}
