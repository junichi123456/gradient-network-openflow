package jp.mcserver.plugin.arena;

import java.util.Arrays;
import java.util.stream.Collectors;
import jp.mcserver.core.arena.Fighter;
import jp.mcserver.core.arena.FighterType;
import jp.mcserver.core.arena.Input;
import jp.mcserver.core.arena.PadInput;
import jp.mcserver.core.arena.Pick;
import jp.mcserver.core.arena.Practice;

/** メニューの中身。 */
final class Pages {

    private static final String[] ACTIONS =
            {"ジャンプ", "攻撃", "必殺技", "ガード", "スマッシュ", "つかみ",
                    "小さくジャンプ"};
    private static final String[] BUTTONS = {"A", "B", "X", "Y", "LB", "RB", "LT", "RT", "BACK",
            "START", "L3", "R3"};
    private static final String[] JAPANESE = {"白槍の騎士", "幻影剣の騎士", "不帰の巡礼者", "覇権の狂王",
            "反骨裂きの騎士", "綻びの織女", "追憶の近衛"};

    private Pages() {
    }

    static String character(int chr) {
        return chr == Pick.RANDOM ? "ランダム" : FighterType.ALL[chr].name + "（" + JAPANESE[chr] + "）";
    }

    private static int turn(int value, int by, int size) {
        return Math.floorMod(value + by, size);
    }

    private static String yes(boolean on) {
        return on ? "する" : "しない";
    }

    static Menu main(FightModule module, Seat seat) {
        Settings set = seat.settings;
        Bout bout = seat.bout;
        boolean practice = bout.mode == Bout.Mode.PRACTICE;
        Menu menu = new Menu("FALLEN ARENA").back(() -> seat.open(null));
        if (practice) {
            menu.go("練習にもどる", () -> seat.open(null));
            menu.go("練習の設定", () -> seat.open(practice(module, seat)));
            menu.pick("自分のキャラ", () -> character(set.chr), by -> {
                set.chr = turn(set.chr, by, Pick.CHOICES);
                module.practice(seat, () -> main(module, seat).at(2));
            });
            menu.go("CPUと対戦", () -> seat.open(cpu(module, seat)));
            menu.go("ほかの人と対戦", () -> module.waiting(seat) ? "待つのをやめる"
                    : module.waitingCount() > 0 ? "相手が待っています" : "相手を待つ",
                    () -> module.toggleWait(seat), () -> true);
            menu.go("操作の設定", () -> seat.open(keys(module, seat, false)));
            menu.go("画面・音・コントローラー", () -> seat.open(view(module, seat)));
            menu.go("元の場所へ帰る", () -> module.leave(seat));
        } else {
            menu.go("対戦にもどる", () -> seat.open(null));
            menu.go("画面・音・コントローラー", () -> seat.open(view(module, seat)));
            menu.go("対戦をやめて練習へ", () -> module.practice(seat, null));
            menu.go("元の場所へ帰る", () -> module.leave(seat));
        }
        return menu;
    }

    private static Menu practice(FightModule module, Seat seat) {
        Settings set = seat.settings;
        Practice p = seat.bout.practice;
        return new Menu("練習の設定").back(() -> seat.open(main(module, seat).at(1)))
                .pick("相手の動き", () -> Practice.ACTIONS[p.action],
                        by -> p.action = turn(p.action, by, Practice.ACTIONS.length))
                .pick("相手のダメージ", () -> Practice.DAMAGES[p.damage],
                        by -> p.damage = turn(p.damage, by, Practice.DAMAGES.length))
                .pick("相手のキャラ", () -> character(set.rival), by -> {
                    set.rival = turn(set.rival, by, Pick.CHOICES);
                    module.practice(seat, () -> practice(module, seat).at(2));
                })
                .pick("CPUの強さ", () -> Integer.toString(set.level),
                        by -> set.level = turn(set.level - 1, by, 9) + 1)
                .pick("技の情報を出す", () -> yes(set.info), by -> set.info = !set.info)
                .go("位置を戻す", () -> {
                    seat.bout.reposition(seat);
                    seat.open(null);
                });
    }

    private static Menu cpu(FightModule module, Seat seat) {
        return cpuRows(module, seat, new Menu("CPUと対戦")
                .note("3回場外へ落とした方の勝ち。制限時間は5分")
                .back(() -> seat.open(main(module, seat).at(3))));
    }

    /** 続けて対戦する前に、キャラを選び直す画面。 */
    private static Menu again(FightModule module, Seat seat) {
        Settings set = seat.settings;
        Menu menu = new Menu("キャラクターを選ぶ").aside().back(() -> {
            module.cancelAgain(seat);
            seat.open(result(module, seat));
        });
        if (seat.bout.mode == Bout.Mode.CPU) {
            return cpuRows(module, seat, menu);
        }
        return menu.go("はじめる", () -> module.again(seat) ? "相手を待っています"
                        : module.rivalAgain(seat) ? "相手が待っています" : null,
                        () -> module.rematch(seat), () -> true)
                .pick("自分のキャラ", () -> character(set.chr),
                        by -> set.chr = turn(set.chr, by, Pick.CHOICES));
    }

