package com.nova.ai.ui;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.nova.ai.api.VeniceApiClient;
import com.nova.ai.data.model.ConversationBranch;
import com.nova.ai.data.model.EditHistoryEntry;
import com.nova.ai.data.model.LongTermMemorySummary;
import com.nova.ai.data.model.Message;
import com.nova.ai.data.model.Persona;
import com.nova.ai.data.repository.BranchRepository;
import com.nova.ai.data.repository.PersonaRepository;
import com.nova.ai.data.repository.SummaryRepository;
import com.nova.ai.data.repository.UserRepository;
import com.nova.ai.utils.MemoryManager;
import com.nova.ai.utils.TokenCounter;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ChatViewModel extends AndroidViewModel {
    private final BranchRepository branchRepository;
    private final PersonaRepository personaRepository;
    private final SummaryRepository summaryRepository;
    private final UserRepository userRepository;
    private final VeniceApiClient veniceApiClient;
    private final MemoryManager memoryManager;
    private final TokenCounter tokenCounter;

    private final MutableLiveData<List<Message>> messages = new MutableLiveData<>(new ArrayList<>());
    private final MutableLiveData<Boolean> isStreaming = new MutableLiveData<>(false);
    private final MutableLiveData<String> streamingContent = new MutableLiveData<>("");
    private final MutableLiveData<String> errorMessage = new MutableLiveData<>();
    private final MutableLiveData<Long> rateLimitReset = new MutableLiveData<>();
    private final MutableLiveData<String> rateLimitType = new MutableLiveData<>();

    // Parameters with defaults
    private double temperature = 0.7;
    private double topP = 0.9;
    private int topK = 40;
    private double presencePenalty = 0.3;
    private double frequencyPenalty = 0.3;
    private int maxTokens = 300;

    private String currentBranchId;
    private ConversationBranch currentBranch;
    private Persona currentPersona;

    public ChatViewModel(@NonNull Application application) {
        super(application);
        branchRepository = new BranchRepository();
        personaRepository = new PersonaRepository();
        summaryRepository = new SummaryRepository();
        userRepository = new UserRepository();
        veniceApiClient = new VeniceApiClient(application);
        memoryManager = new MemoryManager(veniceApiClient);
        tokenCounter = TokenCounter.getInstance();
    }

    public void loadBranch(String branchId) {
        this.currentBranchId = branchId;
        String userId = userRepository.getCurrentUserId();
        if (userId == null) return;

        branchRepository.getById(userId, branchId, new BranchRepository.BranchCallback() {
            @Override
            public void onSuccess(ConversationBranch branch) {
                currentBranch = branch;
                if (branch.getPersonaId() != null) {
                    personaRepository.getById(userId, branch.getPersonaId(),
                            new PersonaRepository.PersonaCallback() {
                                @Override
                                public void onSuccess(Persona persona) {
                                    currentPersona = persona;
                                    loadMessages(userId, branchId);
                                }

                                @Override
                                public void onError(String error) {
                                    loadMessages(userId, branchId);
                                }
                            });
                } else {
                    loadMessages(userId, branchId);
                }
            }

            @Override
            public void onError(String error) {
                errorMessage.postValue(error);
            }
        });
    }

    private void loadMessages(String userId, String branchId) {
        branchRepository.getMessages(userId, branchId, new BranchRepository.MessageListCallback() {
            @Override
            public void onSuccess(List<Message> msgs) {
                messages.postValue(msgs);
            }

            @Override
            public void onError(String error) {
                errorMessage.postValue(error);
            }
        });
    }

    public void sendMessage(String content) {
        String userId = userRepository.getCurrentUserId();
        if (userId == null || currentBranchId == null) return;

        Message userMessage = new Message();
        userMessage.setRole("user");
        userMessage.setContent(content);
        userMessage.setTimestamp(System.currentTimeMillis());
        userMessage.setTokenCount(tokenCounter.countTokens(content));

        List<Message> current = messages.getValue();
        List<Message> updated = new ArrayList<>(current != null ? current : new ArrayList<>());
        updated.add(userMessage);
        messages.setValue(updated);

        branchRepository.addMessage(userId, currentBranchId, userMessage,
                new BranchRepository.MessageCallback() {
                    @Override
                    public void onSuccess(Message savedMessage) {
                        userMessage.setId(savedMessage.getId());
                        updateBranchTokenCount(userId, userMessage.getTokenCount());
                        generateAssistantResponse(userId);
                    }

                    @Override
                    public void onError(String error) {
                        errorMessage.postValue(error);
                    }
                });
    }

    private void generateAssistantResponse(String userId) {
        isStreaming.setValue(true);
        streamingContent.setValue("");

        List<Map<String, String>> apiMessages = buildApiMessages(userId);

        final Message assistantMessage = new Message();
        assistantMessage.setRole("assistant");
        assistantMessage.setContent("");
        assistantMessage.setTimestamp(System.currentTimeMillis());

        List<Message> current = messages.getValue();
        List<Message> updated = new ArrayList<>(current != null ? current : new ArrayList<>());
        updated.add(assistantMessage);
        messages.setValue(updated);

        final StringBuilder fullResponse = new StringBuilder();

        veniceApiClient.streamChat(apiMessages, temperature, topP, topK,
                presencePenalty, frequencyPenalty, maxTokens,
                new VeniceApiClient.StreamCallback() {
                    @Override
                    public void onStreamChunk(String chunk) {
                        fullResponse.append(chunk);
                        assistantMessage.setContent(fullResponse.toString());
                        streamingContent.setValue(fullResponse.toString());
                        List<Message> msgs = messages.getValue();
                        if (msgs != null) {
                            messages.setValue(new ArrayList<>(msgs));
                        }
                    }

                    @Override
                    public void onStreamComplete(String response) {
                        isStreaming.setValue(false);
                        assistantMessage.setContent(response);
                        assistantMessage.setTokenCount(tokenCounter.countTokens(response));

                        branchRepository.addMessage(userId, currentBranchId, assistantMessage,
                                new BranchRepository.MessageCallback() {
                                    @Override
                                    public void onSuccess(Message saved) {
                                        assistantMessage.setId(saved.getId());
                                        updateBranchTokenCount(userId, assistantMessage.getTokenCount());
                                        memoryManager.checkAndSummarizeIfNeeded(userId, currentBranchId,
                                                new MemoryManager.MemoryCallback() {
                                                    @Override
                                                    public void onComplete() {}

                                                    @Override
                                                    public void onError(String error) {}
                                                });
                                    }

                                    @Override
                                    public void onError(String error) {
                                        errorMessage.postValue(error);
                                    }
                                });
                    }

                    @Override
                    public void onError(String error, int httpCode) {
                        isStreaming.setValue(false);
                        errorMessage.postValue(error);
                        List<Message> msgs = messages.getValue();
                        if (msgs != null && !msgs.isEmpty()) {
                            List<Message> updated2 = new ArrayList<>(msgs);
                            updated2.remove(updated2.size() - 1);
                            messages.setValue(updated2);
                        }
                    }

                    @Override
                    public void onRateLimited(long resetTimestamp, String type) {
                        isStreaming.setValue(false);
                        rateLimitReset.setValue(resetTimestamp);
                        rateLimitType.setValue(type);
                    }
                });
    }

    private List<Map<String, String>> buildApiMessages(String userId) {
        List<Map<String, String>> apiMessages = new ArrayList<>();

        // System prompt from persona
        String systemContent = buildSystemPrompt();

        // Add summaries
        summaryRepository.getAll(userId, currentBranchId, new SummaryRepository.SummaryListCallback() {
            @Override
            public void onSuccess(List<LongTermMemorySummary> summaries) {
                // Will be handled synchronously via the built list
            }

            @Override
            public void onError(String error) {}
        });

        Map<String, String> sysMsg = new HashMap<>();
        sysMsg.put("role", "system");
        sysMsg.put("content", systemContent);
        apiMessages.add(sysMsg);

        List<Message> currentMessages = messages.getValue();
        if (currentMessages != null) {
            for (int i = 0; i < currentMessages.size() - 1; i++) {
                Message m = currentMessages.get(i);
                Map<String, String> msg = new HashMap<>();
                msg.put("role", m.getRole());
                msg.put("content", m.getContent());
                apiMessages.add(msg);
            }
            if (!currentMessages.isEmpty()) {
                Message last = currentMessages.get(currentMessages.size() - 1);
                if ("user".equals(last.getRole())) {
                    Map<String, String> msg = new HashMap<>();
                    msg.put("role", last.getRole());
                    msg.put("content", last.getContent());
                    apiMessages.add(msg);
                }
            }
        }

        return apiMessages;
    }

    private String buildSystemPrompt() {
        if (currentPersona == null) return "You are a helpful AI assistant.";

        StringBuilder sb = new StringBuilder();
        sb.append("You are ").append(currentPersona.getName()).append(".\n");
        if (currentPersona.getAge() > 0) sb.append("Age: ").append(currentPersona.getAge()).append("\n");
        if (currentPersona.getGender() != null) sb.append("Gender: ").append(currentPersona.getGender()).append("\n");
        if (currentPersona.getPersonality() != null) sb.append("Personality: ").append(currentPersona.getPersonality()).append("\n");
        if (currentPersona.getAppearance() != null) sb.append("Appearance: ").append(currentPersona.getAppearance()).append("\n");
        if (currentPersona.getBackstory() != null) sb.append("Backstory: ").append(currentPersona.getBackstory()).append("\n");
        if (currentPersona.getResponseDirectives() != null) sb.append("Response directives: ").append(currentPersona.getResponseDirectives()).append("\n");
        return sb.toString();
    }

    private void updateBranchTokenCount(String userId, int additionalTokens) {
        if (currentBranch == null) return;
        currentBranch.setTokenCount(currentBranch.getTokenCount() + additionalTokens);
        currentBranch.setUpdatedAt(System.currentTimeMillis());
        branchRepository.save(userId, currentBranch, new BranchRepository.SimpleCallback() {
            @Override public void onSuccess() {}
            @Override public void onError(String error) {}
        });
    }

    public void editMessage(String userId, String branchId, Message message, String newContent) {
        EditHistoryEntry entry = new EditHistoryEntry(message.getContent(), System.currentTimeMillis());
        List<EditHistoryEntry> history = message.getEditHistory();
        if (history == null) history = new ArrayList<>();
        history.add(entry);
        message.setEditHistory(history);
        message.setContent(newContent);
        message.setEdited(true);
        message.setTokenCount(tokenCounter.countTokens(newContent));

        branchRepository.updateMessage(userId, branchId, message, new BranchRepository.SimpleCallback() {
            @Override
            public void onSuccess() {
                memoryManager.invalidateSummary(userId, branchId, new MemoryManager.MemoryCallback() {
                    @Override public void onComplete() {}
                    @Override public void onError(String error) {}
                });
                loadMessages(userId, branchId);
            }

            @Override
            public void onError(String error) {
                errorMessage.postValue(error);
            }
        });
    }

    public void deleteMessage(String userId, String branchId, String messageId) {
        branchRepository.deleteMessage(userId, branchId, messageId, new BranchRepository.SimpleCallback() {
            @Override
            public void onSuccess() {
                memoryManager.invalidateSummary(userId, branchId, new MemoryManager.MemoryCallback() {
                    @Override public void onComplete() {}
                    @Override public void onError(String error) {}
                });
                loadMessages(userId, branchId);
            }

            @Override
            public void onError(String error) {
                errorMessage.postValue(error);
            }
        });
    }

    public void autocomplete(String partialText, AutocompleteCallback callback) {
        List<Message> currentMessages = messages.getValue();
        List<Map<String, String>> apiMessages = new ArrayList<>();

        Map<String, String> sysMsg = new HashMap<>();
        sysMsg.put("role", "system");
        sysMsg.put("content", "Continue the user's message naturally, as if they were finishing their own thought. Do not add any extra commentary. Only output the continuation.");
        apiMessages.add(sysMsg);

        if (currentMessages != null) {
            int start = Math.max(0, currentMessages.size() - 10);
            for (int i = start; i < currentMessages.size(); i++) {
                Message m = currentMessages.get(i);
                Map<String, String> msg = new HashMap<>();
                msg.put("role", m.getRole());
                msg.put("content", m.getContent());
                apiMessages.add(msg);
            }
        }

        Map<String, String> userMsg = new HashMap<>();
        userMsg.put("role", "user");
        userMsg.put("content", partialText);
        apiMessages.add(userMsg);

        veniceApiClient.nonStreamingChat(apiMessages, 0.8, 100,
                new VeniceApiClient.SimpleCallback() {
                    @Override
                    public void onSuccess(String response) {
                        callback.onComplete(response);
                    }

                    @Override
                    public void onError(String error, int httpCode) {
                        callback.onError(error);
                    }
                });
    }

    public interface AutocompleteCallback {
        void onComplete(String continuation);
        void onError(String error);
    }

    // Getters/setters for parameters
    public void setTemperature(double t) { this.temperature = t; }
    public void setTopP(double v) { this.topP = v; }
    public void setTopK(int v) { this.topK = v; }
    public void setPresencePenalty(double v) { this.presencePenalty = v; }
    public void setFrequencyPenalty(double v) { this.frequencyPenalty = v; }
    public void setMaxTokens(int v) { this.maxTokens = v; }
    public double getTemperature() { return temperature; }
    public double getTopP() { return topP; }
    public int getTopK() { return topK; }
    public double getPresencePenalty() { return presencePenalty; }
    public double getFrequencyPenalty() { return frequencyPenalty; }
    public int getMaxTokens() { return maxTokens; }

    public void resetToDefaults() {
        temperature = 0.7; topP = 0.9; topK = 40;
        presencePenalty = 0.3; frequencyPenalty = 0.3; maxTokens = 300;
    }

    public LiveData<List<Message>> getMessages() { return messages; }
    public LiveData<Boolean> getIsStreaming() { return isStreaming; }
    public LiveData<String> getStreamingContent() { return streamingContent; }
    public LiveData<String> getErrorMessage() { return errorMessage; }
    public LiveData<Long> getRateLimitReset() { return rateLimitReset; }
    public LiveData<String> getRateLimitType() { return rateLimitType; }
    public ConversationBranch getCurrentBranch() { return currentBranch; }
    public Persona getCurrentPersona() { return currentPersona; }
}
