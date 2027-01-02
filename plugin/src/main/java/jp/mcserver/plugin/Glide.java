package jp.mcserver.plugin;

import org.bukkit.entity.Display;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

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
        boolean seen = next.getScale().lengthSquared() > 0;
        if (seen != display.getViewRange() > 0) {
            display.setViewRange(seen ? RANGE : 0);
        }
    }

    /** 見えている物の、描く距離の倍率。 */
    private static final float RANGE = 4;

    /**
     * 見えなくする。大きさを 0 にするだけでは、描画側は面を全部積んでから捨てるので軽くならない。
     * 描く距離も 0 にして、積む前に外す。次に {@link #to} で大きさを与えると戻る。
     */
    public static void hide(Display display) {
        to(display, new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(),
                new Quaternionf()), 0);
    }
}
