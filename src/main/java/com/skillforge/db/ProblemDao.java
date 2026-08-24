package com.skillforge.db;

import com.skillforge.model.Problem;
import org.springframework.stereotype.Component;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

@Component
public class ProblemDao {

    private final DatabaseManager db;

    public ProblemDao(DatabaseManager db) {
        this.db = db;
    }

    public void insertOrUpdate(Problem p) {
        String sql = "INSERT INTO problems (id, title, title_slug, difficulty, topic, leetcode_url, description) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?) " +
                     "ON CONFLICT(title_slug) DO UPDATE SET " +
                     "  difficulty = excluded.difficulty, " +
                     "  topic = excluded.topic, " +
                     "  leetcode_url = excluded.leetcode_url, " +
                     "  description = excluded.description";
        try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
            ps.setInt(1, p.getId());
            ps.setString(2, p.getTitle());
            ps.setString(3, p.getTitleSlug());
            ps.setString(4, p.getDifficulty());
            ps.setString(5, p.getTopic());
            ps.setString(6, p.getLeetcodeUrl());
            ps.setString(7, p.getDescription());
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public void batchInsert(List<Problem> problems) {
        String sql = "INSERT OR IGNORE INTO problems (id, title, title_slug, difficulty, topic, leetcode_url, refreshed) " +
                     "VALUES (?, ?, ?, ?, ?, ?, 1)";
        try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
            for (Problem p : problems) {
                ps.setInt(1, p.getId());
                ps.setString(2, p.getTitle());
                ps.setString(3, p.getTitleSlug());
                ps.setString(4, p.getDifficulty());
                ps.setString(5, p.getTopic());
                ps.setString(6, p.getLeetcodeUrl());
                ps.addBatch();
            }
            ps.executeBatch();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    /** 刷新操作时强制更新（覆盖已有数据） */
    public void batchRefresh(List<Problem> problems) {
        String sql = "INSERT OR REPLACE INTO problems (id, title, title_slug, difficulty, topic, leetcode_url, refreshed) " +
                     "VALUES (?, ?, ?, ?, ?, ?, 1)";
        try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
            for (Problem p : problems) {
                ps.setInt(1, p.getId());
                ps.setString(2, p.getTitle());
                ps.setString(3, p.getTitleSlug());
                ps.setString(4, p.getDifficulty());
                ps.setString(5, p.getTopic());
                ps.setString(6, p.getLeetcodeUrl());
                ps.addBatch();
            }
            ps.executeBatch();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    public List<Problem> findByTopic(String topic) {
        List<Problem> result = new ArrayList<>();
        String sql = "SELECT * FROM problems WHERE topic = ? ORDER BY difficulty, title";
        try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
            ps.setString(1, topic);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) result.add(mapRow(rs));
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return result;
    }

    /** 获取某分类下未被"一次做对"排除的题目 */
    public List<Problem> findAvailableByTopic(String topic, List<Integer> excludedIds) {
        List<Problem> result = new ArrayList<>();
        if (excludedIds.isEmpty()) {
            return findByTopic(topic);
        }
        String placeholders = String.join(",", excludedIds.stream().map(i -> "?").toArray(String[]::new));
        String sql = "SELECT * FROM problems WHERE topic = ? AND id NOT IN (" + placeholders + ") ORDER BY difficulty, title";
        try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
            ps.setString(1, topic);
            for (int i = 0; i < excludedIds.size(); i++) {
                ps.setInt(i + 2, excludedIds.get(i));
            }
            ResultSet rs = ps.executeQuery();
            while (rs.next()) result.add(mapRow(rs));
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return result;
    }

    public List<Problem> findAll() {
        List<Problem> result = new ArrayList<>();
        String sql = "SELECT * FROM problems ORDER BY topic, difficulty";
        try (Statement stmt = db.getConnection().createStatement()) {
            ResultSet rs = stmt.executeQuery(sql);
            while (rs.next()) result.add(mapRow(rs));
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return result;
    }

    public Problem findById(int id) {
        String sql = "SELECT * FROM problems WHERE id = ?";
        try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
            ps.setInt(1, id);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return mapRow(rs);
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public Problem findBySlug(String slug) {
        String sql = "SELECT * FROM problems WHERE title_slug = ?";
        try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
            ps.setString(1, slug);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return mapRow(rs);
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    public int countByTopic(String topic) {
        String sql = "SELECT COUNT(*) FROM problems WHERE topic = ?";
        try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
            ps.setString(1, topic);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return rs.getInt(1);
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }

    public int countAll() {
        String sql = "SELECT COUNT(*) FROM problems";
        try (Statement stmt = db.getConnection().createStatement()) {
            ResultSet rs = stmt.executeQuery(sql);
            if (rs.next()) return rs.getInt(1);
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }

    private Problem mapRow(ResultSet rs) throws SQLException {
        Problem p = new Problem();
        p.setId(rs.getInt("id"));
        p.setTitle(rs.getString("title"));
        p.setTitleSlug(rs.getString("title_slug"));
        p.setDifficulty(rs.getString("difficulty"));
        p.setTopic(rs.getString("topic"));
        p.setLeetcodeUrl(rs.getString("leetcode_url"));
        p.setDescription(rs.getString("description"));
        return p;
    }
}
