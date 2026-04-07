package com.nova.ai.data.model;

public class ImageHistoryEntry {
    private String prompt;
    private String model = "zimage";
    private String size = "1024x1024";
    private int seed;
    private boolean enhance;
    private String localFilePath;
    private long timestamp;

    public ImageHistoryEntry() {}

    public String getPrompt() { return prompt; }
    public void setPrompt(String prompt) { this.prompt = prompt; }

    public String getModel() { return model; }
    public void setModel(String model) { this.model = model; }

    public String getSize() { return size; }
    public void setSize(String size) { this.size = size; }

    public int getSeed() { return seed; }
    public void setSeed(int seed) { this.seed = seed; }

    public boolean isEnhance() { return enhance; }
    public void setEnhance(boolean enhance) { this.enhance = enhance; }

    public String getLocalFilePath() { return localFilePath; }
    public void setLocalFilePath(String localFilePath) { this.localFilePath = localFilePath; }

    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
}
