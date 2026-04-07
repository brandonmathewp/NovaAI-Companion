package com.nova.ai.data.model;

public class LongTermMemorySummary {
    private String id;
    private String summaryText;
    private long createdAt;
    private int tokenCountAtSummary;
    private String summarizedMessageStartId;
    private String summarizedMessageEndId;

    public LongTermMemorySummary() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getSummaryText() { return summaryText; }
    public void setSummaryText(String summaryText) { this.summaryText = summaryText; }

    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }

    public int getTokenCountAtSummary() { return tokenCountAtSummary; }
    public void setTokenCountAtSummary(int tokenCountAtSummary) { this.tokenCountAtSummary = tokenCountAtSummary; }

    public String getSummarizedMessageStartId() { return summarizedMessageStartId; }
    public void setSummarizedMessageStartId(String summarizedMessageStartId) { this.summarizedMessageStartId = summarizedMessageStartId; }

    public String getSummarizedMessageEndId() { return summarizedMessageEndId; }
    public void setSummarizedMessageEndId(String summarizedMessageEndId) { this.summarizedMessageEndId = summarizedMessageEndId; }
}
