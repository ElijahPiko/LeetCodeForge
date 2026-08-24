package com.skillforge.model;

public class TopicMastery {
    private String topicName;
    private int totalAttempts;
    private int passedAttempts;
    private double passRate;
    private double averageTimeSec;
    private double masteryScore;
    private int rank;

    public TopicMastery() {}

    public TopicMastery(String topicName) { this.topicName = topicName; }

    public String getTopicName() { return topicName; }
    public void setTopicName(String topicName) { this.topicName = topicName; }
    public int getTotalAttempts() { return totalAttempts; }
    public void setTotalAttempts(int totalAttempts) { this.totalAttempts = totalAttempts; }
    public int getPassedAttempts() { return passedAttempts; }
    public void setPassedAttempts(int passedAttempts) { this.passedAttempts = passedAttempts; }
    public double getPassRate() { return passRate; }
    public void setPassRate(double passRate) { this.passRate = passRate; }
    public double getAverageTimeSec() { return averageTimeSec; }
    public void setAverageTimeSec(double averageTimeSec) { this.averageTimeSec = averageTimeSec; }
    public double getMasteryScore() { return masteryScore; }
    public void setMasteryScore(double masteryScore) { this.masteryScore = masteryScore; }
    public int getRank() { return rank; }
    public void setRank(int rank) { this.rank = rank; }
}
