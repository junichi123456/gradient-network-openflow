package jp.mcserver.core.arena;

/**
 * 追憶の近衛の技。武器ごとに、ひとそろいの技を持つ。
 *
 * <p>武器の性格はレイドと同じに分ける。双直剣は両手が追い合う速さ、双曲刀は回転と宙返り、
 * 戦斧は片手で振り回す斜めの斬り、大剣は突きと踏み込みの間合い、大槌は足を止めた重さ。
 *
 * <p>横必殺技は、その武器の連撃である。もう一度押すたびに次の一撃へつながり（chain）、
 * 最後の一撃（last）を出し切ると武器が次へ進む。空中の通常攻撃と空中の前攻撃は、真下へ叩き落とす（-90度）。
 */
final class AttendantMoves extends MoveSyntax {

    private AttendantMoves() {
    }

    static Move[] of(FighterType.Arm arm) {
        return switch (arm) {
            case TWIN -> twin();
            case SABER -> saber();
            case AXE -> axe();
            case GREAT -> great();
            case MAUL -> maul();
        };
    }

    /** 武器を頭上へ掲げ、刃で次元を裂く姿。持ち替えの前後で同じ形になるよう、成分をすべて書く。 */
    private static final String RAISED = "hx=0 hy=1 lean=-6 tw=14 hd=-6 gx=.26 gy=1.9 gz=.34 wa=88 wz=0 lx=.2 ly=1.8"
            + " lz=-.4 wb=88 wy=0 two=0 rx=-.3 ry=0 kx=.3 ky=0 spin=0 roll=0";

    /** 持ち替えは、どの武器でも同じ。 */
    private static Move swap() {
        // 掲げた刃が次元の向こうへ消え、次の武器が手に落ちてくる
        return M("dspecial", "武器変換", 22, "special=1 swap=9",
            new Key[] { K(8, RAISED, "out"), K(11, ""), K(22, "B") });
    }

    /** 両手に1本ずつ持つ武器の上必殺技。足もとの次元を裂いて消え、倒した向きへ抜けて、出口で斬り払う。 */
    private static Move warp() {
        return M("uspecial", "次元送り", 48, "special=1 up=1 inv=9,18 blink=9,18,dir,.41",
            new Key[] { K(8, "hy=.8 lean=14 tw=30 gx=.3 gy=1.9 gz=.3 wa=90 wz=0 lx=.2 ly=1.9 lz=-.3 wb=90 wy=0"), K(18, ""),
              K(26, "hy=1.12 lean=4 tw=-10 roll=360 gx=.7 gy=1.5 gz=.3 wa=20 wz=0 ry=.4 ky=.5 lx=.7 ly=1.5 lz=-.3 wb=20 wy=0", "out"),
              K(48, "gx=.2 gy=1.4 wa=-20 wb=-20") },
            C(5, 8, 0, 1.3, 1.1, 5, 78, 44, 40, "both=1"),
            W(19, 26, 7.5, 76, 42, 60, "s=0 r=.34 both=1 g=1 big=1 hand=2"));
    }

    /**
     * 両手で1本を持つ武器の上必殺技。武器を振り上げながら跳び、正面と真上に当てる。
     * 倒した向きへ、真上から45度まで傾けられる。
     */
    private static Move upper(String name, double speed, double harm, double grow) {
        return M("uspecial", name, 50, "special=1 up=1 aim=8,16,25," + speed + ",8,45",
            new Key[] { K(7, "two=1 hy=.62 lean=34 tw=62 hx=-.14 rx=-.5 kx=.5 gx=.1 gy=.66 gz=.5 wa=-34 wz=40"),
              K(11, "hy=1 lean=4 tw=-6 hx=.14 gx=.8 gy=1.3 gz=.16 wa=24 wz=0 kx=.5 ky=.5", "out"),
              K(16, "hy=1.12 lean=-16 tw=-24 gx=.14 gy=2.06 gz=.06 wa=94 wz=-6 rx=-.16 ry=.1 kx=.3 ky=.7", "out"), K(28, ""),
              K(50, "lean=6 tw=0 gx=.3 gy=1.5 wa=30 ry=.3 ky=.4") },
            C(8, 13, .95, 1.1, .85, harm, 74, 46, grow, "big=1"), C(10, 24, .2, 2.5, .95, harm, 88, 46, grow, "big=1"));
    }

    /**
     * 両手で1本を持つ武器の通常必殺技。押しているあいだ溜め、離すと振る。最大まで溜めても待てる。
     * 近すぎると柄が当たり、3分の1のダメージで真上へ浮く。
     *
     * @param haft 柄が当たる距離
     */
    private static Move hoard(String name, int dur, String trait, Key[] keys, int from, int to, double haft,
                              double harm, double ang, double base, double grow) {
        return M("nspecial", name, dur, "special=1 chargeF=15 chargeMax=50 keep=1 " + trait, keys,
            B(from, to, -.5, haft, -.2, 2.3, harm / 3, 90, 52, 40), W(from, to, harm, ang, base, grow, "s=.35 r=.3 big=1"));
    }

    // ------------------------------------------------------------ 双直剣

    /** 両の剣を右後ろへ引き絞る。 */
    private static final String LOW = "hy=.8 lean=22 tw=86 hx=-.12 hd=-12 rx=-.68 kx=.46 gx=-.3 gy=1.22 gz=.78 wa=30 wz=122"
            + " lx=.46 ly=1.2 lz=.02 wb=6 wy=-34";
    private static final String RISE_A = "tw=-6 hx=.2 hy=.86 lean=20 kx=.78 gx=.82 gy=1.16 gz=.18 wa=6 wz=6 lx=.34 ly=.92 lz=.1 wb=-20 wy=-76";
    private static final String RISE_B = "tw=-72 hy=1.06 lean=-4 hx=.28 gx=.1 gy=1.86 gz=-.3 wa=62 wz=-116 lx=.44 ly=1.82 lz=-.56 wb=52 wy=66";
    /** 左上で溜める。 */
    private static final String HIGH = "hy=.94 lean=-10 tw=-88 hx=-.06 hd=-4 rx=.34 kx=-.44 lx=-.1 ly=1.84 lz=-.58 wb=44 wy=138"
            + " gx=.24 gy=1.42 gz=-.34 wa=24 wz=-128";
    private static final String FALL_A = "tw=10 hx=.22 hy=.86 lean=20 rx=.74 lx=.84 ly=1.12 lz=-.06 wb=-2 wy=0 gx=.5 gy=1.34 gz=-.12 wa=12 wz=-62";
    private static final String FALL_B = "tw=84 hx=.26 hy=.76 lean=28 lx=.18 ly=.86 lz=.34 wb=-16 wy=-116 gx=.28 gy=.96 gz=.84 wa=-14 wz=104";
    /** 両腕を翼のように広げる。 */
    private static final String WINGS = "gx=.16 gy=1.34 gz=.92 wa=0 wz=84 lx=.16 ly=1.3 lz=-.92 wb=0 wy=96 tw=0";
    /** 乱舞。両手が半周ずれて追い合う。 */
    private static final String[] WEAVE = {
        "gx=.02 gy=1.8 gz=.62 wa=64 wz=64 lx=.48 ly=.92 lz=.36 wb=-22 wy=-78 tw=42 hy=.8 lean=20",
        "gx=.84 gy=1.24 gz=.1 wa=0 wz=0 lx=.78 ly=1.46 lz=-.14 wb=30 wy=-4 tw=4 hy=.87 lean=26",
        "gx=.48 gy=.92 gz=-.36 wa=-22 wz=-78 lx=.02 ly=1.8 lz=-.62 wb=64 wy=64 tw=-42 hy=.8 lean=20",
        "gx=.78 gy=1.46 gz=.14 wa=30 wz=-4 lx=.84 ly=1.24 lz=-.1 wb=0 wy=0 tw=-4 hy=.87 lean=26"};
    /** 頭の後ろで交差させて振りかぶる。 */
    private static final String CROSSED = "gx=-.1 gy=1.94 gz=.3 wa=146 wz=-14 lx=-.1 ly=1.94 lz=-.3 wb=146 wy=-14 tw=0";
    private static final String CROSS_CUT = "gx=.84 gy=1 gz=-.04 wa=-26 wz=-24 lx=.84 ly=1 lz=.04 wb=-26 wy=-24 tw=0";