    private static Menu cpuRows(FightModule module, Seat seat, Menu menu) {
        Settings set = seat.settings;
        return menu.go("はじめる", () -> module.versusCpu(seat))
                .pick("自分のキャラ", () -> character(set.chr),
                        by -> set.chr = turn(set.chr, by, Pick.CHOICES))
                .pick("相手のキャラ", () -> character(set.rival),
                        by -> set.rival = turn(set.rival, by, Pick.CHOICES))
                .pick("CPUの強さ", () -> Integer.toString(set.level),
                        by -> set.level = turn(set.level - 1, by, 9) + 1);
    }

    private static String pad(Seat seat, int action) {
        String own = Arrays.stream(seat.settings.pad.buttonsOf(action))
                .mapToObj(b -> b < BUTTONS.length ? BUTTONS[b] : "ボタン" + (b + 1))
                .collect(Collectors.joining("・"));
        return action == Input.SMASH ? "右スティック" + (own.isEmpty() ? "" : "・" + own)
                : own.isEmpty() ? "なし" : own;
    }

    private static String bound(Seat seat, int action, boolean waiting) {
        if (waiting) {
            return "割り当てるキーかボタンを押してください";
        }
        return (action == PadInput.HOP ? "—" : seat.keys.keyOf(action).label) + "  ／  " + pad(seat, action);
    }

    /**
     * 操作の設定。
     *
     * @param first はじめて入った人。ここで決めるまで先へ進めない
     */
    static Menu keys(FightModule module, Seat seat, boolean first) {
        int[] waiting = {-1};
        Menu menu = new Menu(first ? "FALLEN ARENA へようこそ — 操作を決めてください" : "操作の設定");
        menu.note("移動 A・D　　上入力 W　　下入力・しゃがむ S");
        menu.note("上下左右と組み合わせると、別の技になります");
        menu.note("コントローラー: 十字キーはその向きの強攻撃。小さくジャンプ＋攻撃で、その場に近い空中攻撃");
        if (first) {
            menu.go("この操作で練習をはじめる", () -> {
                seat.settings.ready = true;
                module.save(seat);
                seat.open(null);
            });
        } else {
            menu.back(() -> seat.open(main(module, seat).at(5)));
        }
        for (int k = 0; k < PadInput.COUNT; k++) {
            int action = k;
            menu.go(ACTIONS[k], () -> bound(seat, action, waiting[0] == action), () -> {
                waiting[0] = action;
                seat.bind(action, () -> waiting[0] = -1);
            }, () -> true);
        }
        menu.pick("W でもジャンプ", () -> yes(seat.keys.tapJump),
                by -> seat.keys.tapJump = !seat.keys.tapJump);
        menu.pick("スティックを弾いて攻撃でスマッシュ", () -> yes(seat.settings.pad.flickSmash),
                by -> seat.settings.pad.flickSmash = !seat.settings.pad.flickSmash);
        menu.go("初めの設定に戻す", () -> {
            seat.keys.reset();
            seat.settings.pad.reset();
        });
        menu.footer(() -> waiting[0] >= 0
                ? "使えるキー: スペース Shift Ctrl 左クリック 右クリック F 2 3 7 8（Q でやめる）"
                : "ためられるのは スペース・Shift・Ctrl・右クリック と、コントローラーです");
        return menu;
    }

    private static Menu view(FightModule module, Seat seat) {
        Settings set = seat.settings;
        return new Menu("画面・音・コントローラー")
                .note("マイクラの設定の「視野」と同じ数字を選んでください。30 が元のゲームに近い写り方です")
                .back(() -> seat.open(main(module, seat).at(seat.bout.practice == null ? 1 : 6)))
                .pick("視野", () -> Integer.toString(set.fov), by -> {
                    int at = 0;
                    for (int i = 0; i < Settings.FOV.length; i++) {
                        at = Settings.FOV[i] <= set.fov ? i : at;
                    }
                    set.fov = Settings.FOV[turn(at, by, Settings.FOV.length)];
                    seat.hud.fov(set.fov);
                })
                .pick("カメラの引き", () -> Math.round(set.zoom * 100) + "%",
                        by -> set.zoom = Math.clamp(Math.round(set.zoom * 10 + by) / 10.0, .7, 1.5))
                .pick("曲を流す", () -> yes(set.music), by -> set.music = !set.music)
                .footer(() -> !module.pads.running() ? "コントローラー: 受け口が閉じています"
                        : seat.link.connected() ? "コントローラー: つながっています"
                        : "コントローラー: 中継ツールに番号 " + set.code + " を入れるとつながります");
    }

    static Menu result(FightModule module, Seat seat) {
        Bout bout = seat.bout;
        Fighter winner = bout.duel.winner;
        Menu menu = new Menu(winner == null ? "引き分け" : bout.name(winner.idx) + " の勝ち").aside();
        for (int k = 0; k < 2; k++) {
            Fighter f = bout.duel.f[k];
            menu.note(bout.name(k) + "  残り " + Math.max(0, f.stocks) + "  " + (int) f.dmg + "%");
        }
        return menu.go("もう一度対戦する", () -> module.rivalAgain(seat) ? "相手が待っています" : null,
                        () -> seat.open(again(module, seat)), () -> true)
                .go("練習へもどる", () -> module.practice(seat, null))
                .go("元の場所へ帰る", () -> module.leave(seat));
    }
}
