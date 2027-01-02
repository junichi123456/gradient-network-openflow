package jp.mcserver.plugin.mob;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import jp.mcserver.core.mob.FlightPath;
import jp.mcserver.core.mob.GuardBee;
import jp.mcserver.core.mob.GuardBeeBody;
import jp.mcserver.core.mob.GuardBeeBody.Part;
import jp.mcserver.core.mob.GuardBeeBody.Placed;
import jp.mcserver.core.mob.GuardBeeMind;
import jp.mcserver.core.raid.Vec3;
import jp.mcserver.plugin.Glide;
import net.kyori.adventure.text.Component;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Giant;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * 番蜂1体（`minecraft_server_spec.md` §1.5）。
 *
 * <p>中身は<b>見えない本物の敵対モブ</b>である。体力・攻撃・防具による軽減・死亡時の表示・
 * ピースフルでの消滅・遠くでの自然消滅は、すべて本体の仕組みがそのまま働く。
 * 考え方（AI）だけを止め、速度を毎tick与えて飛ばす。
 *
 * <p>器には巨人（{@link Giant}）を縮めて使う。敵対モブで、固有の行動も弱点も持たないからである。
 * 見た目は、器に乗せた表示エンティティで描く。乗せておけば移動の通信が要らず、動きも滑らかになる。
 */
final class GuardBeeEntity {

    /** 巨人の素の高さ（ブロック）。 */
    private static final double GIANT_HEIGHT = 12;

    private static final Color HURT = Color.fromRGB(0xFF, 0x70, 0x60);
    private static final int HURT_TICKS = 8;

    /** 倒れてから消えるまで（tick）。器が消えるまでの時間に合わせる。 */
    private static final int FALL_TICKS = 18;

    private final Block nest;
    private final Giant body;
    private final Interaction hitbox;
    private final Map<Part, ItemDisplay> displays = new EnumMap<>(Part.class);
    private final GuardBeeMind mind = new GuardBeeMind();

    private LivingEntity target;
    private List<Vec3> path = List.of();
    private Vec3 goal;
    private int planned;
    private int wander;
    private float yaw;
    private int hurt;
    private int fallen = -1;
    private double pace;
    private Location boxed;

