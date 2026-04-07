package com.nova.ai.data.repository;

import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.nova.ai.data.model.LongTermMemorySummary;

import java.util.ArrayList;
import java.util.List;

public class SummaryRepository {
    private final FirebaseFirestore db;

    public interface SummaryListCallback {
        void onSuccess(List<LongTermMemorySummary> summaries);
        void onError(String error);
    }

    public interface SimpleCallback {
        void onSuccess();
        void onError(String error);
    }

    public SummaryRepository() {
        this.db = FirebaseFirestore.getInstance();
    }

    private com.google.firebase.firestore.CollectionReference collection(String userId, String branchId) {
        return db.collection("users").document(userId)
                .collection("conversationBranches").document(branchId)
                .collection("summaries");
    }

    public void getAll(String userId, String branchId, SummaryListCallback callback) {
        collection(userId, branchId).orderBy("createdAt").get()
                .addOnSuccessListener(querySnapshot -> {
                    List<LongTermMemorySummary> summaries = new ArrayList<>();
                    for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                        LongTermMemorySummary s = doc.toObject(LongTermMemorySummary.class);
                        if (s != null) {
                            s.setId(doc.getId());
                            summaries.add(s);
                        }
                    }
                    callback.onSuccess(summaries);
                })
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    public void save(String userId, String branchId, LongTermMemorySummary summary, SimpleCallback callback) {
        if (summary.getId() == null || summary.getId().isEmpty()) {
            collection(userId, branchId).add(summary)
                    .addOnSuccessListener(ref -> {
                        summary.setId(ref.getId());
                        callback.onSuccess();
                    })
                    .addOnFailureListener(e -> callback.onError(e.getMessage()));
        } else {
            collection(userId, branchId).document(summary.getId()).set(summary)
                    .addOnSuccessListener(v -> callback.onSuccess())
                    .addOnFailureListener(e -> callback.onError(e.getMessage()));
        }
    }

    public void deleteAll(String userId, String branchId, SummaryListCallback listCallback, SimpleCallback doneCallback) {
        getAll(userId, branchId, new SummaryListCallback() {
            @Override
            public void onSuccess(List<LongTermMemorySummary> summaries) {
                if (summaries.isEmpty()) {
                    doneCallback.onSuccess();
                    return;
                }
                com.google.firebase.firestore.WriteBatch batch = db.batch();
                for (LongTermMemorySummary s : summaries) {
                    batch.delete(collection(userId, branchId).document(s.getId()));
                }
                batch.commit()
                        .addOnSuccessListener(v -> doneCallback.onSuccess())
                        .addOnFailureListener(e -> doneCallback.onError(e.getMessage()));
            }

            @Override
            public void onError(String error) {
                doneCallback.onError(error);
            }
        });
    }
}