    private static Move[] twin() {
        return new Move[] {
          M("jab", "右の一閃", 16, "next=jab2 from=7",
            new Key[] { K(2, "tw=50 gx=-.05 gy=1.6 gz=.6 wa=110 wz=30 hx=-.04"), K(6, "tw=-14 gx=.82 gy=1.1 gz=.12 wa=-25 wz=-6 hx=.14 lean=16 kx=.5", "out"), K(8, ""), K(16, "B") },
            W(3, 6, 2.4, 65, 12, 14, "r=.2")),
          M("jab2", "左の一閃", 17, "next=jab3 from=7",
            new Key[] { K(2, "tw=-30 lx=.1 ly=1.6 lz=-.6 wb=100 wy=20 hx=.06"), K(6, "tw=34 lx=.84 ly=1.12 lz=-.08 wb=-20 wy=-4 hx=.18 lean=16 kx=.5", "out"), K(8, ""), K(17, "B") },
            W(3, 6, 2.4, 65, 12, 14, "hand=1 r=.2")),
          M("jab3", "交差斬り", 31, "",
            new Key[] { K(5, CROSSED + " lean=-10 hx=-.06"), K(9, CROSS_CUT + " lean=26 hx=.28 kx=.8 hy=.86", "out"), K(14, ""), K(31, "B") },
            W(7, 10, 6, 42, 42, 85, "hand=2 r=.24")),
          M("ftilt", "双突き", 27, "",
            new Key[] { K(6, "hy=.84 lean=12 tw=0 hx=-.18 rx=-.56 kx=.46 gx=-.3 gy=1.26 gz=.4 wa=0 wz=-4 lx=-.3 ly=1.26 lz=-.4 wb=0 wy=-4"),
              K(10, "hx=.36 lean=28 kx=.86 gx=1 gy=1.24 gz=.14 lx=.94 ly=1.24 lz=-.14", "out"), K(14, ""), K(27, "B") },
            W(7, 11, 9, 40, 30, 76, "hand=2 r=.2")),
          M("utilt", "翼開き", 29, "",
            new Key[] { K(4, "hy=.82 lean=16 tw=0 gx=.5 gy=.8 gz=.2 wa=-20 wz=-30 lx=.5 ly=.8 lz=-.2 wb=-20 wy=-30"),
              K(11, "hy=1.06 lean=-10 gx=-.05 gy=2 gz=.4 wa=150 wz=10 lx=-.05 ly=2 lz=-.4 wb=150 wy=10", "out"), K(14, ""), K(29, "B") },
            W(5, 11, 7.5, 86, 36, 75, "hand=2 r=.24")),
          M("dtilt", "地払い", 22, "",
            new Key[] { K(4, "hy=.66 lean=24 tw=60 gx=-.1 gy=.7 gz=.7 wa=6 wz=90 rx=-.5 kx=.46"), K(8, "tw=-14 lean=34 gx=.8 gy=.42 gz=.2 wa=-6 wz=0 hx=.1", "out"), K(10, ""), K(22, "B") },
            W(5, 8, 6, 74, 34, 48, "r=.22")),
          M("dash", "駆け抜け", 36, "slide=.985 dashMove=1",
            new Key[] { K(5, LOW), K(11, RISE_A, "out"), K(15, RISE_B, "out"), K(20, ""), K(36, "B") },
            W(7, 13, 10, 62, 50, 60, "s=0 r=.26 hand=2"), C(7, 13, .8, .9, .55, 10.5, 62, 50, 65)),
          M("fsmash", "大交差", 50, "chargeF=12 chargeMax=60 vel=13,.17,NaN",
            new Key[] { K(12, CROSSED + " hy=1.04 lean=-18 hx=-.2 hd=10 rx=-.34 kx=.3"), K(18, CROSS_CUT + " hy=.68 lean=42 hx=.42 kx=.96 rx=-.66 gy=.86 ly=.86", "out"), K(28, ""), K(50, "B") },
            W(14, 18, 16.5, 40, 32, 91, "r=.3 big=1 hand=2")),
          M("usmash", "双月", 46, "chargeF=9 chargeMax=60",
            new Key[] { K(9, "hy=.7 lean=26 tw=0 gx=.5 gy=.66 gz=.24 wa=-30 wz=-20 lx=.5 ly=.66 lz=-.24 wb=-30 wy=-20"),
              K(17, "hy=1.12 lean=-16 gx=-.16 gy=2.06 gz=.3 wa=196 wz=0 lx=-.16 ly=2.06 lz=-.3 wb=196 wy=0 rx=-.2 kx=.25", "out"), K(24, ""), K(46, "B") },
            W(10, 17, 14.5, 86, 30, 88, "r=.3 big=1 hand=2")),
          M("dsmash", "輪舞", 48, "chargeF=8 chargeMax=60",
            new Key[] { K(8, "hy=.68 lean=32 tw=88 rx=-.44 kx=.5 gx=-.2 gy=.9 gz=.82 wa=10 wz=110 lx=.44 ly=.84 lz=.06 wb=0 wy=-46"),
              K(10, WINGS + " gy=.72 ly=.66 hy=.7 lean=14 spin=40", "lin"), K(24, "spin=720", "lin"), K(30, ""), K(48, "B") },
            W(10, 16, 13, 30, 34, 80, "s=0 r=.26 big=1 both=1 hand=2"), W(17, 24, 6.5, 34, 40, 62, "s=0 r=.26 both=1 hand=2")),
          M("nair", "前転双刃", 34, "air=1 land=8",
            new Key[] { K(4, "roll=30 ry=.5 ky=.5 tw=0 gx=.1 gy=1.9 gz=.3 wa=92 wz=-6 lx=.1 ly=1.9 lz=-.3 wb=92 wy=-6"), K(15, "roll=400", "lin"),
              K(20, "roll=372 ry=.3 ky=.4 gx=.5 gy=1.2 wa=10 lx=.5 ly=1.2 wb=10", "out"), K(34, "B") },
            W(5, 15, 8, -90, 24, 48, "s=0 r=.26 both=1 hand=2")),
          M("fair", "落とし双牙", 34, "air=1 land=12",
            new Key[] { K(7, CROSSED + " lean=-16 ry=.3 ky=.5"), K(12, CROSS_CUT + " lean=26 wa=-58 wb=-58 gy=1.1 ly=1.1 ry=.45", "out"), K(17, ""), K(34, "B") },
            W(8, 12, 11, -90, 30, 60, "r=.25 hand=2 big=1")),
          M("bair", "背刃", 31, "air=1 land=11",
            new Key[] { K(5, "tw=-30 gx=.4 gy=1.5 gz=-.1 wa=40 wz=-30 lx=.4 ly=1.5 lz=.1 wb=40 wy=-30"), K(10, "tw=40 lean=-12 gx=-.6 gy=1.3 gz=.4 wa=180 wz=0 lx=-.6 ly=1.3 lz=-.4 wb=180 wy=0", "out"), K(15, ""), K(31, "B") },
            W(6, 10, 11.5, 140, 30, 88, "r=.24 hand=2")),
          M("uair", "双弧", 30, "air=1 land=9",
            new Key[] { K(4, "tw=0 gx=.6 gy=1.4 gz=.3 wa=-10 wz=0 lx=.6 ly=1.4 lz=-.3 wb=-10 wy=0"), K(11, "lean=-14 gx=-.2 gy=2.05 wa=190 lx=-.2 ly=2.05 wb=190", "out"), K(14, ""), K(30, "B") },
            W(5, 11, 9, 82, 30, 75, "r=.24 hand=2")),
          M("dair", "錐揉み落とし", 44, "air=1 land=16 vel=12,NaN,-.34",
            new Key[] { K(10, "tw=0 lean=10 gx=.14 gy=1.2 gz=.16 wa=-88 wz=0 lx=.14 ly=1.2 lz=-.16 wb=-88 wy=0 ry=.7 ky=.75"), K(26, "spin=720", "lin"), K(44, "B") },
            W(12, 15, 1.9, 80, 12, 0, "r=.3 both=1 hand=2 hold=14"), W(16, 19, 1.9, 80, 12, 0, "g=1 r=.3 both=1 hand=2 hold=14"), W(20, 26, 6.5, 66, 40, 68, "g=2 r=.32 both=1 hand=2")),
          // 正面をすばやく払い、次の攻撃へつなぐ
          M("nspecial", "払い切り", 17, "special=1 vel=3,.12,NaN soft=.05",
            new Key[] { K(2, "tw=64 hy=.9 lean=10 hx=-.06 gx=-.12 gy=1.24 gz=.74 wa=8 wz=96 lx=.5 ly=1.2 lz=-.1 wb=6 wy=20"),
              K(7, "tw=-44 hx=.2 kx=.56 lean=16 gx=.8 gy=1.2 gz=-.06 wa=2 wz=-56 lx=.1 ly=1.2 lz=-.7 wb=10 wy=70", "out"), K(9, ""), K(17, "B") },
            W(4, 7, 4, 66, 57, 0, "s=0 r=.26 link=1")),
          warp(), swap(),
          // 王宮六連
          M("sspecial", "王宮六連・昇り", 27, "special=1 once=1 chain=second from=10 vel=3,.19,NaN soft=.05",
            new Key[] { K(4, LOW), K(7, RISE_A, "out"), K(11, RISE_B, "out"), K(15, ""), K(27, "B") },
            W(5, 10, 1.4, 66, 13, 0, "s=0 r=.3 hand=2 hold=28")),
          M("second", "王宮六連・返し", 27, "special=1 chain=third from=10 vel=3,.16,NaN soft=.05",
            new Key[] { K(3, HIGH), K(6, FALL_A, "out"), K(10, FALL_B, "out"), K(15, ""), K(27, "B") },
            W(4, 9, 1.4, 66, 13, 0, "s=0 r=.3 hand=2 hold=28")),
          M("third", "王宮六連・旋回", 30, "special=1 chain=fourth from=14 vel=3,.16,NaN soft=.05",
            new Key[] { K(3, WINGS + " hy=.9 lean=12 spin=-20"), K(13, "spin=380 hy=1 ry=.16 ky=.24", "lin"), K(17, "ry=0 ky=0 hy=.84"), K(30, "B") },
            W(4, 12, 1.8, 70, 15, 0, "s=0 r=.3 both=1 hand=2 hold=30")),
          M("fourth", "王宮六連・乱舞", 36, "special=1 chain=fifth from=20 vel=3,.14,NaN soft=.05",
            new Key[] { K(3, WEAVE[0]), K(6, WEAVE[1]), K(9, WEAVE[2]), K(12, WEAVE[3]), K(15, WEAVE[0]), K(18, WEAVE[1]), K(23, ""), K(36, "B") },
            W(4, 6, .7, 66, 9, 0, "s=0 r=.34 hand=2 hold=16"), W(7, 9, .7, 66, 9, 0, "g=1 s=0 r=.34 hand=2 hold=16"), W(10, 12, .7, 66, 9, 0, "g=2 s=0 r=.34 hand=2 hold=16"),
            W(13, 15, .7, 66, 9, 0, "g=3 s=0 r=.34 hand=2 hold=16"), W(16, 19, .8, 66, 13, 0, "g=4 s=0 r=.34 hand=2 hold=28")),
          M("fifth", "王宮六連・交差", 34, "special=1 chain=sixth from=12 vel=4,.17,NaN soft=.05",
            new Key[] { K(4, CROSSED + " hy=1 lean=-12 ry=.2 ky=.1"), K(8, CROSS_CUT + " hy=.72 lean=38 hx=.28 kx=.84 rx=-.56 ry=0 ky=0", "out"), K(14, ""), K(34, "B") },
            W(5, 9, 1.6, 62, 15, 0, "s=0 r=.3 hand=2 hold=32")),
          M("sixth", "王宮六連・双突", 46, "special=1 last=1 vel=9,.3,NaN soft=.05",
            new Key[] { K(8, "hy=.78 lean=12 tw=0 hx=-.26 hd=-10 kx=.5 rx=-.62 gx=-.34 gy=1.28 gz=.4 wa=0 wz=-4 lx=-.34 ly=1.28 lz=-.4 wb=0 wy=-4"),
              K(12, "hx=.52 hy=.74 lean=34 kx=1 rx=-.7 gx=1.04 gy=1.26 gz=.12 lx=.98 ly=1.26 lz=-.14", "out"), K(24, ""),
              K(32, "hy=1.02 lean=-10 tw=12 hx=.1 hd=10 kx=.4 rx=-.3 gx=.2 gy=.96 gz=.8 wa=-34 wz=76 lx=.2 ly=.96 lz=-.8 wb=-34 wy=76"), K(46, "B") },
            W(10, 14, 5.2, 40, 50, 96, "s=-.2 r=.36 big=1 hand=2")),
        };
    }

