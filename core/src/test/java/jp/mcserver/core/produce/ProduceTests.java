package jp.mcserver.core.produce;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.BiConsumer;
import jp.mcserver.core.produce.PriceRule.Mark;
import jp.mcserver.core.produce.PriceRule.Tally;

/** 作物買取所（§14.5）。 */
public final class ProduceTests {

    private ProduceTests() {}

    public static void run(BiConsumer<String, Boolean> check) {
        crops(check);
        rule(check);
        longRun(check);
        forecast(check);
        sale(check);
        clock(check);
    }

    private static void crops(BiConsumer<String, Boolean> check) {
        check.accept("作物は9種", Crop.values().length == 9);
        check.accept("上位の作物は1.2倍", Crop.CARROT.basePrice() == 1.2 && Crop.BEETROOT.basePrice() == 1.2
                && Crop.MELON.basePrice() == 1.2 && Crop.PUMPKIN.basePrice() == 1.2);
        check.accept("残る作物は1倍", Crop.APPLE.basePrice() == 1 && Crop.POTATO.basePrice() == 1 && Crop.WHEAT.basePrice() == 1
                && Crop.SWEET_BERRIES.basePrice() == 1 && Crop.GLOW_BERRIES.basePrice() == 1);
        check.accept("スイカの薄切り9つで1個", Crop.MELON.units(Crop.of("MELON_SLICE").pieces() * 9L) == 1
                && Crop.MELON.units(Crop.of("MELON").pieces()) == 1);
        check.accept("干し草の俵は小麦9個", Crop.of("HAY_BLOCK").equals(new Crop.Share(Crop.WHEAT, 9)));
        boolean none = true;
        for (String item : List.of("POISONOUS_POTATO", "CARVED_PUMPKIN", "BROWN_MUSHROOM", "RED_MUSHROOM", "JACK_O_LANTERN",
                "GOLDEN_APPLE", "ENCHANTED_GOLDEN_APPLE", "GOLDEN_CARROT", "GLISTERING_MELON_SLICE", "COCOA_BEANS",
                "CHORUS_FRUIT", "POPPED_CHORUS_FRUIT", "KELP", "DRIED_KELP", "BAKED_POTATO", "BREAD", "WHEAT_SEEDS")) {
            none &= Crop.of(item) == null;
        }
        check.accept("例外の品と、焼いたものは対象外", none);
    }

    private static List<Mark> flat(int count) {
        return new ArrayList<>(Collections.nCopies(count, new Mark(1, 0)));
    }

    private static double after(Tally tally) {
        return PriceRule.next(1, flat(1), List.of(tally), 1).price();
    }

    private static boolean near(double a, double b) {
        return Math.abs(a - b) < 1e-9;
    }

    private static void rule(BiConsumer<String, Boolean> check) {
        check.accept("貯蔵が収穫の3.0倍ちょうどで下がる", near(after(new Tally(100, 300, 50)), 1 / 1.1));
        check.accept("貯蔵が3倍に届かなければ動かない", near(after(new Tally(100, 299, 50)), 1));
        check.accept("貯蔵が1.4倍ちょうどなら動かない", near(after(new Tally(100, 140, 50)), 1));
        check.accept("貯蔵が1.4倍を下回れば上がる", near(after(new Tally(100, 139, 50)), 1.1));
        check.accept("販売が少なければ上がる", near(after(new Tally(100, 200, 10)), 1.1));
        check.accept("品薄で販売も少なければ2段上がる", near(after(new Tally(100, 100, 10)), 1.21));
        check.accept("余っていれば、販売が少なくても下がる", near(after(new Tally(100, 500, 0)), 1 / 1.1));
        check.accept("収穫も貯蔵もなければ動かない", near(after(Tally.NONE), 1));
        check.accept("収穫がなく貯蔵だけなら下がる", near(after(new Tally(0, 5, 0)), 1 / 1.1));

        List<Tally> steady = new ArrayList<>(Collections.nCopies(10, new Tally(100, 200, 50)));
        check.accept("10サイクル目に販売の比率が落ち着いていれば下がる",
                near(PriceRule.next(1, flat(10), steady, 10).price(), 1 / 1.1));
        check.accept("10サイクルごとの判定なので、途中では下がらない",
                near(PriceRule.next(1, flat(10), steady, 11).price(), 1));
        List<Tally> rough = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            rough.add(new Tally(100, 200, i % 2 == 0 ? 30 : 90));
        }
        check.accept("比率がばらついていれば下がらない", near(PriceRule.next(1, flat(10), rough, 10).price(), 1));

