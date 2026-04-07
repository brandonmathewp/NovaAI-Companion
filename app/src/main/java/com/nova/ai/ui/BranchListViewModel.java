package com.nova.ai.ui;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.nova.ai.data.model.ConversationBranch;
import com.nova.ai.data.repository.BranchRepository;
import com.nova.ai.data.repository.UserRepository;

import java.util.List;

public class BranchListViewModel extends AndroidViewModel {
    private final BranchRepository branchRepository;
    private final UserRepository userRepository;

    private final MutableLiveData<List<ConversationBranch>> branches = new MutableLiveData<>();
    private final MutableLiveData<String> errorMessage = new MutableLiveData<>();
    private final MutableLiveData<ConversationBranch> newBranch = new MutableLiveData<>();

    public BranchListViewModel(@NonNull Application application) {
        super(application);
        branchRepository = new BranchRepository();
        userRepository = new UserRepository();
    }

    public void loadBranches() {
        String userId = userRepository.getCurrentUserId();
        if (userId == null) return;
        branchRepository.getAll(userId, new BranchRepository.BranchListCallback() {
            @Override
            public void onSuccess(List<ConversationBranch> list) {
                branches.postValue(list);
            }

            @Override
            public void onError(String error) {
                errorMessage.postValue(error);
            }
        });
    }

    public void createNewBranch(String title, String personaId) {
        String userId = userRepository.getCurrentUserId();
        if (userId == null) return;

        ConversationBranch branch = new ConversationBranch();
        branch.setTitle(title);
        branch.setPersonaId(personaId);
        branch.setCreatedAt(System.currentTimeMillis());
        branch.setUpdatedAt(System.currentTimeMillis());
        branch.setTokenCount(0);

        branchRepository.save(userId, branch, new BranchRepository.SimpleCallback() {
            @Override
            public void onSuccess() {
                newBranch.postValue(branch);
                loadBranches();
            }

            @Override
            public void onError(String error) {
                errorMessage.postValue(error);
            }
        });
    }

    public LiveData<List<ConversationBranch>> getBranches() { return branches; }
    public LiveData<String> getErrorMessage() { return errorMessage; }
    public LiveData<ConversationBranch> getNewBranch() { return newBranch; }
    public String getCurrentUserId() { return userRepository.getCurrentUserId(); }
}
