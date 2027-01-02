package jp.mcserver.core.produce;

/**
 * 作物買取所が扱う作物（§14.5）。
 *
 * <p>数量は「最小の品」で数え、{@link #parts} で割って1個に直す。スイカは薄切り9つで1個、
 * 干し草の俵は小麦9個と数える。
 */
public enum Crop {
    BEETROOT("ビートルート", true, 1),
    CARROT("ニンジン", true, 1),
    MELON("スイカ", true, 9),
    PUMPKIN("カボチャ", true, 1),
    APPLE("リンゴ", false, 1),
    POTATO("ジャガイモ", false, 1),
    WHEAT("小麦", false, 1),
    SWEET_BERRIES("スイートベリー", false, 1),
    GLOW_BERRIES("グロウベリー", false, 1);

    /** 初期の買取価格（1個あたりの exp）。上位の作物は 1.2 倍。 */
    public static final double BASE = 1.0;
    public static final double UPPER = 1.2;

    private final String title;
    private final boolean upper;
    private final int parts;

    Crop(String title, boolean upper, int parts) {
        this.title = title;
        this.upper = upper;
        this.parts = parts;
    }

    public String title() {
        return title;
    }

    public double basePrice() {
        return upper ? BASE * UPPER : BASE;
    }

    /** 1個と数えるのに要る最小の品の数。 */
    public int parts() {
        return parts;
    }

    public double units(long pieces) {
        return (double) pieces / parts;
    }

    /**
     * 品目1つが、どの作物の最小の品いくつにあたるか。対象外なら {@code null}。
     *
     * @param item 品目の名前（大文字。Bukkit の {@code Material} と同じ）
     */
    public static Share of(String item) {
        return switch (item) {
            case "BEETROOT" -> new Share(BEETROOT, 1);
            case "CARROT" -> new Share(CARROT, 1);
            case "MELON_SLICE" -> new Share(MELON, 1);
            case "MELON" -> new Share(MELON, 9);
            case "PUMPKIN" -> new Share(PUMPKIN, 1);
            case "APPLE" -> new Share(APPLE, 1);
            case "POTATO" -> new Share(POTATO, 1);
            case "WHEAT" -> new Share(WHEAT, 1);
            case "HAY_BLOCK" -> new Share(WHEAT, 9);
            case "SWEET_BERRIES" -> new Share(SWEET_BERRIES, 1);
            case "GLOW_BERRIES" -> new Share(GLOW_BERRIES, 1);
            default -> null;
        };
    }

    public record Share(Crop crop, int pieces) {}
}
