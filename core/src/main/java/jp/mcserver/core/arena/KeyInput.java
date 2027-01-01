package jp.mcserver.core.arena;

import java.util.Arrays;

/**
 * マイクラの操作を対戦の入力へ直す。
 *
 * <p>マイクラから届くのは1秒20回だが、対戦は60コマで進む。1回の届けを3コマに使い、
 * <b>押してすぐ離した操作も必ず1回は「押した」になる</b>ように覚えておく。
 */
public final class KeyInput {

    /** サーバーへ届くキー。 */
    public enum Key {
        SPACE("スペース", true), SHIFT("Shift", true), CTRL("Ctrl", true),
        LEFT("左クリック", false), RIGHT("右クリック", true), F("F", false),
        TWO("数字 2", false), THREE("数字 3", false), SEVEN("数字 7", false),
        EIGHT("数字 8", false);

        public final String label;
        /** 押し続けているかどうかが届くか。届かないキーでは、ためる技をためられない。 */
        public final boolean holds;

        Key(String label, boolean holds) {
            this.label = label;
            this.holds = holds;
        }
    }

    private static final Key[] DEFAULT =
            {Key.SPACE, Key.LEFT, Key.RIGHT, Key.SHIFT, Key.CTRL, Key.F};

    private final Key[] map = DEFAULT.clone();
    private final boolean[] held = new boolean[Key.values().length];
    private final boolean[] tapped = new boolean[Key.values().length];
    private boolean left;
    private boolean right;
    private boolean up;
    private boolean down;
    private boolean leftTap;
    private boolean rightTap;
    private boolean upTap;
    private boolean downTap;
    /** 上入力（W）でもジャンプするか。 */
    public boolean tapJump;

    public void reset() {
        System.arraycopy(DEFAULT, 0, map, 0, map.length);
        tapJump = false;
    }

    public Key keyOf(int action) {
        return map[action];
    }

    /**
     * 割り当て直す。すでに使っている動作とは入れ替える。
     *
     * @return 割り当てられたか。ガードが、押し続けられないキーになる組み合わせは断る
     */
    public boolean bind(int action, Key key) {
        boolean taken = action != Input.SHIELD && map[Input.SHIELD] == key;
        if (!(action == Input.SHIELD ? key : taken ? map[action] : map[Input.SHIELD]).holds) {
            return false;
        }
        for (int k = 0; k < map.length; k++) {
            if (k != action && map[k] == key) {
                map[k] = map[action];
            }
        }
        map[action] = key;
        return true;
    }

    /** 割り当てを丸ごと入れる。重なりがあるか、ガードを押し続けられないなら入れない。 */
    public void assign(Key[] keys) {
        if (keys.length == map.length && Arrays.stream(keys).distinct().count() == map.length
                && keys[Input.SHIELD].holds) {
            System.arraycopy(keys, 0, map, 0, map.length);
        }
    }

    public void press(Key key) {
        held[key.ordinal()] = true;
        tapped[key.ordinal()] = true;
    }

    public void release(Key key) {
        held[key.ordinal()] = false;
    }

    /** 押したことだけが分かり、離したことは届かないキー（左クリック・F・数字）。 */
    public void tap(Key key) {
        tapped[key.ordinal()] = true;
    }

    public void move(boolean left, boolean right, boolean up, boolean down) {
        leftTap |= left;
        rightTap |= right;
        upTap |= up;
        downTap |= down;
        this.left = left;
        this.right = right;
        this.up = up;
        this.down = down;
    }

    /** 押しているものを全部離した扱いにする。 */
    public void clear() {
        Arrays.fill(held, false);
        Arrays.fill(tapped, false);
        move(false, false, false, false);
        leftTap = rightTap = upTap = downTap = false;
    }

    /** いまの状態を1コマぶんとして読む。1回の届けの終わりに {@link #settle} を呼ぶ。 */
    public Input read() {
        Input i = new Input();
        i.assist = true;
        i.x = (right || rightTap ? 1 : 0) - (left || leftTap ? 1 : 0);
        i.y = up || upTap ? 1 : down || downTap ? -1 : 0;
        i.tapJump = tapJump && i.y > 0;
        for (int k = 0; k < map.length; k++) {
            i.k[k] = held[map[k].ordinal()] || tapped[map[k].ordinal()];
        }
        return i;
    }

    /** 押した記録を消す。 */
    public void settle() {
        Arrays.fill(tapped, false);
        leftTap = rightTap = upTap = downTap = false;
    }
}
