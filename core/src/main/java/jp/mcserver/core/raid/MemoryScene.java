package jp.mcserver.core.raid;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import jp.mcserver.core.raid.AttendantDefinition.Arm;

/**
 * 追憶の近衛が渡り歩く、記憶の場所（`raid_species.md` §6）。武器は場所ごとに決まっている。
 *
 * <p>景色は<b>会場の中心をその場所の中心として、同じ座標の上に描き直す</b>。人も個体も動かさず、
 * 周りだけが変わる。座標は床の面を 0（足の下のブロック）とし、1 から上が人の居る高さである。
 *
 * <p>中央の {@link #clear()} より内には、ぶつかる物を置かない。中身を出し入れできる物
 * （樽・鉢・書見台など）も置かない。場所が変わると中身ごと消えるためである。
 */
public enum MemoryScene {

    /** 側近として仕えた場所。王宮式の速い剣で戦う。 */
    PALACE("王宮の中庭", Arm.TWIN, 21, 17, 1000) {
        @Override
        void draw(Canvas at) {
            palace(at);
        }
    },
    /** 老人に呼び止められた通り。立て看板の前で戦う。 */
    TOWN("城下町", Arm.AXE, 18, 11, 12400) {
        @Override
        void draw(Canvas at) {
            town(at);
        }
    },
    /** 書棚と石階段の先。狭く、家具が隅を占める。 */
    STUDY("老人の茶の間", Arm.MAUL, 13, 9, 18000) {
        @Override
        void draw(Canvas at) {
            study(at);
        }
    },
    /** 花畑と店先。 */
    FLORIST("隣の国の花屋", Arm.SABER, 21, 17, 5000) {
        @Override
        void draw(Canvas at) {
            florist(at);
        }
    },
    /** 空も地面も無い、暗い場所。ほかの場所のかけらが浮かぶ。 */
    BEYOND("次元のかなた", Arm.GREAT, 21, 15, 18000) {
        @Override
        void draw(Canvas at) {
            beyond(at);
        }
    };

    /** 景色を描いてよい半径（ブロック）。会場の火（半径35）の手前まで。 */
    public static final double REACH = 34;
    /** 景色を描いてよい高さ。会場の天井（床から18）の手前まで。 */
    public static final int TOP = 17;

    /** 景色の中の1マス。 */
    public record Cell(int x, int y, int z) {
    }

    private final String title;
    private final Arm arm;
    private final int half;
    private final int clear;
    private final long time;
    private Map<Cell, String> blocks;

    MemoryScene(String title, Arm arm, int half, int clear, long time) {
        this.title = title;
        this.arm = arm;
        this.half = half;
        this.clear = clear;
        this.time = time;
    }

    /** 画面に出す名前。 */
    public String title() {
        return title;
    }

    /** ここで使う武器。 */
    public Arm arm() {
        return arm;
    }

    /** 人と個体が居られる範囲。中心から東西・南北それぞれこの距離まで（ブロック）。 */
    public int half() {
        return half;
    }

    /** ぶつかる物を置かない範囲。中心から東西・南北それぞれこの距離まで（ブロック）。 */
    public int clear() {
        return clear;
    }

    /** ここに居るあいだの、空の時刻。 */
    public long time() {
        return time;
    }

    /** 置くブロック。値は {@code minecraft:} を省いたブロックの種類と状態である。 */
    public synchronized Map<Cell, String> blocks() {
        if (blocks == null) {
            Canvas canvas = new Canvas(new Random(ordinal() * 7919L + 17));
            draw(canvas);
            canvas.cells.values().removeIf("air"::equals);
            blocks = java.util.Collections.unmodifiableMap(canvas.cells);
        }
        return blocks;
    }

    abstract void draw(Canvas at);

    /** 人がすり抜けられるブロックか。 */
    public static boolean passable(String block) {
        String name = block.replaceAll("\\[.*", "");
        return name.equals("air") || FLOWERS.contains(name) || name.endsWith("_carpet") || name.endsWith("_banner")
                || List.of("short_grass", "fern", "tall_grass", "rose_bush", "peony", "lilac").contains(name);
    }

    private static final List<String> FLOWERS = List.of("poppy", "cornflower", "allium", "azure_bluet", "oxeye_daisy",
            "pink_tulip", "red_tulip", "white_tulip", "orange_tulip", "lily_of_the_valley", "dandelion");

    // ------------------------------------------------------------ 描く道具

