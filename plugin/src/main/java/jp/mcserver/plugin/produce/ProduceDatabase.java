package jp.mcserver.plugin.produce;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import jp.mcserver.core.produce.Crop;
import jp.mcserver.core.produce.Forecast;
import jp.mcserver.core.produce.PriceRule.Mark;
import jp.mcserver.core.produce.PriceRule.Tally;

/** 作物買取所の記録（{@code produce.db}）。価格の履歴・集計中の数・場所ごとの貯蔵量・窓口と看板。 */
final class ProduceDatabase implements AutoCloseable {

    /** 窓口や看板の場所。Hub を作り直しても残るよう、世界は名前で持つ。 */
    record Spot(String world, int x, int y, int z) {}

    private final Connection connection;

    private ProduceDatabase(Connection connection) {
        this.connection = connection;
    }

    static ProduceDatabase open(File folder) throws SQLException {
        if (!folder.exists() && !folder.mkdirs()) {
            throw new SQLException("データフォルダを作成できない: " + folder);
        }
        ProduceDatabase db = new ProduceDatabase(
                DriverManager.getConnection("jdbc:sqlite:" + new File(folder, "produce.db").getAbsolutePath()));
        try (Statement st = db.connection.createStatement()) {
            st.execute("PRAGMA journal_mode=WAL");
            st.execute("PRAGMA synchronous=NORMAL");
            st.execute("CREATE TABLE IF NOT EXISTS produce_state (key TEXT PRIMARY KEY, value INTEGER NOT NULL)");
            st.execute("""
                    CREATE TABLE IF NOT EXISTS produce_history (
                        cycle INTEGER NOT NULL, crop TEXT NOT NULL, price REAL NOT NULL, way INTEGER NOT NULL,
                        harvest REAL NOT NULL, stock REAL NOT NULL, sold REAL NOT NULL,
                        PRIMARY KEY (cycle, crop))""");
            st.execute("CREATE TABLE IF NOT EXISTS produce_stock (place TEXT PRIMARY KEY, counts TEXT NOT NULL)");
            st.execute("""
                    CREATE TABLE IF NOT EXISTS produce_earned (
                        player_uuid TEXT PRIMARY KEY, day INTEGER NOT NULL, exp INTEGER NOT NULL)""");
            st.execute("""
                    CREATE TABLE IF NOT EXISTS produce_fixtures (
                        world TEXT NOT NULL, x INTEGER NOT NULL, y INTEGER NOT NULL, z INTEGER NOT NULL,
                        kind TEXT NOT NULL, PRIMARY KEY (world, x, y, z))""");
        }
        return db;
    }

    @Override
    public void close() throws SQLException {
        connection.close();
    }

