package com.nova.ai.utils;

import com.nova.ai.api.VeniceApiClient;
import com.nova.ai.data.model.ConversationBranch;
import com.nova.ai.data.model.LongTermMemorySummary;
import com.nova.ai.data.model.Message;
import com.nova.ai.data.repository.BranchRepository;
import com.nova.ai.data.repository.SummaryRepository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MemoryManager {
    private static final int SUMMARIZATION_THRESHOLD = 24576;
    private static final int KEEP_LAST_MESSAGES = 20;

    private final BranchRepository branchRepository;
    private final SummaryRepository summaryRepository;
    private final VeniceApiClient veniceApiClient;
    private final TokenCounter tokenCounter;

    public interface MemoryCallback {
        void onComplete();
        void onError(String error);
    }

    public MemoryManager(VeniceApiClient veniceApiClient) {
        this.branchRepository = new BranchRepository();
        this.summaryRepository = new SummaryRepository();
        this.veniceApiClient = veniceApiClient;
        this.tokenCounter = TokenCounter.getInstance();
    }

    public void checkAndSummarizeIfNeeded(String userId, String branchId, MemoryCallback callback) {
        branchRepository.getById(userId, branchId, new BranchRepository.BranchCallback() {
            @Override
            public void onSuccess(ConversationBranch branch) {
                if (branch.getTokenCount() >= SUMMARIZATION_THRESHOLD) {
                    summarizeBranch(userId, branchId, branch, callback);
                } else {
                    callback.onComplete();
                }
            }

            @Override
            public void onError(String error) {
                callback.onError(error);
            }
        });
    }

    private void summarizeBranch(String userId, String branchId, ConversationBranch branch,
                                   MemoryCallback callback) {
        branchRepository.getMessages(userId, branchId, new BranchRepository.MessageListCallback() {
            @Override
            public void onSuccess(List<Message> messages) {
                if (messages.size() <= KEEP_LAST_MESSAGES) {
                    callback.onComplete();
                    return;
                }
                List<Message> toSummarize = messages.subList(0, messages.size() - KEEP_LAST_MESSAGES);

                StringBuilder convText = new StringBuilder();
                for (Message m : toSummarize) {
                    convText.append(m.getRole()).append(": ").append(m.getContent()).append("\n");
                }

                String summarizationPrompt = "Summarize the key facts, user preferences, and important context from this conversation in 300 tokens or less.\n\n"
                        + convText;

                List<Map<String, String>> summarizationMessages = new ArrayList<>();
                Map<String, String> userMsg = new HashMap<>();
                userMsg.put("role", "user");
                userMsg.put("content", summarizationPrompt);
                summarizationMessages.add(userMsg);

                veniceApiClient.nonStreamingChat(summarizationMessages, 0.3, 400,
                        new VeniceApiClient.SimpleCallback() {
                            @Override
                            public void onSuccess(String response) {
                                LongTermMemorySummary summary = new LongTermMemorySummary();
                                summary.setSummaryText(response);
                                summary.setCreatedAt(System.currentTimeMillis());
                                summary.setTokenCountAtSummary(branch.getTokenCount());
                                summary.setSummarizedMessageStartId(toSummarize.get(0).getId());
                                summary.setSummarizedMessageEndId(toSummarize.get(toSummarize.size() - 1).getId());

                                summaryRepository.save(userId, branchId, summary, new SummaryRepository.SimpleCallback() {
                                    @Override
                                    public void onSuccess() {
                                        List<String> idsToDelete = new ArrayList<>();
                                        for (Message m : toSummarize) idsToDelete.add(m.getId());

                                        branchRepository.batchDeleteMessages(userId, branchId, idsToDelete,
                                                new BranchRepository.SimpleCallback() {
                                                    @Override
                                                    public void onSuccess() {
                                                        int newTokenCount = 0;
                                                        List<Message> remaining = messages.subList(
                                                                messages.size() - KEEP_LAST_MESSAGES, messages.size());
                                                        for (Message m : remaining) {
                                                            newTokenCount += m.getTokenCount();
                                                        }
                                                        newTokenCount += tokenCounter.countTokens(response);

                                                        branch.setTokenCount(newTokenCount);
                                                        branchRepository.save(userId, branch,
                                                                new BranchRepository.SimpleCallback() {
                                                                    @Override
                                                                    public void onSuccess() {
                                                                        callback.onComplete();
                                                                    }

                                                                    @Override
                                                                    public void onError(String error) {
                                                                        callback.onError(error);
                                                                    }
                                                                });
                                                    }

                                                    @Override
                                                    public void onError(String error) {
                                                        callback.onError(error);
                                                    }
                                                });
                                    }

                                    @Override
                                    public void onError(String error) {
                                        callback.onError(error);
                                    }
                                });
                            }

                            @Override
                            public void onError(String error, int httpCode) {
                                callback.onError(error);
                            }
                        });
            }

            @Override
            public void onError(String error) {
                callback.onError(error);
            }
        });
    }

    public void invalidateSummary(String userId, String branchId, MemoryCallback callback) {
        summaryRepository.deleteAll(userId, branchId, null, new SummaryRepository.SimpleCallback() {
            @Override
            public void onSuccess() {
                callback.onComplete();
            }

            @Override
            public void onError(String error) {
                callback.onError(error);
            }
        });
    }
}
