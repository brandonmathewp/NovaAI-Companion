package com.nova.ai;

import android.app.AlertDialog;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.nova.ai.data.model.Message;
import com.nova.ai.data.repository.UserRepository;
import com.nova.ai.databinding.ActivityChatBinding;
import com.nova.ai.ui.ChatViewModel;
import com.nova.ai.ui.adapter.ChatAdapter;

import java.util.ArrayList;

import io.noties.markwon.Markwon;
import io.noties.markwon.ext.strikethrough.StrikethroughPlugin;
import io.noties.markwon.ext.tables.TablePlugin;

public class ChatActivity extends AppCompatActivity {
    public static final String EXTRA_BRANCH_ID = "branch_id";

    private ActivityChatBinding binding;
    private ChatViewModel viewModel;
    private ChatAdapter chatAdapter;
    private UserRepository userRepository;
    private String branchId;
    private CountDownTimer rateLimitTimer;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityChatBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        setSupportActionBar(binding.toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }

        branchId = getIntent().getStringExtra(EXTRA_BRANCH_ID);
        userRepository = new UserRepository();
        viewModel = new ViewModelProvider(this).get(ChatViewModel.class);

        Markwon markwon = Markwon.builder(this)
                .usePlugin(StrikethroughPlugin.create())
                .usePlugin(TablePlugin.create(this))
                .build();

        chatAdapter = new ChatAdapter(markwon);
        chatAdapter.setOnMessageLongClickListener((message, position) ->
                showMessageMenu(message));

        binding.recyclerMessages.setLayoutManager(new LinearLayoutManager(this));
        binding.recyclerMessages.setAdapter(chatAdapter);

        observeViewModel();
        setupClickListeners();

        if (branchId != null) {
            viewModel.loadBranch(branchId);
        }
    }

    private void observeViewModel() {
        viewModel.getMessages().observe(this, messages -> {
            chatAdapter.setMessages(messages != null ? messages : new ArrayList<>());
            if (messages != null && !messages.isEmpty()) {
                binding.recyclerMessages.scrollToPosition(messages.size() - 1);
            }
        });

        viewModel.getIsStreaming().observe(this, isStreaming -> {
            binding.btnSend.setEnabled(!isStreaming);
            binding.btnWand.setEnabled(!isStreaming);
        });

        viewModel.getErrorMessage().observe(this, error -> {
            if (error != null) Toast.makeText(this, error, Toast.LENGTH_LONG).show();
        });

        viewModel.getRateLimitReset().observe(this, resetTs -> {
            if (resetTs == null) return;
            long now = System.currentTimeMillis() / 1000;
            long secsLeft = resetTs - now;
            if (secsLeft <= 0) return;
            binding.btnSend.setEnabled(false);
            binding.textRateLimit.setVisibility(android.view.View.VISIBLE);
            if (rateLimitTimer != null) rateLimitTimer.cancel();
            rateLimitTimer = new CountDownTimer(secsLeft * 1000, 1000) {
                @Override
                public void onTick(long ms) {
                    binding.textRateLimit.setText("Rate limited. Try again in " + (ms / 1000) + "s");
                }

                @Override
                public void onFinish() {
                    binding.textRateLimit.setVisibility(android.view.View.GONE);
                    binding.btnSend.setEnabled(true);
                }
            }.start();
        });
    }

    private void setupClickListeners() {
        binding.btnSend.setOnClickListener(v -> {
            String text = binding.editMessage.getText().toString().trim();
            if (!text.isEmpty()) {
                binding.editMessage.setText("");
                viewModel.sendMessage(text);
            }
        });

        binding.btnWand.setOnClickListener(v -> {
            String partial = binding.editMessage.getText().toString();
            if (partial.isEmpty()) {
                Toast.makeText(this, "Type something first", Toast.LENGTH_SHORT).show();
                return;
            }
            binding.btnWand.setEnabled(false);
            viewModel.autocomplete(partial, new ChatViewModel.AutocompleteCallback() {
                @Override
                public void onComplete(String continuation) {
                    binding.btnWand.setEnabled(true);
                    binding.editMessage.append(continuation);
                    binding.editMessage.setSelection(binding.editMessage.getText().length());
                }

                @Override
                public void onError(String error) {
                    binding.btnWand.setEnabled(true);
                    Toast.makeText(ChatActivity.this, error, Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private void showMessageMenu(Message message) {
        String[] options;
        if ("assistant".equals(message.getRole())) {
            options = new String[]{"Edit", "Delete", "Regenerate"};
        } else {
            options = new String[]{"Edit", "Delete"};
        }

        new AlertDialog.Builder(this)
                .setItems(options, (dialog, which) -> {
                    if (which == 0) showEditDialog(message);
                    else if (which == 1) confirmDelete(message);
                    else if (which == 2) regenerate(message);
                })
                .show();
    }

    private void showEditDialog(Message message) {
        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_edit_message, null);
        EditText editText = dialogView.findViewById(R.id.editMessageContent);
        editText.setText(message.getContent());

        new AlertDialog.Builder(this)
                .setTitle(R.string.edit_message)
                .setView(dialogView)
                .setPositiveButton(R.string.save, (d, w) -> {
                    String newContent = editText.getText().toString().trim();
                    if (!newContent.isEmpty()) {
                        viewModel.editMessage(userRepository.getCurrentUserId(),
                                branchId, message, newContent);
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void confirmDelete(Message message) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.delete_message)
                .setMessage(R.string.confirm_delete)
                .setPositiveButton(R.string.delete, (d, w) ->
                        viewModel.deleteMessage(userRepository.getCurrentUserId(), branchId, message.getId()))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void regenerate(Message message) {
        viewModel.deleteMessage(userRepository.getCurrentUserId(), branchId, message.getId());
        viewModel.getMessages().observe(this, messages -> {
            if (messages != null && !messages.isEmpty()) {
                Message last = messages.get(messages.size() - 1);
                if ("user".equals(last.getRole())) {
                    viewModel.sendMessage(last.getContent());
                }
            }
        });
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (item.getItemId() == android.R.id.home) {
            finish();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (rateLimitTimer != null) rateLimitTimer.cancel();
    }
}
