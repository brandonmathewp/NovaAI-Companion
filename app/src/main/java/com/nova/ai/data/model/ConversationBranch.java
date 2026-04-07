package com.nova.ai.data.model;

public class ConversationBranch {
    private String id;
    private String title;
    private String personaId;
    private String parentBranchId;
    private String branchPointMessageId;
    private long createdAt;
    private long updatedAt;
    private int tokenCount;

    public ConversationBranch() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getPersonaId() { return personaId; }
    public void setPersonaId(String personaId) { this.personaId = personaId; }

    public String getParentBranchId() { return parentBranchId; }
    public void setParentBranchId(String parentBranchId) { this.parentBranchId = parentBranchId; }

    public String getBranchPointMessageId() { return branchPointMessageId; }
    public void setBranchPointMessageId(String branchPointMessageId) { this.branchPointMessageId = branchPointMessageId; }

    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }

    public long getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(long updatedAt) { this.updatedAt = updatedAt; }

    public int getTokenCount() { return tokenCount; }
    public void setTokenCount(int tokenCount) { this.tokenCount = tokenCount; }
}