    // ------------------------------------------------------------ 双曲刀

    /** 両の刀を膝の前へ抱え込む。 */
    private static final String TUCK = "hy=.68 lean=34 tw=0 hx=-.12 rx=-.36 kx=.4 gx=.3 gy=.82 gz=.36 wa=-40 wz=20 lx=.3 ly=.82 lz=-.36 wb=-40 wy=20";

    private static Move[] saber() {
        return new Move[] {
          M("jab", "花摘み", 18, "next=jab2 from=8",
            new Key[] { K(3, "tw=70 gx=-.1 gy=1.1 gz=.8 wa=20 wz=110"), K(7, "tw=-30 gx=.74 gy=1.24 gz=0 wa=14 wz=-40 hx=.12 lean=14", "out"), K(9, ""), K(18, "B") },
            W(4, 7, 2.6, 66, 12, 14, "r=.22")),
          M("jab2", "返し花", 32, "",
            new Key[] { K(3, "tw=-30 lx=.1 ly=1.2 lz=-.8 wb=14 wy=100 spin=0"), K(13, "tw=0 spin=360 hx=.2 gx=.3 gy=1.2 gz=.8 wa=0 wz=70 lx=.3 ly=1.2 lz=-.8 wb=0 wy=70", "lin"), K(17, ""), K(32, "B") },
            W(4, 8, 2.2, 66, 12, 0, "s=0 r=.24 both=1 hand=2 hold=14"), W(9, 13, 5, 44, 42, 78, "g=1 s=0 r=.26 both=1 hand=2")),
          M("ftilt", "引き裂き", 30, "",
            new Key[] { K(7, "hy=.74 lean=34 tw=0 hx=-.16 gx=.24 gy=1.16 gz=-.36 wa=10 wz=-130 lx=.24 ly=1.04 lz=.36 wb=10 wy=-130"),
              K(12, "hy=.98 lean=-4 hx=.34 kx=.7 gx=.8 gy=1.3 gz=.5 wa=4 wz=26 lx=.8 ly=1.26 lz=-.5 wb=4 wy=26", "out"), K(17, ""), K(30, "B") },
            W(8, 13, 8.5, 40, 30, 78, "s=0 r=.24 hand=2")),
          M("utilt", "半月", 31, "",
            new Key[] { K(5, TUCK), K(12, "hy=1.06 lean=-12 gx=-.1 gy=2.02 gz=.3 wa=170 wz=0 lx=-.1 ly=2.02 lz=-.3 wb=170 wy=0", "out"), K(15, ""), K(31, "B") },
            W(6, 12, 7, 86, 38, 70, "hand=2 r=.25")),
          M("dtilt", "足もとの花", 25, "",
            new Key[] { K(5, "hy=.62 lean=30 tw=80 rx=-.7 kx=.4 gx=-.1 gy=.6 gz=.8 wa=4 wz=100"), K(10, "tw=-30 gx=.74 gy=.44 gz=-.1 wa=-4 wz=-30 hx=.14", "out"), K(12, ""), K(25, "B") },
            W(6, 10, 6, 78, 38, 44, "s=0 r=.23")),
          M("dash", "滑り斬り", 38, "slide=.987 dashMove=1",
            new Key[] { K(6, "hy=.6 lean=-20 tw=60 hx=-.1 kx=.9 rx=-.3 gx=.1 gy=.8 gz=.8 wa=0 wz=84 lx=.2 ly=.9 lz=-.7 wb=10 wy=60"), K(17, "spin=300 gx=.7 gy=1 gz=.4 wz=20 hy=.76 lean=14", "lin"), K(22, "spin=360"), K(38, "B") },
            W(7, 17, 9, 74, 52, 55, "s=0 r=.28 both=1 hand=2"), C(7, 15, .6, .6, .55, 10.5, 74, 52, 62)),
          M("fsmash", "花吹雪", 54, "chargeF=13 chargeMax=60 vel=14,.15,NaN",
            new Key[] { K(13, "hy=.66 lean=36 tw=88 spin=-30 hx=-.1 gx=-.2 gy=1 gz=.8 wa=14 wz=116 lx=.46 ly=1 lz=.06 wb=0 wy=-50"),
              K(16, WINGS + " spin=60 hy=.9 lean=10"), K(26, "spin=420 hx=.3 kx=.6 gx=.5 gz=.7 wz=50", "lin"), K(33, ""), K(54, "B") },
            W(15, 20, 4.5, 60, 12, 0, "s=0 r=.3 hand=2 hold=18 both=1"), W(21, 27, 11, 40, 36, 88, "g=1 s=0 r=.32 big=1 hand=2")),
          M("usmash", "弧月", 50, "chargeF=10 chargeMax=60",
            new Key[] { K(10, TUCK + " hy=.62"), K(14, "hy=1 lean=-4 gx=.8 gy=1.3 wa=20 wz=0 lx=.8 ly=1.3 wb=20 wy=0 ry=.1 ky=.1"), K(24, "roll=-330 hy=1.2 ry=.5 ky=.5 gx=.3 gy=2 wa=80 lx=.3 ly=2 wb=80", "lin"),
              K(30, "roll=-360 ry=0 ky=0 hy=.7"), K(50, "B") },
            W(11, 16, 5.5, 86, 20, 0, "s=0 r=.3 hand=2 hold=16 both=1"), W(17, 24, 9, 86, 36, 86, "g=1 s=0 r=.34 big=1 hand=2 both=1")),
          M("dsmash", "散華", 50, "chargeF=9 chargeMax=60",
            new Key[] { K(9, "hy=.66 lean=30 tw=-70 gx=.4 gy=.9 gz=0 wa=0 wz=-60 lx=-.2 ly=.9 lz=-.8 wb=6 wy=110"), K(11, WINGS + " gy=.62 ly=.9 hy=.72 lean=10 spin=-30"), K(25, "spin=-740 gy=.9 ly=.6", "lin"), K(31, ""), K(50, "B") },
            W(11, 17, 11.5, 74, 38, 72, "s=0 r=.28 big=1 both=1 hand=2"), W(18, 25, 6.5, 32, 40, 62, "s=0 r=.28 both=1 hand=2")),
          M("nair", "独楽落とし", 38, "air=1 land=9",
            new Key[] { K(4, WINGS + " spin=-20 ry=.4 ky=.5 lean=0"), K(16, "spin=420 gy=1.1 ly=1.1 wa=-16 wb=-16", "lin"), K(22, ""), K(38, "B") },
            W(5, 16, 7.5, -90, 24, 48, "s=0 r=.27 both=1 hand=2")),
          M("fair", "花落とし", 39, "air=1 land=13",
            new Key[] { K(6, CROSSED + " lean=-10 ry=.5 ky=.5"), K(15, "roll=360 lean=20 gx=.84 gy=1.1 gz=.24 wa=-40 wz=0 lx=.84 ly=1.1 lz=-.24 wb=-40 wy=0", "lin"), K(20, "roll=360 wa=-60 wb=-60"), K(39, "B") },
            W(8, 16, 10, -90, 30, 60, "s=0 r=.26 hand=2 big=1")),
          M("bair", "後ろ舞い", 34, "air=1 land=12",
            new Key[] { K(5, "tw=-20 gx=.4 gy=1.3 gz=.5 wa=6 wz=50 lx=.4 ly=1.3 lz=-.5 wb=6 wy=50"), K(12, "spin=180 gx=.8 gz=.24 wz=6 lx=.8 lz=-.24 wy=6", "out"), K(18, ""), K(34, "spin=360 gx=-.02 gy=1.3 gz=.62 wa=8 wz=24 lx=-.02 ly=1.3 lz=-.62 wb=8 wy=24") },
            W(7, 13, 10, 140, 32, 84, "s=0 r=.25 hand=2")),
          M("uair", "宙返り月", 34, "air=1 land=10",
            new Key[] { K(4, "tw=0 gx=.7 gy=1.5 gz=.28 wa=20 wz=0 lx=.7 ly=1.5 lz=-.28 wb=20 wy=0"), K(15, "roll=-360 ry=.5 ky=.5", "lin"), K(19, ""), K(34, "B") },
            W(5, 9, 2.6, 84, 16, 0, "s=0 r=.28 hand=2 both=1 hold=12"), W(10, 15, 5.5, 84, 36, 74, "g=1 s=0 r=.3 hand=2 both=1")),
          M("dair", "蜻蛉返り", 42, "air=1 land=14",
            new Key[] { K(8, "tw=0 gx=-.1 gy=1.6 gz=.4 wa=150 wz=0 lx=-.1 ly=1.6 lz=-.4 wb=150 wy=0 ry=.6 ky=.6"), K(15, "lean=34 gx=.3 gy=.8 wa=-110 lx=.3 ly=.8 wb=-110", "out"), K(22, ""), K(42, "B") },
            W(10, 16, 9, 80, 46, 56, "s=0 r=.3 both=1 hand=2")),
          // 正面をすばやく払い、次の攻撃へつなぐ
          M("nspecial", "払い花", 18, "special=1 vel=3,.1,NaN soft=.05",
            new Key[] { K(3, "tw=76 hy=.84 lean=16 hx=-.08 gx=-.1 gy=1 gz=.8 wa=14 wz=110 lx=.46 ly=1.1 lz=0 wb=4 wy=0"),
              K(8, "tw=-50 hx=.18 kx=.56 lean=12 gx=.8 gy=1.3 gz=-.1 wa=12 wz=-64 lx=.1 ly=1.2 lz=-.76 wb=8 wy=84", "out"), K(10, ""), K(18, "B") },
            W(5, 8, 4, 72, 57, 0, "s=0 r=.27 link=1")),
          warp(), swap(),
          // 花嵐
          M("sspecial", "花嵐・払い", 28, "special=1 once=1 chain=second from=11 vel=3,.18,NaN soft=.05",
            new Key[] { K(5, "hy=.66 lean=30 tw=88 hx=-.16 rx=-.84 kx=.4 gx=-.16 gy=.96 gz=.84 wa=20 wz=116 lx=.46 ly=1.1 lz=-.4 wb=2 wy=4"),
              K(8, "tw=-4 hx=.24 kx=.86 gx=.86 gy=.84 gz=.2 wa=-4 wz=6"), K(12, "tw=-80 hy=.74 lean=20 gx=.1 gy=1.1 gz=-.36 wa=10 wz=-134 lx=.4 ly=1.2 lz=-.76 wb=8 wy=84", "out"), K(16, ""), K(28, "B") },
            W(6, 11, 2.2, 68, 14, 0, "s=0 r=.3 hand=2 hold=30")),
          M("second", "花嵐・独楽", 32, "special=1 chain=third from=15 vel=3,.16,NaN soft=.05",
            new Key[] { K(3, WINGS + " spin=20 hy=.94 lean=6"), K(14, "spin=-380 hy=1.04 ry=.4 ky=.2", "lin"), K(18, "ry=0 ky=0 hy=.8"), K(32, "B") },
            W(4, 8, 1.6, 72, 13, 0, "s=0 r=.3 both=1 hand=2 hold=18"), W(9, 14, 1.8, 72, 15, 0, "g=1 s=0 r=.3 both=1 hand=2 hold=30")),
          M("third", "花嵐・乱れ咲き", 36, "special=1 chain=fourth from=19 vel=3,.14,NaN soft=.05",
            new Key[] { K(3, WEAVE[2]), K(6, WEAVE[3]), K(9, WEAVE[0]), K(12, WEAVE[1]), K(17, WEAVE[2]), K(22, ""), K(36, "B") },
            W(4, 7, 1.1, 66, 9, 0, "s=0 r=.34 hand=2 hold=16"), W(8, 10, 1.1, 66, 9, 0, "g=1 s=0 r=.34 hand=2 hold=16"), W(11, 13, 1.1, 66, 9, 0, "g=2 s=0 r=.34 hand=2 hold=16"),
            W(14, 18, 1.5, 66, 13, 0, "g=3 s=0 r=.34 hand=2 hold=28")),
          M("fourth", "花嵐・月返し", 38, "special=1 chain=fifth from=17 vel=4,.16,NaN soft=.05",
            new Key[] { K(4, TUCK), K(8, "hy=.96 lean=4 gx=.88 gy=1.1 gz=.3 wa=10 wz=-4 lx=.88 ly=1.1 lz=-.3 wb=10 wy=-4", "out"), K(18, "roll=-340 hy=1.1 ry=.5 ky=.5 gx=.3 gy=1.9 wa=70 lx=.3 ly=1.9 wb=70", "lin"), K(23, "roll=-360 ry=0 ky=0 hy=.7"), K(38, "B") },
            W(5, 12, 3, 74, 18, 0, "s=0 r=.32 hand=2 hold=36")),
          M("fifth", "花嵐・落花", 50, "special=1 last=1 vel=6,.2,NaN soft=.05",
            new Key[] { K(5, CROSSED + " hy=1 lean=-10 ry=.5 ky=.5"), K(13, "roll=330 gx=.5 gy=1.9 wa=80 wz=0 lx=.5 ly=1.9 wb=80 wy=0", "lin"), K(16, "roll=360 hy=.66 lean=42 hx=.28 ry=0 ky=0 kx=.8 rx=-.5 gx=.84 gy=.9 gz=.24 wa=-24 wz=4 lx=.84 ly=.9 lz=-.24 wb=-24 wy=4", "out"),
              K(28, ""), K(50, "B") },
            W(9, 17, 6.6, 48, 50, 98, "s=-.2 r=.36 big=1 hand=2")),
        };
    }

