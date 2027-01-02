package jp.mcserver.plugin.arena;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.UUID;
import jp.mcserver.core.arena.Input;
import jp.mcserver.core.arena.KeyInput;
import jp.mcserver.core.arena.PadInput;
import jp.mcserver.core.arena.Pick;
import org.bukkit.Location;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

/** 1人ぶんの設定と、預かっている持ち物。人ごとに1つのファイルへ書く。 */
final class Settings {

    /** 視野の選択肢。マイクラの設定画面と同じ数字を選んでもらう。 */
    static final int[] FOV = {30, 40, 50, 60, 70, 80, 90, 100, 110};
    private static final Random RANDOM = new java.security.SecureRandom();
    /** 人数を書いていなかったころのキャラの数。 */
    private static final int FIRST_CAST = 6;

    final KeyInput keys = new KeyInput();
    final PadInput pad = new PadInput();
    /** 操作の設定を一度でも決めたか。まだなら、練習と設定以外を選べない。 */
    boolean ready;

    /** 選んだキャラ。{@link Pick#RANDOM} のこともある。 */
    int chr;
    int rival = 1;
    int level = 3;
    int fov = 70;
    double zoom = 1;
    boolean music = true;
    boolean info = true;
    /** コントローラーの中継ツールと結び付ける番号。 */
    int code;

    private final File file;
    private final YamlConfiguration yaml;

    Settings(File folder, UUID who) {
        file = new File(folder, who + ".yml");
        yaml = YamlConfiguration.loadConfiguration(file);
        ready = yaml.getBoolean("ready");
        // 「ランダム」はキャラの番号の次なので、キャラが増えると番号がずれる。書いたときの人数も見る
        int cast = yaml.getInt("cast", FIRST_CAST);
        chr = chosen(yaml.getInt("character", 0), cast);
        rival = chosen(yaml.getInt("rival", 1), cast);
        level = Math.clamp(yaml.getInt("level", 3), 1, 9);
        fov = Math.clamp(yaml.getInt("fov", 70), 30, 110);
        zoom = Math.clamp(yaml.getDouble("zoom", 1), .7, 1.5);
        music = yaml.getBoolean("music", true);
        info = yaml.getBoolean("info", true);
        code = yaml.getInt("code", 0);
        if (code < 100000 || code > 999999) {
            code = 100000 + RANDOM.nextInt(900000);
        }
        keys.tapJump = yaml.getBoolean("tap-jump");
        List<String> saved = yaml.getStringList("keys");
        if (saved.size() == Input.COUNT) {
            try {
                KeyInput.Key[] read = saved.stream().map(KeyInput.Key::valueOf)
                        .toArray(KeyInput.Key[]::new);
                keys.assign(read);
            } catch (IllegalArgumentException e) {
                keys.reset();
            }
        }
        pad.flickSmash = yaml.getBoolean("flick-smash");
        // 最小のジャンプができる前に書かれた設定。LB がスマッシュのままなら、新しい使い方へ移す
        boolean old = yaml.contains("pad.0") && !yaml.contains("pad." + PadInput.HOP);
        boolean moved = old && yaml.getIntegerList("pad." + Input.SMASH).equals(List.of(4));
        for (int k = 0; k < PadInput.COUNT; k++) {
            if (yaml.contains("pad." + k)) {
                pad.assign(k, yaml.getIntegerList("pad." + k).stream()
                        .mapToInt(Integer::intValue).toArray());
            }
        }
        if (moved) {
            pad.assign(Input.SMASH, new int[0]);
        } else if (old) {
            pad.assign(PadInput.HOP, new int[0]);
        }
    }

    private static int chosen(int saved, int cast) {
        return saved == cast ? Pick.RANDOM : Math.clamp(saved, 0, Pick.RANDOM);
    }

    void save() throws IOException {
        yaml.set("ready", ready);
        yaml.set("cast", Pick.RANDOM);
        yaml.set("character", chr);
        yaml.set("rival", rival);
        yaml.set("level", level);
        yaml.set("fov", fov);
        yaml.set("zoom", zoom);
        yaml.set("music", music);
        yaml.set("info", info);
        yaml.set("code", code);
        yaml.set("tap-jump", keys.tapJump);
        yaml.set("flick-smash", pad.flickSmash);
        String[] names = new String[Input.COUNT];
        for (int k = 0; k < Input.COUNT; k++) {
            names[k] = keys.keyOf(k).name();
        }
        for (int k = 0; k < PadInput.COUNT; k++) {
            yaml.set("pad." + k, Arrays.stream(pad.buttonsOf(k)).boxed().toList());
        }
        yaml.set("keys", List.of(names));
        yaml.save(file);
    }

    /** 持ち物を1つ預かり、いた場所を覚える。途中でサーバーが落ちても、次に入ったときに返せる。 */
    void deposit(Location home, ItemStack item, String mode, boolean flight) throws IOException {
        yaml.set("deposit.home", home);
        yaml.set("deposit.item", item);
        yaml.set("deposit.mode", mode);
        yaml.set("deposit.flight", flight);
        save();
    }

    boolean deposited() {
        return yaml.contains("deposit.mode");
    }

    Location home() {
        try {
            return yaml.getLocation("deposit.home");
        } catch (RuntimeException e) {
            return null; // もう無い次元
        }
    }

    ItemStack item() {
        return yaml.getItemStack("deposit.item");
    }

    String mode() {
        return yaml.getString("deposit.mode", "SURVIVAL");
    }

    boolean flight() {
        return yaml.getBoolean("deposit.flight");
    }

    void clearDeposit() throws IOException {
        yaml.set("deposit", null);
        save();
    }
}
