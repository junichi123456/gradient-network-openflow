package jp.mcserver.plugin.arena;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

/**
 * 客側の画面だけを変える通信。Paper の公開 API に無いため、サーバー本体のクラスを名前で呼ぶ。
 *
 * <p>サーバー側の状態は変えない。本体の作りが変わって呼べなくなったときは {@link #available} が
 * false になり、闘技場を開かない。
 */
final class Wire {

    private static Constructor<?> camera;
    private static Constructor<?> gameEvent;
    private static Object changeMode;
    private static Field connection;
    private static Method send;
    private static String problem;

    static {
        try {
            String game = "net.minecraft.network.protocol.game.";
            Class<?> entity = Class.forName("net.minecraft.world.entity.Entity");
            camera = Class.forName(game + "ClientboundSetCameraPacket").getConstructor(entity);
            Class<?> event = Class.forName(game + "ClientboundGameEventPacket");
            Class<?> type = Class.forName(game + "ClientboundGameEventPacket$Type");
            gameEvent = event.getConstructor(type, float.class);
            changeMode = event.getField("CHANGE_GAME_MODE").get(null);
            connection = Class.forName("net.minecraft.server.level.ServerPlayer")
                    .getField("connection");
            send = connection.getType().getMethod("send",
                    Class.forName("net.minecraft.network.protocol.Packet"));
        } catch (ReflectiveOperationException | LinkageError e) {
            problem = e.toString();
        }
    }

    private Wire() {
    }

    static boolean available() {
        return problem == null;
    }

    static String problem() {
        return problem;
    }

    /** 画面を、その実体の目から見たものにする。本人を渡すと元に戻る。 */
    static void look(Player player, Entity through) {
        try {
            send(player, camera.newInstance(handle(through)));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * 客側にだけ、遊び方がクリエイティブだと伝える（false なら本当の遊び方へ戻す）。
     *
     * <p>空振りのあと、客側はクリエイティブ以外では左クリックをしばらく受け付けない。
     * 攻撃ボタンとして使うと連打が抜けるため、それを避ける。サーバー側は変えないので、
     * 持ち物を出すことなどはできない。
     */
    static void quickClicks(Player player, boolean on) {
        try {
            int mode = on ? 1 : player.getGameMode().getValue();
            send(player, gameEvent.newInstance(changeMode, (float) mode));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void send(Player player, Object packet) throws ReflectiveOperationException {
        send.invoke(connection.get(handle(player)), packet);
    }

    private static Object handle(Entity entity) throws ReflectiveOperationException {
        return entity.getClass().getMethod("getHandle").invoke(entity);
    }
}
