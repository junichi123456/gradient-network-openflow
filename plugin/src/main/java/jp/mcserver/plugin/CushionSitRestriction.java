package jp.mcserver.plugin;

import org.bukkit.entity.Cushion;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityMountEvent;

/**
 * クッションの座る機能を無効化する（`minecraft_server_spec.md` §1.4）。
 *
 * <p>クッションは見た目こそブロックだが、実体は額縁と同じく壁や床に付く
 * <b>エンティティ</b>で、座る動作は「乗る」として処理される。右クリックではなく
 * 乗る瞬間を止めるため、設置・破壊・染色は妨げない。
 */
final class CushionSitRestriction implements Listener {

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onMount(EntityMountEvent event) {
        if (event.getMount() instanceof Cushion && event.getEntity() instanceof Player) {
            event.setCancelled(true);
        }
    }
}
