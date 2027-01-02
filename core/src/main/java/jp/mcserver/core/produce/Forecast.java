package jp.mcserver.core.produce;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import jp.mcserver.core.produce.PriceRule.Mark;
import jp.mcserver.core.produce.PriceRule.Tally;

/**
 * Hub の看板に出す、値動きの告知（§14.5）。
 *
 * <p>どちらも直近2サイクルの動きから作る。理由は表に出さない。
 */
public final class Forecast {

    private Forecast() {}

    public static final int TOP = 3;
    public static final int LOOK_BACK = 2;

    /** 作物1種の記録。 */
    public record Book(List<Mark> marks, List<Tally> tallies) {}

    /**
     * @param change 値動きの割合。+0.10 なら 10% の値上がり
     */
    public record Entry(Crop crop, double change) {
        public int percent() {
            return (int) Math.round(change * 100);
        }
    }

    /** 次のサイクルで値上がりしそうな作物。見込みの上げ幅が大きい順。 */
    public static List<Entry> rising(Map<Crop, Book> books, int cycle) {
        List<Entry> found = new ArrayList<>();
        Map<Crop, Double> scarcity = new EnumMap<>(Crop.class);
        books.forEach((crop, book) -> {
            if (book.tallies().size() < LOOK_BACK) {
                return;
            }
            Tally next = extend(book.tallies());
            List<Tally> ahead = new ArrayList<>(book.tallies());
            ahead.add(next);
            double now = last(book.marks()).price();
            double then = PriceRule.next(crop.basePrice(), book.marks(), ahead, cycle + 1).price();
            scarcity.put(crop, next.harvest() > 0 ? next.stock() / next.harvest() : Double.MAX_VALUE);
            add(found, crop, then / now - 1, 1);
        });
        found.sort(Comparator.comparingDouble(Entry::change).reversed()
                .thenComparing(entry -> scarcity.get(entry.crop())));
        return List.copyOf(PriceRule.tail(found.reversed(), TOP).reversed());
    }

    /** 直近2サイクルの値下げ幅が大きい作物。 */
    public static List<Entry> falling(Map<Crop, Book> books) {
        List<Entry> found = new ArrayList<>();
        books.forEach((crop, book) -> {
            List<Mark> marks = book.marks();
            if (marks.size() > LOOK_BACK) {
                add(found, crop, last(marks).price() / marks.get(marks.size() - 1 - LOOK_BACK).price() - 1, -1);
            }
        });
        found.sort(Comparator.comparingDouble(Entry::change));
        return List.copyOf(found.subList(0, Math.min(TOP, found.size())));
    }

    private static void add(List<Entry> found, Crop crop, double change, int way) {
        if (change * way > 0.001) {
            found.add(new Entry(crop, change));
        }
    }

    /** 直近2サイクルの増減が、そのまま続いたとしたときの次の集計。 */
    static Tally extend(List<Tally> tallies) {
        Tally now = last(tallies);
        Tally before = tallies.get(tallies.size() - 2);
        return new Tally(ahead(before.harvest(), now.harvest()), ahead(before.stock(), now.stock()),
                ahead(before.sold(), now.sold()));
    }

    private static double ahead(double before, double now) {
        return Math.max(0, now + (now - before));
    }

    private static <T> T last(List<T> list) {
        return list.get(list.size() - 1);
    }
}