    /** 1つの景色を描き込む先。あとから描いたものが残る。 */
    static final class Canvas {

        private final Map<Cell, String> cells = new LinkedHashMap<>();
        private final Random random;

        Canvas(Random random) {
            this.random = random;
        }

        void set(int x, int y, int z, String block) {
            if (y >= 0 && y <= TOP && Math.hypot(x, z) <= REACH) {
                cells.put(new Cell(x, y, z), block);
            }
        }

        void box(int x0, int y0, int z0, int x1, int y1, int z1, String block) {
            for (int x = Math.min(x0, x1); x <= Math.max(x0, x1); x++) {
                for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
                    for (int z = Math.min(z0, z1); z <= Math.max(z0, z1); z++) {
                        set(x, y, z, block);
                    }
                }
            }
        }

        String get(int x, int y, int z) {
            return cells.getOrDefault(new Cell(x, y, z), "air");
        }

        /** 重みを付けて選ぶ。並びは「種類 重み 種類 重み…」。 */
        String mix(Object... weighted) {
            double total = 0;
            for (int i = 1; i < weighted.length; i += 2) {
                total += ((Number) weighted[i]).doubleValue();
            }
            double pick = random.nextDouble() * total;
            for (int i = 0; i < weighted.length; i += 2) {
                pick -= ((Number) weighted[i + 1]).doubleValue();
                if (pick < 0) {
                    return (String) weighted[i];
                }
            }
            return (String) weighted[0];
        }

        boolean chance(double share) {
            return random.nextDouble() < share;
        }

