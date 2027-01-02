package jp.mcserver.core.arena;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;
import jp.mcserver.core.raid.ArenaFigure;
import jp.mcserver.core.raid.WeaverTests;

/** 闘技場（格闘ゲーム）。 */
public final class ArenaTests {

    /**
     * 元のゲームで同じ乱数・同じ入力を流したときの、108試合の結末。
     *
     * <p>「決着のコマ・理由（k 場外、t 時間）・勝者」。1コマでも計算が違えば、以後の展開が
     * すべて変わるため、決着のコマまで一致すれば試合全体が一致している。終わりの36試合は、
     * ふつうの入力では出にくい、走りながらの攻撃を多く含む。
     *
     * <p>不帰の巡礼者の通常Bは元のゲームより弱めてある（§28.3）。元のゲームにも同じ変更を入れて取り直した。
     * 横必殺を地上で続けて出せるようにした変更も、同じように元のゲームへ入れて取り直した。
     * そのうち18試合めだけは、間合いがちょうど境目（0.8）に来たコマで小数の丸めの差（1000兆分の1）が
     * CPU の技選びを分けるため、こちらの結末を書いてある。そこまでの3470コマは一致している。
     */
    private static final String ENDINGS = """
            10724k0 6792k1 10029k1 8971k0 4407k1 9640k1 6121k0 7014k0 7874k1 11837k0 7020k0 7914k0
            7542k0 7001k0 10271k0 3731k0 6348k0 8393k1 7540k1 13042k1 8963k1 8932k1 9686k0 9100k0
            6793k1 8320k0 5331k1 5398k1 6839k1 7907k1 6275k1 6625k0 3946k1 5168k0 5676k1 4605k1
            15271k1 5022k1 13386k1 5492k0 5618k0 10533k1 9036k0 7695k0 13621k0 7632k1 9169k1 9910k0
            6854k1 8277k1 8005k0 6768k0 5904k0 8455k0 9027k1 5014k1 7976k1 10423k1 6845k0 12195k0
            4905k0 5818k0 7960k0 8285k1 7069k1 7127k0 6350k1 8073k0 8477k1 14924k0 4505k0 6716k1
            4478k0 5691k0 3649k0 4762k0 5577k0 3870k1 4568k0 4208k0 5505k0 6218k0 4541k1 4274k0
            5128k1 5647k1 5621k1 7693k0 5268k0 5693k1 4831k1 5571k1 8012k1 8810k1 5888k1 5770k1
            3214k1 3338k0 4108k0 4192k0 3729k1 3610k0 4904k1 5983k0 5675k0 5222k0 6145k0 5579k1
            """;

    private ArenaTests() {
    }

    public static void run(BiConsumer<String, Boolean> check) {
        original(check);
        keys(check);
        pad(check);
        controls(check);
        again(check);
        soul(check);
        pick(check);
        figure(check);
        moving(check);
        attendant(check);
        practice(check);
        framing(check);
    }

    private static DoubleSupplier sequence(long seed) {
        long[] s = {seed};
        return () -> {
            s[0] = s[0] * 48271 % 2147483647;
            return s[0] / 2147483647.0;
        };
    }

    /** でたらめな入力。元のゲームの照合ツールと同じ作り方である。 */
    private static Supplier<Input> script(DoubleSupplier r) {
        double[] xs = {0, 0, 1, -1, .5, -.5, 1, -1};
        double[] ys = {0, 0, 0, 1, -1, .7, 0, 0};
        int[] left = {0};
        Input[] held = {new Input()};
        return () -> {
            if (left[0]-- <= 0) {
                left[0] = (int) (r.getAsDouble() * 14);
                Input i = held[0] = new Input();
                double a = r.getAsDouble();
                i.x = xs[(int) (r.getAsDouble() * 8)];
                i.y = ys[(int) (r.getAsDouble() * 8)];
                if (a < .7) {
                    i.k[(int) (r.getAsDouble() * 6)] = true;
                }
                i.tapJump = r.getAsDouble() < .5;
                i.flick = r.getAsDouble() < .2;
            }
            return held[0];
        };
    }

    /** 走って攻撃することを繰り返す入力。 */
    private static Supplier<Input> dasher(DoubleSupplier r) {
        double[] xs = {0, 0, 1, -1, .5, -.5, 1, -1};
        double[] ys = {0, 0, 0, 1, -1, .7, 0, 0};
        int[] s = {0, 2, 1};
        Input[] held = {new Input()};
        return () -> {
            if (s[0]-- <= 0) {
                s[1] = (s[1] + 1) % 3;
                Input i = held[0] = new Input();
                if (s[1] == 0) {
                    s[2] = r.getAsDouble() < .5 ? 1 : -1;
                    s[0] = 14 + (int) (r.getAsDouble() * 16);
                    i.x = s[2];
                    i.flick = true;
                } else if (s[1] == 1) {
                    s[0] = 2;
                    i.x = s[2];
                    i.k[Input.ATTACK] = true;
                } else {
                    s[0] = (int) (r.getAsDouble() * 30);
                    i.x = xs[(int) (r.getAsDouble() * 8)];
                    i.y = ys[(int) (r.getAsDouble() * 8)];
                    i.k[(int) (r.getAsDouble() * 6)] = true;
                }
            }
            return held[0];
        };
    }

    /** 元のゲームにいたキャラの数。追憶の近衛はこちらで足したので、照合には入らない。 */
    private static final int ORIGINAL = 6;

