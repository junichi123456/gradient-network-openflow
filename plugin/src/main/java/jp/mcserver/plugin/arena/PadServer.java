package jp.mcserver.plugin.arena;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;
import jp.mcserver.core.arena.PadState;

/**
 * コントローラーの中継ツールからの受け口。
 *
 * <p>マイクラ本体はコントローラーを読まないため、遊ぶ人の PC で動く小さなツールが1秒60回読み、
 * ここへ送る。どの人のものかは、画面に出す6桁の番号で見分ける。
 *
 * <p>届く形（18バイト）: {@code 'F' 'A'}・版・空き・番号(int)・通し番号(int)・ボタン(short)・
 * 左右のスティック x y x y(byte, -127〜127)。返すのは {@code 'F' 'A'}・結果の3バイトで、
 * 結果は 1 つながった、0 その番号の人がいない。
 */
final class PadServer {

    static final int SIZE = 18;
    private static final long LOST = 500;

    /** 1人ぶんの受け皿。 */
    static final class Link {
        private final Deque<PadState> queue = new ArrayDeque<>();
        private PadState last = PadState.NONE;
        private int sequence;
        private long heard;

        private synchronized void push(int seq, PadState state) {
            long now = System.currentTimeMillis();
            // 並びが入れ替わって届いた古いものは捨てる。ツールを開き直したときは数え直す
            if (seq <= sequence && now - heard < LOST) {
                return;
            }
            sequence = seq;
            heard = now;
            queue.addLast(state);
            while (queue.size() > 6) {
                queue.removeFirst();
            }
        }

        /** 1コマぶん取り出す。届いていなければ直前のまま。 */
        synchronized PadState poll() {
            if (!connected()) {
                queue.clear();
                last = PadState.NONE;
            } else if (!queue.isEmpty()) {
                last = queue.removeFirst();
                if (queue.size() > 3) { // たまり過ぎたら追いつく。押した記録は残す
                    PadState skipped = queue.removeFirst();
                    last = new PadState(last.buttons() | skipped.buttons(), skipped.x(),
                            skipped.y(), skipped.cx(), skipped.cy());
                }
            }
            return last;
        }

        synchronized boolean connected() {
            return System.currentTimeMillis() - heard < LOST;
        }
    }

    private final Logger logger;
    private final Map<Integer, Link> links = new ConcurrentHashMap<>();
    private DatagramSocket socket;

    PadServer(Logger logger) {
        this.logger = logger;
    }

    /** @param everywhere false なら、サーバーと同じ PC からだけ受ける */
    void start(int port, boolean everywhere) {
        if (port <= 0) {
            return;
        }
        try {
            socket = new DatagramSocket(everywhere ? new InetSocketAddress(port)
                    : new InetSocketAddress(InetAddress.getLoopbackAddress(), port));
        } catch (IOException e) {
            logger.warning("コントローラーの受け口 " + port + " を開けませんでした: " + e.getMessage());
            return;
        }
        Thread.ofPlatform().daemon().name("arena-pad").start(this::listen);
    }

    boolean running() {
        return socket != null && !socket.isClosed();
    }

    Link join(int code) {
        return links.computeIfAbsent(code, c -> new Link());
    }

    void leave(int code) {
        links.remove(code);
    }

    private void listen() {
        byte[] buffer = new byte[64];
        DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
        while (running()) {
            try {
                packet.setLength(buffer.length);
                socket.receive(packet);
                if (packet.getLength() != SIZE || buffer[0] != 'F' || buffer[1] != 'A') {
                    continue;
                }
                ByteBuffer in = ByteBuffer.wrap(buffer, 4, SIZE - 4);
                Link link = links.get(in.getInt());
                int seq = in.getInt();
                if (link != null) {
                    link.push(seq, new PadState(in.getShort() & 0xffff, in.get() / 127.0,
                            in.get() / 127.0, in.get() / 127.0, in.get() / 127.0));
                }
                if (seq % 30 == 0) {
                    byte[] reply = {'F', 'A', (byte) (link == null ? 0 : 1)};
                    socket.send(new DatagramPacket(reply, reply.length,
                            packet.getSocketAddress()));
                }
            } catch (IOException e) {
                // 閉じられたか、返事が相手に届かなかっただけ。受け続ける
            }
        }
    }

    void stop() {
        if (socket != null) {
            socket.close();
        }
    }
}
