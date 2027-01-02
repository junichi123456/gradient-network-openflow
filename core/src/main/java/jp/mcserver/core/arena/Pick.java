package jp.mcserver.core.arena;

import java.util.random.RandomGenerator;

/**
 * 選んだキャラと、実際に出るキャラ。「ランダム」を選ぶと、対戦のたびに引き直す。
 *
 * @param choice 選んだもの。{@link #RANDOM} か、キャラの番号
 * @param chr    実際に出るキャラの番号
 */
public record Pick(int choice, int chr) {

    /** 「ランダム」を表す番号。キャラの番号のすぐ次。 */
    public static final int RANDOM = FighterType.ALL.length;
    /** 選べるものの数。 */
    public static final int CHOICES = RANDOM + 1;

    public static Pick of(int choice, RandomGenerator random) {
        return new Pick(choice, choice == RANDOM ? random.nextInt(RANDOM) : choice);
    }

    /** 選び直していなければ同じキャラのまま。練習で相手だけ替えたとき、自分まで替わらないようにする。 */
    public Pick keep(int choice, RandomGenerator random) {
        return this.choice == choice ? this : of(choice, random);
    }
}
