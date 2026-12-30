package jp.mcserver.core.raid;

/**
 * 綻びの織女の7つの技（`raid_species.md` §5「技の一覧」）。
 *
 * <p>糸を<b>張る</b>4つ、張った糸を星か月に<b>走らせる</b>2つ、攻撃を<b>誘う</b>1つに分かれる。
 */
public enum Eminence {

    SUNLIGHT("サンライトエミナンス", Role.LAY, 20, 14),
    TWILIGHT("トワイライトエミナンス", Role.LAY, 16, 14),
    NIGHTLIGHT("ナイトライトエミナンス", Role.LAY, 16, 14),
    DAYLIGHT("デイライトエミナンス", Role.LAY, 20, 14),
    STARLIGHT("スターライトエミナンス", Role.RUN, 24, 12),
    MOONLIGHT("ムーンライトエミナンス", Role.RUN, 30, 12),
    SPOTLIGHT("スポットライトエミナンス", Role.LURE, 8, 28);

    /** 技の役。 */
    public enum Role {
        LAY, RUN, LURE
    }

    /** スポットライトで、体を糸で覆っている長さ（tick）。 */
    public static final int COVER_TICKS = 16;

    private final String title;
    private final Role role;
    private final int release;
    private final int recover;

    Eminence(String title, Role role, int release, int recover) {
        this.title = title;
        this.role = role;
        this.release = release;
        this.recover = recover;
    }

    public String title() {
        return title;
    }

    public Role role() {
        return role;
    }

    /** 構え始めてから、糸が張られる・走り出す・覆い始めるまで（tick）。 */
    public int release() {
        return release;
    }

    /** 身振りの全体の長さ（tick）。 */
    public int length() {
        return release + recover;
    }

    /** 1回に張る糸、または走らせる星・月の数。 */
    public int count(int form) {
        return switch (this) {
            // 3秒ごとに張り足されるので、第三形態でも本数は増やさない
            case SUNLIGHT, DAYLIGHT -> form == 0 ? 5 : 7;
            case TWILIGHT, NIGHTLIGHT -> 2;
            case STARLIGHT -> 2 + form;
            case MOONLIGHT -> form == 2 ? 2 : 1;
            case SPOTLIGHT -> 0;
        };
    }

    /** スポットライトの、覆っているあいだか。 */
    public static boolean covering(int tick) {
        return tick >= SPOTLIGHT.release && tick < SPOTLIGHT.release + COVER_TICKS;
    }
}