    // ------------------------------------------------------------ 戦斧

    private static final String AXE_R = "hy=.86 lean=4 tw=78 hx=-.14 hd=-4 rx=-.6 kx=.5 gx=-.34 gy=1.78 gz=.62 wa=128 wz=30 lx=.74 ly=1.3 lz=-.22";
    private static final String AXE_L = "hy=.86 lean=2 tw=-74 hx=-.1 hd=-4 rx=.52 kx=-.58 gx=.04 gy=1.84 gz=-.42 wa=128 wz=-40 lx=-.46 ly=1.16 lz=-.62";
    private static final String AXE_DL = "tw=-50 hx=.32 hy=.72 lean=40 gx=.84 gy=.94 gz=-.06 wa=-22 wz=-14 rx=.84 kx=-.46 lx=-.4 ly=1.2 lz=-.6";
    private static final String AXE_DR = "tw=50 hx=.32 hy=.72 lean=38 gx=.84 gy=.94 gz=.3 wa=-22 wz=12 kx=.84 rx=-.46 lx=.4 ly=1.1 lz=-.5";

    private static Move[] axe() {
        return new Move[] {
          M("jab", "肩割り", 24, "next=jab2 from=11",
            new Key[] { K(5, AXE_R), K(10, AXE_DL + " hx=.16", "out"), K(13, ""), K(24, "B") },
            W(6, 10, 4.5, 64, 18, 22, "r=.24")),
          M("jab2", "返し割り", 38, "",
            new Key[] { K(6, AXE_L), K(11, AXE_DR + " hx=.24", "out"), K(17, ""), K(38, "B") },
            W(7, 11, 7.5, 42, 44, 82, "r=.26")),
          M("ftilt", "横薙ぎ", 36, "",
            new Key[] { K(8, "tw=86 hy=.86 lean=6 hx=-.12 gx=-.3 gy=1.3 gz=.74 wa=8 wz=130 rx=-.5 kx=.46 lx=.6 ly=1.2"), K(14, "tw=-30 hx=.24 kx=.66 lean=16 gx=.86 gy=1.2 gz=.2 wa=0 wz=-10 lx=-.3 ly=1.2 lz=-.6", "out"), K(20, ""), K(36, "B") },
            W(9, 14, 11.5, 38, 32, 82, "s=0 r=.26")),
          M("utilt", "鉤上げ", 36, "",
            new Key[] { K(7, "tw=70 hy=.76 lean=26 gx=.1 gy=.7 gz=.6 wa=-30 wz=60"), K(15, "tw=-30 hy=1.06 lean=-14 gx=.1 gy=2.06 gz=.1 wa=120 wz=-10 lx=-.3 ly=1.1 lz=-.6", "out"), K(20, ""), K(36, "B") },
            W(8, 15, 10.5, 86, 42, 76, "r=.27")),
          M("dtilt", "刈り払い", 30, "",
            new Key[] { K(7, "hy=.6 lean=44 tw=84 gx=-.2 gy=.66 gz=.84 wa=-2 wz=128 rx=-.6 kx=.5 lx=.5 ly=.4"), K(12, "tw=-20 gx=.8 gy=.46 gz=.2 wa=-6 wz=-6 hx=.14", "out"), K(16, ""), K(30, "B") },
            W(8, 12, 9, 76, 40, 48, "s=0 r=.25")),
          M("dash", "踏み込み断ち", 42, "slide=.982 dashMove=1",
            new Key[] { K(8, "hy=.76 lean=32 tw=88 gx=-.44 gy=.92 gz=.66 wa=-18 wz=152 rx=-.66 kx=.5 lx=.66 ly=1.1 lz=-.2"), K(15, "tw=-50 hy=1.04 lean=-16 gx=.4 gy=1.95 gz=-.04 wa=76 wz=-20 lx=-.4 ly=1.1 lz=-.6", "out"), K(22, ""), K(42, "B") },
            W(10, 15, 12, 66, 54, 64, "s=0 r=.28"), C(10, 15, 1.15, .9, .7, 12, 66, 54, 64)),
          M("fsmash", "大断", 62, "chargeF=17 chargeMax=60 vel=19,.14,NaN",
            new Key[] { K(17, "two=1 hy=1.05 lean=-22 tw=30 hx=-.24 hd=12 rx=-.46 kx=.34 gx=-.24 gy=2.02 gz=.24 wa=158 wz=0"), K(25, "lean=46 tw=-14 hx=.38 hy=.64 kx=.96 rx=-.6 gx=.86 gy=.86 gz=.14 wa=-28 wz=-6", "out"), K(38, ""), K(62, "B") },
            W(20, 25, 20, 40, 34, 90, "r=.32 big=1")),
          M("usmash", "背負い割り", 56, "chargeF=13 chargeMax=60",
            new Key[] { K(13, "two=1 hy=.7 lean=30 tw=40 gx=.5 gy=.7 gz=.3 wa=-30 wz=0"), K(23, "hy=1.1 lean=-18 tw=10 gx=-.2 gy=2.1 gz=.2 wa=190 wz=0", "out"), K(31, ""), K(56, "B") },
            W(15, 22, 17, 86, 32, 88, "r=.32 big=1")),
          M("dsmash", "薙ぎ払い", 54, "chargeF=12 chargeMax=60",
            new Key[] { K(12, "hy=.6 lean=46 tw=84 spin=-40 gx=-.24 gy=.72 gz=.84 wa=-4 wz=120 lx=.52 ly=.3 lz=-.3"), K(14, "spin=10 tw=20 gx=.4 gy=.6 gz=.84 wa=-6 wz=60"), K(28, "spin=400", "lin"), K(34, ""), K(54, "B") },
            W(14, 28, 15, 32, 36, 84, "s=0 r=.3 big=1 both=1")),
          M("nair", "風車落とし", 40, "air=1 land=11",
            new Key[] { K(6, "two=1 tw=0 roll=20 ry=.5 ky=.5 gx=.1 gy=1.9 gz=.2 wa=96 wz=0"), K(19, "roll=390", "lin"), K(25, "roll=372 gx=.5 gy=1.2 wa=10", "out"), K(40, "B") },
            W(7, 19, 9.5, -90, 26, 50, "s=0 r=.28 both=1")),
          M("fair", "落とし斧", 43, "air=1 land=16",
            new Key[] { K(10, "two=1 lean=-18 tw=30 gx=-.2 gy=2.02 gz=.3 wa=156 wz=0 ry=.4 ky=.5"), K(16, "lean=34 tw=-16 gx=.84 gy=1 gz=.14 wa=-60 wz=0 ry=.5", "out"), K(23, ""), K(43, "B") },
            W(11, 16, 13.5, -90, 32, 66, "s=0 r=.28 big=1")),
          M("bair", "裏斧", 39, "air=1 land=14",
            new Key[] { K(8, "tw=-60 gx=.3 gy=1.5 gz=-.2 wa=40 wz=-60"), K(14, "tw=88 lean=-10 gx=-.6 gy=1.3 gz=.5 wa=176 wz=0", "out"), K(20, ""), K(39, "B") },
            W(9, 14, 13.5, 142, 32, 90, "s=0 r=.27")),
          M("uair", "上弦", 37, "air=1 land=12",
            new Key[] { K(7, "tw=40 gx=.6 gy=1.3 gz=.3 wa=-20 wz=0"), K(15, "tw=0 lean=-16 gx=-.2 gy=2.06 gz=.2 wa=196 wz=0", "out"), K(20, ""), K(37, "B") },
            W(8, 14, 11, 84, 32, 80, "r=.28")),
          M("dair", "斧落とし", 50, "air=1 land=20 vel=16,NaN,-.34",
            new Key[] { K(14, "two=1 tw=0 lean=-10 gx=0 gy=2 gz=.2 wa=120 ry=.7 ky=.7"), K(19, "lean=30 gx=.4 gy=1 wa=-80", "out"), K(31, ""), K(50, "B") },
            W(16, 30, 13, 70, 46, 72, "s=0 r=.32 big=1")),
          hoard("溜め薙ぎ", 52, "gain=.5",
            new Key[] { K(14, "two=1 hy=.8 lean=10 tw=88 hx=-.2 hd=-6 rx=-.66 kx=.46 gx=-.42 gy=1.34 gz=.7 wa=14 wz=142"), K(15, ""),
              K(22, "hy=.78 tw=-44 hx=.34 kx=.9 rx=-.6 lean=20 gx=.84 gy=1.2 gz=.1 wa=-4 wz=-18", "out"), K(31, ""), K(52, "B") },
            17, 22, 1.25, 14, 40, 34, 84),
          upper("昇り斧", .34, 10, 62), swap(),
          // 辻断ち
          M("sspecial", "辻断ち・一", 34, "special=1 once=1 chain=second from=13 vel=5,.2,NaN soft=.05",
            new Key[] { K(6, AXE_R), K(11, AXE_DL, "out"), K(17, ""), K(34, "B") },
            W(7, 11, 4.5, 64, 15, 0, "s=0 r=.32 hold=34")),
          M("second", "辻断ち・二", 34, "special=1 chain=third from=13 vel=5,.18,NaN soft=.05",
            new Key[] { K(6, AXE_L), K(11, AXE_DR, "out"), K(17, ""), K(34, "B") },
            W(7, 11, 4.5, 64, 15, 0, "s=0 r=.32 hold=34")),
          M("third", "辻断ち・三", 58, "special=1 last=1 vel=8,.22,NaN soft=.05",
            new Key[] { K(8, "two=1 hy=.62 lean=42 tw=30 hx=-.2 rx=-.56 kx=.42 gx=-.3 gy=1.3 gz=.4 wa=186 wz=0"), K(11, "hy=1.06 lean=-6 roll=40 ry=.5 ky=.5 gx=-.1 gy=1.96 gz=.2 wa=130"), K(18, "roll=330 gx=.5 gy=1.9 wa=70", "lin"),
              K(21, "roll=360 hy=.6 lean=48 hx=.34 tw=-10 ry=0 ky=0 kx=.8 rx=-.6 gx=.86 gy=.8 gz=.1 wa=-30", "out"), K(36, ""), K(58, "B") },
            W(14, 22, 8.5, 44, 54, 88, "s=-.2 r=.38 big=1")),
        };
    }

