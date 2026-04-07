package com.nova.ai.data.repository;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.WriteBatch;
import com.nova.ai.data.model.ConversationBranch;
import com.nova.ai.data.model.Message;

import java.util.ArrayList;
import java.util.List;

public class BranchRepository {
    private final FirebaseFirestore db;

    public interface BranchCallback {
        void onSuccess(ConversationBranch branch);
        void onError(String error);
    }

    public interface BranchListCallback {
        void onSuccess(List<ConversationBranch> branches);
        void onError(String error);
    }

    public interface MessageCallback {
        void onSuccess(Message message);
        void onError(String error);
    }

    public interface MessageListCallback {
        void onSuccess(List<Message> messages);
        void onError(String error);
    }

    public interface SimpleCallback {
        void onSuccess();
        void onError(String error);
    }

    public BranchRepository() {
        this.db = FirebaseFirestore.getInstance();
    }

    private com.google.firebase.firestore.CollectionReference branchCollection(String userId) {
        return db.collection("users").document(userId).collection("conversationBranches");
    }

    private com.google.firebase.firestore.CollectionReference messageCollection(String userId, String branchId) {
        return branchCollection(userId).document(branchId).collection("messages");
    }

    // Branch CRUD
    public void getAll(String userId, BranchListCallback callback) {
        branchCollection(userId).orderBy("updatedAt", com.google.firebase.firestore.Query.Direction.DESCENDING).get()
                .addOnSuccessListener(querySnapshot -> {
                    List<ConversationBranch> branches = new ArrayList<>();
                    for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                        ConversationBranch b = doc.toObject(ConversationBranch.class);
                        if (b != null) {
                            b.setId(doc.getId());
                            branches.add(b);
                        }
                    }
                    callback.onSuccess(branches);
                })
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    public void getById(String userId, String branchId, BranchCallback callback) {
        branchCollection(userId).document(branchId).get()
                .addOnSuccessListener(doc -> {
                    ConversationBranch b = doc.toObject(ConversationBranch.class);
                    if (b != null) {
                        b.setId(doc.getId());
                        callback.onSuccess(b);
                    } else {
                        callback.onError("Branch not found");
                    }
                })
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    public void save(String userId, ConversationBranch branch, SimpleCallback callback) {
        if (branch.getId() == null || branch.getId().isEmpty()) {
            branchCollection(userId).add(branch)
                    .addOnSuccessListener(ref -> {
                        branch.setId(ref.getId());
                        callback.onSuccess();
                    })
                    .addOnFailureListener(e -> callback.onError(e.getMessage()));
        } else {
            branchCollection(userId).document(branch.getId()).set(branch)
                    .addOnSuccessListener(v -> callback.onSuccess())
                    .addOnFailureListener(e -> callback.onError(e.getMessage()));
        }
    }

    public void delete(String userId, String branchId, SimpleCallback callback) {
        branchCollection(userId).document(branchId).delete()
                .addOnSuccessListener(v -> callback.onSuccess())
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    // Message CRUD
    public void getMessages(String userId, String branchId, MessageListCallback callback) {
        messageCollection(userId, branchId).orderBy("timestamp").get()
                .addOnSuccessListener(querySnapshot -> {
                    List<Message> messages = new ArrayList<>();
                    for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                        Message m = doc.toObject(Message.class);
                        if (m != null) {
                            m.setId(doc.getId());
                            messages.add(m);
                        }
                    }
                    callback.onSuccess(messages);
                })
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    public void addMessage(String userId, String branchId, Message message, MessageCallback callback) {
        messageCollection(userId, branchId).add(message)
                .addOnSuccessListener(ref -> {
                    message.setId(ref.getId());
                    callback.onSuccess(message);
                })
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    public void updateMessage(String userId, String branchId, Message message, SimpleCallback callback) {
        messageCollection(userId, branchId).document(message.getId()).set(message)
                .addOnSuccessListener(v -> callback.onSuccess())
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    public void deleteMessage(String userId, String branchId, String messageId, SimpleCallback callback) {
        messageCollection(userId, branchId).document(messageId).delete()
                .addOnSuccessListener(v -> callback.onSuccess())
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    public void batchDeleteMessages(String userId, String branchId, List<String> messageIds, SimpleCallback callback) {
        WriteBatch batch = db.batch();
        for (String id : messageIds) {
            batch.delete(messageCollection(userId, branchId).document(id));
        }
        batch.commit()
                .addOnSuccessListener(v -> callback.onSuccess())
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    // Branching logic: create a new branch from a message point, copying messages up to that point
    public void createBranchFromPoint(String userId, ConversationBranch newBranch,
                                       List<Message> messagesToCopy, SimpleCallback callback) {
        save(userId, newBranch, new SimpleCallback() {
            @Override
            public void onSuccess() {
                if (messagesToCopy == null || messagesToCopy.isEmpty()) {
                    callback.onSuccess();
                    return;
                }
                copyMessages(userId, newBranch.getId(), messagesToCopy, 0, callback);
            }

            @Override
            public void onError(String error) {
                callback.onError(error);
            }
        });
    }

    private void copyMessages(String userId, String branchId, List<Message> messages, int index, SimpleCallback callback) {
        if (index >= messages.size()) {
            callback.onSuccess();
            return;
        }
        Message original = messages.get(index);
        Message copy = new Message();
        copy.setRole(original.getRole());
        copy.setContent(original.getContent());
        copy.setTimestamp(original.getTimestamp());
        copy.setEdited(original.isEdited());
        copy.setEditHistory(original.getEditHistory());
        copy.setTokenCount(original.getTokenCount());

        addMessage(userId, branchId, copy, new MessageCallback() {
            @Override
            public void onSuccess(Message message) {
                copyMessages(userId, branchId, messages, index + 1, callback);
            }

            @Override
            public void onError(String error) {
                callback.onError(error);
            }
        });
    }
}
