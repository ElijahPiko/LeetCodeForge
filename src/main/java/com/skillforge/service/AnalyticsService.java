package com.skillforge.service;

import com.skillforge.config.AppConfig;
import com.skillforge.db.ProblemDao;
import com.skillforge.db.SubmissionDao;
import com.skillforge.model.Problem;
import com.skillforge.model.Submission;
import com.skillforge.model.TopicMastery;

import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class AnalyticsService {

    private final SubmissionDao submissionDao;
    private final ProblemDao problemDao;

    public AnalyticsService(SubmissionDao submissionDao, ProblemDao problemDao) {
        this.submissionDao = submissionDao;
        this.problemDao = problemDao;
    }

    /**
     * 将提交记录的 topic 归一化到 AppConfig 中的标准分类名。
     * 容错处理：编码损坏(cn ?)、子串匹配、从 problems 表回溯。
     */
    private String normalizeTopic(Submission s) {
        String topic = s.getTopic();
        if (topic == null) topic = "";
        String trimmed = topic.trim();

        // 1. 精确匹配
        for (String std : AppConfig.TOPIC_NAMES) {
            if (std.equals(trimmed)) return std;
        }

        // 2. 子串匹配（处理可能的截断）
        for (String std : AppConfig.TOPIC_NAMES) {
            if (std.contains(trimmed) || trimmed.contains(std)) return std;
        }

        // 3. 前 N 字节匹配（中文 UTF-8 3字节，但可能截断为2/1字节）
        byte[] rawBytes = trimmed.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        for (String std : AppConfig.TOPIC_NAMES) {
            byte[] stdBytes = std.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            // 匹配前导非 ? 字节序列
            int matchLen = 0;
            for (int i = 0; i < Math.min(rawBytes.length, stdBytes.length); i++) {
                if (rawBytes[i] == stdBytes[i] && rawBytes[i] != 0x3f) matchLen++;
                else break;
            }
            if (matchLen >= 3) return std; // 至少匹配一个完整中文字符
        }

        // 4. 从 problems 表回溯（应对 topic 完全损坏为 ???）
        if (s.getProblemId() > 0) {
            Problem p = problemDao.findById(s.getProblemId());
            if (p != null && p.getTopic() != null) {
                String pt = p.getTopic().trim();
                for (String std : AppConfig.TOPIC_NAMES) {
                    if (std.equals(pt)) return std;
                }
            }
        }

        return "未分类";
    }

    /** 计算所有分类的掌握度 (0-100) */
    public Map<String, Double> calculateMasteryMap() {
        Map<String, Double> masteryMap = new LinkedHashMap<>();
        List<Submission> all = submissionDao.findAll();

        // 初始化所有分类
        for (String topic : AppConfig.TOPIC_NAMES) {
            masteryMap.put(topic, 0.0);
        }

        if (all.isEmpty()) return masteryMap;

        // 用归一化后的 topic 分组
        Map<String, List<Submission>> byTopic = new LinkedHashMap<>();
        for (String topic : AppConfig.TOPIC_NAMES) {
            byTopic.put(topic, new ArrayList<>());
        }
        for (Submission s : all) {
            String normTopic = normalizeTopic(s);
            byTopic.computeIfAbsent(normTopic, k -> new ArrayList<>()).add(s);
        }

        for (String topic : AppConfig.TOPIC_NAMES) {
            List<Submission> subs = byTopic.getOrDefault(topic, Collections.emptyList());
            if (subs.isEmpty()) continue;

            int total = subs.size();
            long passed = subs.stream().filter(Submission::isPassed).count();
            double passRate = (double) passed / total;

            double passScore = passRate * 60.0;
            double volumeScore = Math.min((double) total / 10.0, 1.0) * 15.0;

            long hardCount = subs.stream()
                    .filter(s -> "Hard".equals(s.getDifficulty()) && s.isPassed()).count();
            long mediumCount = subs.stream()
                    .filter(s -> "Medium".equals(s.getDifficulty()) && s.isPassed()).count();
            double diffScore = Math.min((hardCount * 3.0 + mediumCount * 1.0) / 10.0, 1.0) * 10.0;

            double avgTime = subs.stream().mapToInt(Submission::getTimeSpentSeconds).average().orElse(600);
            double timeScore = Math.max(0, 1.0 - avgTime / 1800.0) * 15.0;

            double mastery = passScore + volumeScore + diffScore + timeScore;
            mastery = Math.min(mastery, 100.0);
            masteryMap.put(topic, Math.round(mastery * 10.0) / 10.0);
        }

        return masteryMap;
    }

    public List<TopicMastery> getAllTopicMastery() {
        Map<String, Double> masteryMap = calculateMasteryMap();
        List<Submission> all = submissionDao.findAll();
        Map<String, List<Submission>> byTopic = new LinkedHashMap<>();
        for (Submission s : all) {
            String norm = normalizeTopic(s);
            byTopic.computeIfAbsent(norm, k -> new ArrayList<>()).add(s);
        }

        List<TopicMastery> result = new ArrayList<>();
        for (String topic : AppConfig.TOPIC_NAMES) {
            List<Submission> subs = byTopic.getOrDefault(topic, Collections.emptyList());
            TopicMastery tm = new TopicMastery(topic);
            tm.setTotalAttempts(subs.size());
            if (!subs.isEmpty()) {
                long passed = subs.stream().filter(Submission::isPassed).count();
                tm.setPassedAttempts((int) passed);
                tm.setPassRate(Math.round((double) passed / subs.size() * 1000.0) / 10.0);
                tm.setAverageTimeSec(
                    Math.round(subs.stream().mapToInt(Submission::getTimeSpentSeconds).average().orElse(0) * 10.0) / 10.0
                );
            }
            tm.setMasteryScore(masteryMap.getOrDefault(topic, 0.0));
            result.add(tm);
        }

        result.sort((a, b) -> Double.compare(b.getMasteryScore(), a.getMasteryScore()));
        for (int i = 0; i < result.size(); i++) {
            result.get(i).setRank(i + 1);
        }
        return result;
    }

    public Map<String, Object> getOverallStats() {
        Map<String, Object> stats = new LinkedHashMap<>();
        List<Submission> all = submissionDao.findAll();
        stats.put("totalSubmissions", all.size());
        stats.put("totalProblems",
                (int) all.stream().map(Submission::getProblemId).distinct().count());
        stats.put("totalTopics", AppConfig.TOPIC_SLUGS.size());

        if (!all.isEmpty()) {
            long passed = all.stream().filter(Submission::isPassed).count();
            stats.put("overallPassRate", Math.round((double) passed / all.size() * 1000.0) / 10.0);
            stats.put("totalTimeMinutes",
                    Math.round(all.stream().mapToInt(Submission::getTimeSpentSeconds).sum() / 60.0 * 10.0) / 10.0);
            stats.put("easyCount", all.stream().filter(s -> "Easy".equals(s.getDifficulty())).count());
            stats.put("hardCount", all.stream().filter(s -> "Hard".equals(s.getDifficulty())).count());
            stats.put("mediumCount", all.stream().filter(s -> "Medium".equals(s.getDifficulty())).count());
        } else {
            stats.put("overallPassRate", 0.0);
            stats.put("totalTimeMinutes", 0.0);
            stats.put("easyCount", 0);
            stats.put("mediumCount", 0);
            stats.put("hardCount", 0);
        }

        return stats;
    }

    public List<Map<String, Object>> getRecentSubmissions(int limit) {
        List<Submission> recent = submissionDao.findRecent(limit);
        List<Map<String, Object>> result = new ArrayList<>();
        for (Submission s : recent) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", s.getId());
            row.put("problemTitle", s.getProblemTitle() != null ? s.getProblemTitle() : ("#" + s.getProblemId()));
            // 显示归一化后的 topic
            row.put("topic", normalizeTopic(s));
            row.put("difficulty", s.getDifficulty());
            row.put("passed", s.isPassed());
            int mins = s.getTimeSpentSeconds() / 60;
            int secs = s.getTimeSpentSeconds() % 60;
            row.put("time", String.format("%d:%02d", mins, secs));
            row.put("submittedAt", s.getSubmittedAt() != null
                    ? s.getSubmittedAt().toLocalDate().toString() : "");
            result.add(row);
        }
        return result;
    }

    public List<String> getWeakTopics() {
        Map<String, Double> masteryMap = calculateMasteryMap();
        return masteryMap.entrySet().stream()
                .filter(e -> e.getValue() < 30.0)
                .map(Map.Entry::getKey)
                .collect(Collectors.toList());
    }
}
