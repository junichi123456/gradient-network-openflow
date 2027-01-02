package jp.mcserver.plugin;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;

/**
 * 個体のモデルが入ったリソースパックを、参加した人へ配る。
 *
 * <p><b>jar と同じ中身のパックが必ず届くようにするためである。</b>各自が手で入れる方式では、
 * 古いパックが残っていると新しい個体の番号が無く、別の部品（幻の武器など）の寄せ集めに見える。
 *
 * <p>配信の窓口は、既定ではこの PC の中からしか繋がらない空きポートに開く。外からの参加者へ
 * 配るときは、設定の {@code resource-pack.port} に開放済みのポートを書く。
 */
final class RaidPack implements Listener {

    /** 送り直しても重ならないよう、固定の識別子を使う。 */
    private static final UUID ID = UUID.fromString("6c1d6f0e-3f0b-4c57-9a3e-7d1f1f6a2b41");

    private static final String PROMPT = "レイドの個体を表示するために必要です";

    private final RaidPlugin plugin;
    private final Set<UUID> loaded = new HashSet<>();
    private byte[] content;
    private byte[] hash;
    private HttpServer server;
    private ExecutorService workers;
    private boolean open;

    RaidPack(RaidPlugin plugin) {
        this.plugin = plugin;
    }

    void enable() {
        int port = plugin.getConfig().getInt("resource-pack.port", 0);
        open = port > 0;
        try (InputStream in = plugin.getResource("resourcepack.zip")) {
            if (in == null) {
                plugin.getLogger().warning("jar にリソースパックが入っていません。配布は行いません");
                return;
            }
            content = in.readAllBytes();
            hash = MessageDigest.getInstance("SHA-1").digest(content);
            server = HttpServer.create(open ? new InetSocketAddress(port)
                    : new InetSocketAddress(InetAddress.getByName("127.0.0.1"), 0), 0);
        } catch (IOException | NoSuchAlgorithmException failed) {
            plugin.getLogger().warning("リソースパックを配れません: " + failed.getMessage());
            return;
        }
        workers = Executors.newFixedThreadPool(2, task -> {
            Thread thread = new Thread(task, "raid-pack");
            thread.setDaemon(true);
            return thread;
        });
        server.setExecutor(workers);
        server.createContext(path(), this::serve);
        server.start();
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        plugin.getLogger().info("リソースパックを配ります（" + content.length / 1024 + " KB）");
    }

    void disable() {
        if (server != null) {
            server.stop(0);
            workers.shutdownNow();
            server = null;
        }
    }

    /** 中身が変われば名前も変わるため、古いものが使い回されない。 */
    private String path() {
        return "/" + HexFormat.of().formatHex(hash) + ".zip";
    }

    private void serve(HttpExchange exchange) throws IOException {
        try (exchange) {
            boolean head = exchange.getRequestMethod().equals("HEAD");
            if (!head && !exchange.getRequestMethod().equals("GET")) {
                exchange.sendResponseHeaders(405, -1);
                return;
            }
            exchange.getResponseHeaders().set("Content-Type", "application/zip");
            exchange.sendResponseHeaders(200, head ? -1 : content.length);
            if (!head) {
                exchange.getResponseBody().write(content);
            }
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        InetSocketAddress from = player.getAddress();
        String host = "127.0.0.1";
        if (open) {
            // その人がサーバーへ繋ぐのに使った名前なら、配信の窓口にも届く
            InetSocketAddress used = player.getVirtualHost();
            if (used == null) {
                return;
            }
            host = used.getHostString();
        } else if (from == null || !from.getAddress().isLoopbackAddress()) {
            return;
        }
        player.addResourcePack(ID, "http://" + host + ":" + server.getAddress().getPort() + path(),
                hash, PROMPT, false);
    }

    @EventHandler
    public void onStatus(PlayerResourcePackStatusEvent event) {
        if (!ID.equals(event.getID())) {
            return;
        }
        Player player = event.getPlayer();
        switch (event.getStatus()) {
            case SUCCESSFULLY_LOADED -> {
                loaded.add(player.getUniqueId());
                plugin.useAuthoredModels();
            }
            case DECLINED -> player.sendMessage("§eリソースパックを断ったため、レイドの個体が正しく表示されません。\n"
                    + "§7サーバー一覧でこのサーバーを選び「編集」→「サーバーリソースパック: 有効」にして入り直してください");
            case FAILED_DOWNLOAD, FAILED_RELOAD, INVALID_URL -> player.sendMessage(
                    "§eリソースパックを読み込めませんでした（" + event.getStatus()
                            + "）。入り直しても直らなければ、この文をそのまま知らせてください");
            default -> { }
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        loaded.remove(event.getPlayer().getUniqueId());
    }

    /** 描いたモデルが見えない状態で出そうとしていれば知らせる。 */
    void warnIfMissing(Player player) {
        if (server != null && !loaded.contains(player.getUniqueId())) {
            player.sendMessage("§eあなたの画面には最新のリソースパックが入っていません。形が崩れて見えます。\n"
                    + "§7入り直して、リソースパックの確認が出たら「はい」を選んでください");
        }
    }
}
