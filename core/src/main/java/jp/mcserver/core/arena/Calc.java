package jp.mcserver.core.arena;

import java.util.List;
import java.util.function.Predicate;

/** 対戦の計算で使う小さな関数。 */
final class Calc {
    static final double DEG = Math.PI / 180;

    private Calc() {}

    static double clamp(double v, double a, double b) {
        return Math.max(a, Math.min(b, v));
    }

    static int sgn(double v) {
        return v < 0 ? -1 : 1;
    }

    static int sign(double v) {
        return v < 0 ? -1 : v > 0 ? 1 : 0;
    }

    /** 元のゲームと同じ丸めになる計算順。 */
    static double hypot(double x, double y) {
        x = Math.abs(x);
        y = Math.abs(y);
        double m = Math.max(x, y);
        if (m == 0) return 0;
        double a = x / m, b = y / m;
        return Math.sqrt(a * a + b * b) * m;
    }

    static boolean any(boolean[] k) {
        for (boolean b : k) if (b) return true;
        return false;
    }

    static <T> int count(List<T> list, Predicate<T> p) {
        int n = 0;
        for (T t : list) if (p.test(t)) n++;
        return n;
    }
}
