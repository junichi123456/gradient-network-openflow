package jp.mcserver.core.produce;

/**
 * 1回の売却で、何をいくつ引き取り、いくら払うか（§14.5）。
 *
 * @param loose 引き取る単品の数（スイカは薄切り）
 * @param packed 引き取るまとまりの数（スイカの丸ごと、干し草の俵）
 * @param units 作物としての個数
 * @param exp 支払う額
 */
public record Sale(int loose, int packed, int units, int exp) {

    /** 買取で得られる exp の1日の上限。§2 の日次上限と同じ。 */
    public static final int DAILY_CAP = 30_000;

    /**
     * @param loose 手持ちの単品の数
     * @param packed 手持ちのまとまりの数
     * @param limit 売る個数の上限
     * @param room 今日まだ受け取れる exp
     */
    public static Sale plan(Crop crop, int loose, int packed, int limit, double price, int room) {
        // 1 exp 未満は切り捨てるので、上限ちょうどまで売れる
        int max = (int) Math.min(limit, Math.floor((room + 1) / price - 1e-9));
        int useLoose;
        int usePacked;
        if (crop.parts() > 1) {
            usePacked = Math.min(packed, Math.max(0, max));
            useLoose = Math.min(loose / crop.parts(), Math.max(0, max) - usePacked) * crop.parts();
        } else {
            useLoose = Math.min(loose, Math.max(0, max));
            usePacked = Math.min(packed, (Math.max(0, max) - useLoose) / 9);
        }
        int units = crop.parts() > 1 ? usePacked + useLoose / crop.parts() : useLoose + usePacked * 9;
        int exp = (int) Math.floor(units * price + 1e-9);
        // 1 exp に満たない売却は、ただで取り上げることになるので受け付けない
        return exp < 1 ? new Sale(0, 0, 0, 0) : new Sale(useLoose, usePacked, units, Math.min(exp, room));
    }

    public boolean empty() {
        return units == 0;
    }
}
