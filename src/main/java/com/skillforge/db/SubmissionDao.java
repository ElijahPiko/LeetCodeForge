package com.skillforge.db;

import com.skillforge.model.Submission;
import org.springframework.stereotype.Component;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Component
public class SubmissionDao {

    private final DatabaseManager db;

    public SubmissionDao(DatabaseManager db) {
        this.db = db;
    }

    public void insert(Submission s) {
        String sql = "INSERT INTO submissions (problem_id, topic, difficulty, passed, time_spent_seconds, code) " +
                     "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
            ps.setInt(1, s.getProblemId());
            ps.setString(2, s.getTopic());
            ps.setString(3, s.getDifficulty());
            ps.setInt(4, s.isPassed() ? 1 : 0);
            ps.setInt(5, s.getTimeSpentSeconds());
            ps.setString(6, s.getCode());
            ps.executeUpdate();
        } catch (SQLException e) {
            e.printStackTrace();
        }
    }

    /** 获取题目最早的一次提交记录 */
    public Submission findFirstByProblemId(int problemId) {
        String sql = "SELECT * FROM submissions WHERE problem_id = ? ORDER BY submitted_at ASC LIMIT 1";
        try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
            ps.setInt(1, problemId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return mapRow(rs);
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return null;
    }

    /** 判断题目是否"一次做对"：只有一次提交且通过 */
    public boolean isOneShotPass(int problemId) {
        String sql = "SELECT COUNT(*) AS cnt, SUM(passed) AS total_passed FROM submissions WHERE problem_id = ?";
        try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
            ps.setInt(1, problemId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                int count = rs.getInt("cnt");
                int passed = rs.getInt("total_passed");
                return count == 1 && passed == 1;
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return false;
    }

    /** 获取所有"一次做对"的题目 ID 列表 */
    public List<Integer> findOneShotPassProblemIds() {
        List<Integer> ids = new ArrayList<>();
        String sql = "SELECT problem_id FROM submissions GROUP BY problem_id " +
                     "HAVING COUNT(*) = 1 AND SUM(passed) = 1";
        try (Statement stmt = db.getConnection().createStatement()) {
            ResultSet rs = stmt.executeQuery(sql);
            while (rs.next()) ids.add(rs.getInt("problem_id"));
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return ids;
    }

    /** 获取某道题的平均耗时（秒） */
    public double getAverageTimeByProblemId(int problemId) {
        String sql = "SELECT AVG(time_spent_seconds) FROM submissions WHERE problem_id = ?";
        try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
            ps.setInt(1, problemId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return rs.getDouble(1);
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }

    /** 获取某分类的平均耗时（秒） */
    public double getAverageTimeByTopic(String topic) {
        String sql = "SELECT AVG(time_spent_seconds) FROM submissions WHERE topic = ?";
        try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
            ps.setString(1, topic);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return rs.getDouble(1);
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }

    public List<Submission> findByTopic(String topic) {
        List<Submission> result = new ArrayList<>();
        String sql = "SELECT * FROM submissions WHERE topic = ? ORDER BY submitted_at DESC";
        try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
            ps.setString(1, topic);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) result.add(mapRow(rs));
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return result;
    }

    public List<Submission> findAll() {
        List<Submission> result = new ArrayList<>();
        String sql = "SELECT s.*, p.title AS problem_title FROM submissions s " +
                     "LEFT JOIN problems p ON s.problem_id = p.id " +
                     "ORDER BY s.submitted_at DESC LIMIT 500";
        try (Statement stmt = db.getConnection().createStatement()) {
            ResultSet rs = stmt.executeQuery(sql);
            while (rs.next()) {
                Submission s = mapRow(rs);
                try { s.setProblemTitle(rs.getString("problem_title")); } catch (Exception ignored) {}
                result.add(s);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return result;
    }

    public List<Submission> findRecent(int limit) {
        List<Submission> result = new ArrayList<>();
        String sql = "SELECT s.*, p.title AS problem_title FROM submissions s " +
                     "LEFT JOIN problems p ON s.problem_id = p.id " +
                     "ORDER BY s.submitted_at DESC LIMIT ?";
        try (PreparedStatement ps = db.getConnection().prepareStatement(sql)) {
            ps.setInt(1, limit);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Submission s = mapRow(rs);
                try { s.setProblemTitle(rs.getString("problem_title")); } catch (Exception ignored) {}
                result.add(s);
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return result;
    }

    public int countByTopic(String topic) {
        String sql = "SELECT COUNT(*) FROM submissions WHERE topic = ?";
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
        String sql = "SELECT COUNT(*) FROM submissions";
        try (Statement stmt = db.getConnection().createStatement()) {
            ResultSet rs = stmt.executeQuery(sql);
            if (rs.next()) return rs.getInt(1);
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return 0;
    }

    private Submission mapRow(ResultSet rs) throws SQLException {
        Submission s = new Submission();
        s.setId(rs.getInt("id"));
        s.setProblemId(rs.getInt("problem_id"));
        s.setTopic(rs.getString("topic"));
        s.setDifficulty(rs.getString("difficulty"));
        s.setPassed(rs.getInt("passed") == 1);
        s.setTimeSpentSeconds(rs.getInt("time_spent_seconds"));
        s.setCode(rs.getString("code"));
        String ts = rs.getString("submitted_at");
        if (ts != null) s.setSubmittedAt(LocalDateTime.parse(ts.replace(" ", "T")));
        return s;
    }
}
