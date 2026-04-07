package com.nova.ai.ui;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.nova.ai.api.VeniceApiClient;
import com.nova.ai.data.model.Persona;
import com.nova.ai.data.repository.PersonaRepository;
import com.nova.ai.data.repository.UserRepository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PersonaEditorViewModel extends AndroidViewModel {
    private final PersonaRepository personaRepository;
    private final UserRepository userRepository;
    private final VeniceApiClient veniceApiClient;

    private final MutableLiveData<Persona> persona = new MutableLiveData<>(new Persona());
    private final MutableLiveData<Boolean> isSaved = new MutableLiveData<>(false);
    private final MutableLiveData<Boolean> isDeleted = new MutableLiveData<>(false);
    private final MutableLiveData<String> errorMessage = new MutableLiveData<>();
    private final MutableLiveData<String> generatedBackstory = new MutableLiveData<>();
    private final MutableLiveData<Boolean> isGenerating = new MutableLiveData<>(false);

    public PersonaEditorViewModel(@NonNull Application application) {
        super(application);
        personaRepository = new PersonaRepository();
        userRepository = new UserRepository();
        veniceApiClient = new VeniceApiClient(application);
    }

    public void loadPersona(String personaId) {
        String userId = userRepository.getCurrentUserId();
        if (userId == null) return;
        personaRepository.getById(userId, personaId, new PersonaRepository.PersonaCallback() {
            @Override
            public void onSuccess(Persona p) {
                persona.postValue(p);
            }

            @Override
            public void onError(String error) {
                errorMessage.postValue(error);
            }
        });
    }

    public void savePersona(Persona p) {
        String userId = userRepository.getCurrentUserId();
        if (userId == null) return;
        p.setUpdatedAt(System.currentTimeMillis());
        if (p.getCreatedAt() == 0) p.setCreatedAt(System.currentTimeMillis());

        personaRepository.save(userId, p, new PersonaRepository.SimpleCallback() {
            @Override
            public void onSuccess() {
                isSaved.postValue(true);
            }

            @Override
            public void onError(String error) {
                errorMessage.postValue(error);
            }
        });
    }

    public void deletePersona(String personaId) {
        String userId = userRepository.getCurrentUserId();
        if (userId == null) return;
        personaRepository.delete(userId, personaId, new PersonaRepository.SimpleCallback() {
            @Override
            public void onSuccess() {
                isDeleted.postValue(true);
            }

            @Override
            public void onError(String error) {
                errorMessage.postValue(error);
            }
        });
    }

    public void generateBackstory(String prompt) {
        isGenerating.setValue(true);
        List<Map<String, String>> messages = new ArrayList<>();
        Map<String, String> sysMsg = new HashMap<>();
        sysMsg.put("role", "system");
        sysMsg.put("content", "Expand the following into a detailed, human-like backstory of about 3 paragraphs (300-500 tokens):");
        messages.add(sysMsg);
        Map<String, String> userMsg = new HashMap<>();
        userMsg.put("role", "user");
        userMsg.put("content", prompt);
        messages.add(userMsg);

        veniceApiClient.nonStreamingChat(messages, 0.9, 500,
                new VeniceApiClient.SimpleCallback() {
                    @Override
                    public void onSuccess(String response) {
                        isGenerating.postValue(false);
                        generatedBackstory.postValue(response);
                    }

                    @Override
                    public void onError(String error, int httpCode) {
                        isGenerating.postValue(false);
                        errorMessage.postValue(error);
                    }
                });
    }

    public LiveData<Persona> getPersona() { return persona; }
    public LiveData<Boolean> getIsSaved() { return isSaved; }
    public LiveData<Boolean> getIsDeleted() { return isDeleted; }
    public LiveData<String> getErrorMessage() { return errorMessage; }
    public LiveData<String> getGeneratedBackstory() { return generatedBackstory; }
    public LiveData<Boolean> getIsGenerating() { return isGenerating; }
}
