package jp.mcserver.plugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import jp.mcserver.core.raid.Attire;
import jp.mcserver.core.raid.Vec3;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.AbstractHorse;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.entity.SkeletonHorse;
import org.bukkit.entity.ZombieHorse;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * 馬鎧の外装が連れてくる立体（{@link Attire#tack}）を、馬に描く。
 *
 * <p><b>人が乗っているあいだだけ</b>馬へ乗せる。乗った人の操作は先に描画側へ反映されるので、
 * 追いかけさせると遅れて見える。人が乗っていないときに乗せると、馬は「誰かが乗っている」ことになり、
 * 騎乗・餌やり・繁殖ができなくなる。そのあいだは位置を追うだけにする。
 */
final class AttireSteed {

    /** 馬を見に行く間隔（tick）。 */
    private static final int LOOK = 10;

    /** 立ち上がる・戻るのにかける長さ（tick）。 */
    private static final int REAR = 5;

    /** 追うだけのとき、描画側が間を埋める長さ（tick）。馬そのものの動きと揃える。 */
    private static final int GLIDE = 3;

    /** 1頭ぶんの飾り。 */
    private static final class Worn {
        private final AbstractHorse horse;
        private final Attire attire;
        private final ItemStack armor;
        private final List<ItemDisplay> displays = new ArrayList<>();
        private boolean rearing;
        /** 目の前へ来た飾りを隠している相手。いなければ null。 */
        private Player shielded;
        private long next;

        private Worn(AbstractHorse horse, Attire attire, ItemStack armor) {
            this.horse = horse;
            this.attire = attire;
            this.armor = armor;
        }
    }

    private final Plugin plugin;
    private final AttireForge forge;
    private final Map<UUID, Worn> horses = new HashMap<>();
    private BukkitTask task;
    private long tick;

    AttireSteed(Plugin plugin, AttireForge forge) {
        this.plugin = plugin;
        this.forge = forge;
    }

    void enable() {
        task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
    }

    void disable() {
        if (task != null) {
            task.cancel();
        }
        horses.values().forEach(AttireSteed::clear);
        horses.clear();
    }

    private static void clear(Worn worn) {
        worn.displays.forEach(Entity::remove);
        worn.displays.clear();
        worn.shielded = null;
    }

    private void tick() {
        tick++;
        if (tick % LOOK == 0) {
            look();
        }
        for (Iterator<Worn> i = horses.values().iterator(); i.hasNext();) {
            Worn worn = i.next();
            if (!worn.horse.isValid() || worn.horse.isInvisible()) {
                clear(worn);
                i.remove();
            } else {
                follow(worn);
            }
        }
    }

    /** 馬鎧を着た馬を探し、着替えと脱いだことに気づく。 */
    private void look() {
        Set<UUID> dressed = new HashSet<>();
        for (World world : plugin.getServer().getWorlds()) {
            for (AbstractHorse horse : world.getEntitiesByClass(AbstractHorse.class)) {
                if (!horse.canUseEquipmentSlot(EquipmentSlot.BODY) || horse.isInvisible()) {
                    continue;
                }
                ItemStack armor = horse.getEquipment().getItem(EquipmentSlot.BODY);
                Attire attire = forge.of(armor);
                if (attire == null) {
                    continue;
                }
                dressed.add(horse.getUniqueId());
                Worn worn = horses.get(horse.getUniqueId());
                // チャンクを読み直すと、同じ馬でも別の実体になる
                if (worn == null || worn.horse != horse || !armor.equals(worn.armor)) {
                    if (worn != null) {
                        clear(worn);
                    }
                    horses.put(horse.getUniqueId(), new Worn(horse, attire, armor.clone()));
                }
            }
        }
        horses.entrySet().removeIf(entry -> {
            if (dressed.contains(entry.getKey())) {
                return false;
            }
            clear(entry.getValue());
            return true;
        });
    }

    /** 後ろ脚で立つあいだ（跳んだときも立つ）、目の前へ来る飾りを乗っている本人からだけ隠す。 */
    private void shield(Worn worn, Player rider) {
        if (worn.shielded == rider) {
            return;
        }
        for (int i = 0; i < worn.displays.size(); i++) {
            if (Attire.blocksRider(worn.attire.tack().get(i))) {
                if (worn.shielded != null) {
                    worn.shielded.showEntity(plugin, worn.displays.get(i));
                }
                if (rider != null) {
                    rider.hideEntity(plugin, worn.displays.get(i));
                }
            }
        }
        worn.shielded = rider;
    }

    private void follow(Worn worn) {
        AbstractHorse horse = worn.horse;
        boolean undead = horse instanceof ZombieHorse || horse instanceof SkeletonHorse;
        double scale = AttireWearer.scale(horse);
        double pixel = Attire.horsePixel(undead) * scale;
        double size = pixel / Attire.PIXEL;
        double seat = Attire.horseSeat(undead) * scale;
        Location at = horse.getLocation().add(0, seat, 0);
        float yaw = horse.getBodyYaw();
        at.setYaw(yaw);
        at.setPitch(0);
        if (worn.displays.stream().anyMatch(display -> !display.isValid() || display.getWorld() != horse.getWorld())) {
            clear(worn);
        }
        if (worn.displays.isEmpty()) {
            for (Attire.Ornament ornament : worn.attire.tack()) {
                worn.displays.add(AttireWearer.display(at, worn.attire.tackModel(ornament), worn.armor,
                        Attire.TACK_WIDTH * size, Attire.tackReach(ornament) * size, GLIDE));
            }
            worn.next = tick;
        }
        // 人は必ず先頭に座る。飾りはその後ろに並ぶので、操作を奪わない
        boolean ridden = horse.getPassengers().stream().anyMatch(Player.class::isInstance);
        for (ItemDisplay display : worn.displays) {
            boolean aboard = display.getVehicle() == horse;
            if (ridden) {
                if (!aboard) {
                    display.setTeleportDuration(1);
                    horse.addPassenger(display);
                }
                if (display.getYaw() != yaw) {
                    display.setRotation(yaw, 0);
                }
                continue;
            }
            if (aboard) {
                display.leaveVehicle();
                display.setTeleportDuration(GLIDE);
            }
            if (!display.getLocation().equals(at)) {
                display.teleport(at);
            }
        }
        boolean rearing = horse.isRearing();
        shield(worn, ridden && rearing && horse.getPassengers().getFirst() instanceof Player rider ? rider : null);
        if (tick >= worn.next || rearing != worn.rearing) {
            int duration = rearing != worn.rearing ? REAR : Attire.BEAT;
            worn.rearing = rearing;
            worn.next = tick + duration;
            // 立ち上がると、乗る位置そのものが後ろへずれる。そのぶんを戻す
            Vec3 base = new Vec3(0, -seat, 0).plus(rearing && ridden
                    ? new Vec3(0, -0.15 * scale, 0.7 * scale) : Vec3.ZERO);
            for (int i = 0; i < worn.displays.size(); i++) {
                AttireWearer.place(worn.displays.get(i), worn.attire.poseTack(i, tick + duration, rearing), base,
                        pixel, size, duration);
            }
        }
    }
}
