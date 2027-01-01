package jp.mcserver.core.arena;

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
     */
    private static final String ENDINGS = """
            13356k1 6003k1 6644k1 7691k1 4407k1 7274k0 6524k0 7014k0 7048k1 12463k0 6808k1 7914k0
            7708k1 7749k0 10305k0 4608k0 7389k0 8876k0 8468k1 5457k1 11119k1 7908k0 9839k0 9232k0
            6160k1 6869k0 9157k1 5845k1 6755k1 14843k0 6275k1 7175k1 8280k1 5281k0 5676k1 4605k1
            9620k1 4845k1 13668k1 10954k1 6384k0 10459k0 8242k0 5477k0 12063k1 7163k1 7242k1 11530k1
            7114k1 13908k0 8167k0 4161k0 5111k0 5950k0 11017k1 4853k1 6744k1 6540k1 6819k0 11316k1
            6078k0 7479k0 6256k1 7243k1 7069k1 8949k1 6350k1 7315k0 7451k1 13067k0 5882k0 6716k1
            4478k0 5691k0 3363k0 4762k0 5577k0 3870k1 4568k0 4208k0 5505k0 6218k0 4541k1 4274k0
            5128k1 5647k1 5621k1 7693k0 5268k0 5693k1 4831k1 5571k1 8012k1 8810k1 5888k1 5770k1
            3214k1 3338k0 4108k0 4192k0 3729k1 3610k0 4904k1 5983k0 5675k0 5222k0 5831k0 5579k1
            """;

    private ArenaTests() {
    }

    public static void run(BiConsumer<String, Boolean> check) {
        original(check);
        keys(check);
        pad(check);
        controls(check);
        soul(check);
        pick(check);
        figure(check);
        moving(check);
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

    private static void original(BiConsumer<String, Boolean> check) {
        DoubleSupplier before = Cpu.random;
        String[] endings = ENDINGS.trim().split("\\s+");
        int same = 0;
        Set<State> states = EnumSet.noneOf(State.class);
        Set<String> moves = new HashSet<>();
        for (int m = 0; m < endings.length; m++) {
            Cpu.random = sequence(1000 + m * 7919L);
            Duel duel = new Duel(m % 6, m / 6 % 6);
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
        for (int c = 0; c < MoveTable.MOVES.length; c++) {
            all += MoveTable.MOVES[c].size();
            for (String id : MoveTable.MOVES[c].keySet()) {
                if (!moves.contains(c + id)) {
                    unseen.add(c + id);
                }
            }
        }
        check.accept("闘技場: 照合で全キャラの技を通っている（" + moves.size() + "/" + all + " 残り" + unseen + "）",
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
    private static void figure(BiConsumer<String, Boolean> check) {
        for (int chr = 0; chr < FighterType.ALL.length; chr++) {
            FighterType type = FighterType.ALL[chr];
            ArenaFigure figure = ArenaFigure.of(chr);
            String weapon = new String[] {"槍", "剣", "鈴杖", "王笏", "槍", ""}[chr];
            double tip = 0;
            double grip = 0;
            double low = 99;
            double high = 0;
            double gap = 0;
            boolean proper = true;
            int parts = figure.pieces().size();
            Duel duel = new Duel(chr, chr == 0 ? 1 : 0);
            Fighter f = duel.f[0];
            for (Move move : MoveTable.MOVES[chr].values()) {
                for (int face : new int[] {1, -1}) {
                    f.start(move.id);
                    f.x = f.y = 0;
                    f.face = face;
                    for (int t = 0; t <= move.dur; t++) {
                        float[] p = Poses.eval(move, t);
                        Pt a = new Pt();
                        Pt b = new Pt();
                        Poses.weaponSeg(f, p, 0, 1, a, b);
                        List<ArenaFigure.Placed> placed = figure.solve(p, face);
                        for (ArenaFigure.Placed at : placed) {
                            double volume = at.x().cross(at.y()).dot(at.z());
                            proper &= Math.abs(volume - 1) < 1e-6;
                            if (at.part().equals(weapon)) {
                                // 巡礼者の杖は、切っ先が +Y で、握りより .36 先に原点がある
                                double top = (chr == 2 ? type.len - .36 : -type.len) * type.sc;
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
            float[] stand = MoveTable.POSES[chr].get("base");
            for (ArenaFigure.Placed at : figure.solve(stand, 1)) {
                if (at.part().endsWith("すね") || at.part().endsWith("脛")) {
                    // 巡礼者だけは、すねの先に足の高さが残る
                    double shin = new double[] {0.6 * 0.76, 0.5 * 0.9, 12.4 / 16 * 0.72 + 0.0855,
                            0.76 * 0.74 * 1.1, 0.75 * 0.7}[chr] * at.scale().y() / at.scale().x();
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
            String who = "闘技場: " + type.name + " ";
            check.accept(who + "の切っ先は当たり判定と重なる（ずれ " + tip + "）", tip < 1e-6);
            check.accept(who + "の握りも重なる（ずれ " + grip + "）", grip < 1e-6);
            check.accept(who + "の部品は裏返らず、抜けもない", proper);
            check.accept(String.format("%sは地面に立つ（足裏 %.3f）", who, low), Math.abs(low) < 0.06);
            check.accept(String.format("%sの頭は原作の高さにある（%.2f）", who, high),
                    high > 1.7 && high < (chr == 4 ? 2.9 : 2.4));
        }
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
                    // 立つ・歩く・走るあいだは、部品が1コマで飛ばない。織女の脚だけは歩幅が広いぶん速い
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
                    jump < (chr == 5 ? .45 : .34));
        }
        Cpu.random = usual;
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