    long state(String key, long otherwise) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("SELECT value FROM produce_state WHERE key = ?")) {
            ps.setString(1, key);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getLong(1) : otherwise;
            }
        }
    }

    /** まとめて書く。途中で落ちても、半端な状態は残らない。 */
    interface Work {
        void run() throws SQLException;
    }

    void together(Work work) throws SQLException {
        connection.setAutoCommit(false);
        try {
            work.run();
            connection.commit();
        } catch (SQLException | RuntimeException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(true);
        }
    }

    void saveState(Map<String, Long> values) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("INSERT OR REPLACE INTO produce_state VALUES (?, ?)")) {
            for (Map.Entry<String, Long> entry : values.entrySet()) {
                ps.setString(1, entry.getKey());
                ps.setLong(2, entry.getValue());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    void saveCycle(int cycle, Crop crop, Mark mark, Tally tally) throws SQLException {
        try (PreparedStatement ps = connection
                .prepareStatement("INSERT OR REPLACE INTO produce_history VALUES (?, ?, ?, ?, ?, ?, ?)")) {
            ps.setInt(1, cycle);
            ps.setString(2, crop.name());
            ps.setDouble(3, mark.price());
            ps.setInt(4, mark.way());
            ps.setDouble(5, tally.harvest());
            ps.setDouble(6, tally.stock());
            ps.setDouble(7, tally.sold());
            ps.executeUpdate();
        }
    }

    /** 価格を決めるのに要る分だけ、古い順に読む。0サイクル目は初期値。 */
    Map<Crop, Forecast.Book> history(int from) throws SQLException {
        Map<Crop, Forecast.Book> books = new EnumMap<>(Crop.class);
        for (Crop crop : Crop.values()) {
            books.put(crop, new Forecast.Book(new ArrayList<>(), new ArrayList<>()));
        }
        try (PreparedStatement ps = connection.prepareStatement("SELECT * FROM produce_history WHERE cycle >= ? ORDER BY cycle")) {
            ps.setInt(1, from);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Forecast.Book book = books.get(Crop.valueOf(rs.getString("crop")));
                    book.marks().add(new Mark(rs.getDouble("price"), rs.getInt("way")));
                    if (rs.getInt("cycle") > 0) {
                        book.tallies().add(new Tally(rs.getDouble("harvest"), rs.getDouble("stock"), rs.getDouble("sold")));
                    }
                }
            }
        }
        return books;
    }

    Map<String, long[]> stock() throws SQLException {
        Map<String, long[]> found = new HashMap<>();
        try (Statement st = connection.createStatement();
                ResultSet rs = st.executeQuery("SELECT place, counts FROM produce_stock")) {
            while (rs.next()) {
                long[] counts = new long[Crop.values().length];
                String[] parts = rs.getString(2).split(",");
                for (int i = 0; i < counts.length && i < parts.length; i++) {
                    counts[i] = Long.parseLong(parts[i]);
                }
                found.put(rs.getString(1), counts);
            }
        }
        return found;
    }

    void saveStock(Collection<String> places, Map<String, long[]> stock) throws SQLException {
        try (PreparedStatement put = connection.prepareStatement("INSERT OR REPLACE INTO produce_stock VALUES (?, ?)");
                PreparedStatement drop = connection.prepareStatement("DELETE FROM produce_stock WHERE place = ?")) {
            for (String place : places) {
                long[] counts = stock.get(place);
                if (counts == null) {
                    drop.setString(1, place);
                    drop.addBatch();
                    continue;
                }
                StringBuilder text = new StringBuilder();
                for (long count : counts) {
                    text.append(text.isEmpty() ? "" : ",").append(count);
                }
                put.setString(1, place);
                put.setString(2, text.toString());
                put.addBatch();
            }
            put.executeBatch();
            drop.executeBatch();
        }
    }

    int earned(UUID player, long day) throws SQLException {
        try (PreparedStatement ps = connection
                .prepareStatement("SELECT exp FROM produce_earned WHERE player_uuid = ? AND day = ?")) {
            ps.setString(1, player.toString());
            ps.setLong(2, day);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }

    void saveEarned(UUID player, long day, int exp) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("INSERT OR REPLACE INTO produce_earned VALUES (?, ?, ?)")) {
            ps.setString(1, player.toString());
            ps.setLong(2, day);
            ps.setInt(3, exp);
            ps.executeUpdate();
        }
    }

    Map<Spot, String> fixtures() throws SQLException {
        Map<Spot, String> found = new HashMap<>();
        try (Statement st = connection.createStatement(); ResultSet rs = st.executeQuery("SELECT * FROM produce_fixtures")) {
            while (rs.next()) {
                found.put(new Spot(rs.getString(1), rs.getInt(2), rs.getInt(3), rs.getInt(4)), rs.getString(5));
            }
        }
        return found;
    }

    /** @param kind {@code null} なら外す */
    void saveFixture(Spot spot, String kind) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(kind == null
                ? "DELETE FROM produce_fixtures WHERE world = ? AND x = ? AND y = ? AND z = ?"
                : "INSERT OR REPLACE INTO produce_fixtures VALUES (?, ?, ?, ?, ?)")) {
            ps.setString(1, spot.world());
            ps.setInt(2, spot.x());
            ps.setInt(3, spot.y());
            ps.setInt(4, spot.z());
            if (kind != null) {
                ps.setString(5, kind);
            }
            ps.executeUpdate();
        }
    }
}