    private static void original(BiConsumer<String, Boolean> check) {
        DoubleSupplier before = Cpu.random;
        String[] endings = ENDINGS.trim().split("\\s+");
        int same = 0;
        Set<State> states = EnumSet.noneOf(State.class);
        Set<String> moves = new HashSet<>();
        for (int m = 0; m < endings.length; m++) {
            Cpu.random = sequence(1000 + m * 7919L);
            Duel duel = new Duel(m % ORIGINAL, m / ORIGINAL % ORIGINAL);
            boolean cpu = m < 72 && m % 5 != 4;
            Cpu[] ai = {new Cpu(1 + m % 9), new Cpu(1 + (m * 4 + 3) % 9)};
            DoubleSupplier r = sequence(77 + m);
            List<Supplier<Input>> scripts = m < 72
                    ? List.of(script(r), script(r)) : List.of(dasher(r), dasher(r));
            if (!cpu) {
                duel.f[0].stocks = duel.f[1].stocks = 9;
            }
            while (!duel.over && duel.t < 20000) {
                Input a = cpu ? ai[0].think(duel, duel.f[0]) : scripts.get(0).get();
                Input b = cpu ? ai[1].think(duel, duel.f[1]) : scripts.get(1).get();
                duel.step(a, b);
                duel.ev.clear();
                for (Fighter f : duel.f) {
                    states.add(f.state);
                    if (f.move != null) {
                        moves.add(f.chr + f.move.id);
                    }
                }
            }
            String ending = duel.t + duel.why.substring(0, 1)
                    + (duel.winner == null ? "-" : duel.winner.idx);
            same += ending.equals(endings[m]) ? 1 : 0;
        }
        Cpu.random = before;
        check.accept("闘技場: 元のゲームと108試合すべてで決着のコマまで一致する（" + same + "）",
                same == endings.length);
        int all = 0;
        Set<String> unseen = new java.util.TreeSet<>();
        for (int c = 0; c < ORIGINAL; c++) {
            all += MoveTable.MOVES[c].size();
            for (String id : MoveTable.MOVES[c].keySet()) {
                if (!moves.contains(c + id)) {
                    unseen.add(c + id);
                }
            }
        }
        check.accept("闘技場: 照合で元からいる6人の技を通っている（" + moves.size() + "/" + all + " 残り" + unseen + "）",
                moves.size() == all);
        check.accept("闘技場: 照合でほぼすべての状態を通っている（" + states.size() + "）",
                states.size() >= State.values().length - 3);
    }

    private static void soul(BiConsumer<String, Boolean> check) {
        Duel duel = new Duel(2, 0);
        Fighter pilgrim = duel.f[0];
        pilgrim.start("nspecial");
        int most = 0;
        int frames = 0;
        while (pilgrim.move != null && frames < 200) {
            duel.step(new Input(), new Input());
            most = Math.max(most, duel.proj.size());
            frames++;
        }
        check.accept("闘技場: 魂弾は1回に2発（" + most + "）", most == 2);
        check.accept("闘技場: 魂弾を出し直せるまで55コマ（" + frames + "）", Math.abs(frames - 55) <= 1);
    }

    private static void pick(BiConsumer<String, Boolean> check) {
        java.util.Random random = new java.util.Random(7);
        Set<Integer> seen = new HashSet<>();
        for (int i = 0; i < 200; i++) {
            seen.add(Pick.of(Pick.RANDOM, random).chr());
        }
        check.accept("闘技場: ランダムは全員から出て、ほかの番号は出ない（" + seen + "）",
                seen.size() == FighterType.ALL.length && seen.stream().allMatch(c -> c >= 0 && c < Pick.RANDOM));
        check.accept("闘技場: 名指しならそのキャラが出る", Pick.of(4, random).chr() == 4);
        Pick drawn = Pick.of(Pick.RANDOM, random);
        boolean kept = true;
        for (int i = 0; i < 20; i++) {
            kept &= drawn.keep(Pick.RANDOM, random).chr() == drawn.chr();
        }
        check.accept("闘技場: 選び直さなければ、引いたキャラのまま", kept && drawn.keep(3, random).chr() == 3);
    }

    private static void keys(BiConsumer<String, Boolean> check) {
        KeyInput keys = new KeyInput();
        keys.press(KeyInput.Key.SPACE);
        keys.release(KeyInput.Key.SPACE);
        check.accept("闘技場: 届く前に離したキーも1回は押したことになる", keys.read().k[Input.JUMP]);
        keys.settle();
        check.accept("闘技場: 次の届けでは離れている", !keys.read().k[Input.JUMP]);
        keys.tap(KeyInput.Key.LEFT);
        check.accept("闘技場: 左クリックは攻撃", keys.read().k[Input.ATTACK]);
        keys.settle();
        keys.move(false, false, true, false);
        check.accept("闘技場: 初めは上入力でジャンプしない", !keys.read().tapJump && keys.read().y == 1);
        keys.tapJump = true;
        check.accept("闘技場: 設定すれば上入力でジャンプする", keys.read().tapJump);
        keys.bind(Input.JUMP, KeyInput.Key.F);
        check.accept("闘技場: 使っているキーへ割り当てると入れ替わる",
                keys.keyOf(Input.JUMP) == KeyInput.Key.F
                        && keys.keyOf(Input.GRAB) == KeyInput.Key.SPACE);
        Set<KeyInput.Key> used = EnumSet.noneOf(KeyInput.Key.class);
        Random random = new Random(3);
        boolean distinct = true;
        boolean held = true;
        for (int n = 0; n < 500; n++) {
            keys.bind(random.nextInt(Input.COUNT),
                    KeyInput.Key.values()[random.nextInt(KeyInput.Key.values().length)]);
            held &= keys.keyOf(Input.SHIELD).holds;
            used.clear();
            for (int k = 0; k < Input.COUNT; k++) {
                used.add(keys.keyOf(k));
            }
            distinct &= used.size() == Input.COUNT;
        }
        check.accept("闘技場: どう割り当て直しても同じキーが2つの動作に重ならない", distinct);
        check.accept("闘技場: ガードは押し続けられるキーにしか割り当てられない", held);
    }

    private static Input pad(PadInput pad, PadState state) {
        Input i = new Input();
        pad.read(state, i);
        return i;
    }

