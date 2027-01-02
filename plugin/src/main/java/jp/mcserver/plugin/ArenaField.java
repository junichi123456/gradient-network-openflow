package jp.mcserver.plugin;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import org.bukkit.Chunk;
import org.bukkit.ChunkSnapshot;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.data.BlockData;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.entity.Tameable;

/**
 * 会場を最初の姿へ戻す（§12.1）。個体を出すたびに呼ぶ。
 *
 * <p>戻すのは地形と実体である。設置と破壊は {@link RaidArena} が禁じているが、バケツ・爆発・
 * コマンドでは地形が変わりうるため、<b>「変わっていないはず」を当てにせず、全部を見比べる。</b>
 * 書き込むのは違っていた場所だけである。
 *
 * <p>最初の姿は、自前の会場なら {@link RaidArenaGenerator} の設計図から求める。配布ワールドには
 * 設計図が無いため、<b>はじめて見たときの姿</b>をファイルへ控え、以後はそれへ戻す。
 * 配布ワールドを差し替えたときは、控え（{@value #FILE}）を消せば取り直す。
 */
final class ArenaField {

    private static final String FILE = "raid_arena_original.dat";

    /** 見比べる高さ。床下の岩盤（y=-1）から天井（y=19）までを含む3区画である。 */
    private static final int BASE_Y = -16;
    private static final int HEIGHT = 48;

    /** 個体を出す前に必ず戻し終える範囲（チャンク）。火の際（半径35）までを含む。 */
    private static final int INNER = 3;

    /** 壁の外側までのチャンク。中心から近い順に並べる。 */
    private static final List<int[]> CHUNKS = chunks();

    /** 片付けた数。 */
    record Report(int blocks, int items, int others) {

        boolean clean() {
            return blocks + items + others == 0;
        }

        @Override
        public String toString() {
            return "地形 " + blocks + " か所 / 落下物 " + items + " 件 / その他の実体 " + others + " 体";
        }
    }

    private final RaidPlugin plugin;
    private final Path file;

    /** ブロックの種類の一覧。0番は空気である。 */
    private final List<BlockData> palette = new ArrayList<>();
    private final Map<BlockData, Short> numbers = new HashMap<>();
    /** チャンクごとの最初の姿。 */
    private final Map<Long, short[]> originals = new HashMap<>();
    /** 何の会場の姿を持っているか。 */
    private String known;
    /** 控えが読めず、地形を戻せないと分かったか。 */
    private boolean broken;

    /** 初期化の通し番号。後から読み込んだチャンクの分が、古い指示で動かないようにする。 */
    private int round;

    ArenaField(RaidPlugin plugin) {
        this.plugin = plugin;
        this.file = plugin.getDataFolder().toPath().resolve(FILE);
    }

    /**
     * 起動時の支度。配布ワールドなら最初の姿を控える。使い始めてからでは遅いためである。
     *
     * <p>自前の会場は、その場で地形を直しておく。以前に作られたものは、床も天井も石になっている
     * ためである（{@link RaidArenaGenerator}）。
     */
    void enable() {
        World built = plugin.getServer().getWorld(RaidArena.BUILT_WORLD);
        World distributed = plugin.getServer().getWorld(RaidArena.WORLD);
        World arena = distributed != null ? distributed : built;
        if (arena == null || !learn(arena)) {
            return;
        }
        int repaired = 0;
        for (int[] at : arena == built ? CHUNKS : List.<int[]>of()) {
            repaired += restore(arena.getChunkAt(at[0], at[1]));
        }
        if (repaired > 0) {
            plugin.getLogger().info("会場の地形を " + repaired + " か所直しました");
        }
    }

    /**
     * 最初の姿へ戻す。
     *
     * <p>前の個体の片付けは呼び出し側（{@link RaidPlugin#prepareField}）が済ませておく。
     *
     * @param spare これより新しい落下物は残す（tick）。0 なら全部片付ける
     */
    Report reset(World world, int spare) {
        int mine = ++round;
        boolean known = learn(world);
        int blocks = 0;
        for (int[] at : CHUNKS) {
            boolean loaded = world.isChunkLoaded(at[0], at[1]);
            if (loaded || inner(at)) {
                blocks += known ? restore(world.getChunkAt(at[0], at[1])) : 0;
            }
            if (!loaded) {
                later(world, at, mine, spare, known);
            }
        }
        int items = 0;
        int others = 0;
        for (Entity entity : world.getEntities()) {
            if (keeps(entity, spare)) {
                continue;
            }
            if (entity instanceof Item) {
                items++;
            } else {
                others++;
            }
            entity.remove();
        }
        world.getPlayers().forEach(ArenaField::settle);
        return new Report(blocks, items, others);
    }

