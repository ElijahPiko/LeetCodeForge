package com.skillforge.db;

import com.skillforge.config.AppConfig;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import javax.annotation.PreDestroy;
import java.sql.*;

@Component
public class DatabaseManager {

    private Connection connection;

    @PostConstruct
    public void init() {
        try {
            Class.forName("org.sqlite.JDBC");
            connection = DriverManager.getConnection("jdbc:sqlite:" + AppConfig.dbPath);
            initTables();
        } catch (Exception e) {
            System.err.println("数据库初始化失败: " + e.getMessage());
            e.printStackTrace();
        }
    }

    public Connection getConnection() {
        return connection;
    }

    private void initTables() throws SQLException {
        try (Statement stmt = connection.createStatement()) {
            stmt.execute(
                "CREATE TABLE IF NOT EXISTS problems (" +
                "  id INTEGER PRIMARY KEY," +
                "  title TEXT NOT NULL," +
                "  title_slug TEXT UNIQUE," +
                "  difficulty TEXT CHECK(difficulty IN ('Easy','Medium','Hard'))," +
                "  topic TEXT NOT NULL," +
                "  leetcode_url TEXT," +
                "  description TEXT," +
                "  cached_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP," +
                "  refreshed INTEGER DEFAULT 0" +
                ")"
            );
            stmt.execute(
                "CREATE TABLE IF NOT EXISTS submissions (" +
                "  id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "  problem_id INTEGER NOT NULL," +
                "  topic TEXT NOT NULL," +
                "  difficulty TEXT NOT NULL," +
                "  passed INTEGER NOT NULL," +
                "  time_spent_seconds INTEGER NOT NULL," +
                "  code TEXT," +
                "  submitted_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP," +
                "  FOREIGN KEY(problem_id) REFERENCES problems(id)" +
                ")"
            );
            stmt.execute(
                "CREATE TABLE IF NOT EXISTS config (" +
                "  key TEXT PRIMARY KEY," +
                "  value TEXT" +
                ")"
            );
            // 兼容旧数据库：添加 refreshed 列
            try {
                stmt.execute("ALTER TABLE problems ADD COLUMN refreshed INTEGER DEFAULT 0");
            } catch (SQLException ignored) {}
        }
    }

    /** 读取配置 */
    public String getConfig(String key) {
        String sql = "SELECT value FROM config WHERE key = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, key);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return rs.getString("value");
        } catch (SQLException e) { /* ignore */ }
        return null;
    }

    /** 写入配置 */
    public void setConfig(String key, String value) {
        String sql = "INSERT OR REPLACE INTO config (key, value) VALUES (?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, key);
            ps.setString(2, value);
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    @PreDestroy
    public void close() {
        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }
}
