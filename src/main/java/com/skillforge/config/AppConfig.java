package com.skillforge.config;

import java.util.LinkedHashMap;
import java.util.Map;

public class AppConfig {

    /** 知识维度分类及其对应的 LeetCode tag slug */
    public static final Map<String, String> TOPIC_SLUGS = new LinkedHashMap<>();
    static {
        TOPIC_SLUGS.put("数组",          "array");
        TOPIC_SLUGS.put("链表",          "linked-list");
        TOPIC_SLUGS.put("栈与队列",      "stack");
        TOPIC_SLUGS.put("哈希表",        "hash-table");
        TOPIC_SLUGS.put("字符串",        "string");
        TOPIC_SLUGS.put("树",            "tree");
        TOPIC_SLUGS.put("图",            "graph");
        TOPIC_SLUGS.put("堆",            "heap");
        TOPIC_SLUGS.put("二分查找",      "binary-search");
        TOPIC_SLUGS.put("排序",          "sorting");
        TOPIC_SLUGS.put("贪心",          "greedy");
        TOPIC_SLUGS.put("动态规划",      "dynamic-programming");
        TOPIC_SLUGS.put("回溯",          "backtracking");
        TOPIC_SLUGS.put("深度优先搜索",  "depth-first-search");
        TOPIC_SLUGS.put("广度优先搜索",  "breadth-first-search");
        TOPIC_SLUGS.put("分治",          "divide-and-conquer");
        TOPIC_SLUGS.put("双指针",        "two-pointers");
        TOPIC_SLUGS.put("滑动窗口",      "sliding-window");
        TOPIC_SLUGS.put("数学",          "math");
        TOPIC_SLUGS.put("并查集",        "union-find");
    }

    public static final String[] TOPIC_NAMES =
            TOPIC_SLUGS.keySet().toArray(new String[0]);

    public static final String LEETCODE_GRAPHQL = "https://leetcode.com/graphql";

    /** 每个分类拉取的题目数量上限 */
    public static int problemsPerTopic = 100;

    /** 数据库文件路径 */
    public static String dbPath = "skillforge.db";
}
