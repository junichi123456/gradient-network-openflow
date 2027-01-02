package jp.mcserver.plugin.arena;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Consumable;
import io.papermc.paper.datacomponent.item.consumable.ItemUseAnimation;
import java.io.IOException;
import java.util.List;
import jp.mcserver.core.arena.Framing;
import jp.mcserver.core.arena.Input;
import jp.mcserver.core.arena.KeyInput;
import jp.mcserver.core.arena.PadState;
import net.kyori.adventure.key.Key;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.SoundCategory;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

/**
 * 遊んでいる1人ぶんの席。操作の受け取り、カメラ、画面の文字、預かった持ち物を受け持つ。
 *
 * <p>本人の体は舞台の外の小部屋に立たせたまま動かさない。画面だけを、舞台を横から写すカメラへ移す。
 */
final class Seat {

    /** 手に持たせる道具の場所。この番号が選ばれ続けるので、ほかの番号キーは「押した」と分かる。 */
    static final int HAND = 4;
    /**
     * カメラの見下ろす角度。向きは 360/256 度刻みでしか送れず、引き具合に合わせて変えると
     * 画面が上下に跳ねる。元のゲームの範囲（3.3〜4.7度）の中の、ちょうど送れる値に固定する。
     */
    private static final double PITCH = 3 * 360 / 256.0;
    /** 画面が移ってから、次の操作を受け付けるまで（tick）。押し続けや連打で先へ進むのを防ぐ。 */
    private static final int PAUSE = 7;
    private static final int DPAD = 0xf << 12;
    private static final int START = 1 << 9;
    private static final int BACK = 1 << 8;

    final Player player;
    final Settings settings;
    final KeyInput keys;
    final PadServer.Link link;
    final Plugin plugin;
    Bout bout;
    Hud hud;
    private ItemDisplay camera;
    private org.bukkit.Input last;
    private Menu menu;
    private int binding = -1;
    private Runnable onBound;
    private int bindWait;
    private int padHeld;
    /** メニューを閉じたときに押していたボタン。離すまで対戦へ渡さない。 */
    private int padMuted;
    private int padDirection;
    private int settled;
    private int ignoreSwing = -1;
    /** この tick までは、メニューの操作を受け付けない。 */
    private int quietUntil;
    private int rightAt;
    private List<Sounds.Track> songs = List.of();
    private Sounds.Track song;
    private int songIndex;
    private int songLeft;

    Seat(Plugin plugin, Player player, Settings settings, PadServer.Link link) {
        this.plugin = plugin;
        this.player = player;
        this.settings = settings;
        this.keys = settings.keys;
        this.link = link;
    }

    // ------------------------------------------------------------ 出入り

    /** 持ち物を1つ預かり、体を小部屋へ移す。 */
    boolean enter(Location box) throws IOException {
        ItemStack held = player.getInventory().getItem(HAND);
        settings.deposit(player.getLocation(), held, player.getGameMode().name(),
                player.getAllowFlight());
        player.leaveVehicle();
        player.closeInventory();
        if (!jp.mcserver.plugin.AttireWearer.move(player, box)) {
            settings.clearDeposit();
            return false;
        }
        player.getInventory().setItem(HAND, controller());
        player.getInventory().setHeldItemSlot(HAND);
        player.setGameMode(GameMode.ADVENTURE);
        player.setAllowFlight(true);
        player.setFlying(false);
        player.setInvisible(true);
        player.setCollidable(false);
        player.setFallDistance(0);
        return true;
    }

    /** 席を移る。対戦相手と同じ舞台へ行くとき。 */
    void move(Location box) {
        dropCamera();
        jp.mcserver.plugin.AttireWearer.move(player, box);
        settled = 0;
    }

