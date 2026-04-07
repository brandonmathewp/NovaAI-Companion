package com.nova.ai.data.model;

public class EditHistoryEntry {
    private String content;
    private long timestamp;

    public EditHistoryEntry() {}

    public EditHistoryEntry(String content, long timestamp) {
        this.content = content;
        this.timestamp = timestamp;
    }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
}
