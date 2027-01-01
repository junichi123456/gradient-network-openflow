package jp.mcserver.core.arena;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;

/**
 * コントローラーを対戦の入力へ直す。割り当て・スティックの遊び・はじき入力の判定は、
 * 元のゲーム（Fallen Arena）と同じである。
 */
public final class PadInput {

    /** 元のゲームの初期設定。並びは {@link Input#JUMP} から {@link Input#GRAB}。 */
    private static final int[][] DEFAULT = {{2, 3}, {0}, {1}, {6, 7}, {4}, {5}};

    /** 割り当てられないボタン（START と十字キー）。 */
    private static final int[] FIXED = {9, 12, 13, 14, 15};

    private final int[][] map = new int[Input.COUNT][];
    private final Deque<Double> tilt = new ArrayDeque<>();

    public PadInput() {
        reset();
    }

    public void reset() {
        for (int k = 0; k < map.length; k++) {
            map[k] = DEFAULT[k].clone();
        }
    }

    public int[] buttonsOf(int action) {
        return map[action].clone();
    }

    /** 割り当てを丸ごと入れる。元のゲームの設定ファイルや保存した設定から使う。 */
    public void assign(int action, int[] buttons) {
        int[] kept = Arrays.stream(buttons).filter(PadInput::assignable).distinct().toArray();
        if (kept.length > 0) {
            map[action] = kept;
        }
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
        int spare = map[action][0];
        for (int k = 0; k < map.length; k++) {
            if (k != action && Arrays.stream(map[k]).anyMatch(b -> b == button)) {
                int[] rest = Arrays.stream(map[k]).filter(b -> b != button).toArray();
                map[k] = rest.length == 0 ? new int[] {spare} : rest;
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
        double x = (pad.down(15) ? 1 : 0) - (pad.down(14) ? 1 : 0);
        double y = (pad.down(12) ? 1 : 0) - (pad.down(13) ? 1 : 0);
        boolean cross = x != 0 || y != 0;
        if (!cross) {
            x = pad.x();
            y = pad.y();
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
        }
        if (x != 0 || y != 0) {
            into.x = x;
            into.y = y;
            into.tapJump = false;
        }
        for (int k = 0; k < map.length; k++) {
            for (int button : map[k]) {
                into.k[k] |= pad.down(button);
            }
        }
        if (Math.hypot(pad.cx(), pad.cy()) > .6) { // 右スティックはその向きのスマッシュ
            boolean side = Math.abs(pad.cx()) > Math.abs(pad.cy());
            into.x = side ? Math.signum(pad.cx()) : 0;
            into.y = side ? 0 : Math.signum(pad.cy());
            into.k[Input.SMASH] = true;
            into.tapJump = false;
        }
        tilt.addLast(cross ? 0 : Math.sqrt(x * x + y * y));
        if (tilt.size() > 6) {
            tilt.removeFirst();
        }
        if (tilt.getLast() > .85 && tilt.getFirst() < .35) {
            into.flick = true;
        }
    }
}