    /** 預かったものを返す。次に入ったときに片付ける場合にも使う。 */
    static void giveBack(Plugin plugin, Player player, Settings settings, boolean home) {
        player.getInventory().setItem(HAND, settings.item());
        player.setInvisible(false);
        player.setCollidable(true);
        Location at = settings.home();
        if (home) {
            jp.mcserver.plugin.AttireWearer.move(player, at != null && at.getWorld() != null ? at
                    : plugin.getServer().getWorlds().get(0).getSpawnLocation());
        }
        player.setGameMode(GameMode.valueOf(settings.mode()));
        player.setAllowFlight(settings.flight()
                || player.getGameMode() == GameMode.CREATIVE
                || player.getGameMode() == GameMode.SPECTATOR);
        try {
            // 先に本人のデータを書き、そのあとで預かりの記録を消す。逆だと途中で落ちたときに失う
            player.saveData();
            settings.clearDeposit();
        } catch (IOException e) {
            plugin.getLogger().warning("闘技場の記録を消せませんでした: " + e.getMessage());
        }
    }

    void leave(boolean home) {
        dropCamera();
        giveBack(plugin, player, settings, home);
    }

    /** 本人が抜けたとき。持ち物だけ戻し、場所と遊び方は次に入ったときに戻す。 */
    void abandon() {
        player.getInventory().setItem(HAND, settings.item());
        dropCamera();
    }

    /** 右クリックを押し続けられる道具。姿は無い。 */
    @SuppressWarnings("UnstableApiUsage")
    private static ItemStack controller() {
        ItemStack stack = new ItemStack(Material.PAPER);
        stack.setData(DataComponentTypes.ITEM_MODEL, Key.key("minecraft", "air"));
        stack.setData(DataComponentTypes.ITEM_NAME,
                net.kyori.adventure.text.Component.text("闘技場の操作"));
        stack.setData(DataComponentTypes.CONSUMABLE, Consumable.consumable()
                .consumeSeconds(36000).animation(ItemUseAnimation.NONE)
                .hasConsumeParticles(false)
                .build());
        stack.editPersistentDataContainer(c -> c.set(marker(),
                org.bukkit.persistence.PersistentDataType.BOOLEAN, true));
        return stack;
    }

    private static NamespacedKey marker() {
        return new NamespacedKey("raidplugin", "arena_controller");
    }

    static boolean isController(ItemStack stack) {
        return stack != null && stack.hasItemMeta()
                && stack.getPersistentDataContainer().has(marker());
    }

    // ------------------------------------------------------------ カメラ

    private void dropCamera() {
        music(List.of(), 0);
        if (camera != null) {
            if (player.isOnline()) {
                Wire.look(player, player);
                Wire.quickClicks(player, false);
            }
            hud.remove();
            camera.remove();
            camera = null;
            hud = null;
            settled = 0;
        }
    }

    boolean ready() {
        return camera != null;
    }

    Location ear() {
        return camera.getLocation();
    }

    /** カメラを置く。体を移した直後は客側の準備ができていないので、少し待ってから切り替える。 */
    void film(Location origin, Framing framing, double shake) {
        Location at = spot(origin, framing, shake);
        if (camera == null) {
            if (settled++ < 8) {
                return;
            }
            camera = origin.getWorld().spawn(at, ItemDisplay.class, e -> {
                e.setVisibleByDefault(false);
                e.setPersistent(false);
                e.setTeleportDuration(1);
            });
            player.showEntity(plugin, camera);
            hud = new Hud(plugin, player, camera, settings.fov);
            settled = 0;
            return;
        }
        camera.teleport(at);
        // 何かの拍子に客側だけ戻ることがあるため、ときどき送り直す
        if (++settled == 3 || settled % 40 == 0) {
            Wire.look(player, camera);
            if (settled == 3) {
                Wire.quickClicks(player, true);
            }
        }
    }

    private Location spot(Location origin, Framing framing, double shake) {
        double distance = framing.distanceFor(settings.fov, settings.zoom);
        double rise = distance * Math.tan(Math.toRadians(PITCH));
        Location at = origin.clone().add(framing.x + (Math.random() - .5) * shake,
                framing.lookY + rise + (Math.random() - .5) * shake, distance);
        at.setYaw(180);
        at.setPitch((float) PITCH + .001f);
        return at;
    }

    // ------------------------------------------------------------ 曲