        List<Mark> up = new ArrayList<>(List.of(new Mark(1, 0), new Mark(1.1, 1), new Mark(1.21, 1), new Mark(1.331, 1)));
        check.accept("3連続で上がれば、品薄でも次は必ず下がる",
                near(PriceRule.next(1, up, List.of(new Tally(100, 100, 0)), 4).price(), 1.21));
        List<Mark> down = new ArrayList<>(List.of(new Mark(1, 0), new Mark(0.9, -1), new Mark(0.8, -1), new Mark(0.7, -1)));
        check.accept("3連続で下がれば、余っていても次は必ず上がる",
                near(PriceRule.next(1, down, List.of(new Tally(100, 900, 0)), 4).price(), 0.77));

        List<Mark> path = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            path.add(new Mark(1 + i * 0.005, 1));
        }
        check.accept("50サイクル目は、直近50の中央値",
                near(PriceRule.next(1, path.subList(0, 50), List.of(Tally.NONE), 50).price(), 1 + 24.5 * 0.005));
        check.accept("100サイクル目は、直近100の中央値",
                near(PriceRule.next(1, path, List.of(Tally.NONE), 100).price(), 1 + 49.5 * 0.005));
    }

    private static void longRun(BiConsumer<String, Boolean> check) {
        Random random = new Random(5);
        boolean band = true;
        boolean wall = true;
        boolean turn = true;
        boolean stuck = false;
        for (int world = 0; world < 300; world++) {
            List<Mark> marks = flat(1);
            List<Tally> tallies = new ArrayList<>();
            double glut = random.nextDouble() * 6;
            double eager = random.nextDouble();
            for (int cycle = 1; cycle <= 400; cycle++) {
                double harvest = random.nextInt(8) == 0 ? 0 : 50 + random.nextInt(100);
                tallies.add(new Tally(harvest, 100 * glut * random.nextDouble(), harvest * eager * random.nextDouble()));
                int run = PriceRule.streak(marks);
                double before = marks.get(marks.size() - 1).price();
                Mark next = PriceRule.next(1, marks, tallies, cycle);
                marks.add(next);
                if (cycle % 50 != 0) {
                    turn &= run < 3 || next.price() < before;
                    turn &= run > -3 || next.price() > before;
                }
                wall &= next.price() >= 1 / 2.1 - 1e-9 && next.price() <= 2.1 + 1e-9;
                List<Double> recent = PriceRule.tail(marks, 20).stream().map(Mark::price).toList();
                band &= Collections.max(recent) <= Collections.min(recent) * 2.1 + 1e-9;
            }
        }
        for (Tally always : List.of(new Tally(100, 1000, 20), new Tally(100, 110, 5))) {
            List<Mark> marks = flat(1);
            List<Tally> tallies = new ArrayList<>();
            int same = 0;
            for (int cycle = 1; cycle <= 400; cycle++) {
                tallies.add(always);
                marks.add(PriceRule.next(1, marks, tallies, cycle));
                same = near(marks.get(cycle).price(), marks.get(cycle - 1).price()) ? same + 1 : 0;
                stuck |= same > 4;
            }
        }
        check.accept("12万サイクルで、直近20の最高値は最安値の2.1倍まで", band);
        check.accept("12万サイクルで、初期値の1/2.1〜2.1倍に収まる", wall);
        check.accept("12万サイクルで、3連続の次は必ず向きが変わる", turn);
        check.accept("偏った需給が続いても、値段が止まり続けない", !stuck);
    }

    private static void forecast(BiConsumer<String, Boolean> check) {
        Map<Crop, Forecast.Book> books = new EnumMap<>(Crop.class);
        for (Crop crop : Crop.values()) {
            double base = crop.basePrice();
            List<Mark> marks = new ArrayList<>(List.of(new Mark(base, 0), new Mark(base, 0), new Mark(base, 0)));
            List<Tally> tallies = List.of(new Tally(100, 200, 50), new Tally(100, 200, 50));
            switch (crop) {
                case CARROT -> tallies = List.of(new Tally(100, 130, 10), new Tally(100, 120, 10));
                case WHEAT -> tallies = List.of(new Tally(100, 200, 50), new Tally(100, 160, 50));
                case APPLE -> tallies = List.of(new Tally(100, 130, 50), new Tally(100, 125, 50));
                case MELON -> tallies = List.of(new Tally(100, 150, 50), new Tally(100, 137, 50));
                case PUMPKIN -> marks.set(2, new Mark(base / 1.21, -1));
                case POTATO -> marks.set(2, new Mark(base / 1.1, -1));
                default -> { }
            }
            books.put(crop, new Forecast.Book(marks, tallies));
        }
        List<Crop> up = Forecast.rising(books, 2).stream().map(Forecast.Entry::crop).toList();
        check.accept("値上がりの予測は、見込みの大きい順に3つ（" + up + "）", up.equals(List.of(Crop.CARROT, Crop.APPLE, Crop.WHEAT)));
        List<Forecast.Entry> down = Forecast.falling(books);
        check.accept("値下がりは、実際に下がった作物だけを幅の順に", down.size() == 2 && down.get(0).crop() == Crop.PUMPKIN
                && down.get(0).percent() == -17 && down.get(1).percent() == -9);
        books.replaceAll((crop, book) -> new Forecast.Book(book.marks().subList(0, 2), book.tallies().subList(0, 1)));
        check.accept("2サイクル分が揃うまでは何も出さない", Forecast.rising(books, 1).isEmpty() && Forecast.falling(books).isEmpty());
    }

    private static void sale(BiConsumer<String, Boolean> check) {
        check.accept("小麦100個を1.0で100", Sale.plan(Crop.WHEAT, 100, 0, 9999, 1, 30000).equals(new Sale(100, 0, 100, 100)));
        check.accept("俵は9個ずつ、ばらを先に", Sale.plan(Crop.WHEAT, 5, 10, 64, 1, 30000).equals(new Sale(5, 6, 59, 59)));
        check.accept("薄切りの端数は売れない", Sale.plan(Crop.MELON, 25, 1, 9999, 1.2, 30000).equals(new Sale(18, 1, 3, 3)));
        check.accept("1 exp に満たなければ受け付けない", Sale.plan(Crop.WHEAT, 1, 0, 64, 0.5, 30000).empty());
        check.accept("上限を超える分は引き取らない", Sale.plan(Crop.WHEAT, 2000, 0, 9999, 1.1, 1000).equals(new Sale(909, 0, 909, 999)));
        check.accept("上限に届いていれば売れない", Sale.plan(Crop.WHEAT, 2000, 0, 9999, 1.1, 0).empty());
        Random random = new Random(3);
        boolean sound = true;
        for (int i = 0; i < 20000; i++) {
            Crop crop = Crop.values()[random.nextInt(9)];
            int loose = random.nextInt(2000);
            int packed = crop == Crop.WHEAT || crop == Crop.MELON ? random.nextInt(300) : 0;
            int limit = random.nextBoolean() ? 64 : 9999;
            int room = random.nextInt(3000);
            double price = 0.47 + random.nextDouble() * 2.1;
            Sale sale = Sale.plan(crop, loose, packed, limit, price, room);
            sound &= sale.loose() <= loose && sale.packed() <= packed && sale.units() <= limit && sale.exp() <= room
                    && sale.exp() <= sale.units() * price + 1e-6 && sale.exp() > sale.units() * price - 1 - 1e-6;
        }
        check.accept("2万通りで、手持ち・個数・上限を超えず、払いすぎも取りすぎもない", sound);
    }

    private static void clock(BiConsumer<String, Boolean> check) {
        ZoneId zone = ZoneId.of("Asia/Tokyo");
        ZonedDateTime five = ZonedDateTime.of(2027, 1, 1, 5, 0, 0, 0, zone);
        check.accept("定刻なら、ちょうど12時間後", CycleClock.next(five).equals(five.plusHours(12))
                && CycleClock.next(five.plusHours(12)).equals(five.plusHours(24)));
        check.accept("締めの直前に遅れて集計したら、次の次まで待つ", CycleClock.next(five.plusHours(11)).equals(five.plusHours(24)));
        check.accept("日付は05:00に変わる", CycleClock.day(five.minusSeconds(1)).equals(five.toLocalDate().minusDays(1))
                && CycleClock.day(five).equals(five.toLocalDate()));
    }
}