    /** 人の居ない場所の分。読み込みを待たせず、読めたものから戻す。 */
    private void later(World world, int[] at, int mine, int spare, boolean known) {
        world.getChunkAtAsync(at[0], at[1]).thenAccept(chunk -> {
            if (mine != round || !plugin.isEnabled()) {
                return;
            }
            if (known && !inner(at)) {
                restore(chunk);
            }
            for (Entity entity : chunk.getEntities()) {
                // 個体の部品はどれも保存されない実体である。いま出た個体には触らない
                if (entity.isPersistent() && !keeps(entity, spare)) {
                    entity.remove();
                }
            }
        });
    }

    /**
     * 残すもの。人、人が乗っているもの、飼い主のいる動物、身に着けた外装の飾り（§12.4）である。
     */
    private static boolean keeps(Entity entity, int spare) {
        if (entity instanceof Item item) {
            return item.getTicksLived() < spare;
        }
        return entity instanceof Player
                || entity instanceof Tameable pet && pet.isTamed()
                || entity.getScoreboardTags().contains(AttireWearer.MARK)
                || entity.getPassengers().stream().anyMatch(Player.class::isInstance)
                || entity.getVehicle() instanceof Player;
    }

    /** 戻した床や壁に埋まった人と、足場が消えて宙に残った人を、床の上へ移す。 */
    private static void settle(Player player) {
        Location at = player.getLocation();
        if (player.getGameMode() == GameMode.SPECTATOR
                || RaidArena.distanceFromCenter(at) >= RaidArena.WALL_RADIUS) {
            return;
        }
        boolean below = at.getY() < RaidArena.FLOOR_Y - 0.01;
        boolean hanging = at.getY() > RaidArena.FLOOR_Y + 3 && !player.isFlying()
                && !player.isGliding() && player.getVehicle() == null;
        if (below || hanging) {
            at.setY(RaidArena.FLOOR_Y);
            player.setFallDistance(0);
            AttireWearer.move(player, at);
        }
    }

    // ------------------------------------------------------------ 地形

    private int restore(Chunk chunk) {
        short[] original = originals.get(key(chunk.getX(), chunk.getZ()));
        if (original == null) {
            return 0;
        }
        ChunkSnapshot now = chunk.getChunkSnapshot(false, false, false);
        int lowest = chunk.getWorld().getMinHeight();
        int changed = 0;
        for (int i = 0; i < original.length; i++) {
            int x = i & 15;
            int z = i >> 4 & 15;
            int y = BASE_Y + (i >> 8);
            if ((i & 4095) == 0 && blank(original, i)
                    && now.isSectionEmpty(y - lowest >> 4)) {
                i += 4095;
                continue;
            }
            BlockData wanted = palette.get(original[i]);
            if (!same(wanted, now, x, y, z)) {
                chunk.getBlock(x, y, z).setBlockData(wanted, false);
                changed++;
            }
        }
        return changed;
    }

    /** その区画が、もともと空か。 */
    private static boolean blank(short[] original, int from) {
        for (int i = from; i < from + 4096; i++) {
            if (original[i] != 0) {
                return false;
            }
        }
        return true;
    }

    private static boolean same(BlockData wanted, ChunkSnapshot now, int x, int y, int z) {
        Material type = now.getBlockType(x, y, z);
        if (type != wanted.getMaterial()) {
            return false;
        }
        // 火は燃え具合を、空気は状態を持たない。ほかは水を含んだバリアなどを見分ける
        return type.isAir() || type == Material.FIRE || wanted.equals(now.getBlockData(x, y, z));
    }

    // ------------------------------------------------------------ 最初の姿

