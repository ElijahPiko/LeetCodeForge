package com.skillforge.model;

public class Problem {
    private int id;
    private String title;
    private String titleSlug;
    private String difficulty;
    private String topic;
    private String leetcodeUrl;
    private String description;

    public Problem() {}

    public Problem(int id, String title, String titleSlug, String difficulty,
                   String topic, String leetcodeUrl) {
        this.id = id;
        this.title = title;
        this.titleSlug = titleSlug;
        this.difficulty = difficulty;
        this.topic = topic;
        this.leetcodeUrl = leetcodeUrl;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getTitleSlug() { return titleSlug; }
    public void setTitleSlug(String titleSlug) { this.titleSlug = titleSlug; }
    public String getDifficulty() { return difficulty; }
    public void setDifficulty(String difficulty) { this.difficulty = difficulty; }
    public String getTopic() { return topic; }
    public void setTopic(String topic) { this.topic = topic; }
    public String getLeetcodeUrl() { return leetcodeUrl; }
    public void setLeetcodeUrl(String leetcodeUrl) { this.leetcodeUrl = leetcodeUrl; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    @Override
    public String toString() {
        return "[" + difficulty + "] " + title + " (" + topic + ")";
    }
}
