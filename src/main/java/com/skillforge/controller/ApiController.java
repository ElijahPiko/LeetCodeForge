package com.skillforge.controller;

import com.skillforge.config.AppConfig;
import com.skillforge.db.ProblemDao;
import com.skillforge.db.SubmissionDao;
import com.skillforge.model.Problem;
import com.skillforge.model.Submission;
import com.skillforge.model.TopicMastery;
import com.skillforge.service.AnalyticsService;
import com.skillforge.service.LeetCodeApiService;
import com.skillforge.service.ProblemSelector;

import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api")
public class ApiController {

    private final ProblemSelector problemSelector;
    private final AnalyticsService analyticsService;
    private final LeetCodeApiService apiService;
    private final ProblemDao problemDao;
    private final SubmissionDao submissionDao;

    public ApiController(ProblemSelector problemSelector,
                         AnalyticsService analyticsService,
                         LeetCodeApiService apiService,
                         ProblemDao problemDao,
                         SubmissionDao submissionDao) {
        this.problemSelector = problemSelector;
        this.analyticsService = analyticsService;
        this.apiService = apiService;
        this.problemDao = problemDao;
        this.submissionDao = submissionDao;
    }

    /** 随机选题 */
    @GetMapping("/problem/random")
    public Map<String, Object> randomProblem() {
        Map<String, Object> resp = new LinkedHashMap<>();
        Problem p = problemSelector.select();
        if (p == null) {
            resp.put("success", false);
            resp.put("message", "题库为空，请先同步题目");
            return resp;
        }
        resp.put("success", true);
        resp.put("id", p.getId());
        resp.put("title", p.getTitle());
        resp.put("titleSlug", p.getTitleSlug());
        resp.put("difficulty", p.getDifficulty());
        resp.put("topic", p.getTopic());
        resp.put("leetcodeUrl", p.getLeetcodeUrl());
        resp.put("description", p.getDescription() != null ? p.getDescription() : "");
        resp.put("availableCount", problemDao.countAll());
        return resp;
    }

    /** 获取题目描述 */
    @GetMapping("/problem/description")
    public Map<String, Object> getDescription(@RequestParam String titleSlug) {
        Map<String, Object> resp = new LinkedHashMap<>();
        String desc = apiService.fetchDescription(titleSlug);
        if (desc == null) {
            resp.put("success", false);
            resp.put("message", "获取失败");
            return resp;
        }
        Problem p = problemDao.findBySlug(titleSlug);
        if (p != null) {
            p.setDescription(desc);
            problemDao.insertOrUpdate(p);
        }
        resp.put("success", true);
        resp.put("description", desc);
        return resp;
    }

    /** 提交答案 — 从数据库查 topic，不信任客户端传入 */
    @PostMapping("/submit")
    public Map<String, Object> submit(@RequestBody Map<String, Object> body) {
        Map<String, Object> resp = new LinkedHashMap<>();
        try {
            int problemId = ((Number) body.get("problemId")).intValue();
            String difficulty = (String) body.get("difficulty");
            boolean passed = Boolean.TRUE.equals(body.get("passed"));
            int timeSeconds = ((Number) body.get("timeSeconds")).intValue();
            String code = (String) body.getOrDefault("code", "");

            // 从数据库获取正确的 topic
            Problem p = problemDao.findById(problemId);
            String topic = (p != null) ? p.getTopic() : "未分类";

            Submission sub = new Submission(problemId, topic, difficulty, passed, timeSeconds, code);
            submissionDao.insert(sub);

            resp.put("success", true);
            resp.put("message", passed ? "恭喜通过！" : "未通过，继续加油");
        } catch (Exception e) {
            resp.put("success", false);
            resp.put("message", "提交失败: " + e.getMessage());
        }
        return resp;
    }

    /** 获取统计 */
    @GetMapping("/stats")
    public Map<String, Object> getStats() {
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("overall", analyticsService.getOverallStats());
        resp.put("mastery", analyticsService.getAllTopicMastery());
        resp.put("recent", analyticsService.getRecentSubmissions(30));
        resp.put("weakTopics", analyticsService.getWeakTopics());
        return resp;
    }

    /** 获取分类列表 */
    @GetMapping("/topics")
    public List<String> getTopics() {
        return Arrays.asList(AppConfig.TOPIC_NAMES);
    }

    /** 同步题目（增量） */
    @PostMapping("/sync")
    public Map<String, Object> syncProblems() {
        Map<String, Object> resp = new LinkedHashMap<>();
        try {
            int total = apiService.fetchAllTopics(false);
            resp.put("success", true);
            resp.put("total", total);
            resp.put("message", "同步完成，共获取 " + total + " 道新题");
        } catch (Exception e) {
            resp.put("success", false);
            resp.put("message", "同步失败: " + e.getMessage());
        }
        return resp;
    }

    /** 刷新题目（强制覆盖） */
    @PostMapping("/refresh")
    public Map<String, Object> refreshProblems() {
        Map<String, Object> resp = new LinkedHashMap<>();
        try {
            int total = apiService.fetchAllTopics(true);
            resp.put("success", true);
            resp.put("total", total);
            resp.put("message", "刷新完成，共更新 " + total + " 道题");
        } catch (Exception e) {
            resp.put("success", false);
            resp.put("message", "刷新失败: " + e.getMessage());
        }
        return resp;
    }

    /** 题库概览 */
    @GetMapping("/problems/overview")
    public Map<String, Object> problemOverview() {
        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("total", problemDao.countAll());
        List<Integer> oneShotIds = submissionDao.findOneShotPassProblemIds();
        resp.put("oneShotPassCount", oneShotIds.size());
        Map<String, Integer> byTopic = new LinkedHashMap<>();
        for (String topic : AppConfig.TOPIC_NAMES) {
            byTopic.put(topic, problemDao.countByTopic(topic));
        }
        resp.put("byTopic", byTopic);
        resp.put("availableTopics", AppConfig.TOPIC_NAMES.length);
        return resp;
    }

    /** DEBUG: 查看数据库中提交记录的原始 topic 值 */
    @GetMapping("/debug/submissions")
    public List<Map<String, Object>> debugSubmissions() {
        List<Map<String, Object>> result = new ArrayList<>();
        List<Submission> all = submissionDao.findAll();
        for (Submission s : all) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", s.getId());
            row.put("problemId", s.getProblemId());
            row.put("topic_raw", s.getTopic());
            row.put("topic_hex", bytesToHex(s.getTopic().getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            row.put("difficulty", s.getDifficulty());
            row.put("passed", s.isPassed());
            result.add(row);
        }
        return result;
    }

    private String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder();
        for (byte b : bytes) sb.append(String.format("%02x", b));
        return sb.toString();
    }
}