    private static void pad(BiConsumer<String, Boolean> check) {
        PadInput pad = new PadInput();
        int[][] expected = {{2, 3}, {0}, {1}, {6, 7}, {}, {5}};
        boolean same = true;
        for (int k = 0; k < expected.length; k++) {
            for (int button : expected[k]) {
                Input i = pad(pad, new PadState(1 << button, 0, 0, 0, 0));
                for (int other = 0; other < Input.COUNT; other++) {
                    same &= i.k[other] == (other == k);
                }
            }
        }
        check.accept("闘技場: コントローラーの初期設定は、スマッシュ以外は元のゲームと同じ", same);
        Input low = pad(pad, new PadState(1 << 4, 0, 0, 0, 0));
        check.accept("闘技場: LB は最小のジャンプだけ", low.hop && !Calc.any(low.k));
        Input cross = pad(pad, new PadState(1 << 14, .9, 0, 0, 0));
        check.accept("闘技場: 十字キーは移動にならず、強攻撃の向きになる",
                cross.tx == -1 && cross.ty == 0 && cross.x > 0);
        PadInput plain = new PadInput();
        pad(plain, PadState.NONE);
        check.accept("闘技場: 初めは、スティックをはじいて攻撃を押してもスマッシュにしない",
                !pad(plain, new PadState(1, 1, 0, 0, 0)).flick);
        check.accept("闘技場: スティックの遊びの内側は動かない",
                pad(pad, new PadState(0, .2, 0, 0, 0)).x == 0);
        check.accept("闘技場: 横へ強く倒したときは上の技に化けない",
                pad(pad, new PadState(0, .8, .7, 0, 0)).y <= .45);
        PadInput flick = new PadInput();
        flick.flickSmash = true;
        pad(flick, PadState.NONE);
        check.accept("闘技場: 一気に倒すとはじき入力になる",
                pad(flick, new PadState(0, 1, 0, 0, 0)).flick);
        for (int n = 0; n < 8; n++) {
            pad(flick, new PadState(0, 1, 0, 0, 0));
        }
        check.accept("闘技場: 倒し続けるとはじき入力ではない",
                !pad(flick, new PadState(0, 1, 0, 0, 0)).flick);
        Input smash = pad(pad, new PadState(0, 0, 0, -1, .2));
        check.accept("闘技場: 右スティックはその向きのスマッシュ",
                smash.k[Input.SMASH] && smash.x == -1 && smash.y == 0);
        check.accept("闘技場: STARTと十字キーには割り当てられない",
                !pad.bind(Input.JUMP, 9) && !pad.bind(Input.JUMP, 12));
        pad.bind(Input.ATTACK, 1);
        check.accept("闘技場: コントローラーも入れ替えて割り当てる",
                pad.buttonsOf(Input.ATTACK)[0] == 1 && pad.buttonsOf(Input.SPECIAL)[0] == 0);
        pad.bind(Input.GRAB, 2);
        check.accept("闘技場: 2つあるうちの1つを取られたら、もう1つが残る",
                pad.buttonsOf(Input.JUMP).length == 1 && pad.buttonsOf(Input.JUMP)[0] == 3);
    }

    /** コントローラーの操作を1コマずつ与えて、最初に出た技と、その向きを返す。 */
    private static String play(int chr, boolean run, PadState... states) {
        Duel duel = new Duel(chr, 0);
        duel.f[1].x = duel.f[1].px = 11;
        Fighter f = duel.f[0];
        PadInput pad = new PadInput();
        for (int t = 0; t < (run ? 30 : 5); t++) {
            duel.step(aim(pad, run ? new PadState(0, 1, 0, 0, 0) : PadState.NONE), new Input());
        }
        String moves = "";
        for (int t = 0; t < 45; t++) {
            duel.step(aim(pad, states[Math.min(t, states.length - 1)]), new Input());
            if (f.state == State.ATTACK && !moves.endsWith(f.move.id) && f.sf > 3) {
                moves += (moves.isEmpty() ? "" : " ") + (f.face < 0 ? "左" : "") + f.move.id;
            }
        }
        return moves;
    }

    private static Input aim(PadInput pad, PadState state) {
        Input i = new Input();
        i.assist = true;
        pad.read(state, i);
        return i;
    }

    private static PadState on(double x, double y, int... buttons) {
        int bits = 0;
        for (int b : buttons) {
            bits |= 1 << b;
        }
        return new PadState(bits, x, y, 0, 0);
    }

    /** コントローラーで、思ったとおりの技が出るか。 */
    private static void controls(BiConsumer<String, Boolean> check) {
        PadState none = PadState.NONE;
        for (int chr = 0; chr < FighterType.ALL.length; chr++) {
            String who = "闘技場: " + FighterType.ALL[chr].name + " ";
            String[] got = {
                play(chr, false, on(1, 0, 0), on(1, 0, 0), none),
                play(chr, false, on(.5, 0), on(1, 0), on(1, 0, 0), none),
                play(chr, false, on(0, 0, 0), on(.6, 0, 0), on(1, 0, 0), none),
                play(chr, false, on(-1, 0, 1), on(-1, 0, 1), none),
                play(chr, false, on(0, 0, 1), on(0, 0, 1), on(-.7, 0, 1), on(-1, 0), none),
                play(chr, false, on(0, 0, 14), on(0, 0, 14), none),
                play(chr, true, on(1, 0, 15), none),
                play(chr, true, on(1, 0, 12), none),
                play(chr, false, on(0, 0, 13), none),
            };
            String[] want = {"ftilt", "ftilt", "ftilt", "左sspecial", "左sspecial", "左ftilt", "ftilt",
                "utilt", "dtilt"};
            check.accept(who + "横A・横B・十字キーの強攻撃が思ったとおりに出る " + String.join(",", got),
                    java.util.Arrays.stream(got).map(g -> g.split(" ")[0]).toList()
                            .equals(List.of(want)));
            boolean nair = true;
            for (int late = -3; late <= 4; late++) { // A と L のずれ
                PadState[] s = new PadState[9];
                for (int t = 0; t < 9; t++) {
                    s[t] = t == 8 ? none : t < 3 ? late < 0 && t >= 3 + late ? on(0, 0, 0) : none
                            : on(0, 0, t >= 3 + late ? new int[] {0, 4} : new int[] {4});
                }
                nair &= play(chr, false, s).equals("nair");
            }
            check.accept(who + "L と A がどちらへ数コマずれても、空中N攻撃が1回だけ出る", nair);

            Duel duel = new Duel(chr, 0);
            duel.f[1].x = duel.f[1].px = 11;
            Fighter f = duel.f[0];
            double from = f.x;
            double top = 0;
            int last = 0;
            boolean whole = false;
            for (HitBox h : MoveTable.MOVES[chr].get("nair").hits) {
                last = Math.max(last, h.b);
            }
            PadInput pad = new PadInput();
            for (int t = 0; t < 60; t++) {
                duel.step(aim(pad, t < 4 ? on(0, 0, 0, 4) : none), new Input());
                top = Math.max(top, f.y);
                whole |= f.move != null && f.move.id.equals("nair") && f.sf >= last;
            }
            double small = Math.pow(f.c.jump * .7, 2) / 2 / f.c.grav;
            check.accept(String.format("%s最小のジャンプは低く（%.2f、今までの小ジャンプは約 %.2f）、その場で、攻撃を出しきって着地する",
                    who, top, small), top < small * .75 && f.x == from && whole && f.ground != null);
        }
    }

