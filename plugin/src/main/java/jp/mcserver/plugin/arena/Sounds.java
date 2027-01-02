package jp.mcserver.plugin.arena;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.bukkit.Location;
import org.bukkit.SoundCategory;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

/**
 * 効果音と曲。
 *
 * <p>元のゲームの音は、リソースパックに入っているときだけ鳴らす。音そのものはこのソースに
 * 含まれないため（素材の規約で、音だけを配ることはできない）、入っていないパックで動くときは
 * マイクラの音で代える。
 */
final class Sounds {

    private static final String SPACE = "fallen";

    private record Vanilla(String key, float volume, float pitch) {
    }

    record Track(String key, int ticks) {
    }

    private static final Map<String, Vanilla> SUBSTITUTE = Map.ofEntries(
            // 後から加わった4人の音
            Map.entry("soul", new Vanilla("particle.soul_escape", 1, 1.2f)),
            Map.entry("bier", new Vanilla("entity.vex.charge", .6f, .7f)),
            Map.entry("bell", new Vanilla("block.bell.use", .8f, 1.2f)),
            Map.entry("bellpull", new Vanilla("block.bell.use", .8f, .9f)),
            Map.entry("bellpush", new Vanilla("block.bell.use", .8f, 1.5f)),
            Map.entry("bellbig", new Vanilla("block.bell.resonate", 1, .7f)),
            Map.entry("knock", new Vanilla("block.wood.hit", 1, .7f)),
            Map.entry("circle", new Vanilla("block.enchantment_table.use", .7f, .8f)),
            Map.entry("decree", new Vanilla("block.respawn_anchor.charge", .7f, .7f)),
            Map.entry("hoof", new Vanilla("entity.horse.gallop", .9f, .9f)),
            Map.entry("stone", new Vanilla("block.deepslate_bricks.place", 1, .6f)),
            Map.entry("spear", new Vanilla("item.trident.riptide_1", .6f, 1.2f)),
            Map.entry("sent", new Vanilla("entity.illusioner.cast_spell", .6f, 1.2f)),
            Map.entry("silk", new Vanilla("block.cobweb.place", 1, 1.4f)),
            Map.entry("silkbind", new Vanilla("block.cobweb.break", 1, .8f)),
            Map.entry("starlit", new Vanilla("block.amethyst_block.resonate", 1, 1.6f)),
            Map.entry("moonlit", new Vanilla("block.beacon.activate", .6f, .9f)),
            Map.entry("starrun", new Vanilla("block.amethyst_cluster.hit", 1, 1.7f)),
            Map.entry("moonrun", new Vanilla("block.amethyst_cluster.hit", 1, .7f)),
            Map.entry("leg", new Vanilla("entity.spider.step", 1, .7f)),
            Map.entry("swing0", new Vanilla("entity.player.attack.sweep", .5f, 1.5f)),
            Map.entry("swing1", new Vanilla("entity.player.attack.sweep", .8f, .9f)),
            Map.entry("block0", new Vanilla("item.shield.block", .8f, 1.1f)),
            Map.entry("block1", new Vanilla("item.shield.block", 1, 1.6f)),
            Map.entry("counter", new Vanilla("block.anvil.land", .6f, 1.7f)),
            Map.entry("jump", new Vanilla("entity.breeze.jump", .4f, 1.5f)),
            Map.entry("djump", new Vanilla("entity.breeze.jump", .5f, 1.9f)),
            Map.entry("land", new Vanilla("block.deepslate.step", .6f, .9f)),
            Map.entry("ledge", new Vanilla("block.chain.place", .7f, 1.2f)),
            Map.entry("grab", new Vanilla("item.armor.equip_leather", 1, .9f)),
            Map.entry("charge", new Vanilla("block.beacon.power_select", .5f, 1.9f)),
            Map.entry("javelin", new Vanilla("item.trident.throw", 1, 1)),
            Map.entry("spawn", new Vanilla("block.amethyst_block.chime", 1, 1.4f)),
            Map.entry("shot", new Vanilla("entity.arrow.shoot", .8f, 1.4f)),
            Map.entry("stick", new Vanilla("item.trident.hit_ground", .8f, 1.3f)),
            Map.entry("blink", new Vanilla("entity.enderman.teleport", .6f, 1.3f)),
            Map.entry("brk", new Vanilla("item.shield.break", 1, .8f)),
            Map.entry("blast", new Vanilla("entity.warden.sonic_boom", .5f, 1.3f)),
            Map.entry("ko", new Vanilla("entity.generic.explode", .8f, .9f)),
            Map.entry("game", new Vanilla("ui.toast.challenge_complete", .8f, 1)),
            Map.entry("go", new Vanilla("block.bell.use", 1, 1.4f)),
            Map.entry("tick", new Vanilla("block.note_block.hat", 1, 1)),
            Map.entry("move", new Vanilla("block.note_block.hat", .5f, 1.6f)),
            Map.entry("ok", new Vanilla("block.note_block.bell", .5f, 1.4f)),
            Map.entry("no", new Vanilla("block.note_block.bass", .5f, .8f)));

    private final Set<String> packed = new HashSet<>();
    /** 対戦の曲と、練習・メニューの曲。 */
    final List<Track> battle = new ArrayList<>();
    final List<Track> lobby = new ArrayList<>();

    Sounds(Plugin plugin) {
        try (InputStream in = plugin.getResource("resourcepack.zip")) {
            if (in == null) {
                return;
            }
            ZipInputStream zip = new ZipInputStream(in);
            String prefix = "assets/" + SPACE + "/sounds/";
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null; ) {
                String name = entry.getName();
                if (name.startsWith(prefix) && name.endsWith(".ogg")) {
                    packed.add(name.substring(prefix.length(), name.length() - 4));
                } else if (name.equals("assets/" + SPACE + "/music.txt")) {
                    String text = new String(zip.readAllBytes(), StandardCharsets.UTF_8);
                    Matcher m = Pattern.compile("(\\w+) (\\d+)").matcher(text);
                    while (m.find()) {
                        (m.group(1).startsWith("lobby") ? lobby : battle).add(new Track(SPACE + ":" + m.group(1),
                                Integer.parseInt(m.group(2))));
                    }
                }
            }
        } catch (IOException e) {
            plugin.getLogger().warning("闘技場の音を調べられませんでした: " + e.getMessage());
        }
    }

    boolean original() {
        return !packed.isEmpty();
    }

    /** ある高さ・向きに聞こえるよう、耳のそばで鳴らす。pan は左 -1 から右 1。 */
    void play(Player player, Location ear, String name, double pan) {
        Location at = ear.clone().add(Math.clamp(pan, -1, 1) * 1.5, 0, -1.5);
        if (packed.contains(name)) {
            player.playSound(at, SPACE + ":" + name, SoundCategory.PLAYERS, 1, 1);
            return;
        }
        Vanilla v = SUBSTITUTE.get(name);
        if (v == null && (name.startsWith("hit") || name.startsWith("blow"))) {
            int k = name.charAt(name.length() - 2) - '0';
            boolean big = name.endsWith("1");
            v = new Vanilla(big ? "entity.player.attack.crit" : "entity.player.attack.strong",
                    .7f + k * .08f, 1.3f - k * .12f);
        }
        if (v != null) {
            player.playSound(at, "minecraft:" + v.key(), SoundCategory.PLAYERS, v.volume(),
                    v.pitch());
        }
    }
}
