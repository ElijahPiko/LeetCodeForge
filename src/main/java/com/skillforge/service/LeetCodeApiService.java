package com.skillforge.service;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.skillforge.config.AppConfig;
import com.skillforge.db.ProblemDao;
import com.skillforge.model.Problem;
import okhttp3.*;

import org.springframework.stereotype.Service;
import org.springframework.web.cors.CorsConfigurationSource;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
public class LeetCodeApiService {

    private static final String QUESTION_LIST_QUERY =
        "query problemsetQuestionList($categorySlug: String, $limit: Int, $skip: Int, $filters: QuestionListFilterInput) {\n" +
        "  problemsetQuestionList: questionList(\n" +
        "    categorySlug: $categorySlug\n" +
        "    limit: $limit\n" +
        "    skip: $skip\n" +
        "    filters: $filters\n" +
        "  ) {\n" +
        "    total: totalNum\n" +
        "    questions: data {\n" +
        "      questionId\n" +
        "      title\n" +
        "      titleSlug\n" +
        "      difficulty\n" +
        "      topicTags {\n" +
        "        name\n" +
        "        slug\n" +
        "      }\n" +
        "    }\n" +
        "  }\n" +
        "}";

    private static final String QUESTION_CONTENT_QUERY =
        "query questionContent($titleSlug: String!) {\n" +
        "  question(titleSlug: $titleSlug) {\n" +
        "    content\n" +
        "  }\n" +
        "}";

    private final OkHttpClient client;
    private final Gson gson;
    private final ProblemDao problemDao;
    private final CorsConfigurationSource corsConfigurationSource;

    public LeetCodeApiService(ProblemDao problemDao, CorsConfigurationSource corsConfigurationSource) {
        this.client = new OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .build();
        this.gson = new Gson();
        this.problemDao = problemDao;
        this.corsConfigurationSource = corsConfigurationSource;
    }

    /**
     * 按分类拉取题目并缓存到本地数据库
     * @param topicName 中文分类名
     * @param forceRefresh true=强制重新拉取覆盖本地, false=仅插入新题
     * @return 本次拉取的题目数
     */
    public int fetchAndCacheByTopic(String topicName, boolean forceRefresh) {
        String tagSlug = AppConfig.TOPIC_SLUGS.get(topicName);
        if (tagSlug == null) {
            System.err.println("未知分类: " + topicName);
            return 0;
        }

        int limit = AppConfig.problemsPerTopic;
        List<Problem> problems = fetchProblemsByTag(tagSlug, limit);
        if (problems.isEmpty()) return 0;

        for (Problem p : problems) {
            p.setTopic(topicName);
        }

        if (forceRefresh) {
            problemDao.batchRefresh(problems);
        } else {
            problemDao.batchInsert(problems);
        }
        return problems.size();
    }

    /** 拉取所有分类（增量模式） */
    public int fetchAllTopics(boolean forceRefresh) {
        int total = 0;
        for (String topicName : AppConfig.TOPIC_SLUGS.keySet()) {
            int count = fetchAndCacheByTopic(topicName, forceRefresh);
            total += count;
            System.out.println("   " + topicName + ": " + count + " 题");
        }
        return total;
    }

    /** 获取某道题的详细描述 */
    public String fetchDescription(String titleSlug) {
        JsonObject variables = new JsonObject();
        variables.addProperty("titleSlug", titleSlug);

        JsonObject body = buildGraphQLBody(QUESTION_CONTENT_QUERY, variables);
        Request request = new Request.Builder()
                .url(AppConfig.LEETCODE_GRAPHQL)
                .post(RequestBody.create(MediaType.get("application/json"), gson.toJson(body)))
                .header("User-Agent", "Mozilla/5.0")
                .build();

        try (Response response = client.newCall(request).execute()) {
            if (!response.isSuccessful()) return null;
            JsonObject json = gson.fromJson(response.body().string(), JsonObject.class);
            JsonObject data = json.getAsJsonObject("data");
            if (data == null) return null;
            JsonObject question = data.getAsJsonObject("question");
            if (question == null || question.isJsonNull()) return null;
            String content = question.get("content").getAsString();
            return content.replaceAll("<[^>]+>", "")
                          .replaceAll("&nbsp;", " ")
                          .replaceAll("&lt;", "<")
                          .replaceAll("&gt;", ">")
                          .replaceAll("&amp;", "&")
                          .trim();
        } catch (IOException e) {
            System.err.println("获取题目描述失败: " + titleSlug + " - " + e.getMessage());
            return null;
        }
    }

    // ---- 私有辅助 ----

    private List<Problem> fetchProblemsByTag(String tagSlug, int limit) {
        List<Problem> result = new ArrayList<>();
        int skip = 0;
        int remaining = limit;

        while (remaining > 0) {
            int batchSize = Math.min(remaining, 50);
            JsonObject filters = new JsonObject();
            filters.addProperty("tags", tagSlug);

            JsonObject variables = new JsonObject();
            variables.addProperty("categorySlug", "");
            variables.addProperty("limit", batchSize);
            variables.addProperty("skip", skip);
            variables.add("filters", filters);

            JsonObject body = buildGraphQLBody(QUESTION_LIST_QUERY, variables);
            Request request = new Request.Builder()
                    .url(AppConfig.LEETCODE_GRAPHQL)
                    .post(RequestBody.create(MediaType.get("application/json"), gson.toJson(body)))
                    .header("User-Agent", "Mozilla/5.0")
                    .build();

            try (Response response = client.newCall(request).execute()) {
                if (!response.isSuccessful()) {
                    System.err.println("HTTP " + response.code() + " for tag=" + tagSlug + ", skip=" + skip);
                    break;
                }
                String respBody = response.body().string();
                JsonObject json = gson.fromJson(respBody, JsonObject.class);
                JsonObject data = json.getAsJsonObject("data");
                if (data == null) break;
                JsonObject questionList = data.getAsJsonObject("problemsetQuestionList");
                if (questionList == null) break;
                JsonArray questions = questionList.getAsJsonArray("questions");
                if (questions == null || questions.size() == 0) break;

                for (JsonElement elem : questions) {
                    JsonObject q = elem.getAsJsonObject();
                    Problem p = new Problem();
                    p.setId(q.get("questionId").getAsInt());
                    p.setTitle(q.get("title").getAsString());
                    p.setTitleSlug(q.get("titleSlug").getAsString());
                    p.setDifficulty(q.get("difficulty").getAsString());
                    p.setLeetcodeUrl("https://leetcode.cn/problems/" + p.getTitleSlug() + "/");
                    result.add(p);
                }

                int fetched = questions.size();
                skip += fetched;
                remaining -= fetched;
                if (fetched < batchSize) break;
            } catch (IOException e) {
                System.err.println("网络请求失败: " + e.getMessage());
                break;
            }
        }
        return result;
    }

    private JsonObject buildGraphQLBody(String query, JsonObject variables) {
        JsonObject body = new JsonObject();
        body.addProperty("query", query);
        body.add("variables", variables);
        return body;
    }
}