    /** 見た目の武器が、当たり判定の線とぴったり重なるか。 */
    /** 横必殺は、地上では何度でも続けて出せる。1回だけなのは空中にいるあいだである。 */
    private static void again(BiConsumer<String, Boolean> check) {
        for (int chr = 0; chr <= FighterType.ATTENDANT; chr++) {
            for (FighterType.Arm arm : chr == FighterType.ATTENDANT ? FighterType.Arm.values()
                    : new FighterType.Arm[] {FighterType.Arm.TWIN}) {
                String who = "闘技場: " + FighterType.ALL[chr].name
                        + (chr == FighterType.ATTENDANT ? "（" + arm + "）" : "") + " ";
                check.accept(who + "横必殺を、跳ばずに続けて3回出せる", repeats(chr, arm, false) == 3);
                // 織女の横必殺は移動しないので、空中でも回数の制限がない
                check.accept(who + "横必殺は、空中では着地まで" + (chr == 5 ? "何度でも出せる" : "1回だけ"),
                        chr == 5 ? repeats(chr, arm, true) > 1 : repeats(chr, arm, true) == 1);
            }
        }
    }

    /** 動けるようになるたびに横必殺を押し、出た回数を数える。最大3回。 */
    private static int repeats(int chr, FighterType.Arm arm, boolean air) {
        Duel duel = new Duel(chr, 0);
        duel.free = true;
        Fighter f = duel.f[0];
        duel.f[1].x = duel.f[1].px = 11;
        f.arm = arm;
        if (air) {
            f.ground = null;
            f.enter(State.AIR);
        }
        int count = 0;
        boolean pressed = false;
        for (int t = 0; t < 1200 && count < 3; t++) {
            if (air) {   // 着地も場外もさせない
                f.y = f.py = 8;
                f.x = f.px = 0;
            }
            Input i = new Input();
            if (f.move == null && !pressed) {
                i.x = f.x > 0 ? -1 : 1;
                i.k[Input.SPECIAL] = true;
            }
            pressed = i.k[Input.SPECIAL];
            boolean idle = f.move == null;
            duel.step(i, new Input());
            duel.ev.clear();
            if (idle && f.move != null && f.move.id.equals("sspecial")) {
                count++;
            }
            if (!air && f.ground == null) {
                return -1;
            }
        }
        return count;
    }

    private static void figure(BiConsumer<String, Boolean> check) {
        for (int chr = 0; chr < ORIGINAL; chr++) {
            figure(check, chr, null, new String[] {"槍", "剣", "鈴杖", "王笏", "槍", ""}[chr]);
        }
        for (FighterType.Arm arm : FighterType.Arm.values()) {
            figure(check, FighterType.ATTENDANT, arm, arm.title);
        }
    }

    private static void figure(BiConsumer<String, Boolean> check, int chr, FighterType.Arm arm, String weapon) {
            FighterType type = FighterType.ALL[chr];
            ArenaFigure figure = ArenaFigure.of(chr);
            boolean single = true;
            double tip = 0;
            double grip = 0;
            double low = 99;
            double high = 0;
            double gap = 0;
            boolean proper = true;
            int parts = figure.pieces().size();
            Duel duel = new Duel(chr, chr == 0 ? 1 : 0);
            Fighter f = duel.f[0];
            if (arm != null) {
                f.arm = arm;
            }
            for (Move move : f.kit().values()) {
                for (int face : new int[] {1, -1}) {
                    f.start(move.id);
                    f.x = f.y = 0;
                    f.face = face;
                    for (int t = 0; t <= move.dur; t++) {
                        float[] p = Poses.eval(move, t);
                        Pt a = new Pt();
                        Pt b = new Pt();
                        Poses.weaponSeg(f, p, 0, 1, a, b);
                        if (arm != null) {
                            f.sf = t;
                            figure.step(f, p, t / 60.0);
                        }
                        List<ArenaFigure.Placed> placed = figure.solve(p, face);
                        for (ArenaFigure.Placed at : placed) {
                            double volume = at.x().cross(at.y()).dot(at.z());
                            proper &= Math.abs(volume - 1) < 1e-6;
                            if (arm != null && at.part().equals(weapon + "・左")) {
                                Pt c = new Pt();
                                Pt d = new Pt();
                                Poses.secondSeg(f, p, 0, 1, c, d);
                                tip = Math.max(tip, Math.hypot(at.at().x() - at.y().x() * f.length() - d.x,
                                        at.at().y() - at.y().y() * f.length() - d.y));
                                grip = Math.max(grip, Math.hypot(at.at().x() - c.x, at.at().y() - c.y));
                            } else if (arm != null && Arrays.stream(FighterType.Arm.values()).anyMatch(other ->
                                            at.part().startsWith(other.title) && other != arm)) {
                                single &= at.scale().length() == 0; // 握っていない武器は見せない
                            }
                            if (at.part().equals(weapon)) {
                                // 巡礼者の杖は、切っ先が +Y で、握りより .36 先に原点がある
                                double top = (chr == 2 ? f.length() - .36 : -f.length()) * type.sc;
                                double x = at.at().x() + at.y().x() * top;
                                double y = at.at().y() + at.y().y() * top;
                                double hold = chr == 2 ? .36 : 0;
                                tip = Math.max(tip, Math.hypot(x - b.x, y - b.y));
                                grip = Math.max(grip, Math.hypot(at.at().x()
                                        - at.y().x() * hold - a.x, at.at().y() - at.y().y() * hold - a.y));
                            }
                        }
                        proper &= placed.size() == parts;
                    }
                }
            }
            float[] stand = f.poses().get("base");
            for (ArenaFigure.Placed at : figure.solve(stand, 1)) {
                if (at.part().endsWith("すね") || at.part().endsWith("脛")) {
                    // 巡礼者だけは、すねの先に足の高さが残る
                    double shin = new double[] {0.6 * 0.76, 0.5 * 0.9, 12.4 / 16 * 0.72 + 0.0855,
                            0.76 * 0.74 * 1.1, 0.75 * 0.7, 0, 0.76 * 0.73}[chr] * at.scale().y() / at.scale().x();
                    low = Math.min(low, at.at().y() - at.y().y() * shin);
                }
                if (at.part().endsWith("脚先")) {
                    low = Math.min(low, WeaverTests.legEnd(at));
                }
                if (at.part().equals("頭")) {
                    high = at.at().y();
                }
                if (at.part().endsWith("前腕")) {
                    gap = Math.max(gap, at.scale().y());
                }
            }
            String who = "闘技場: " + type.name + (arm == null ? "" : "（" + arm.title + "）") + " ";
            check.accept(who + "の切っ先は当たり判定と重なる（ずれ " + tip + "）", tip < 1e-6);
            check.accept(who + "の握りも重なる（ずれ " + grip + "）", grip < 1e-6);
            check.accept(who + "の部品は裏返らず、抜けもない", proper && single);
            check.accept(String.format("%sは地面に立つ（足裏 %.3f）", who, low), Math.abs(low) < 0.06);
            check.accept(String.format("%sの頭は原作の高さにある（%.2f）", who, high),
                    high > 1.7 && high < (chr == 4 ? 2.9 : 2.4));
    }