    /** 最初の姿を用意する。 @return 地形を戻せるか */
    private boolean learn(World world) {
        if (world.getName().equals(known)) {
            return !broken;
        }
        known = world.getName();
        broken = false;
        palette.clear();
        numbers.clear();
        originals.clear();
        number(Material.AIR.createBlockData());
        if (known.equals(RaidArena.BUILT_WORLD)) {
            for (int[] at : CHUNKS) {
                short[] cells = new short[HEIGHT * 256];
                RaidArenaGenerator.draw(at[0], at[1], (x, y, z, type) ->
                        cells[index(x, y, z)] = number(type));
                originals.put(key(at[0], at[1]), cells);
            }
            return true;
        }
        try {
            if (Files.exists(file)) {
                load();
            } else {
                capture(world);
                save();
                plugin.getLogger().info("会場 " + known + " の最初の姿を控えました（" + file + "）");
            }
        } catch (IOException | IllegalArgumentException failed) {
            broken = true;
            plugin.getLogger().warning("会場の控え " + file + " を扱えないため、地形は戻しません: "
                    + failed.getMessage());
        }
        return !broken;
    }

    private final Map<Material, Short> plain = new HashMap<>();

    private short number(Material type) {
        return plain.computeIfAbsent(type, any -> number(any.createBlockData()));
    }

    private short number(BlockData data) {
        return numbers.computeIfAbsent(data, any -> {
            palette.add(any);
            return (short) (palette.size() - 1);
        });
    }

    private void capture(World world) {
        for (int[] at : CHUNKS) {
            ChunkSnapshot now = world.getChunkAt(at[0], at[1]).getChunkSnapshot(false, false, false);
            short[] cells = new short[HEIGHT * 256];
            for (int i = 0; i < cells.length; i++) {
                int y = BASE_Y + (i >> 8);
                if (!now.getBlockType(i & 15, y, i >> 4 & 15).isAir()) {
                    cells[i] = number(now.getBlockData(i & 15, y, i >> 4 & 15));
                }
            }
            originals.put(key(at[0], at[1]), cells);
        }
    }

    private void save() throws IOException {
        Files.createDirectories(file.getParent());
        Path next = file.resolveSibling(FILE + ".new");
        try (DataOutputStream out = new DataOutputStream(
                new GZIPOutputStream(Files.newOutputStream(next)))) {
            out.writeInt(palette.size());
            for (BlockData data : palette) {
                out.writeUTF(data.getAsString());
            }
            for (int[] at : CHUNKS) {
                for (short cell : originals.get(key(at[0], at[1]))) {
                    out.writeShort(cell);
                }
            }
        }
        Files.move(next, file, StandardCopyOption.REPLACE_EXISTING);
    }

    private void load() throws IOException {
        try (DataInputStream in = new DataInputStream(new java.io.BufferedInputStream(
                new GZIPInputStream(Files.newInputStream(file))))) {
            palette.clear();
            for (int left = in.readInt(); left > 0; left--) {
                palette.add(plugin.getServer().createBlockData(in.readUTF()));
            }
            for (int[] at : CHUNKS) {
                short[] cells = new short[HEIGHT * 256];
                for (int i = 0; i < cells.length; i++) {
                    cells[i] = in.readShort();
                    if (cells[i] < 0 || cells[i] >= palette.size()) {
                        throw new IOException("中身が壊れています");
                    }
                }
                originals.put(key(at[0], at[1]), cells);
            }
        }
    }

    // ------------------------------------------------------------ 座標

    private static int index(int x, int y, int z) {
        return (y - BASE_Y) << 8 | z << 4 | x;
    }

    private static long key(int x, int z) {
        return (long) x << 32 | z & 0xffffffffL;
    }

    private static boolean inner(int[] at) {
        return at[0] >= -INNER && at[0] < INNER && at[1] >= -INNER && at[1] < INNER;
    }

    private static List<int[]> chunks() {
        int reach = (int) Math.ceil((RaidArena.WALL_RADIUS + 2) / 16);
        List<int[]> all = new ArrayList<>();
        for (int x = -reach; x < reach; x++) {
            for (int z = -reach; z < reach; z++) {
                all.add(new int[] {x, z});
            }
        }
        all.sort(Comparator.comparingDouble(at -> Math.hypot(at[0] + 0.5, at[1] + 0.5)));
        return List.copyOf(all);
    }
}