    // ------------------------------------------------------------ 大剣

    /** 切っ先を相手へ据えたまま、深く引く。 */
    private static final String LEVEL = "hy=.84 lean=-2 tw=82 hx=-.24 hd=-4 rx=-.74 kx=.44 gx=-.3 gy=1.6 gz=.36 wa=-4 wz=-2";
    private static final String LUNGE = "tw=-40 hx=.44 hy=.76 lean=28 rx=-.84 kx=.96 gx=1.02 gy=1.3 gz=.06 wa=-2 wz=0";
    private static final String SHEATH = "tw=-88 hy=.66 lean=28 hx=-.16 hd=-12 rx=.6 kx=-.66 gx=.16 gy=1.02 gz=-.44 wa=-4 wz=-164";

    private static Move[] great() {
        return new Move[] {
          M("jab", "切っ先", 27, "",
            new Key[] { K(5, LEVEL + " hx=-.1"), K(9, LUNGE + " hx=.2 kx=.66", "out"), K(13, ""), K(27, "B") },
            W(6, 10, 6.5, 50, 34, 50, "tip=1.25 r=.2")),
          M("ftilt", "一文字", 40, "",
            new Key[] { K(9, "tw=-84 hy=.92 lean=2 rx=.1 kx=.3 gx=.18 gy=1.3 gz=-.34 wa=4 wz=-140"), K(16, "tw=40 hx=.24 rx=.5 kx=-.3 gx=.86 gy=1.24 gz=.3 wa=-2 wz=14", "out"), K(23, ""), K(40, "B") },
            W(11, 16, 12, 38, 32, 84, "s=0 r=.26 tip=1.1")),
          M("utilt", "伸び上がり", 40, "",
            new Key[] { K(8, "tw=70 hy=.76 lean=24 gx=.1 gy=.8 gz=.6 wa=-20 wz=70"), K(17, "tw=-40 hy=1.08 lean=-14 gx=.06 gy=2.04 gz=0 wa=112 wz=-10", "out"), K(23, ""), K(40, "B") },
            W(9, 17, 11, 85, 42, 78, "r=.27")),
          M("dtilt", "足もと突き", 31, "",
            new Key[] { K(7, "hy=.64 lean=26 tw=70 gx=-.2 gy=.8 gz=.5 wa=-8 wz=0"), K(11, "hx=.24 kx=.8 tw=-20 lean=36 gx=.94 gy=.6 gz=.1 wa=-8", "out"), K(16, ""), K(31, "B") },
            W(8, 12, 8.5, 66, 40, 52, "r=.22")),
          M("dash", "次元一文字", 46, "slide=.984 dashMove=1",
            new Key[] { K(9, SHEATH), K(16, "tw=40 hx=.4 hy=.72 lean=20 rx=.9 kx=-.8 gx=.96 gy=1.2 gz=.3 wa=2 wz=12", "out"), K(25, ""), K(46, "B") },
            W(11, 16, 12.5, 52, 54, 68, "s=0 r=.28"), C(11, 16, .8, .9, .55, 12.5, 52, 54, 68)),
          M("fsmash", "間合い断ち", 66, "chargeF=19 chargeMax=60 vel=21,.26,NaN",
            new Key[] { K(19, SHEATH + " hy=.62 lean=34"), K(27, "tw=60 hx=.54 hy=.7 lean=16 rx=.96 kx=-.9 gx=.9 gy=1.24 gz=.5 wa=4 wz=36", "out"), K(41, ""), K(66, "B") },
            W(22, 27, 20.5, 38, 36, 90, "s=0 r=.32 big=1 tip=1.1")),
          M("usmash", "天蓋", 60, "chargeF=15 chargeMax=60",
            new Key[] { K(15, "hy=.7 lean=26 tw=60 gx=.5 gy=.8 gz=.4 wa=-24 wz=0"), K(26, "hy=1.12 lean=-16 tw=0 gx=-.16 gy=2.12 gz=.2 wa=200", "out"), K(34, ""), K(60, "B") },
            W(17, 25, 17.5, 86, 33, 88, "r=.33 big=1")),
          M("dsmash", "円環", 58, "chargeF=13 chargeMax=60",
            new Key[] { K(13, "hy=.84 lean=4 tw=88 spin=-50 gx=-.2 gy=1.1 gz=.66 wa=0 wz=130 rx=-.5 kx=.5"), K(16, "spin=10 tw=20 gx=.6 gy=.9 gz=.5 wa=-10 wz=40"), K(31, "spin=400", "lin"), K(38, ""), K(58, "B") },
            W(16, 31, 15.5, 34, 38, 82, "s=0 r=.3 big=1 both=1")),
          M("nair", "舞い落とし", 44, "air=1 land=12",
            new Key[] { K(7, "tw=30 spin=-30 ry=.4 ky=.5 gx=.5 gy=1.5 gz=.4 wa=14 wz=20"), K(22, "spin=390 gy=1.2 wa=-20", "lin"), K(28, ""), K(44, "B") },
            W(8, 22, 10, -90, 26, 50, "s=0 r=.28 both=1")),
          M("fair", "落とし太刀", 47, "air=1 land=18",
            new Key[] { K(11, "lean=-16 tw=30 gx=-.16 gy=2.06 gz=.3 wa=150 wz=0 ry=.4 ky=.5"), K(18, "lean=32 tw=-10 gx=.84 gy=1.1 gz=.14 wa=-66 ry=.5", "out"), K(25, ""), K(47, "B") },
            W(12, 18, 14, -90, 32, 66, "s=0 r=.28 big=1")),
          M("bair", "背中越し", 42, "air=1 land=15",
            new Key[] { K(8, "tw=40 gx=.3 gy=1.5 gz=.4 wa=60 wz=0"), K(15, "tw=88 lean=-12 gx=-.5 gy=1.4 gz=.5 wa=184 wz=0", "out"), K(22, ""), K(42, "B") },
            W(10, 15, 14, 142, 32, 90, "r=.27")),
          M("uair", "虹", 41, "air=1 land=13",
            new Key[] { K(7, "tw=40 gx=.6 gy=1.4 gz=.3 wa=-10 wz=0"), K(17, "tw=0 lean=-16 gx=-.2 gy=2.08 gz=.2 wa=190", "out"), K(23, ""), K(41, "B") },
            W(8, 16, 11.5, 84, 32, 80, "r=.28")),
          M("dair", "次元刺し", 54, "air=1 land=21 vel=17,NaN,-.36",
            new Key[] { K(15, "tw=0 lean=6 gx=.3 gy=2 gz=.1 wa=-86 ry=.7 ky=.75"), K(19, "gy=1.3 wa=-90 lean=16", "out"), K(33, ""), K(54, "B") },
            W(17, 32, 13.5, 72, 46, 72, "s=-.1 r=.3 big=1")),
          // 溜めているあいだは、攻撃を受けても止まらない
          hoard("溜め斬り", 58, "gain=.25 armor=15,15,999",
            new Key[] { K(14, "two=1 hy=.76 lean=-14 tw=40 hx=-.22 hd=6 rx=-.56 kx=.5 gx=-.3 gy=1.86 gz=.36 wa=168 wz=10"), K(15, ""),
              K(23, "hy=.62 lean=44 tw=-10 hx=.4 kx=.96 rx=-.66 gx=.88 gy=.9 gz=.12 wa=-22 wz=-4", "out"), K(36, ""), K(58, "B") },
            18, 23, 1.05, 15, 42, 34, 84),
          upper("昇り太刀", .34, 10, 60), swap(),
          // 追想五連
          M("sspecial", "追想五連・突き", 34, "special=1 once=1 chain=second from=13 vel=6,.24,NaN soft=.05",
            new Key[] { K(6, LEVEL), K(10, LUNGE, "out"), K(16, ""), K(34, "B") },
            W(7, 11, 3, 50, 12, 0, "s=-.2 r=.32 hold=34")),
          M("second", "追想五連・払い", 34, "special=1 chain=third from=14 vel=5,.12,NaN soft=.05",
            new Key[] { K(6, "tw=-84 hy=.94 lean=2 hx=.06 rx=.1 kx=.3 gx=.18 gy=1.36 gz=-.34 wa=4 wz=-140"), K(9, "tw=4 hx=.24 rx=.7 kx=-.3 gx=.96 gz=.1 wa=0 wz=-4"), K(13, "tw=82 hy=.98 lean=-4 gx=.1 gy=1.4 gz=.74 wa=6 wz=128", "out"), K(18, ""), K(34, "B") },
            W(7, 12, 3, 58, 12, 0, "s=-.2 r=.32 hold=34")),
          M("third", "追想五連・切り上げ", 34, "special=1 chain=fourth from=14 vel=5,.14,NaN soft=.05",
            new Key[] { K(5, "tw=84 hy=.74 lean=26 hx=-.06 rx=-.5 kx=.56 gx=-.1 gy=.84 gz=.66 wa=-14 wz=128"), K(8, "tw=-8 hx=.22 hy=.92 lean=6 kx=.7 gx=.9 gy=1.26 gz=.14 wa=12 wz=0"), K(13, "tw=-74 hy=1.06 lean=-16 gx=.04 gy=2.04 gz=-.2 wa=92 wz=-110", "out"), K(18, ""), K(34, "B") },
            W(6, 11, 3, 74, 16, 0, "s=-.2 r=.32 hold=36")),
          M("fourth", "追想五連・舞い", 38, "special=1 chain=fifth from=17 vel=4,.16,NaN soft=.05",
            new Key[] { K(4, "tw=-60 hy=1 lean=-6 spin=30 gx=.1 gy=1.8 gz=-.1 wa=36 wz=-120"), K(8, "spin=-60 tw=0 gx=.84 gy=1.5 gz=.12 wa=14 wz=-10 ky=.4"), K(16, "spin=-350 tw=40 gy=1.1 gx=.6 gz=.4 wa=-8 wz=40 lean=14 hy=.84 ky=0", "lin"), K(21, "spin=-360"), K(38, "B") },
            W(6, 15, 3.6, 62, 14, 0, "s=-.2 r=.34 both=1 hold=46")),
          M("fifth", "追想五連・居合", 62, "special=1 last=1 vel=16,.34,NaN soft=.05",
            new Key[] { K(8, SHEATH), K(15, ""), K(20, "tw=50 hx=.54 hy=.68 lean=20 rx=.96 kx=-.9 gx=.92 gy=1.26 gz=.44 wa=4 wz=30", "out"), K(38, ""), K(62, "B") },
            W(16, 20, 8.5, 38, 54, 90, "s=-.3 r=.4 big=1 tip=1.15"), C(16, 20, 0, 1.2, 1.1, 8.5, 38, 54, 90, "big=1")),
        };
    }

