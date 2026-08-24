package com.skillforge.model;

import java.time.LocalDateTime;

public class Submission {
    private int id;
    private int problemId;
    private String problemTitle;
    private String topic;
    private String difficulty;
    private boolean passed;
    private int timeSpentSeconds;
    private String code;
    private LocalDateTime submittedAt;

    public Submission() {}

    public Submission(int problemId, String topic, String difficulty,
                      boolean passed, int timeSpentSeconds, String code) {
        this.problemId = problemId;
        this.topic = topic;
        this.difficulty = difficulty;
        this.passed = passed;
        this.timeSpentSeconds = timeSpentSeconds;
        this.code = code;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getProblemId() { return problemId; }
    public void setProblemId(int problemId) { this.problemId = problemId; }
    public String getProblemTitle() { return problemTitle; }
    public void setProblemTitle(String problemTitle) { this.problemTitle = problemTitle; }
    public String getTopic() { return topic; }
    public void setTopic(String topic) { this.topic = topic; }
    public String getDifficulty() { return difficulty; }
    public void setDifficulty(String difficulty) { this.difficulty = difficulty; }
    public boolean isPassed() { return passed; }
    public void setPassed(boolean passed) { this.passed = passed; }
    public int getTimeSpentSeconds() { return timeSpentSeconds; }
    public void setTimeSpentSeconds(int timeSpentSeconds) { this.timeSpentSeconds = timeSpentSeconds; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public LocalDateTime getSubmittedAt() { return submittedAt; }
    public void setSubmittedAt(LocalDateTime submittedAt) { this.submittedAt = submittedAt; }
}
