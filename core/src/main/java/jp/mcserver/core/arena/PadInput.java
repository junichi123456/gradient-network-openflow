package jp.mcserver.core.arena;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;

/**
 * コントローラーを対戦の入力へ直す。スティックの遊びとはじき入力の判定は、元のゲーム
 * （Fallen Arena）と同じである。割り当ては次の3つが違う。
 *
 * <ul>
 *   <li>十字キーは移動ではなく、その向きの強攻撃
 *   <li>LB はスマッシュではなく、最小のジャンプ
 *   <li>スティックをはじいて攻撃を押しても、スマッシュにしない（{@link #flickSmash} で戻せる）
 * </ul>
 */
public final class PadInput {

    /** 最小のジャンプ。{@link Input} の動作のうしろに続く、コントローラーだけの動作。 */
    public static final int HOP = Input.COUNT;
    public static final int COUNT = HOP + 1;

    /** 初めの設定。並びは {@link Input#JUMP} から {@link Input#GRAB}、{@link #HOP}。 */
    private static final int[][] DEFAULT = {{2, 3}, {0}, {1}, {6, 7}, {}, {5}, {4}};

    /** 割り当てられないボタン（START と十字キー）。 */
    private static final int[] FIXED = {9, 12, 13, 14, 15};

    private final int[][] map = new int[COUNT][];
    private final Deque<Double> tilt = new ArrayDeque<>();

    /** はじいてすぐ攻撃を押すと、スマッシュにするか。 */
    public boolean flickSmash;

    public PadInput() {
        reset();
    }

    public void reset() {
        for (int k = 0; k < map.length; k++) {
            map[k] = DEFAULT[k].clone();
        }
        flickSmash = false;
    }

    public int[] buttonsOf(int action) {
        return map[action].clone();
    }

    /** 割り当てを丸ごと入れる。保存した設定から使う。空なら、どのボタンも使わない。 */
    public void assign(int action, int[] buttons) {
        map[action] = Arrays.stream(buttons).filter(PadInput::assignable).distinct().toArray();
    }

    /**
     * 1つのボタンへ割り当て直す。すでに使っている動作とは入れ替える。
     *
     * @return 割り当てられたか
     */
    public boolean bind(int action, int button) {
        if (!assignable(button)) {
            return false;
        }
        int[] spare = Arrays.copyOf(map[action], Math.min(1, map[action].length));
        for (int k = 0; k < map.length; k++) {
            if (k != action && Arrays.stream(map[k]).anyMatch(b -> b == button)) {
                int[] rest = Arrays.stream(map[k]).filter(b -> b != button).toArray();
                map[k] = rest.length == 0 ? spare : rest;
            }
        }
        map[action] = new int[] {button};
        return true;
    }

    private static boolean assignable(int button) {
        return button >= 0 && button < 32 && Arrays.stream(FIXED).noneMatch(b -> b == button);
    }

    /** 1コマぶんを読み、into へ重ねる。何も倒していないときは into の向きを変えない。 */
    public void read(PadState pad, Input into) {
        into.tx = (pad.down(15) ? 1 : 0) - (pad.down(14) ? 1 : 0);
        into.ty = (pad.down(12) ? 1 : 0) - (pad.down(13) ? 1 : 0);
        double x = pad.x();
        double y = pad.y();
        double l = Math.sqrt(x * x + y * y);
        if (l < .22) {
            x = 0;
            y = 0;
        } else {
            double m = Math.min(1, (l - .22) / .66);
            x = x / l * m;
            y = y / l * m;
            // 横が強いときは、上下の技に化けないようにする
            if (Math.abs(x) > Math.abs(y)) {
                y = Calc.clamp(y, -.45, .45);
            }
        }
        if (x != 0 || y != 0) {
            into.x = x;
            into.y = y;
            into.tapJump = false;
        }
        for (int k = 0; k < map.length; k++) {
            for (int button : map[k]) {
                if (k == HOP) {
                    into.hop |= pad.down(button);
                } else {
                    into.k[k] |= pad.down(button);
                }
            }
        }
        if (Math.hypot(pad.cx(), pad.cy()) > .6) { // 右スティックはその向きのスマッシュ
            boolean side = Math.abs(pad.cx()) > Math.abs(pad.cy());
            into.x = side ? Math.signum(pad.cx()) : 0;
            into.y = side ? 0 : Math.signum(pad.cy());
            into.k[Input.SMASH] = true;
            into.tapJump = false;
        }
        tilt.addLast(Math.sqrt(x * x + y * y));
        if (tilt.size() > 6) {
            tilt.removeFirst();
        }
        if (flickSmash && tilt.getLast() > .85 && tilt.getFirst() < .35) {
            into.flick = true;
        }
    }
}