    /**
     * @param nest 紐づく巣。命令で出したときは null
     */
    private GuardBeeEntity(Block nest, Giant body) {
        this.nest = nest;
        this.body = body;
        this.yaw = body.getLocation().getYaw();
        Location at = body.getLocation();
        World world = at.getWorld();
        Map<Part, Placed> pose = GuardBeeBody.pose(mind.motion(0, -1), yaw);
        for (Part part : Part.values()) {
            ItemDisplay display = world.spawn(at, ItemDisplay.class, entity -> {
                entity.setItemStack(item(part, null));
                entity.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE);
                entity.setPersistent(false);
                entity.setTransformation(transformation(pose.get(part)));
            });
            displays.put(part, display);
            body.addPassenger(display);
        }
        hitbox = world.spawn(at, Interaction.class, entity -> {
            entity.setInteractionWidth((float) GuardBee.WIDTH);
            entity.setInteractionHeight((float) GuardBee.HEIGHT);
            entity.setPersistent(false);
        });
    }

    /** 出す。ほかのプラグインや保護の仕組みが湧きを止めたときは null。 */
    static GuardBeeEntity spawn(Block nest, Location at, CreatureSpawnEvent.SpawnReason reason) {
        Giant body = at.getWorld().spawn(at, Giant.class, reason, false, GuardBeeEntity::prepare);
        if (!body.isValid()) {
            return null;
        }
        resize(body);
        return new GuardBeeEntity(nest, body);
    }

    private static void prepare(Giant body) {
        body.setInvisible(true);
        body.setSilent(true);
        body.setAware(false);
        body.setGravity(false);
        body.setPersistent(false);
        body.setRemoveWhenFarAway(true);
        body.setCanPickupItems(false);
        body.customName(Component.text(GuardBee.NAME));
        body.setCustomNameVisible(false);
        set(body, Attribute.SCALE, GuardBee.HEIGHT / GIANT_HEIGHT);
        set(body, Attribute.MAX_HEALTH, GuardBee.HEALTH);
        set(body, Attribute.ATTACK_DAMAGE, GuardBee.DAMAGE);
        set(body, Attribute.ATTACK_KNOCKBACK, GuardBee.KNOCKBACK);
        set(body, Attribute.FOLLOW_RANGE, GuardBee.SIGHT);
        body.setHealth(GuardBee.HEALTH);
    }

    private static void set(LivingEntity entity, Attribute attribute, double value) {
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance == null) {
            entity.registerAttribute(attribute);
            instance = entity.getAttribute(attribute);
        }
        instance.setBaseValue(value);
    }

    // ------------------------------------------------------------------ 当たり判定

    /** 本体の体の寸法を書き換える入口。見つからない版では null のまま（器の寸法で動く）。 */
    private static Method handle;
    private static Field dimensions;
    private static Object size;
    private static Method refit;
    private static Method box;
    private static boolean sought;

    /**
     * 器の体を、幅0.95・高さ2.3にする。
     *
     * <p>巨人を縮めただけでは幅が0.69にしかならない。壁への当たり・矢・爆発が体の幅どおりになるよう、
     * 本体の寸法を直に置き換える。姿勢が変わると元へ戻るので、毎tick確かめて掛け直す。
     */
    private static void resize(Giant body) {
        if (!sought) {
            sought = true;
            try {
                handle = body.getClass().getMethod("getHandle");
                Class<?> entity = Class.forName("net.minecraft.world.entity.Entity");
                Class<?> type = Class.forName("net.minecraft.world.entity.EntityDimensions");
                Class<?> aabb = Class.forName("net.minecraft.world.phys.AABB");
                Field field = entity.getDeclaredField("dimensions");
                field.setAccessible(true);
                refit = entity.getDeclaredMethod("makeBoundingBox");
                refit.setAccessible(true);
                box = entity.getMethod("setBoundingBox", aabb);
                size = type.getMethod("scalable", float.class, float.class)
                        .invoke(null, (float) GuardBee.WIDTH, (float) GuardBee.HEIGHT);
                dimensions = field;
            } catch (ReflectiveOperationException | RuntimeException failed) {
                body.getServer().getLogger().warning("[RaidPlugin] 番蜂の体の幅を変えられません。"
                        + "殴る判定は0.95のままで、壁と矢の判定だけが0.69になります: " + failed);
            }
        }
        if (dimensions == null || Math.abs(body.getWidth() - GuardBee.WIDTH) < 1e-3) {
            return;
        }
        try {
            Object inside = handle.invoke(body);
            dimensions.set(inside, size);
            box.invoke(inside, refit.invoke(inside));
        } catch (ReflectiveOperationException failed) {
            dimensions = null;
        }
    }

    // ------------------------------------------------------------------ 問い合わせ

    Block nest() {
        return nest;
    }

    Giant body() {
        return body;
    }

    boolean owns(Entity entity) {
        return entity.equals(hitbox) || entity.equals(body);
    }

    boolean isHitbox(Entity entity) {
        return entity.equals(hitbox);
    }

    boolean isDying() {
        return fallen >= 0;
    }

    String describe() {
        Location at = body.getLocation();
        return String.format("体力 %.0f / %.0f、%.1f, %.1f, %.1f、判定 %.2f×%.2f、%s",
                body.getHealth(), GuardBee.HEALTH, at.getX(), at.getY(), at.getZ(),
                body.getWidth(), body.getHeight(),
                target == null ? "巣のまわりを漂っている" : target.getName() + " を追っている");
    }

    // ------------------------------------------------------------------ 毎tick

    /** @return まだ居るなら true。false なら片付けが済んでいる */
    boolean tick() {
        if (fallen >= 0) {
            if (++fallen > FALL_TICKS) {
                Location at = body.getLocation().add(0, 0.6, 0);
                at.getWorld().spawnParticle(Particle.POOF, at, 18, 0.5, 0.4, 0.5, 0.03);
                remove();
                return false;
            }
            show();
            return true;
        }
        if (!body.isValid()) {
            remove();   // ピースフル・遠さによる消滅・チャンクの読み込みが外れたとき
            return false;
        }
        resize(body);
        look();
        act();
        show();
        voice();
        return true;
    }

    /** 獲物を探す。 */
    private void look() {
        if (target != null && !huntable(target)) {
            target = null;
        }
        if (target != null || mind.time() % 10 != 0) {
            return;
        }
        double nearest = Double.MAX_VALUE;
        for (Player player : body.getWorld().getPlayers()) {
            double distance = player.getLocation().distance(body.getLocation());
            if (distance < nearest && distance <= sight(player) && huntable(player)
                    && body.hasLineOfSight(player)) {
                nearest = distance;
                target = player;
            }
        }
        if (target != null) {
            planned = 0;
        }
    }

    /** 透明な相手や、しゃがんだ相手は、近づかないと気づかない。 */
    private static double sight(Player player) {
        return GuardBee.SIGHT * (player.isInvisible() ? 0.25 : player.isSneaking() ? 0.8 : 1);
    }

    private boolean huntable(LivingEntity entity) {
        return entity.isValid() && !entity.isDead() && entity.getWorld().equals(body.getWorld())
                && !(entity instanceof Player player && (player.getGameMode() == GameMode.CREATIVE
                        || player.getGameMode() == GameMode.SPECTATOR));
    }

    /** 殴られた。反撃する。 */
    void hurtBy(LivingEntity attacker) {
        hurt = HURT_TICKS;
        tint(HURT);
        sound(Sound.ENTITY_BEE_HURT, 0.9f, 0.55f);
        if (attacker != null && !attacker.equals(body) && huntable(attacker)) {
            target = attacker;
        }
    }

    private void act() {
        Vec3 at = vector(body.getLocation());
        boolean seen = false;
        double flat = 0;
        double height = 0;
        if (target != null) {
            Vec3 way = vector(target.getLocation()).minus(at);
            flat = Math.hypot(way.x(), way.z());
            height = way.y();
            seen = body.hasLineOfSight(target);
        }
        switch (mind.tick(target != null, seen, flat, height)) {
            case SWING -> sound(Sound.ENTITY_BEE_LOOP_AGGRESSIVE, 0.8f, 0.9f);
            case STRIKE -> strike();
            case GIVE_UP -> {
                target = null;
                path = List.of();
                wander = 0;
            }
            default -> { }
        }
        Vec3 to = target != null ? chase(at, flat) : drift(at);
        fly(at, to, target != null ? GuardBee.SPEED : GuardBee.SPEED * 0.45);
    }

    private void strike() {
        // 本体の攻撃をそのまま使う。難易度・防具・盾・とげの鎧・死亡時の表示まで任せられる
        sound(Sound.ENTITY_PLAYER_ATTACK_STRONG, 1, 0.7f);
        body.attack(target);
        Vec3 way = vector(target.getLocation()).minus(vector(body.getLocation()));
        Location hit = target.getLocation().add(0, target.getHeight() * 0.65, 0)
                .subtract(new Vector(way.x(), 0, way.z()).multiply(0.25));
        hit.getWorld().spawnParticle(Particle.CRIT, hit, 10, 0.15, 0.15, 0.15, 0.25);
    }

    /** 追うときに向かう点。 */
    private Vec3 chase(Vec3 at, double flat) {
        Vec3 prey = vector(target.getLocation());
        // 足元より少し上を飛ぶ。間合いの内側では、それ以上詰めない
        Vec3 spot = new Vec3(prey.x(), prey.y() + 0.25, prey.z());
        if (flat < 1.15) {
            return new Vec3(at.x(), spot.y(), at.z());
        }
        return route(at, spot, 15);
    }

    /** 巣のまわりを漂う。 */
    private Vec3 drift(Vec3 at) {
        if (goal == null || --wander <= 0) {
            ThreadLocalRandom random = ThreadLocalRandom.current();
            wander = random.nextInt(50, 130);
            goal = at;
            Vec3 home = nest == null ? at : new Vec3(nest.getX() + 0.5, nest.getY(), nest.getZ() + 0.5);
            for (int i = 0; i < 8; i++) {
                int x = (int) Math.floor(home.x() + random.nextDouble(-6, 6));
                int z = (int) Math.floor(home.z() + random.nextDouble(-6, 6));
                int y = (int) Math.floor(home.y() + random.nextDouble(-3, 2));
                // 地面から高く離れすぎないところを選ぶ
                while (y > home.y() - 16 && open(x, y - 2, z) && open(x, y - 1, z)) {
                    y--;
                }
                Vec3 spot = new Vec3(x + 0.5, y + 0.2 + random.nextDouble(0.5), z + 0.5);
                if (FlightPath.fits(this::open, spot)) {
                    goal = spot;
                    planned = 0;
                    break;
                }
            }
        }
        return route(at, goal, 40);
    }

    /** 道筋に沿った、次の点。{@code every} tickごとに引き直す。 */
    private Vec3 route(Vec3 at, Vec3 to, int every) {
        if (--planned <= 0) {
            planned = every;
            path = new ArrayList<>(FlightPath.find(this::open, at, to));
        }
        while (path.size() > 1 && (path.get(0).minus(at).length() < 0.35
                || FlightPath.clear(this::open, at, path.get(1)))) {
            path.remove(0);
        }
        if (path.isEmpty()) {
            return at;
        }
        // 道が通っているときは、古い道筋の終点ではなく、いまの相手へ向かう
        return path.size() == 1 && FlightPath.clear(this::open, at, to) ? to : path.get(0);
    }

    private boolean open(int x, int y, int z) {
        World world = body.getWorld();
        if (y < world.getMinHeight() || !world.isChunkLoaded(x >> 4, z >> 4)) {
            return false;
        }
        Block block = world.getBlockAt(x, y, z);
        Material type = block.getType();
        return type.isAir() || block.isPassable() && !block.isLiquid() && type != Material.FIRE
                && type != Material.SOUL_FIRE && type != Material.COBWEB;
    }

    private void fly(Vec3 at, Vec3 to, double speed) {
        Vector now = body.getVelocity();
        Vec3 next = FlightPath.steer(new Vec3(now.getX(), now.getY(), now.getZ()), at, to, speed);
        body.setVelocity(new Vector(next.x(), next.y(), next.z()));
        double flat = Math.hypot(next.x(), next.z());
        pace += (Math.min(1, flat / GuardBee.SPEED) - pace) * 0.2;

        double want = yaw;
        if (target != null) {
            Vec3 way = vector(target.getLocation()).minus(at);
            want = Math.toDegrees(Math.atan2(-way.x(), way.z()));
        } else if (flat > 0.02) {
            want = Math.toDegrees(Math.atan2(-next.x(), next.z()));
        }
        double turn = Math.IEEEremainder(want - yaw, 360);
        yaw += (float) Math.max(-16, Math.min(16, turn * 0.35));
        body.setRotation(yaw, 0);
    }

    // ------------------------------------------------------------------ 見た目

    private void show() {
        Location at = body.getLocation();
        if (boxed == null || boxed.getWorld() != at.getWorld() || boxed.distanceSquared(at) > 1e-6) {
            boxed = at.clone();
            boxed.setYaw(0);
            boxed.setPitch(0);
            hitbox.teleport(boxed);
        }
        if (hurt > 0 && --hurt == 0) {
            tint(null);
        }
        int time = mind.time() + Math.max(0, fallen);
        boolean quick = mind.swinging() || fallen >= 0;
        boolean wings = time % GuardBeeBody.WING_BEAT == 0;
        int every = quick ? 2 : 4;
        boolean rest = time % every == 0;
        if (!wings && !rest) {
            return;
        }
        Map<Part, Placed> pose = GuardBeeBody.pose(mind.motion(pace, fallen), yaw);
        for (Map.Entry<Part, ItemDisplay> entry : displays.entrySet()) {
            boolean wing = entry.getKey().wing();
            if (wing ? wings : rest) {
                Glide.to(entry.getValue(), transformation(pose.get(entry.getKey())),
                        wing ? GuardBeeBody.WING_BEAT : every);
            }
        }
    }

    /** 表示は器の頭の上に乗る。そのぶん下げて描く。 */
    private static Transformation transformation(Placed placed) {
        Vec3 at = placed.offset();
        // ItemDisplay はモデルを Y 軸まわりに180度回して描く（raid_model_spec.md §7）
        return new Transformation(new Vector3f((float) at.x(), (float) (at.y() - GuardBee.HEIGHT), (float) at.z()),
                new Quaternionf((float) placed.turn().x(), (float) placed.turn().y(), (float) placed.turn().z(),
                        (float) placed.turn().w()).rotateY((float) Math.PI),
                new Vector3f(1, 1, 1), new Quaternionf());
    }

    /** 全身を染める。null で元の色に戻す。 */
    private void tint(Color color) {
        displays.forEach((part, display) -> display.setItemStack(item(part, color)));
    }

    private static ItemStack item(Part part, Color color) {
        ItemStack stack = new ItemStack(Material.PAPER);
        stack.editMeta(meta -> {
            meta.setItemModel(new NamespacedKey("raid", "mob/" + GuardBee.ID + "/" + part.model()));
            if (color != null) {
                var data = meta.getCustomModelDataComponent();
                data.setColors(List.of(color));
                meta.setCustomModelDataComponent(data);
            }
        });
        return stack;
    }

    private void voice() {
        if (mind.time() % 34 == 1) {
            sound(target == null ? Sound.ENTITY_BEE_LOOP : Sound.ENTITY_BEE_LOOP_AGGRESSIVE, 0.7f, 0.6f);
        }
    }

    private void sound(Sound sound, float volume, float pitch) {
        body.getWorld().playSound(body, sound, SoundCategory.HOSTILE, volume, pitch);
    }

    // ------------------------------------------------------------------ 終わり

    /** 体力が尽きた。倒れる動きのあとで消える。 */
    void fall() {
        fallen = 0;
        target = null;
        body.setGravity(true);
        hitbox.remove();
        tint(null);
        sound(Sound.ENTITY_BEE_DEATH, 1, 0.5f);
    }

    void remove() {
        displays.values().forEach(Display::remove);
        displays.clear();
        hitbox.remove();
        if (body.isValid()) {
            body.remove();
        }
    }

    private static Vec3 vector(Location at) {
        return new Vec3(at.getX(), at.getY(), at.getZ());
    }
}
