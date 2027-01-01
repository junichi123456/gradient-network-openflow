package jp.mcserver.core.arena;

/**
 * コントローラーの1コマぶんの状態。中継ツールから届く。
 *
 * <p>ボタンの番号は標準配置で、0 A・1 B・2 X・3 Y・4 LB・5 RB・6 LT・7 RT・8 BACK・9 START・
 * 10 L3・11 R3・12 上・13 下・14 左・15 右。スティックは -1〜1、上が正。
 */
public record PadState(int buttons, double x, double y, double cx, double cy) {

    public static final PadState NONE = new PadState(0, 0, 0, 0, 0);

    public boolean down(int button) {
        return (buttons >> button & 1) != 0;
    }
}