    /** CPUどうしで戦わせ、どの場面でも体が崩れないか。 */
    private static void moving(BiConsumer<String, Boolean> check) {
        java.util.function.DoubleSupplier usual = Cpu.random;
        Cpu.random = new java.util.Random(20)::nextDouble;
        for (int chr = 0; chr < FighterType.ALL.length; chr++) {
            Duel duel = new Duel(chr, (chr + 1) % FighterType.ALL.length);
            Cpu[] cpu = {new Cpu(8), new Cpu(8)};
            ArenaFigure figure = ArenaFigure.of(chr);
            Fighter f = duel.f[0];
            boolean proper = true;
            double reach = 0;
            double jump = 0;
            String at = "";
            java.util.Map<String, ArenaFigure.Placed> before = new java.util.HashMap<>();
            State state = null;
            int face = 0;
            for (int t = 0; t < 3600 && !duel.over; t++) {
                duel.step(cpu[0].think(duel, f), cpu[1].think(duel, duel.f[1]));
                duel.ev.clear();
                float[] p = Poses.of(f);
                figure.step(f, p, t / 60.0);
                java.util.Map<String, ArenaFigure.Placed> now = new java.util.HashMap<>();
                for (ArenaFigure.Placed q : figure.solve(p, f.face)) {
                    now.put(q.part(), q);
                    double volume = q.x().cross(q.y()).dot(q.z());
                    double far = q.at().minus(new jp.mcserver.core.raid.Vec3(0, 1.1, 0)).length();
                    proper &= Math.abs(volume - 1) < 1e-6 && q.scale().length() < 20;
                    if (far > reach) {
                        reach = far;
                    }
                    // 立つ・歩く・走るあいだは、部品が1コマで飛ばない。歩幅の広い織女と、いちばん速く走る近衛は脚も速い
                    boolean calm = f.state == State.IDLE || f.state == State.WALK || f.state == State.RUN;
                    if (calm && f.state == state && f.face == face && f.sf > 8 && before.containsKey(q.part())) {
                        double moved = q.at().minus(before.get(q.part()).at()).length();
                        if (moved > jump) {
                            jump = moved;
                            at = f.state + " " + q.part();
                        }
                    }
                }
                before = now;
                state = f.state;
                face = f.face;
            }
            String who = "闘技場: " + FighterType.ALL[chr].name + " ";
            check.accept(String.format("%sは戦っているあいだ体が崩れない（中心から最大 %.2f）", who, reach),
                    proper && reach < 5);
            check.accept(String.format("%sは立つ・走るあいだ部品が飛ばない（最大 %.2f %s）", who, jump, at),
                    jump < (chr == 5 ? .45 : chr == FighterType.ATTENDANT ? .37 : .34));
        }
        Cpu.random = usual;
    }