    /**
     * 流したい曲の組を毎tick伝える。同じ組のうちは止めずに続け、終われば次の曲へ移る。
     *
     * @param set   曲の組。空なら止める
     * @param first 最初に流す曲。2人対戦で同じ曲にそろえるために渡す
     */
    void music(List<Sounds.Track> set, int first) {
        if (!settings.music || camera == null) {
            set = List.of();
        }
        if (set.equals(songs) && (set.isEmpty() || --songLeft > 0)) {
            return;
        }
        if (song != null) {
            player.stopSound(song.key(), SoundCategory.RECORDS);
        }
        songIndex = set.equals(songs) ? songIndex + 1 : first;
        songs = set;
        song = set.isEmpty() ? null : set.get(Math.floorMod(songIndex, set.size()));
        if (song != null) {
            songLeft = song.ticks();
            player.playSound(ear(), song.key(), SoundCategory.RECORDS, 1, 1);
        }
    }

    // ------------------------------------------------------------ 操作

    void input(org.bukkit.Input now) {
        boolean up = now.isForward();
        boolean down = now.isBackward();
        boolean left = now.isLeft();
        boolean right = now.isRight();
        if (menu != null) {
            if (up && (last == null || !last.isForward())) {
                menuMove(-1);
            }
            if (down && (last == null || !last.isBackward())) {
                menuMove(1);
            }
            if (left && (last == null || !last.isLeft())) {
                menuSide(-1);
            }
            if (right && (last == null || !last.isRight())) {
                menuSide(1);
            }
        }
        last = now;
        keys.move(left, right, up, down);
        hold(KeyInput.Key.SPACE, now.isJump());
        hold(KeyInput.Key.SHIFT, now.isSneak());
        hold(KeyInput.Key.CTRL, now.isSprint());
    }

    private final boolean[] down = new boolean[KeyInput.Key.values().length];

    /** 押している・離したが届くキー。変わったときだけ働く。 */
    void hold(KeyInput.Key key, boolean pressed) {
        if (down[key.ordinal()] == pressed) {
            return;
        }
        down[key.ordinal()] = pressed;
        if (!pressed) {
            keys.release(key);
        } else if (!menuKey(key)) {
            keys.press(key);
        }
    }

    void pressRight() {
        rightAt = plugin.getServer().getCurrentTick();
        hold(KeyInput.Key.RIGHT, true);
    }

    /** 右クリックを押している扱いか。押した直後は、サーバー側の手がまだ上がっていない。 */
    boolean rightHeld() {
        return down[KeyInput.Key.RIGHT.ordinal()]
                && plugin.getServer().getCurrentTick() > rightAt + 1;
    }

    /** 押したことだけが届くキー。 */
    void tap(KeyInput.Key key) {
        if (!menuKey(key)) {
            keys.tap(key);
        }
    }

    void swing() {
        // 道具を捨てる操作（Q）のあと、客側は腕も振る。攻撃とは数えない
        if (ignoreSwing != plugin.getServer().getCurrentTick()) {
            tap(KeyInput.Key.LEFT);
        }
    }

    void menuPressed() {
        ignoreSwing = plugin.getServer().getCurrentTick();
        if (binding >= 0) {
            endBinding(false);
        } else if (quiet(true)) {
            return;
        } else if (menu == null) {
            bout.openMenu(this);
        } else {
            menuBack();
        }
    }

    /** メニューが開いているときのキー。使ったら true。 */
    private boolean menuKey(KeyInput.Key key) {
        if (binding >= 0) {
            if (bindWait <= 0) {
                boolean done = binding < Input.COUNT && keys.bind(binding, key);
                endBinding(done);
            }
            return true;
        }
        if (menu == null) {
            return false;
        }
        if (quiet(key == KeyInput.Key.LEFT)) {
            return true;
        }
        switch (key) {
            case SPACE, LEFT -> menuOk();
            case SHIFT -> menuBack();
            default -> { }
        }
        return true;
    }

    private void menuMove(int by) {
        if (binding < 0 && menu != null && !quiet(false)) {
            menu.move(by);
            sound("move");
        }
    }

    private void menuSide(int by) {
        if (binding < 0 && menu != null && !quiet(false)) {
            sound(menu.side(by) ? "move" : "no");
        }
    }

