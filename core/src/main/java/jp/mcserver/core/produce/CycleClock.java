package jp.mcserver.core.produce;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZonedDateTime;

/**
 * 集計の時刻（§14.5）。毎日 05:00 と 17:00 に締める。
 *
 * <p>05:00 は次元の再生成や利払い（§1.1・§7）と同じ、サーバーの1日の変わり目である。
 */
public final class CycleClock {

    private CycleClock() {}

    public static final int HOURS = 12;
    private static final int TURN = 5;

    /**
     * 次の締め。停止していて集計が遅れたときは、短すぎるサイクルを作らないよう、
     * 半サイクル以上先の時刻を選ぶ。
     */
    public static ZonedDateTime next(ZonedDateTime after) {
        ZonedDateTime at = after.toLocalDate().atTime(LocalTime.of(TURN, 0)).atZone(after.getZone());
        while (Duration.between(after, at).toHours() < HOURS / 2) {
            at = at.plusHours(HOURS);
        }
        return at;
    }

    /** 日次上限を数える日。05:00 に変わる。 */
    public static LocalDate day(ZonedDateTime now) {
        return now.minusHours(TURN).toLocalDate();
    }
}