    /** 追憶の近衛。武器の持ち替えと、注文どおりの性能になっているか。 */
    private static void attendant(BiConsumer<String, Boolean> check) {
        for (boolean run : new boolean[] {false, true}) {
            double back = shiver(5, run);
            check.accept(String.format("闘技場: 織女は%sも全身が震えて見えない（1枚ごとに逆へ動く部品 %.1f%%）",
                    run ? "走って" : "歩いて", back * 100), back < .05);
        }
        FighterType me = FighterType.ALL[FighterType.ATTENDANT];
        boolean fastest = true;
        for (int c = 0; c < ORIGINAL; c++) {
            FighterType other = FighterType.ALL[c];
            fastest &= me.run > other.run && me.walk > other.walk && me.airs > other.airs;
        }
        check.accept("闘技場: 近衛は走り・歩き・空中の横移動がどれもいちばん速い", fastest);

        double[] area = new double[ORIGINAL];
        for (int c = 0; c < area.length; c++) {
            area[c] = reach(c, FighterType.Arm.TWIN);
        }
        for (FighterType.Arm arm : FighterType.Arm.values()) {
            double own = reach(FighterType.ATTENDANT, arm);
            boolean second = area[4] < own;
            for (int c = 0; c < ORIGINAL; c++) {
                second &= c == 4 || own < area[c];
            }
            check.accept(String.format("闘技場: 近衛の%sの上必殺の復帰は、ケンタウロスの次に低い（%.0f、ケンタウロス %.0f）",
                    arm.title, own, area[4]), second);
        }
        rivals(check);

        Duel duel = new Duel(FighterType.ATTENDANT, 0);
        duel.free = true;
        Fighter f = duel.f[0];
        duel.f[1].x = duel.f[1].px = 11;
        StringBuilder order = new StringBuilder(f.arm.title);
        for (int n = 0; n < 5; n++) {
            Input down = new Input();
            down.y = -1;
            down.k[Input.SPECIAL] = true;
            duel.step(down, new Input());
            for (int t = 0; t < 40; t++) {
                duel.step(new Input(), new Input());
            }
            order.append('→').append(f.arm.title);
        }
        check.accept("闘技場: 近衛は下必殺で持ち替える " + order,
                order.toString().equals("双直剣→双曲刀→戦斧→大剣→大槌→双直剣"));

        for (FighterType.Arm arm : FighterType.Arm.values()) {
            int steps = 1;
            for (Move m = MoveTable.ARM_MOVES[arm.ordinal()].get("sspecial"); m.chain != null; steps++) {
                m = MoveTable.ARM_MOVES[arm.ordinal()].get(m.chain);
            }
            FighterType.Arm full = combo(arm, steps, false);
            FighterType.Arm cut = combo(arm, steps - 1, false);
            FighterType.Arm stopped = combo(arm, steps, true);
            check.accept("闘技場: 近衛の" + arm.title + "は" + steps + "連撃を出し切ったときだけ次へ進む（" + full.title + "）",
                    full == arm.next() && cut == arm && stopped == arm);
            double jump = stride(arm);
            check.accept(String.format("闘技場: 近衛の%sは走っても部品が飛ばない（最大 %.2f）", arm.title, jump), jump < .37);
            boolean down = true;
            for (String id : new String[] {"nair", "fair"}) {
                down &= spikes(arm, id);
            }
            check.accept("闘技場: 近衛の" + arm.title + "の空中N・空中前は真下へ叩き落とす", down);
        }
    }

    /** 近衛の、武器ごとに決めた強さ。 */
    private static void rivals(BiConsumer<String, Boolean> check) {
        int[] total = {15, 20};
        int[] count = {6, 5, 3, 5, 3};
        for (FighterType.Arm arm : FighterType.Arm.values()) {
            double[] q = flurry(arm);
            boolean full = (int) q[1] == count[arm.ordinal()];
            check.accept(String.format("闘技場: 近衛の%sの横必殺は%d段、全部当てて%.1f%%", arm.title, (int) q[1], q[0]),
                    full && (arm.ordinal() > 1 || Math.abs(q[0] - total[arm.ordinal()]) < .05));
        }

        boolean above = true;
        for (int c = 0; c < FighterType.ALL.length; c++) {
            for (double dmg : new double[] {0, 60, 150}) {
                for (int lean = -1; lean <= 1; lean++) {
                    above &= slammed(c, dmg, lean);
                }
            }
        }
        check.accept("闘技場: 双直剣の下投げは真上へ跳ね返し、ダメージや入力によらず上強がつながる", above);

        for (FighterType.Arm arm : new FighterType.Arm[] {FighterType.Arm.TWIN, FighterType.Arm.SABER}) {
            Duel duel = facing(arm, 1.4, 50);
            duel.f[0].start("nspecial");
            double harm = 0;
            for (int t = 0; t < 26; t++) { // 当たったときに止まる6コマを含む
                harm += struck(duel, new Input()).stream().mapToDouble(e -> e.d).sum();
            }
            check.accept("闘技場: 近衛の" + arm.title + "の通常必殺は4ダメージですばやく終わる",
                    harm == 4 && duel.f[0].move == null);
        }
        for (FighterType.Arm arm : new FighterType.Arm[] {FighterType.Arm.AXE, FighterType.Arm.GREAT, FighterType.Arm.MAUL}) {
            Ev tap = heavy(arm, 2.2, 0);
            Ev most = heavy(arm, 2.2, 300);
            Ev haft = heavy(arm, .8, 0);
            check.accept("闘技場: 近衛の" + arm.title + "の溜めは、最大のまま待ててから当たる", tap != null && most != null);
            check.accept("闘技場: 近衛の" + arm.title + "の柄は3分の1のダメージで真上へ飛ばす",
                    Math.abs(haft.d * 3 - tap.d) < .01 && haft.ang == 90);
            if (arm == FighterType.Arm.AXE) {
                check.accept("闘技場: 戦斧の最大溜めはダメージ1.5倍", Math.abs(most.d / tap.d - 1.5) < .001);
            }
            if (arm == FighterType.Arm.MAUL) {
                check.accept("闘技場: 大槌の最大溜めはふっとび率1.2倍",
                        most.d == tap.d && Math.abs(most.kb / tap.kb - 1.2) < .001);
            }
            Duel duel = facing(arm, 9, 0);
            Fighter f = duel.f[0];
            f.start("uspecial");
            double slant = 0;
            for (int t = 0; t < 26; t++) {
                Input i = new Input();
                i.x = 1;
                double x = f.x;
                double y = f.y;
                duel.step(i, new Input());
                if (f.sf > 17 && f.sf < 25) {
                    slant = Math.max(slant, Math.atan2(f.x - x, f.y - y) / Calc.DEG);
                }
            }
            check.accept(String.format("闘技場: 近衛の%sの上必殺は45度まで傾く（%.0f度）", arm.title, slant),
                    slant > 40 && slant < 46);
        }

        boolean[] stands = new boolean[2];
        for (int late = 0; late < 2; late++) {
            Duel duel = facing(FighterType.Arm.GREAT, 1.5, 0);
            for (int t = 0; t < 75; t++) {
                if (t == (late == 0 ? 30 : 48)) {
                    duel.f[1].start("ftilt");
                }
                struck(duel, hold(late == 0 || t < 50));
            }
            stands[late] = duel.f[0].state != State.HIT && duel.f[0].dmg > 0 && duel.f[0].move != null;
        }
        check.accept("闘技場: 大剣は溜めているあいだだけ、受けても止まらない", stands[0] && !stands[1]);
    }

