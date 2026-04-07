package com.nova.ai.ui;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.nova.ai.data.model.Persona;
import com.nova.ai.data.repository.PersonaRepository;
import com.nova.ai.data.repository.UserRepository;

import java.util.List;

public class PersonaListViewModel extends AndroidViewModel {
    private final PersonaRepository personaRepository;
    private final UserRepository userRepository;

    private final MutableLiveData<List<Persona>> personas = new MutableLiveData<>();
    private final MutableLiveData<String> errorMessage = new MutableLiveData<>();

    public PersonaListViewModel(@NonNull Application application) {
        super(application);
        personaRepository = new PersonaRepository();
        userRepository = new UserRepository();
    }

    public void loadPersonas() {
        String userId = userRepository.getCurrentUserId();
        if (userId == null) return;
        personaRepository.getAll(userId, new PersonaRepository.PersonaListCallback() {
            @Override
            public void onSuccess(List<Persona> list) {
                personas.postValue(list);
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
                loadPersonas();
            }

            @Override
            public void onError(String error) {
                errorMessage.postValue(error);
            }
        });
    }

    public LiveData<List<Persona>> getPersonas() { return personas; }
    public LiveData<String> getErrorMessage() { return errorMessage; }
}