    // ------------------------------------------------------------ 大槌

    private static final String HOIST = "hy=.98 lean=-18 tw=16 hx=-.14 hd=8 rx=-.44 kx=.44 gx=-.1 gy=2 gz=.2 wa=142 wz=0";
    private static final String POUND = "hy=.58 lean=46 tw=-4 hx=.14 kx=.5 gx=.8 gy=.72 gz=.08 wa=-26 wz=0";

    private static Move[] maul() {
        return new Move[] {
          M("jab", "柄突き", 30, "",
            new Key[] { K(7, "tw=54 hy=.9 lean=10 hx=-.1 gx=-.2 gy=1.1 gz=.4 wa=16 wz=0"), K(11, "tw=-20 hx=.2 kx=.6 gx=.66 gy=1.3 gz=.12 wa=20", "out"), K(15, ""), K(30, "B") },
            W(8, 12, 8, 54, 40, 56, "r=.28")),
          M("ftilt", "横殴り", 46, "",
            new Key[] { K(12, "hy=.88 lean=-6 tw=92 hx=-.2 rx=-.6 kx=.34 gx=-.36 gy=1.5 gz=.5 wa=30 wz=140"), K(19, "tw=-20 hx=.2 kx=.7 lean=-4 gx=.84 gy=1.2 gz=.2 wa=-2 wz=-4", "out"), K(27, ""), K(46, "B") },
            W(14, 19, 16, 38, 36, 89, "s=.1 r=.3 big=1")),
          M("utilt", "突き上げ", 44, "",
            new Key[] { K(11, "hy=.62 lean=32 tw=54 hx=-.2 gx=-.1 gy=.9 gz=.34 wa=20 wz=0"), K(17, "hy=1.08 lean=-8 tw=-20 hx=.16 gx=.36 gy=1.9 gz=.12 wa=80", "out"), K(25, ""), K(44, "B") },
            W(12, 18, 14, 88, 46, 81, "r=.32")),
          M("dtilt", "地ならし", 37, "",
            new Key[] { K(9, "hy=.68 lean=12 tw=20 gx=.1 gy=1.5 gz=.3 wa=110 wz=0"), K(14, "hy=.58 lean=40 gx=.7 gy=.6 wa=-16", "out"), K(20, ""), K(37, "B") },
            W(11, 15, 11.5, 80, 44, 56, "r=.28")),
          M("dash", "担ぎ突進", 46, "slide=.985 dashMove=1 armor=6,18,8",
            new Key[] { K(8, "lean=36 tw=60 hx=.1 gx=.16 gy=1.3 gz=.3 wa=140"), K(20, ""), K(27, "lean=14", "out"), K(46, "B") },
            C(8, 20, 1, 1.1, .85, 13.5, 54, 60, 64, "big=1")),
          M("fsmash", "杭打ち", 74, "chargeF=23 chargeMax=60",
            new Key[] { K(23, HOIST + " lean=-26 gx=-.2 gy=2.06 wa=160"), K(31, POUND + " hx=.3 kx=.8", "out"), K(47, ""), K(74, "B") },
            W(26, 31, 25, 46, 38, 96, "r=.36 big=1"), C(31, 35, 1.9, .3, .9, 14.5, 72, 48, 73, "big=1")),
          M("usmash", "鐘つき", 66, "chargeF=19 chargeMax=60",
            new Key[] { K(19, "hy=.66 lean=30 tw=40 gx=.5 gy=.66 gz=.3 wa=-34 wz=0"), K(29, "hy=1.12 lean=-20 tw=10 gx=-.1 gy=2.1 gz=.2 wa=180", "out"), K(38, ""), K(66, "B") },
            W(21, 28, 22, 87, 36, 94, "r=.36 big=1")),
          M("dsmash", "床鳴らし", 64, "chargeF=17 chargeMax=60",
            new Key[] { K(17, HOIST + " hy=1.1 ry=.2 ky=.2 wa=170"), K(23, POUND + " tw=0 ry=0 ky=0 gx=.5 gy=.5", "out"), K(38, ""), K(64, "B") },
            B(22, 26, -2.5, 2.9, -.3, .8, 17, 70, 46, 78, "big=1 both=1")),
          M("nair", "鉄輪落とし", 47, "air=1 land=14",
            new Key[] { K(8, "tw=0 roll=20 ry=.5 ky=.5 gx=.1 gy=1.9 gz=.2 wa=96 wz=0"), K(23, "roll=390", "lin"), K(30, "roll=372 gx=.5 gy=1.2 wa=10", "out"), K(47, "B") },
            W(9, 23, 12.5, -90, 28, 56, "s=0 r=.32 both=1 big=1")),
          M("fair", "奈落打ち", 54, "air=1 land=21",
            new Key[] { K(14, "lean=-22 tw=20 gx=-.2 gy=2.06 gz=.2 wa=166 wz=0 ry=.5 ky=.5"), K(21, "lean=38 tw=-4 gx=.8 gy=1 gz=.1 wa=-64 ry=.5", "out"), K(30, ""), K(54, "B") },
            W(15, 21, 19, -90, 36, 75, "s=0 r=.34 big=1")),
          M("bair", "後ろ鐘", 48, "air=1 land=18",
            new Key[] { K(11, "tw=30 gx=.4 gy=1.4 gz=.3 wa=40 wz=0"), K(18, "tw=80 lean=-14 gx=-.5 gy=1.5 gz=.4 wa=186", "out"), K(26, ""), K(48, "B") },
            W(12, 18, 18, 142, 36, 96, "r=.33 big=1")),
          M("uair", "天井打ち", 46, "air=1 land=16",
            new Key[] { K(10, "tw=40 gx=.5 gy=1.2 gz=.3 wa=-20 wz=0"), K(19, "tw=0 lean=-16 gx=-.1 gy=2.08 gz=.2 wa=170", "out"), K(26, ""), K(46, "B") },
            W(11, 18, 14.5, 86, 36, 85, "r=.33 big=1")),
          M("dair", "大鎮め", 60, "air=1 land=26 vel=20,NaN,-.42",
            new Key[] { K(18, "tw=0 lean=-20 gx=0 gy=2.1 gz=.2 wa=120 ry=.7 ky=.75"), K(23, "lean=40 gx=.4 gy=.9 wa=-80", "out"), K(38, ""), K(60, "B") },
            W(20, 37, 18, 74, 52, 77, "s=0 r=.36 big=1")),
          hoard("溜め打ち", 62, "gain=0 push=.2",
            new Key[] { K(14, "two=1 hy=.74 lean=18 tw=90 hx=-.24 hd=-6 rx=-.7 kx=.4 gx=-.4 gy=1 gz=.66 wa=-16 wz=146"), K(15, ""),
              K(25, "hy=.94 tw=-50 hx=.3 kx=.86 rx=-.5 lean=-6 gx=.8 gy=1.44 gz=.06 wa=22 wz=-16", "out"), K(37, ""), K(62, "B") },
            19, 25, 1.25, 16, 44, 36, 84),
          upper("昇り槌", .34, 12, 64), swap(),
          // 三連槌
          M("sspecial", "三連槌・打ち込み", 42, "special=1 once=1 chain=second from=18 vel=8,.2,NaN armor=6,14,7 soft=.05",
            new Key[] { K(9, HOIST), K(14, POUND, "out"), K(22, ""), K(42, "B") },
            W(10, 15, 6, 68, 14, 0, "s=-.2 r=.4 hold=46")),
          M("second", "三連槌・かち上げ", 46, "special=1 chain=third from=20 vel=8,.16,NaN soft=.05",
            new Key[] { K(8, "hy=.68 lean=-12 tw=8 hx=-.3 rx=.34 kx=.48 gx=.5 gy=.74 gz=.1 wa=-26 wz=0"), K(16, "hy=1.04 lean=-26 tw=10 hx=-.04 gx=.1 gy=2.04 wa=120 rx=-.5 kx=.2", "out"), K(23, ""), K(46, "B") },
            W(9, 15, 6.5, 76, 18, 0, "s=-.2 r=.4 hold=52")),
          M("third", "三連槌・大旋回", 74, "special=1 last=1 vel=10,.22,NaN armor=6,26,9 soft=.05",
            new Key[] { K(7, "spin=40 hy=.82 lean=6 tw=70 hx=-.1 rx=-.5 kx=.5 gx=.2 gy=1 gz=.74 wa=-4 wz=84"), K(12, "spin=-30 tw=26 lean=-14 gx=.7 gy=1.1 gz=.36 wz=30 rx=-.24 kx=.24"), K(28, "spin=-700 tw=0 gx=.8 gz=.2 wz=6 gy=1.2", "lin"),
              K(32, "spin=-720 tw=50 hy=.7 lean=14 rx=.6 kx=-.5 gz=.5 wz=50", "out"), K(50, ""), K(74, "B") },
            W(12, 20, 3.5, 66, 12, 0, "s=-.3 r=.42 both=1 hold=22"), W(21, 29, 9.5, 42, 54, 92, "g=1 s=-.3 r=.44 both=1 big=1")),
        };
    }
}