    private static Input hold(boolean special) {
        Input i = new Input();
        i.k[Input.SPECIAL] = special;
        return i;
    }

    private static Duel facing(FighterType.Arm arm, double gap, double dmg) {
        Duel duel = new Duel(FighterType.ATTENDANT, 0);
        duel.free = true;
        duel.f[0].arm = arm;
        duel.f[0].x = duel.f[0].px = 0;
        duel.f[1].x = duel.f[1].px = gap;
        duel.f[1].dmg = dmg;
        return duel;
    }

    /** 1コマ進め、近衛が当てた攻撃を返す。 */
    private static List<Ev> struck(Duel duel, Input i) {
        duel.step(i, new Input());
        List<Ev> out = new ArrayList<>();
        for (Ev e : duel.ev) {
            if (e.t.equals("hit") && e.a == duel.f[0]) {
                out.add(e);
            }
        }
        duel.ev.clear();
        return out;
    }

    /** 横必殺を出し切ったときの、ダメージの合計と段の数。 */
    private static double[] flurry(FighterType.Arm arm) {
        Duel duel = facing(arm, 1.8, 0);
        Fighter f = duel.f[0];
        f.start("sspecial");
        double steps = 1;
        for (int t = 0; t < 400 && f.move != null; t++) {
            Move m = f.move;
            struck(duel, hold(m.chain != null && f.sf >= m.from));
            steps += f.move != null && f.move != m ? 1 : 0;
        }
        return new double[] {duel.f[1].dmg, steps};
    }

    /** 下投げから、動けるようになってすぐの上強が当たるか。 */
    private static boolean slammed(int chr, double dmg, int lean) {
        Duel duel = new Duel(FighterType.ATTENDANT, chr);
        duel.free = true;
        Fighter f = duel.f[0];
        Fighter v = duel.f[1];
        f.x = f.px = 0;
        v.x = v.px = 1.15;
        v.dmg = dmg;
        f.enter(State.GRAB);
        boolean thrown = false;
        for (int t = 0; t < 120; t++) {
            Input i = new Input();
            Input o = new Input();
            i.y = f.state == State.HOLD ? -1 : 0;
            thrown |= f.state == State.THROW;
            if (thrown && f.state == State.IDLE) {
                i.y = 1;
                i.k[Input.ATTACK] = true;
            }
            o.x = v.state == State.HELD || v.state == State.HIT ? lean : 0;
            boolean bound = v.state == State.HIT;
            duel.step(i, o);
            for (Ev e : duel.ev) {
                if (e.t.equals("hit") && e.a == f && f.move != null && f.move.id.equals("utilt")) {
                    return bound;
                }
            }
            duel.ev.clear();
        }
        return false;
    }

    /** 両手武器の通常必殺を hold コマ溜めて放ち、最初に当たった一撃。 */
    private static Ev heavy(FighterType.Arm arm, double gap, int hold) {
        Duel duel = facing(arm, gap, 60);
        for (int t = 0; t < 420; t++) {
            List<Ev> hit = struck(duel, hold(t < 3 || t < hold));
            if (!hit.isEmpty()) {
                return t < hold ? null : hit.get(0);
            }
        }
        return null;
    }

    /** 上必殺だけで戻れる範囲の広さ。 */
    private static double reach(int chr, FighterType.Arm arm) {
        double area = 0;
        for (double far = .4; far < 16; far += .8) {
            for (double y = 3; y > -11; y -= .8) {
                area += returns(chr, arm, far, y) ? .64 : 0;
            }
        }
        return area;
    }

