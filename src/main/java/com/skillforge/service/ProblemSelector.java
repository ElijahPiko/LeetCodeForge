package com.skillforge.service;

import com.skillforge.config.AppConfig;
import com.skillforge.db.ProblemDao;
import com.skillforge.db.SubmissionDao;
import com.skillforge.model.Problem;

import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class ProblemSelector {

    private final ProblemDao problemDao;
    private final SubmissionDao submissionDao;
    private final AnalyticsService analyticsService;

    public ProblemSelector(ProblemDao problemDao, SubmissionDao submissionDao,
                           AnalyticsService analyticsService) {
        this.problemDao = problemDao;
        this.submissionDao = submissionDao;
        this.analyticsService = analyticsService;
    }

    /**
     * 加权随机选题
     * 排除"一次做对"的题目，耗时越久权重越高
     */
    public Problem select() {
        Map<String, Double> masteryMap = analyticsService.calculateMasteryMap();
        List<Problem> allProblems = problemDao.findAll();

        if (allProblems.isEmpty()) return null;

        // 排除一次做对的题目
        List<Integer> oneShotPassIds = submissionDao.findOneShotPassProblemIds();
        Set<Integer> excludedSet = new HashSet<>(oneShotPassIds);

        // 按分类分组并过滤
        Map<String, List<Problem>> byTopic = allProblems.stream()
                .filter(p -> !excludedSet.contains(p.getId()))
                .collect(Collectors.groupingBy(Problem::getTopic));

        if (byTopic.isEmpty()) return null;

        // 获取每个分类的平均耗时（用于时间加权）
        Map<String, Double> avgTimeByTopic = new HashMap<>();
        for (String topic : AppConfig.TOPIC_SLUGS.keySet()) {
            avgTimeByTopic.put(topic, submissionDao.getAverageTimeByTopic(topic));
        }

        // 1. 按分类权重选取分类
        List<String> topics = new ArrayList<>(byTopic.keySet());
        List<Double> topicWeights = new ArrayList<>();

        // 全局平均耗时（用于归一化）
        double globalAvgTime = avgTimeByTopic.values().stream()
                .mapToDouble(Double::doubleValue).average().orElse(300);

        for (String topic : topics) {
            double mastery = masteryMap.getOrDefault(topic, 0.0);
            // 基础权重：掌握度越低权重越高
            double baseWeight = 1.0 / (mastery / 100.0 + 0.3);

            // 时间因子：耗时越久（相对全局平均），权重越高
            double avgTime = avgTimeByTopic.getOrDefault(topic, 0.0);
            double timeFactor = 1.0 + (avgTime / (globalAvgTime + 60));

            topicWeights.add(baseWeight * timeFactor);
        }

        String selectedTopic = weightedRandom(topics, topicWeights);

        // 2. 从选中分类中按权重选一道题
        List<Problem> candidates = byTopic.get(selectedTopic);
        if (candidates == null || candidates.isEmpty()) return null;

        List<Double> weights = candidates.stream()
                .map(p -> {
                    double diffWeight;
                    switch (p.getDifficulty()) {
                        case "Hard":   diffWeight = 1.5; break;
                        case "Medium": diffWeight = 1.0; break;
                        default:       diffWeight = 0.6; break;
                    }
                    // 题目级别的耗时因子
                    double problemAvgTime = submissionDao.getAverageTimeByProblemId(p.getId());
                    double timeFactor = 1.0 + (problemAvgTime / (globalAvgTime + 30));
                    return diffWeight * timeFactor;
                })
                .collect(Collectors.toList());

        return weightedRandom(candidates, weights);
    }

    public static <T> T weightedRandom(List<T> items, List<Double> weights) {
        if (items == null || items.isEmpty()) return null;
        if (items.size() == 1) return items.get(0);

        double totalWeight = weights.stream().mapToDouble(Double::doubleValue).sum();
        double rand = Math.random() * totalWeight;
        double cumulative = 0.0;

        for (int i = 0; i < items.size(); i++) {
            cumulative += weights.get(i);
            if (rand <= cumulative) return items.get(i);
        }
        return items.get(items.size() - 1);
    }
}
