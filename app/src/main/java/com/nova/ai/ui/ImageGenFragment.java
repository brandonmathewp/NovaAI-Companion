package com.nova.ai.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.nova.ai.R;
import com.nova.ai.data.model.ImageHistoryEntry;
import com.nova.ai.databinding.FragmentImageGenBinding;
import com.nova.ai.ui.adapter.ImageHistoryAdapter;

import java.util.Random;

public class ImageGenFragment extends Fragment {
    private FragmentImageGenBinding binding;
    private ImageViewModel viewModel;
    private ImageHistoryAdapter historyAdapter;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentImageGenBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(ImageViewModel.class);

        historyAdapter = new ImageHistoryAdapter();
        historyAdapter.setOnReuseClickListener(this::reuseEntry);
        historyAdapter.setOnDeleteClickListener(entry -> {
            viewModel.deleteHistoryEntry(entry);
        });

        binding.recyclerHistory.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerHistory.setAdapter(historyAdapter);

        viewModel.getGeneratedImage().observe(getViewLifecycleOwner(), bitmap -> {
            if (bitmap != null) {
                binding.imageResult.setImageBitmap(bitmap);
                binding.imageResult.setVisibility(View.VISIBLE);
            }
        });

        viewModel.getIsLoading().observe(getViewLifecycleOwner(), loading -> {
            binding.btnGenerate.setEnabled(!loading);
            binding.progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        });

        viewModel.getErrorMessage().observe(getViewLifecycleOwner(), error -> {
            if (error != null) Toast.makeText(requireContext(), error, Toast.LENGTH_LONG).show();
        });

        viewModel.getImageHistory().observe(getViewLifecycleOwner(), history -> {
            if (history != null) {
                historyAdapter.setEntries(history);
                binding.textHistoryEmpty.setVisibility(history.isEmpty() ? View.VISIBLE : View.GONE);
            }
        });

        binding.btnGenerate.setOnClickListener(v -> {
            String prompt = binding.editPrompt.getText().toString().trim();
            if (prompt.isEmpty()) {
                Toast.makeText(requireContext(), R.string.enter_prompt, Toast.LENGTH_SHORT).show();
                return;
            }
            int seed;
            String seedStr = binding.editSeed.getText().toString().trim();
            if (seedStr.isEmpty() || seedStr.equals("-1")) {
                seed = new Random().nextInt(Integer.MAX_VALUE);
            } else {
                try {
                    seed = Integer.parseInt(seedStr);
                } catch (NumberFormatException e) {
                    seed = new Random().nextInt(Integer.MAX_VALUE);
                }
            }
            boolean enhance = binding.checkEnhance.isChecked();
            viewModel.generateImage(prompt, seed, enhance);
        });

        viewModel.loadHistory();
    }

    private void reuseEntry(ImageHistoryEntry entry) {
        binding.editPrompt.setText(entry.getPrompt());
        binding.editSeed.setText(String.valueOf(entry.getSeed()));
        binding.checkEnhance.setChecked(entry.isEnhance());
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
