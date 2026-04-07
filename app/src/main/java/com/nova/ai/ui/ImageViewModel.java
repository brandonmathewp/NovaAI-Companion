package com.nova.ai.ui;

import android.app.Application;
import android.graphics.Bitmap;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.nova.ai.api.PollinationsApiClient;
import com.nova.ai.data.model.ImageHistoryEntry;
import com.nova.ai.utils.LocalStorageManager;

import java.io.IOException;
import java.util.List;

public class ImageViewModel extends AndroidViewModel {
    private final PollinationsApiClient pollinationsApiClient;
    private final LocalStorageManager storageManager;

    private final MutableLiveData<Bitmap> generatedImage = new MutableLiveData<>();
    private final MutableLiveData<Boolean> isLoading = new MutableLiveData<>(false);
    private final MutableLiveData<String> errorMessage = new MutableLiveData<>();
    private final MutableLiveData<List<ImageHistoryEntry>> imageHistory = new MutableLiveData<>();

    public ImageViewModel(@NonNull Application application) {
        super(application);
        pollinationsApiClient = new PollinationsApiClient(application);
        storageManager = new LocalStorageManager(application);
    }

    public void loadHistory() {
        imageHistory.setValue(storageManager.loadImageHistory());
    }

    public void generateImage(String prompt, int seed, boolean enhance) {
        isLoading.setValue(true);
        pollinationsApiClient.generateImage(prompt, "zimage", "1024x1024", seed, enhance,
                new PollinationsApiClient.ImageCallback() {
                    @Override
                    public void onSuccess(Bitmap bitmap) {
                        isLoading.setValue(false);
                        generatedImage.setValue(bitmap);
                        try {
                            String path = storageManager.saveImageToCache(bitmap);
                            ImageHistoryEntry entry = new ImageHistoryEntry();
                            entry.setPrompt(prompt);
                            entry.setSeed(seed);
                            entry.setEnhance(enhance);
                            entry.setLocalFilePath(path);
                            entry.setTimestamp(System.currentTimeMillis());
                            storageManager.addImageHistoryEntry(entry);
                            loadHistory();
                        } catch (IOException e) {
                            // Image still displayed even if save fails
                        }
                    }

                    @Override
                    public void onError(String error, int httpCode) {
                        isLoading.setValue(false);
                        errorMessage.setValue(error);
                    }
                });
    }

    public void deleteHistoryEntry(ImageHistoryEntry entry) {
        storageManager.deleteImageHistoryEntry(entry);
        loadHistory();
    }

    public LiveData<Bitmap> getGeneratedImage() { return generatedImage; }
    public LiveData<Boolean> getIsLoading() { return isLoading; }
    public LiveData<String> getErrorMessage() { return errorMessage; }
    public LiveData<List<ImageHistoryEntry>> getImageHistory() { return imageHistory; }
}
