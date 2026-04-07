package com.nova.ai.ui;

import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.nova.ai.ChatActivity;
import com.nova.ai.R;
import com.nova.ai.data.model.ConversationBranch;
import com.nova.ai.data.model.Persona;
import com.nova.ai.databinding.FragmentChatListBinding;
import com.nova.ai.ui.adapter.BranchListAdapter;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class ChatListFragment extends Fragment {
    private FragmentChatListBinding binding;
    private BranchListViewModel viewModel;
    private PersonaListViewModel personaViewModel;
    private BranchListAdapter adapter;
    private Map<String, String> personaNames = new HashMap<>();

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        binding = FragmentChatListBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(BranchListViewModel.class);
        personaViewModel = new ViewModelProvider(this).get(PersonaListViewModel.class);

        adapter = new BranchListAdapter();
        adapter.setOnBranchClickListener(branch -> {
            Intent intent = new Intent(requireContext(), ChatActivity.class);
            intent.putExtra(ChatActivity.EXTRA_BRANCH_ID, branch.getId());
            startActivity(intent);
        });
        binding.recyclerBranches.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerBranches.setAdapter(adapter);

        viewModel.getBranches().observe(getViewLifecycleOwner(), branches -> {
            if (branches != null) {
                adapter.setPersonaNames(personaNames);
                adapter.setBranches(branches);
            }
        });

        personaViewModel.getPersonas().observe(getViewLifecycleOwner(), personas -> {
            if (personas != null) {
                personaNames.clear();
                for (Persona p : personas) personaNames.put(p.getId(), p.getName());
                adapter.setPersonaNames(personaNames);
            }
        });

        viewModel.getErrorMessage().observe(getViewLifecycleOwner(), error -> {
            if (error != null) Toast.makeText(requireContext(), error, Toast.LENGTH_SHORT).show();
        });

        binding.fab.setOnClickListener(v -> showNewBranchDialog());

        viewModel.loadBranches();
        personaViewModel.loadPersonas();
    }

    private void showNewBranchDialog() {
        List<Persona> currentPersonas = personaViewModel.getPersonas().getValue();

        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        builder.setTitle(R.string.new_conversation);

        final EditText editTitle = new EditText(requireContext());
        editTitle.setHint(R.string.conversation_title);
        editTitle.setPadding(48, 24, 48, 24);
        builder.setView(editTitle);

        builder.setPositiveButton(R.string.create, (d, w) -> {
            String title = editTitle.getText().toString().trim();
            if (title.isEmpty()) title = getString(R.string.new_conversation);
            final String finalTitle = title;

            if (currentPersonas != null && !currentPersonas.isEmpty()) {
                String[] names = new String[currentPersonas.size() + 1];
                names[0] = getString(R.string.no_persona);
                for (int i = 0; i < currentPersonas.size(); i++) names[i + 1] = currentPersonas.get(i).getName();

                new AlertDialog.Builder(requireContext())
                        .setTitle(R.string.select_persona)
                        .setItems(names, (dd, which) -> {
                            String personaId = which == 0 ? null : currentPersonas.get(which - 1).getId();
                            viewModel.createNewBranch(finalTitle, personaId);
                        })
                        .show();
            } else {
                viewModel.createNewBranch(finalTitle, null);
            }
        });
        builder.setNegativeButton(R.string.cancel, null);
        builder.show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
