package jp.mcserver.plugin;

import org.bukkit.entity.Display;
import org.bukkit.util.Transformation;

/**
 * 表示エンティティの形を、少しずつ動いて見えるように変える。
 *
 * <p>補間の開始（{@code setInterpolationDelay}）は、値が同じでも毎回送られる。姿勢が変わらないのに
 * 送ると、描画側は直前の1歩を何度も再生し、<b>止まっているものが震えて見える</b>。
 * そのため、形が変わったときだけ送る。
 */
public final class Glide {

    private Glide() {
    }

    /** @param ticks 何tickかけて変わるか。0 ならその場で切り替える */
    public static void to(Display display, Transformation next, int ticks) {
        if (display.getTransformation().equals(next)) {
            return;
        }
        display.setInterpolationDelay(0);
        if (display.getInterpolationDuration() != ticks) {
            display.setInterpolationDuration(ticks);
        }
        display.setTransformation(next);
    }
}
