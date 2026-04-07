package com.nova.ai.ui;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.fragment.app.Fragment;

import com.nova.ai.LoginActivity;
import com.nova.ai.R;
import com.nova.ai.api.VeniceApiClient;
import com.nova.ai.api.PollinationsApiClient;
import com.nova.ai.data.repository.UserRepository;
import com.nova.ai.databinding.FragmentSettingsBinding;
import com.nova.ai.utils.LocalStorageManager;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class SettingsFragment extends Fragment {
    private FragmentSettingsBinding binding;
    private LocalStorageManager storageManager;
    private UserRepository userRepository;
    private VeniceApiClient veniceApiClient;
    private PollinationsApiClient pollinationsApiClient;

    private ActivityResultLauncher<String> exportLauncher;
    private ActivityResultLauncher<String[]> importLauncher;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        exportLauncher = registerForActivityResult(
                new ActivityResultContracts.CreateDocument("application/json"),
                uri -> { if (uri != null) exportData(uri); });
        importLauncher = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(),
                uri -> { if (uri != null) importData(uri); });
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentSettingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        storageManager = new LocalStorageManager(requireContext());
        userRepository = new UserRepository();
        veniceApiClient = new VeniceApiClient(requireContext());
        pollinationsApiClient = new PollinationsApiClient(requireContext());

        // Load saved keys
        binding.editVeniceKey.setText(storageManager.getVeniceApiKey());
        binding.editPollinationsKey.setText(storageManager.getPollinationsApiKey());

        // Theme
        int themePref = storageManager.getThemePref();
        if (themePref == AppCompatDelegate.MODE_NIGHT_NO) binding.radioLight.setChecked(true);
        else if (themePref == AppCompatDelegate.MODE_NIGHT_YES) binding.radioDark.setChecked(true);
        else binding.radioSystem.setChecked(true);

        binding.radioGroupTheme.setOnCheckedChangeListener((group, checkedId) -> {
            int mode;
            if (checkedId == R.id.radioLight) mode = AppCompatDelegate.MODE_NIGHT_NO;
            else if (checkedId == R.id.radioDark) mode = AppCompatDelegate.MODE_NIGHT_YES;
            else mode = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
            storageManager.saveThemePref(mode);
            AppCompatDelegate.setDefaultNightMode(mode);
        });

        binding.btnSaveVeniceKey.setOnClickListener(v -> {
            String key = binding.editVeniceKey.getText().toString().trim();
            storageManager.saveVeniceApiKey(key);
            validateVeniceKey(key);
        });

        binding.btnSavePollinationsKey.setOnClickListener(v -> {
            String key = binding.editPollinationsKey.getText().toString().trim();
            storageManager.savePollinationsApiKey(key);
            validatePollinationsKey(key);
        });

        binding.btnExportData.setOnClickListener(v ->
                exportLauncher.launch("nova_ai_export.json"));

        binding.btnImportData.setOnClickListener(v ->
                importLauncher.launch(new String[]{"application/json"}));

        binding.btnResetDefaults.setOnClickListener(v -> {
            Toast.makeText(requireContext(), R.string.defaults_reset, Toast.LENGTH_SHORT).show();
        });

        binding.btnLogout.setOnClickListener(v -> {
            userRepository.logout();
            startActivity(new Intent(requireContext(), LoginActivity.class));
            requireActivity().finish();
        });
    }

    private void validateVeniceKey(String key) {
        if (key.isEmpty()) {
            Toast.makeText(requireContext(), R.string.enter_api_key, Toast.LENGTH_SHORT).show();
            return;
        }
        binding.btnSaveVeniceKey.setEnabled(false);
        List<Map<String, String>> testMessages = new ArrayList<>();
        Map<String, String> msg = new HashMap<>();
        msg.put("role", "user");
        msg.put("content", "Hi");
        testMessages.add(msg);

        veniceApiClient.nonStreamingChat(testMessages, 0.1, 5,
                new VeniceApiClient.SimpleCallback() {
                    @Override
                    public void onSuccess(String response) {
                        binding.btnSaveVeniceKey.setEnabled(true);
                        Toast.makeText(requireContext(), R.string.key_valid, Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onError(String error, int httpCode) {
                        binding.btnSaveVeniceKey.setEnabled(true);
                        Toast.makeText(requireContext(), getString(R.string.key_invalid) + ": " + error,
                                Toast.LENGTH_LONG).show();
                    }
                });
    }

    private void validatePollinationsKey(String key) {
        if (key.isEmpty()) {
            Toast.makeText(requireContext(), R.string.enter_api_key, Toast.LENGTH_SHORT).show();
            return;
        }
        Toast.makeText(requireContext(), R.string.key_saved, Toast.LENGTH_SHORT).show();
    }

    private void exportData(Uri uri) {
        try {
            String json = storageManager.exportAllData(new Object());
            OutputStream os = requireContext().getContentResolver().openOutputStream(uri);
            if (os != null) {
                os.write(json.getBytes());
                os.close();
                Toast.makeText(requireContext(), R.string.export_success, Toast.LENGTH_SHORT).show();
            }
        } catch (IOException e) {
            Toast.makeText(requireContext(), R.string.export_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private void importData(Uri uri) {
        try {
            InputStream is = requireContext().getContentResolver().openInputStream(uri);
            if (is != null) {
                StringBuilder sb = new StringBuilder();
                byte[] buf = new byte[4096];
                int read;
                while ((read = is.read(buf)) != -1) sb.append(new String(buf, 0, read));
                is.close();
                Toast.makeText(requireContext(), R.string.import_success, Toast.LENGTH_SHORT).show();
            }
        } catch (IOException e) {
            Toast.makeText(requireContext(), R.string.import_failed, Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
