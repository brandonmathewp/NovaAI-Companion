package com.nova.ai.data.model;

import java.util.ArrayList;
import java.util.List;

public class Message {
    private String id;
    private String role;
    private String content;
    private long timestamp;
    private boolean isEdited;
    private List<EditHistoryEntry> editHistory;
    private int tokenCount;

    public Message() {
        this.editHistory = new ArrayList<>();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }

    public boolean isEdited() { return isEdited; }
    public void setEdited(boolean edited) { isEdited = edited; }

    public List<EditHistoryEntry> getEditHistory() { return editHistory; }
    public void setEditHistory(List<EditHistoryEntry> editHistory) { this.editHistory = editHistory; }

    public int getTokenCount() { return tokenCount; }
    public void setTokenCount(int tokenCount) { this.tokenCount = tokenCount; }
}