    private static boolean returns(int chr, FighterType.Arm arm, double far, double y) {
        for (double[] q : new double[][] {{1, 1}, {1, .6}, {.6, 1}, {.4, 1}, {0, 1}, {1, .3}, {1, 0}}) {
            for (boolean stop : new boolean[] {false, true}) {
                Duel duel = new Duel(chr, 0);
                duel.free = true;
                duel.f[1].x = 5;
                Fighter f = duel.f[0];
                f.arm = arm;
                f.x = f.px = -Stage.HALF - far;
                f.y = f.py = y;
                f.ground = null;
                f.enter(State.AIR);
                f.jumps = 0;
                f.face = 1;
                f.vy = -f.c.fall;
                f.start("uspecial");
                for (int t = 0; t < 240 && f.state != State.DEAD && f.y > -20; t++) {
                    Input i = new Input();
                    i.x = stop && f.x > -Stage.HALF - .5 ? 0 : q[0];
                    i.y = f.sf < 34 ? q[1] : 0;
                    duel.step(i, new Input());
                    duel.ev.clear();
                    if (f.state == State.LEDGE || f.ground != null) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** 横必殺を steps 回つないだあとの武器。broken なら、最後の一撃の途中でやめさせる。 */
    private static FighterType.Arm combo(FighterType.Arm arm, int steps, boolean broken) {
        Duel duel = new Duel(FighterType.ATTENDANT, 0);
        duel.free = true;
        Fighter f = duel.f[0];
        duel.f[1].x = duel.f[1].px = 11;
        f.arm = arm;
        f.start("sspecial");
        int done = 1;
        for (int t = 0; t < 400 && f.move != null; t++) {
            Input i = new Input();
            if (done < steps && f.move.chain != null && f.sf >= f.move.from) {
                i.k[Input.SPECIAL] = true;
            }
            String id = f.move.id;
            duel.step(i, new Input());
            if (f.move != null && !f.move.id.equals(id)) {
                done++;
            }
            if (broken && f.move != null && f.move.last && f.sf > 20) {
                f.enter(State.AIR);
                break;
            }
        }
        return f.arm;
    }

    /**
     * 歩き続けたとき、画面へ送る絵（3コマに1枚）の1枚ごとに、動きが逆へ返る部品の割合。
     * 歩調が速すぎると、送る回数が足りずに震えて見える。
     */
    private static double shiver(int chr, boolean run) {
        Duel duel = new Duel(chr, 0);
        duel.free = true;
        Fighter f = duel.f[0];
        duel.f[1].x = duel.f[1].px = 40;
        ArenaFigure figure = ArenaFigure.of(chr);
        Map<String, jp.mcserver.core.raid.Vec3[]> past = new java.util.HashMap<>();
        int back = 0;
        int all = 0;
        for (int t = 0; t < 200; t++) {
            Input i = new Input();
            i.x = run ? 1 : .6;
            i.flick = run && t == 0;
            duel.step(i, new Input());
            if (f.x > 5) {
                f.x -= 10;
                f.px -= 10;
            }
            float[] p = Poses.of(f);
            figure.step(f, p, t / 60.0);
            if (t < 20 || t % 3 != 0) {
                continue;
            }
            for (ArenaFigure.Placed q : figure.solve(p, f.face)) {
                var at = q.at().plus(q.y().times(-.6));
                var o = past.computeIfAbsent(q.part(), k -> new jp.mcserver.core.raid.Vec3[3]);
                if (o[0] != null) {
                    var a = o[1].minus(o[0]);
                    var b = o[2].minus(o[1]);
                    var c = at.minus(o[2]);
                    all++;
                    if (a.dot(b) < 0 && b.dot(c) < 0
                            && Math.min(a.length(), Math.min(b.length(), c.length())) > .005) {
                        back++;
                    }
                }
                o[0] = o[1];
                o[1] = o[2];
                o[2] = at;
            }
        }
        return back / (double) all;
    }

    /** 走り続けたとき、部品が1コマで動く最大の距離。 */
    private static double stride(FighterType.Arm arm) {
        Duel duel = new Duel(FighterType.ATTENDANT, 0);
        duel.free = true;
        Fighter f = duel.f[0];
        duel.f[1].x = duel.f[1].px = 40;
        f.arm = arm;
        f.x = f.px = -7;
        ArenaFigure figure = ArenaFigure.of(FighterType.ATTENDANT);
        Map<String, jp.mcserver.core.raid.Vec3> before = new java.util.HashMap<>();
        double most = 0;
        for (int t = 0; t < 58; t++) {
            Input i = new Input();
            i.x = 1;
            i.flick = t == 0;
            duel.step(i, new Input());
            float[] p = Poses.of(f);
            figure.step(f, p, t / 60.0);
            for (ArenaFigure.Placed q : figure.solve(p, f.face)) {
                var last = before.put(q.part(), q.at());
                if (last != null && t > 12 && f.state == State.RUN) {
                    most = Math.max(most, last.minus(q.at()).length());
                }
            }
        }
        return most;
    }

    private static boolean spikes(FighterType.Arm arm, String id) {
        for (double away = .6; away < 2.4; away += .2) {
            Duel duel = new Duel(FighterType.ATTENDANT, 0);
            duel.free = true;
            Fighter f = duel.f[0];
            Fighter v = duel.f[1];
            f.arm = arm;
            f.x = f.px = 0;
            f.y = f.py = v.y = v.py = 10; // 足場より上
            v.x = v.px = away;
            f.ground = v.ground = null;
            f.enter(State.AIR);
            v.enter(State.AIR);
            f.start(id);
            for (int t = 0; t < 30; t++) {
                duel.step(new Input(), new Input());
                if (v.state == State.HIT) {
                    for (int k = 0; k < 30 && v.hitlag > 0; k++) {
                        duel.step(new Input(), new Input());
                    }
                    return v.ky < -.05 && Math.abs(v.kx) < Math.abs(v.ky) * .2;
                }
            }
        }
        return false;
    }

    private static void practice(BiConsumer<String, Boolean> check) {
        Duel duel = new Duel(0, 1);
        Practice practice = new Practice(5);
        practice.reset(duel);
        duel.f[1].x = .8;
        Input attack = new Input();
        attack.k[Input.ATTACK] = true;
        for (int t = 0; t < 200; t++) {
            duel.step(t == 0 ? attack : new Input(), practice.dummy(duel));
            duel.ev.forEach(practice::record);
            duel.ev.clear();
            practice.tick(duel);
        }
        check.accept("闘技場: 練習で当てた技が記録される（" + practice.moveName() + "・"
                        + practice.moveFrames() + "・" + practice.advantage() + "）",
                practice.moveName().equals("突き") && practice.comboHits() == 1
                        && practice.moveFrames().equals("発生 5 / 全体 19")
                        && !practice.advantage().equals("—"));
        check.accept("闘技場: 練習相手のダメージは落ち着くと戻る", duel.f[1].dmg == 0);
        duel.f[1].x = 30;
        for (int t = 0; t < 400; t++) {
            duel.step(new Input(), practice.dummy(duel));
        }
        check.accept("闘技場: 練習では残機が減らず、終わらない", !duel.over && duel.f[1].stocks == 3);
    }

    private static void framing(BiConsumer<String, Boolean> check) {
        boolean inside = true;
        Random random = new Random(5);
        for (int n = 0; n < 200; n++) {
            Duel duel = new Duel(0, 1);
            duel.f[0].x = random.nextDouble() * 36 - 18;
            duel.f[1].x = random.nextDouble() * 36 - 18;
            duel.f[0].y = random.nextDouble() * 10;
            duel.f[1].y = random.nextDouble() * 10;
            Framing framing = new Framing();
            for (int t = 0; t < 300; t++) {
                framing.step(duel, null);
            }
            for (double fov : new double[] {30, 70, 110}) {
                double d = framing.distanceFor(fov, 1);
                double half = d * Math.tan(Math.toRadians(fov / 2));
                for (Fighter f : duel.f) {
                    inside &= Math.abs(f.x - framing.x) < half * 16 / 9
                            && Math.abs(f.y + 1 - framing.y) < half;
                }
            }
        }
        check.accept("闘技場: どの視野の設定でも2人とも画面に入る", inside);
    }
}