    /**
     * 画面が移った直後か。
     *
     * @param repeats 押しているあいだ何度も届く操作。届くうちは、離すまで待ち続ける
     */
    private boolean quiet(boolean repeats) {
        int now = plugin.getServer().getCurrentTick();
        if (now >= quietUntil) {
            return false;
        }
        if (repeats) {
            quietUntil = Math.max(quietUntil, now + 4);
        }
        return true;
    }

    private void menuOk() {
        sound(menu.ok() ? "ok" : "no");
    }

    private void menuBack() {
        sound(menu.goBack() ? "ok" : "no");
    }

    void sound(String name) {
        if (ready()) {
            bout.sounds().play(player, ear(), name, 0);
        }
    }

    /** 次に押したキーかボタンを、その動作へ割り当てる。 */
    void bind(int action, Runnable after) {
        binding = action;
        bindWait = 3;
        onBound = after;
    }

    boolean isBinding() {
        return binding >= 0;
    }

    private void endBinding(boolean done) {
        binding = -1;
        sound(done ? "ok" : "no");
        onBound.run();
    }

    Menu menu() {
        return menu;
    }

    /** 開く。null で閉じる。押しっぱなしのものが、切り替わった先で働かないようにする。 */
    void open(Menu next) {
        open(next, PAUSE);
    }

    /** @param pause 別の画面へ移ったとき、操作を受け付けるまでの間。同じ画面の描き直しでは待たない */
    void open(Menu next, int pause) {
        if (next == null || menu == null || !next.title().equals(menu.title())) {
            quietUntil = plugin.getServer().getCurrentTick() + pause;
        }
        menu = next;
        keys.clear();
        padMuted = padHeld;
    }

    // ------------------------------------------------------------ コントローラー

    /** 1コマぶんの入力。メニューが開いている間は何も押していないことにする。 */
    Input read() {
        PadState pad = link.poll();
        boolean open = menu != null;
        padMenu(pad);
        Input i = keys.read();
        if (open || menu != null) {
            return new Input();
        }
        padMuted &= pad.buttons();
        settings.pad.read(new PadState(pad.buttons() & ~padMuted, pad.x(), pad.y(), pad.cx(),
                pad.cy()), i);
        return i;
    }

    private void padMenu(PadState pad) {
        int pressed = pad.buttons() & ~padHeld;
        padHeld = pad.buttons();
        int direction = Math.abs(pad.x()) < .6 && Math.abs(pad.y()) < .6 ? 0
                : Math.abs(pad.x()) > Math.abs(pad.y()) ? pad.x() < 0 ? 1 << 14 : 1 << 15
                : pad.y() > 0 ? 1 << 12 : 1 << 13;
        pressed |= direction & ~padDirection;
        padDirection = direction;
        if (binding >= 0) {
            int buttons = pressed & ~DPAD;
            if (bindWait <= 0 && buttons != 0) {
                padMuted = padHeld;
                endBinding(settings.pad.bind(binding, Integer.numberOfTrailingZeros(buttons)));
            }
            return;
        }
        if ((pressed & START) != 0) {
            menuPressed();
            ignoreSwing = -1;
            return;
        }
        if (menu == null) {
            if ((pressed & BACK) != 0) {
                bout.reposition(this);
            }
            return;
        }
        if (quiet(false)) {
            return;
        }
        if ((pressed & 1 << 12) != 0) {
            menuMove(-1);
        } else if ((pressed & 1 << 13) != 0) {
            menuMove(1);
        } else if ((pressed & 1 << 14) != 0) {
            menuSide(-1);
        } else if ((pressed & 1 << 15) != 0) {
            menuSide(1);
        } else if ((pressed & 1) != 0) {
            menuOk();
        } else if ((pressed & 2) != 0) {
            menuBack();
        }
    }

    /** 1tickの終わり。 */
    void settle() {
        keys.settle();
        if (bindWait > 0) {
            bindWait--;
        }
        if (player.getInventory().getHeldItemSlot() != HAND) {
            player.getInventory().setHeldItemSlot(HAND);
        }
    }
}
