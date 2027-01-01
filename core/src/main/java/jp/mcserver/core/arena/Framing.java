package jp.mcserver.core.arena;

/**
 * カメラの枠取り。2人がいつも入るように寄り引きする。計算は元のゲームと同じで、
 * 視野の広さだけ、見る人のマイクラの設定に合わせて距離へ直す。
 */
public final class Framing {

    /** 元のゲームの縦の視野（度）。 */
    private static final double ORIGINAL_FOV = 34;
    private static final double TAN = Math.tan(Math.toRadians(ORIGINAL_FOV / 2));

    /** カメラの位置。原点は本舞台の中央、z は手前。 */
    public double x;
    public double y = 4.5;
    public double distance = 27;
    /** 見ている点の高さ。 */
    public double lookY = 2.5;

    /** 1コマ進める。focus があれば、そこへ寄る（決着の一撃）。 */
    public void step(Duel duel, double[] focus) {
        double x0 = 99;
        double x1 = -99;
        double y0 = 99;
        double y1 = -99;
        int live = 0;
        for (Fighter f : duel.f) {
            live += f.state != State.DEAD ? 1 : 0;
        }
        for (Fighter f : duel.f) {
            if (live == 0 || f.state != State.DEAD) {
                double fx = Calc.clamp(f.x, -19.5, 19.5);
                double fy = Calc.clamp(f.y + (f.state == State.FLOAT ? 2.4 : 1.1), -7.5, 15);
                x0 = Math.min(x0, fx);
                x1 = Math.max(x1, fx);
                y0 = Math.min(y0, fy);
                y1 = Math.max(y1, fy);
            }
        }
        if (live == 1) {
            x0 = Math.min(x0, 0);
            x1 = Math.max(x1, 0);
            y0 = Math.min(y0, 2);
            y1 = Math.max(y1, 2);
        }
        x0 -= 3.4;
        x1 += 3.4;
        y0 -= 2.9;
        y1 += 2.5;
        double cx = (x0 + x1) / 2;
        double cy = (y0 + y1) / 2;
        double d = Calc.clamp(Math.max((y1 - y0) / 2 / TAN, (x1 - x0) / 2 / TAN / (16.0 / 9)),
                13.5, 40);
        double k = .09;
        if (focus != null) {
            cx = focus[0];
            cy = focus[1];
            d = 9;
            k = .2;
        }
        x += (cx - x) * k;
        lookY += (cy - lookY) * k;
        distance += (d - distance) * k;
        y = lookY + .5 + distance * .045;
    }

    /** その視野の人にとっての、舞台までの距離。 */
    public double distanceFor(double fov, double scale) {
        return distance * TAN / Math.tan(Math.toRadians(fov / 2)) * scale;
    }
}
