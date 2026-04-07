package com.nova.ai.data.repository;

import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.DocumentSnapshot;
import com.nova.ai.data.model.Persona;

import java.util.ArrayList;
import java.util.List;

public class PersonaRepository {
    private final FirebaseFirestore db;

    public interface PersonaCallback {
        void onSuccess(Persona persona);
        void onError(String error);
    }

    public interface PersonaListCallback {
        void onSuccess(List<Persona> personas);
        void onError(String error);
    }

    public interface SimpleCallback {
        void onSuccess();
        void onError(String error);
    }

    public PersonaRepository() {
        this.db = FirebaseFirestore.getInstance();
    }

    private com.google.firebase.firestore.CollectionReference collection(String userId) {
        return db.collection("users").document(userId).collection("personas");
    }

    public void getAll(String userId, PersonaListCallback callback) {
        collection(userId).get()
                .addOnSuccessListener(querySnapshot -> {
                    List<Persona> personas = new ArrayList<>();
                    for (DocumentSnapshot doc : querySnapshot.getDocuments()) {
                        Persona p = doc.toObject(Persona.class);
                        if (p != null) {
                            p.setId(doc.getId());
                            personas.add(p);
                        }
                    }
                    callback.onSuccess(personas);
                })
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    public void getById(String userId, String personaId, PersonaCallback callback) {
        collection(userId).document(personaId).get()
                .addOnSuccessListener(doc -> {
                    Persona p = doc.toObject(Persona.class);
                    if (p != null) {
                        p.setId(doc.getId());
                        callback.onSuccess(p);
                    } else {
                        callback.onError("Persona not found");
                    }
                })
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }

    public void save(String userId, Persona persona, SimpleCallback callback) {
        if (persona.getId() == null || persona.getId().isEmpty()) {
            collection(userId).add(persona)
                    .addOnSuccessListener(ref -> {
                        persona.setId(ref.getId());
                        callback.onSuccess();
                    })
                    .addOnFailureListener(e -> callback.onError(e.getMessage()));
        } else {
            collection(userId).document(persona.getId()).set(persona)
                    .addOnSuccessListener(v -> callback.onSuccess())
                    .addOnFailureListener(e -> callback.onError(e.getMessage()));
        }
    }

    public void delete(String userId, String personaId, SimpleCallback callback) {
        collection(userId).document(personaId).delete()
                .addOnSuccessListener(v -> callback.onSuccess())
                .addOnFailureListener(e -> callback.onError(e.getMessage()));
    }
}
