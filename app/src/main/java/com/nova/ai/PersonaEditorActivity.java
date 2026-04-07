package com.nova.ai;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.nova.ai.data.model.Persona;
import com.nova.ai.databinding.ActivityPersonaEditorBinding;
import com.nova.ai.ui.PersonaEditorViewModel;

public class PersonaEditorActivity extends AppCompatActivity {
    public static final String EXTRA_PERSONA_ID = "persona_id";

    private ActivityPersonaEditorBinding binding;
    private PersonaEditorViewModel viewModel;
    private String personaId;
    private String generatedBackstoryText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityPersonaEditorBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        setSupportActionBar(binding.toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        personaId = getIntent().getStringExtra(EXTRA_PERSONA_ID);
        viewModel = new ViewModelProvider(this).get(PersonaEditorViewModel.class);

        observeViewModel();
        setupClickListeners();

        if (personaId != null) {
            getSupportActionBar().setTitle(R.string.edit_persona);
            viewModel.loadPersona(personaId);
            binding.btnDelete.setVisibility(View.VISIBLE);
        } else {
            getSupportActionBar().setTitle(R.string.new_persona);
            binding.btnDelete.setVisibility(View.GONE);
        }
    }

    private void observeViewModel() {
        viewModel.getPersona().observe(this, persona -> {
            if (persona != null && persona.getId() != null) {
                binding.editName.setText(persona.getName());
                binding.editAge.setText(String.valueOf(persona.getAge() > 0 ? persona.getAge() : 0));
                binding.editGender.setText(persona.getGender());
                binding.editBackstory.setText(persona.getBackstory());
                binding.editResponseDirectives.setText(persona.getResponseDirectives());
                binding.editPersonality.setText(persona.getPersonality());
                binding.editAppearance.setText(persona.getAppearance());
            }
        });

        viewModel.getIsSaved().observe(this, saved -> {
            if (Boolean.TRUE.equals(saved)) {
                Toast.makeText(this, R.string.persona_saved, Toast.LENGTH_SHORT).show();
                finish();
            }
        });

        viewModel.getIsDeleted().observe(this, deleted -> {
            if (Boolean.TRUE.equals(deleted)) {
                Toast.makeText(this, R.string.persona_deleted, Toast.LENGTH_SHORT).show();
                finish();
            }
        });

        viewModel.getErrorMessage().observe(this, error -> {
            if (error != null) Toast.makeText(this, error, Toast.LENGTH_LONG).show();
        });

        viewModel.getIsGenerating().observe(this, generating -> {
            binding.btnGenerateBackstory.setEnabled(!generating);
            binding.btnGenerateBackstory.setText(generating
                    ? getString(R.string.generating)
                    : getString(R.string.generate_backstory));
        });

        viewModel.getGeneratedBackstory().observe(this, backstory -> {
            if (backstory != null) {
                generatedBackstoryText = backstory;
                showBackstoryPreviewDialog(backstory);
            }
        });
    }

    private void setupClickListeners() {
        binding.btnGenerateBackstory.setOnClickListener(v -> {
            String prompt = binding.editBackstory.getText().toString().trim();
            if (prompt.isEmpty()) {
                Toast.makeText(this, R.string.enter_backstory_prompt, Toast.LENGTH_SHORT).show();
                return;
            }
            viewModel.generateBackstory(prompt);
        });

        binding.btnSave.setOnClickListener(v -> {
            Persona persona = collectPersonaFromForm();
            if (persona == null) return;
            viewModel.savePersona(persona);
        });

        binding.btnDelete.setOnClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.delete_persona)
                    .setMessage(R.string.confirm_delete_persona)
                    .setPositiveButton(R.string.delete, (d, w) ->
                            viewModel.deletePersona(personaId))
                    .setNegativeButton(R.string.cancel, null)
                    .show();
        });
    }

    private void showBackstoryPreviewDialog(String backstory) {
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_backstory_preview, null);
        EditText previewText = dialogView.findViewById(R.id.textBackstoryPreview);
        previewText.setText(backstory);

        new AlertDialog.Builder(this)
                .setTitle(R.string.backstory_preview)
                .setView(dialogView)
                .setPositiveButton(R.string.accept, (d, w) -> {
                    binding.editBackstory.setText(backstory);
                })
                .setNeutralButton(R.string.regenerate, (d, w) -> {
                    viewModel.generateBackstory(binding.editBackstory.getText().toString());
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private Persona collectPersonaFromForm() {
        String name = binding.editName.getText().toString().trim();
        if (name.isEmpty()) {
            Toast.makeText(this, R.string.name_required, Toast.LENGTH_SHORT).show();
            return null;
        }
        Persona p = new Persona();
        if (personaId != null) p.setId(personaId);
        p.setName(name);
        try {
            p.setAge(Integer.parseInt(binding.editAge.getText().toString().trim()));
        } catch (NumberFormatException ignored) {}
        p.setGender(binding.editGender.getText().toString().trim());
        p.setBackstory(binding.editBackstory.getText().toString().trim());
        p.setResponseDirectives(binding.editResponseDirectives.getText().toString().trim());
        p.setPersonality(binding.editPersonality.getText().toString().trim());
        p.setAppearance(binding.editAppearance.getText().toString().trim());
        return p;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }
}