        /** 中心を向く4つの面に同じものを描くための、面ごとの座標。 */
        Side side(int quarter) {
            return new Side(this, quarter);
        }
    }

    /**
     * 中心を囲む4面のうちの1つ。{@code along} は面に沿った向き、{@code out} は中心からの遠さである。
     * 0 が北（-Z）、1 が東（+X）、2 が南、3 が西。
     */
    record Side(Canvas at, int quarter) {

        void set(int along, int y, int out, String block) {
            switch (quarter) {
                case 0 -> at.set(along, y, -out, block);
                case 1 -> at.set(out, y, along, block);
                case 2 -> at.set(-along, y, out, block);
                default -> at.set(-out, y, -along, block);
            }
        }

        void box(int a0, int y0, int o0, int a1, int y1, int o1, String block) {
            for (int a = Math.min(a0, a1); a <= Math.max(a0, a1); a++) {
                for (int y = Math.min(y0, y1); y <= Math.max(y0, y1); y++) {
                    for (int o = Math.min(o0, o1); o <= Math.max(o0, o1); o++) {
                        set(a, y, o, block);
                    }
                }
            }
        }

        /** 中心の側を向く向きの名前。 */
        String inward() {
            return List.of("south", "west", "north", "east").get(quarter);
        }

        /** 外側を向く向きの名前。 */
        String outward() {
            return List.of("north", "east", "south", "west").get(quarter);
        }

        /** 面に沿った軸の名前。 */
        String axis() {
            return quarter % 2 == 0 ? "x" : "z";
        }

        /** 階段ブロック。{@code high} は背の高い側が外側か。 */
        String stairs(String kind, boolean high, boolean upsideDown) {
            return kind + "_stairs[facing=" + (high ? outward() : inward()) + ",half=" + (upsideDown ? "top" : "bottom") + "]";
        }
    }

    // ------------------------------------------------------------ 王宮の中庭

    private static void palace(Canvas at) {
        for (int x = -25; x <= 25; x++) {
            for (int z = -25; z <= 25; z++) {
                int ring = Math.max(Math.abs(x), Math.abs(z));
                boolean path = Math.abs(x) <= 2 || Math.abs(z) <= 2;
                boolean hem = Math.abs(x) == 3 && Math.abs(z) > 3 || Math.abs(z) == 3 && Math.abs(x) > 3;
                double r = Math.hypot(x, z);
                String floor = r < 7.5 ? (r > 6.4 ? "chiseled_quartz_block" : r > 5.2 ? "red_concrete"
                        : (x + z & 1) == 0 ? "smooth_quartz" : "polished_diorite")
                        : ring >= 18 ? ((x + z & 1) == 0 ? "polished_deepslate" : "polished_diorite")
                        : path ? "red_wool" : hem ? "smooth_sandstone"
                        : ring == 17 ? "chiseled_stone_bricks" : (Math.floorDiv(x, 2) + Math.floorDiv(z, 2) & 1) == 0
                        ? at.mix("smooth_quartz", 6, "quartz_bricks", 2) : at.mix("polished_andesite", 6, "andesite", 1);
                at.set(x, 0, z, floor);
            }
        }
        for (int q = 0; q < 4; q++) {
            Side s = at.side(q);
            // 外の壁と、縦長の窓
            s.box(-24, 1, 23, 24, 12, 24, "stone_bricks");
            s.box(-24, 1, 22, 24, 1, 22, "polished_deepslate");
            for (int a = -21; a <= 21; a++) {
                if (Math.floorMod(a, 6) != 3 && Math.floorMod(a, 6) != 2 && Math.floorMod(a, 6) != 4) {
                    s.box(a, 3, 23, a, 7, 24, "air");
                    s.box(a, 3, 24, a, 7, 24, "light_blue_stained_glass");
                }
                if (Math.floorMod(a, 6) == 3) {
                    s.set(a, 6, 22, "red_wall_banner[facing=" + s.inward() + "]");
                    s.box(a, 1, 22, a, 1, 22, "chiseled_quartz_block");
                }
            }
            s.box(-24, 13, 23, 24, 13, 24, "chiseled_stone_bricks");
            for (int a = -24; a <= 24; a += 2) {
                s.box(a, 14, 24, a, 14, 24, "stone_brick_wall");
            }
            // 回廊。柱のあいだにアーチを渡し、屋根を掛ける
            for (int a = -18; a <= 18; a += 6) {
                s.set(a, 1, 18, "chiseled_quartz_block");
                s.box(a, 2, 18, a, 6, 18, "quartz_pillar[axis=y]");
                s.set(a, 7, 18, "chiseled_quartz_block");
                s.set(a, 5, 19, "lantern[hanging=true]");
                s.set(a, 6, 19, "quartz_stairs[facing=" + s.inward() + ",half=top]");
            }
            for (int a = -18; a <= 18; a++) {
                int beat = Math.floorMod(a, 6);
                s.set(a, 8, 18, "smooth_quartz");
                if (beat == 1 || beat == 5) {
                    String toward = beat == 1 ? (q % 2 == 0 ? "west" : "north") : (q % 2 == 0 ? "east" : "south");
                    if (q >= 2) {
                        toward = switch (toward) {
                            case "west" -> "east";
                            case "east" -> "west";
                            case "north" -> "south";
                            default -> "north";
                        };
                    }
                    s.set(a, 7, 18, "quartz_stairs[facing=" + toward + ",half=top]");
                } else if (beat != 0) {
                    s.set(a, 7, 18, "smooth_quartz_slab[type=top]");
                }
                s.set(a, 9, 18, "gold_block");
                s.set(a, 9, 17, s.stairs("deepslate_tile", true, false));
            }
            s.box(-19, 9, 19, 19, 9, 22, "dark_oak_planks");
            for (int o = 18; o <= 22; o++) {
                int y = 10 + (o - 18) / 2;
                s.box(-o, y, o, o, y, o, (o & 1) == 0 ? s.stairs("deepslate_tile", true, false) : "deepslate_tiles");
            }
        }
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) {
                // 隅の塔
                for (int x = 21; x <= 25; x++) {
                    for (int z = 21; z <= 25; z++) {
                        for (int y = 1; y <= 15; y++) {
                            at.set(sx * x, y, sz * z, y == 13 ? "chiseled_stone_bricks" : at.mix("stone_bricks", 8, "cracked_stone_bricks", 1));
                        }
                    }
                }
                at.box(sx * 22, 16, sz * 22, sx * 24, 16, sz * 24, "deepslate_tiles");
                at.set(sx * 23, 17, sz * 23, "gold_block");
            }
        }
        // 北の大扉。金で縁を取る
        at.box(-3, 1, -22, 3, 8, -22, "gold_block");
        at.box(-2, 1, -22, 2, 7, -22, "dark_oak_planks");
        at.box(0, 1, -22, 0, 7, -22, "stripped_dark_oak_log[axis=y]");
        at.box(-2, 4, -22, 2, 4, -22, "gold_block");
        at.box(-4, 1, -21, 4, 1, -21, "quartz_stairs[facing=north]");
        at.box(-4, 8, -21, 4, 8, -21, "red_wool");
        for (int x : new int[] {-5, 5}) {
            at.box(x, 1, -21, x, 1, -21, "chiseled_quartz_block");
            at.box(x, 2, -21, x, 3, -21, "iron_block");
            at.set(x, 4, -21, "gold_block");
        }
    }

    // ------------------------------------------------------------ 城下町

    private static void town(Canvas at) {
        for (int x = -24; x <= 24; x++) {
            for (int z = -24; z <= 24; z++) {
                double r = Math.hypot(x, z);
                boolean road = Math.abs(x) <= 3 || Math.abs(z) <= 2;
                at.set(x, 0, z, r > 8.2 && r < 9.4 ? "polished_andesite"
                        : road || r < 8.3 ? at.mix("cobblestone", 5, "stone_bricks", 3, "mossy_cobblestone", 1, "andesite", 2)
                        : at.mix("gravel", 2, "coarse_dirt", 3, "packed_mud", 4, "cobblestone", 2));
            }
        }
        String[] walls = {"white_terracotta", "smooth_sandstone", "bricks", "mud_bricks", "calcite", "stone_bricks"};
        String[] roofs = {"brick", "dark_oak", "deepslate_tile", "spruce"};
        int count = 0;
        for (int q = 0; q < 4; q++) {
            Side s = at.side(q);
            int[] edges = {-23, -14, -4, 4, 14, 23};
            for (int i = 0; i + 1 < edges.length; i++) {
                int a = edges[i];
                int b = edges[i + 1];
                if (i == 2) {
                    continue;
                }
                house(s, a, b - 1, walls[count % walls.length], roofs[count % roofs.length], 7 + count % 3, count % 2 == 0);
                count++;
            }
            // 通りの先は、門で閉じる
            s.box(-4, 1, 22, 3, 9, 23, "stone_bricks");
            s.box(-2, 1, 22, 1, 5, 22, "air");
            s.box(-2, 1, 23, 1, 5, 23, "dark_oak_planks");
            s.box(-2, 6, 22, 1, 6, 22, "chiseled_stone_bricks");
            for (int a = -4; a <= 3; a += 2) {
                s.set(a, 10, 22, "stone_brick_wall");
            }
            s.set(-3, 5, 21, "lantern[hanging=true]");
            s.set(-3, 6, 21, s.stairs("stone_brick", true, true));
            s.set(2, 5, 21, "lantern[hanging=true]");
            s.set(2, 6, 21, s.stairs("stone_brick", true, true));
            // 街灯
            for (int a : new int[] {-9, 9}) {
                s.box(a, 1, 16, a, 3, 16, "dark_oak_fence");
                s.set(a, 4, 16, "lantern[hanging=false]");
            }
        }
        // 立て看板。北の門の手前に立つ
        at.box(-3, 1, -14, -3, 4, -14, "spruce_log[axis=y]");
        at.box(3, 1, -14, 3, 4, -14, "spruce_log[axis=y]");
        at.box(-2, 2, -14, 2, 4, -14, "stripped_spruce_log[axis=x]");
        at.box(-4, 5, -14, 4, 5, -14, "dark_oak_slab[type=bottom]");
        for (int x = -2; x <= 2; x++) {
            at.set(x, 3, -13, "white_wall_banner[facing=south]");
        }
        at.set(-1, 2, -13, "white_wall_banner[facing=south]");
        at.set(1, 4, -13, "white_wall_banner[facing=south]");
        // 市の屋台
        stall(at, -15, 12, "red_wool", "white_wool");
        stall(at, 12, 12, "yellow_wool", "white_wool");
        stall(at, 12, -15, "blue_wool", "white_wool");
        // 井戸
        at.box(-15, 1, -15, -12, 1, -12, "cobblestone_wall");
        at.box(-14, 1, -14, -13, 1, -13, "blue_stained_glass");
        for (int x : new int[] {-15, -12}) {
            for (int z : new int[] {-15, -12}) {
                at.box(x, 2, z, x, 3, z, "oak_fence");
            }
        }
        at.box(-15, 4, -15, -12, 4, -12, "spruce_slab[type=bottom]");
        at.box(-14, 4, -14, -13, 4, -13, "spruce_planks");
    }

    /** 通りに面した家。{@code a}〜{@code b} が間口である。 */
    private static void house(Side s, int a, int b, String wall, String roof, int eaves, boolean jetty) {
        Canvas at = s.at();
        int front = 20;
        s.box(a, 1, front, b, eaves, front + 2, wall);
        s.box(a, 1, front, b, 1, front, "cobblestone");
        for (int post : new int[] {a, b}) {
            s.box(post, 1, front, post, eaves, front, "dark_oak_log[axis=y]");
        }
        s.box(a + 1, 4, front, b - 1, 4, front, "stripped_dark_oak_log[axis=" + s.axis() + "]");
        int door = a + 2 + at.random.nextInt(Math.max(1, b - a - 4));
        s.set(door, 1, front, "spruce_door[facing=" + s.inward() + ",half=lower]");
        s.set(door, 2, front, "spruce_door[facing=" + s.inward() + ",half=upper]");
        s.set(door + 1, 3, front - 1, "lantern[hanging=true]");
        s.set(door + 1, 4, front - 1, s.stairs(roof, true, true));
        for (int w = a + 1; w < b; w++) {
            boolean lit = at.chance(0.7);
            String glass = lit ? "yellow_stained_glass" : "light_gray_stained_glass";
            if (Math.abs(w - door) > 1 && Math.floorMod(w - door, 3) != 1) {
                s.set(w, 2, front, glass);
                s.set(w, 3, front, glass);
                if (lit) {
                    s.set(w, 2, front + 1, "glowstone");
                }
            }
            if (Math.floorMod(w - a, 3) != 0 && eaves > 6) {
                s.set(w, 6, front, glass);
                if (lit) {
                    s.set(w, 6, front + 1, "glowstone");
                }
            }
        }
        if (jetty) {
            // 張り出した2階の軒
            s.box(a, 5, front - 1, b, 5, front - 1, s.stairs("spruce", true, true));
        }
        // 切妻の屋根。棟は間口に沿う
        for (int i = 0; i <= 3; i++) {
            s.box(a, eaves + 1 + i, front - 1 + i, b, eaves + 1 + i, front - 1 + i, s.stairs(roof, true, false));
            if (i < 3) {
                String gable = roof.equals("brick") ? "bricks" : roof.equals("deepslate_tile") ? "deepslate_tiles" : roof + "_planks";
                s.box(a, eaves + 1 + i, front + i, b, eaves + 1 + i, front + 3, gable);
            }
        }
        int chimney = a + 1 + at.random.nextInt(Math.max(1, b - a - 2));
        s.box(chimney, eaves + 3, front + 2, chimney, Math.min(TOP, eaves + 6), front + 2, "bricks");
    }

    private static void stall(Canvas at, int x, int z, String one, String two) {
        for (int dx : new int[] {0, 3}) {
            for (int dz : new int[] {0, 3}) {
                at.box(x + dx, 1, z + dz, x + dx, 3, z + dz, "spruce_fence");
            }
        }
        for (int dx = 0; dx <= 3; dx++) {
            at.box(x + dx, 4, z, x + dx, 4, z + 3, (dx & 1) == 0 ? one : two);
        }
        at.box(x + 1, 1, z + 1, x + 2, 1, z + 2, "spruce_planks");
        at.set(x + 1, 2, z + 1, "melon");
        at.set(x + 2, 2, z + 2, "hay_block[axis=y]");
        at.set(x + 2, 2, z + 1, "red_carpet");
    }

    // ------------------------------------------------------------ 老人の茶の間

    private static void study(Canvas at) {
        int w = 14;
        int ceiling = 9;
        for (int x = -w - 1; x <= w + 1; x++) {
            for (int z = -w - 1; z <= w + 1; z++) {
                // 畳。2枚ずつ互い違いに敷き、縁を黒く取る
                boolean edge = Math.floorMod(x, 7) == 3 || Math.floorMod(z, 7) == 3;
                boolean turned = (Math.floorDiv(x + 3, 7) + Math.floorDiv(z + 3, 7) & 1) == 0;
                at.set(x, 0, z, edge ? "stripped_dark_oak_log[axis=" + (Math.floorMod(x, 7) == 3 ? "z" : "x") + "]"
                        : turned ? "bamboo_planks" : "bamboo_mosaic");
                boolean beam = Math.floorMod(x, 7) == 3 || Math.floorMod(z, 7) == 3;
                at.set(x, ceiling, z, "spruce_planks");
                if (beam) {
                    at.set(x, ceiling - 1, z, "stripped_dark_oak_log[axis=" + (Math.floorMod(z, 7) == 3 ? "x" : "z") + "]");
                }
            }
        }
        for (int q = 0; q < 4; q++) {
            Side s = at.side(q);
            s.box(-w - 1, 1, w + 1, w + 1, ceiling, w + 1, "stone_bricks");
            for (int a = -w; a <= w; a++) {
                int beat = Math.floorMod(a, 7);
                if (beat == 3) {
                    s.box(a, 1, w, a, ceiling - 1, w, "dark_oak_log[axis=y]");
                    s.set(a, 6, w - 1, s.stairs("dark_oak", true, true));
                    s.set(a, 5, w - 1, "lantern[hanging=true]");
                } else {
                    // 下は書棚、上は明かり障子
                    s.set(a, 1, w, "dark_oak_planks");
                    s.box(a, 2, w, a, 5, w, "bookshelf");
                    s.set(a, 6, w, "dark_oak_planks");
                    s.set(a, 7, w, at.chance(0.8) ? "white_stained_glass" : "yellow_stained_glass");
                    s.set(a, 7, w + 1, "glowstone");
                    s.set(a, 8, w, "dark_oak_planks");
                }
            }
        }
        // 石階段。北の書棚を引いた先から、地上へ続く
        at.box(-3, 1, -w - 8, 2, ceiling, -w, "stone_bricks");
        for (int i = 0; i < 8; i++) {
            at.box(-2, 1 + i, -w - i, 1, Math.min(ceiling, 5 + i), -w - i, "air");
            at.box(-2, 1 + i, -w - i, 1, 1 + i, -w - i, "stone_brick_stairs[facing=north]");
            if (i > 0) {
                at.box(-2, 1, -w - i, 1, i, -w - i, "stone_bricks");
            }
            at.box(-3, Math.min(TOP, 6 + i), -w - i, 2, Math.min(TOP, 6 + i), -w - i, "stone_bricks");
            at.box(-3, 1, -w - i, -3, Math.min(TOP, 6 + i), -w - i, "mossy_stone_bricks");
            at.box(2, 1, -w - i, 2, Math.min(TOP, 6 + i), -w - i, "stone_bricks");
        }
        at.set(-2, 4, -w - 2, "glowstone");
        at.set(1, 7, -w - 5, "glowstone");
        at.box(4, 1, -w + 1, 5, 4, -w + 1, "bookshelf");
        // 隅のちゃぶ台と座布団、積んだ本
        table(at, 11, 11, "red_carpet");
        table(at, -11, 11, "green_carpet");
        at.box(11, 1, -13, 13, 1, -11, "bookshelf");
        at.box(12, 2, -13, 13, 2, -12, "bookshelf");
        at.set(13, 3, -13, "bookshelf");
        at.box(-13, 1, -13, -11, 1, -12, "spruce_planks");
        at.set(-13, 2, -13, "lantern[hanging=false]");
        at.set(-12, 2, -12, "brown_carpet");
        // 囲炉裏の跡。床に埋めてあり、つまずかない
        at.box(-2, 0, -2, 2, 0, 2, "polished_deepslate");
        at.box(-1, 0, -1, 1, 0, 1, "gray_concrete_powder");
        at.set(0, 0, 0, "shroomlight");
    }

    private static void table(Canvas at, int x, int z, String cushion) {
        at.box(x - 1, 1, z - 1, x, 1, z, "dark_oak_slab[type=top]");
        at.set(x + 1, 1, z, cushion);
        at.set(x - 1, 1, z + 1, cushion);
        at.set(x, 2, z, "candle[candles=3,lit=true]");
    }

    // ------------------------------------------------------------ 隣の国の花屋

    private static void florist(Canvas at) {
        for (int x = -33; x <= 33; x++) {
            for (int z = -33; z <= 33; z++) {
                int ring = Math.max(Math.abs(x), Math.abs(z));
                double bend = 2.2 * Math.sin(z / 5.0);
                boolean path = Math.abs(x - bend) < 2.2 || Math.hypot(x, z) < 4.5 || z < -14 && Math.abs(x) < 9;
                at.set(x, 0, z, path ? at.mix("dirt_path", 7, "coarse_dirt", 2, "gravel", 1) : "grass_block");
                if (path || ring > 21) {
                    continue;
                }
                // 畝ごとに色をそろえる
                String flower = FLOWERS.get(Math.floorMod(Math.floorDiv(x + 40, 4) * 3 + Math.floorDiv(z + 40, 7), FLOWERS.size()));
                if (Math.floorMod(x, 4) != 0 && at.chance(0.62)) {
                    at.set(x, 1, z, flower);
                } else if (at.chance(0.3)) {
                    at.set(x, 1, z, at.chance(0.8) ? "short_grass" : "fern");
                }
            }
        }
        for (int q = 0; q < 4; q++) {
            Side s = at.side(q);
            // 白い柵と、その向こうの林
            for (int a = -22; a <= 22; a++) {
                if (q > 0) {
                    s.set(a, 1, 22, "birch_fence[" + (q % 2 == 0 ? "east=true,west=true" : "north=true,south=true") + "]");
                }
            }
            for (int a = -27; a <= 27; a++) {
                for (int o = 24; o <= 27; o++) {
                    int top = 5 + (int) Math.round(2.2 * Math.sin(a * 0.55 + q) + 1.6 * Math.sin(a * 0.21 + q * 2) + (o - 24) * 1.2);
                    for (int y = 1; y <= top; y++) {
                        s.set(a, y, o, y == top && at.chance(0.35) ? "flowering_azalea_leaves[persistent=true]"
                                : at.mix("oak_leaves[persistent=true]", 6, "azalea_leaves[persistent=true]", 3,
                                "cherry_leaves[persistent=true]", y > 4 ? 2 : 0));
                    }
                }
            }
        }
        for (int[] spot : new int[][] {{-19, 18}, {19, 17}, {20, -8}, {-20, -4}}) {
            cherry(at, spot[0], spot[1]);
        }
        // 店。北に建ち、縞の日よけの下へ花を並べる
        at.box(-9, 1, -24, 9, 7, -21, "white_terracotta");
        at.box(-9, 1, -21, 9, 1, -21, "bricks");
        for (int x : new int[] {-9, -3, 3, 9}) {
            at.box(x, 1, -21, x, 7, -21, "stripped_cherry_log[axis=y]");
        }
        for (int x = -8; x <= 8; x++) {
            int beat = Math.floorMod(x, 6);
            if (Math.abs(x) > 3 && beat != 3) {
                at.box(x, 2, -21, x, 4, -21, "glass");
                at.box(x, 1, -22, x, 4, -22, "air");
                at.set(x, 1, -22, "moss_block");
                at.set(x, 2, -22, FLOWERS.get(Math.floorMod(x * 5, FLOWERS.size())));
                at.set(x, 5, -22, "glowstone");
            }
            at.set(x, 5, -20, (x & 1) == 0 ? "pink_wool" : "white_wool");
            at.set(x, 5, -19, (x & 1) == 0 ? "pink_wool" : "white_wool");
            at.set(x, 4, -18, (x & 1) == 0 ? "pink_wool" : "white_wool");
            if (Math.abs(x) > 2) {
                // 店先の花台
                at.set(x, 1, -19, "moss_block");
                at.set(x, 2, -19, FLOWERS.get(Math.floorMod(x * 3 + 1, FLOWERS.size())));
            }
        }
        for (int x : new int[] {-9, 9}) {
            at.box(x, 1, -18, x, 3, -18, "stripped_cherry_log[axis=y]");
            at.set(x, 4, -18, "cherry_planks");
        }
        at.box(-1, 1, -21, 1, 3, -21, "cherry_planks");
        at.set(0, 1, -21, "cherry_door[facing=south,half=lower]");
        at.set(0, 2, -21, "cherry_door[facing=south,half=upper]");
        at.set(-2, 3, -20, "lantern[hanging=true]");
        at.set(-2, 4, -20, "cherry_fence");
        at.set(2, 3, -20, "lantern[hanging=true]");
        at.set(2, 4, -20, "cherry_fence");
        at.set(0, 6, -20, "pink_wall_banner[facing=south]");
        for (int i = 0; i <= 3; i++) {
            at.box(-10, 8 + i, -20 - i, 10, 8 + i, -20 - i, "cherry_stairs[facing=north]");
            at.box(-10, 8 + i, -26 + i, 10, 8 + i, -26 + i, "cherry_stairs[facing=south]");
            at.box(-9, 8 + i, -25 + i, 9, 8 + i, -21 - i, "white_terracotta");
        }
    }

    private static void cherry(Canvas at, int x, int z) {
        at.box(x, 1, z, x, 6, z, "cherry_log[axis=y]");
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                for (int dy = 0; dy <= 4; dy++) {
                    double d = Math.hypot(Math.hypot(dx, dz), (dy - 1.2) * 1.5);
                    if (d < 3.6 + at.random.nextDouble() * 0.9 && at.get(x + dx, 5 + dy, z + dz).equals("air")) {
                        at.set(x + dx, 5 + dy, z + dz, "cherry_leaves[persistent=true]");
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------ 次元のかなた

    private static void beyond(Canvas at) {
        for (int x = -32; x <= 32; x++) {
            for (int z = -32; z <= 32; z++) {
                double r = Math.hypot(x, z);
                if (r > 31.5) {
                    continue;
                }
                // 中心から渦を巻いて伸びる、ひび割れの光
                double swirl = Math.sin(Math.atan2(z, x) * 3 + r * 0.38);
                at.set(x, 0, z, swirl > 0.965 ? "crying_obsidian" : swirl > 0.90 ? "amethyst_block"
                        : r > 22 ? at.mix("black_concrete", 14, "obsidian", 5, "sea_lantern", 0.35)
                        : at.mix("black_concrete", 10, "obsidian", 4, "blackstone", 4, "sea_lantern", 0.16));
                at.set(x, TOP, z, at.mix("black_concrete", 60, "sea_lantern", 1, "pearlescent_froglight", 0.6));
                if (r > 30.2) {
                    for (int y = 1; y < TOP; y++) {
                        at.set(x, y, z, at.mix("black_concrete", 50, "sea_lantern", 1, "pearlescent_froglight", 0.5, "amethyst_block", 0.5));
                    }
                }
            }
        }
        // 浮かぶ記憶のかけら。人の頭より上にある
        shard(at, -14, 8, -12, "smooth_quartz", "quartz_pillar[axis=y]", "red_wool");
        shard(at, 15, 9, -10, "cobblestone", "dark_oak_log[axis=y]", "bricks");
        shard(at, -15, 7, 12, "bamboo_planks", "bookshelf", "dark_oak_planks");
        shard(at, 13, 8, 15, "moss_block", "cherry_log[axis=y]", "cherry_leaves[persistent=true]");
        shard(at, 0, 11, 20, "polished_andesite", "stone_bricks", "gold_block");
        shard(at, 1, 10, -21, "end_stone", "purpur_pillar[axis=y]", "amethyst_block");
        for (int i = 0; i < 46; i++) {
            double angle = at.random.nextDouble() * 2 * Math.PI;
            double r = 9 + at.random.nextDouble() * 19;
            at.set((int) Math.round(Math.cos(angle) * r), 6 + at.random.nextInt(9), (int) Math.round(Math.sin(angle) * r),
                    at.mix("obsidian", 4, "crying_obsidian", 3, "amethyst_block", 2, "smooth_quartz", 1, "bookshelf", 1, "red_wool", 1));
        }
        // 縁に突き立つ、黒い石の柱
        for (int i = 0; i < 22; i++) {
            double angle = 2 * Math.PI * i / 22 + at.random.nextDouble() * 0.2;
            double r = 24.5 + at.random.nextDouble() * 4;
            int x = (int) Math.round(Math.cos(angle) * r);
            int z = (int) Math.round(Math.sin(angle) * r);
            int top = 3 + at.random.nextInt(8);
            at.box(x, 1, z, x, top, z, "obsidian");
            at.box(x + 1, 1, z, x + 1, top / 2, z, "crying_obsidian");
            at.box(x, 1, z + 1, x, top * 2 / 3, z + 1, "blackstone");
        }
    }

    /** 割れて浮かぶ、ほかの場所のかけら。 */
    private static void shard(Canvas at, int x, int y, int z, String ground, String post, String top) {
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                double r = Math.hypot(dx, dz) + at.random.nextDouble() * 1.2;
                for (int dy = 0; dy >= -3; dy--) {
                    if (r < 4.2 + dy * 1.25) {
                        at.set(x + dx, y + dy, z + dz, dy == 0 ? ground : at.mix("obsidian", 2, "blackstone", 2, "crying_obsidian", 1));
                    }
                }
            }
        }
        for (int[] spot : new int[][] {{-2, 0, 4}, {1, -2, 3}, {1, 2, 2}}) {
            at.box(x + spot[0], y + 1, z + spot[1], x + spot[0], y + spot[2], z + spot[1], post);
            at.set(x + spot[0], y + spot[2] + 1, z + spot[1], top);
        }
        at.box(x - 2, y + 5, z, x + 1, y + 5, z, top);
    }
}
