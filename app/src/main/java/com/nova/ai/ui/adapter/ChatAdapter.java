package com.nova.ai.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.nova.ai.R;
import com.nova.ai.data.model.Message;

import java.util.ArrayList;
import java.util.List;

import io.noties.markwon.Markwon;

public class ChatAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    private static final int VIEW_TYPE_USER = 0;
    private static final int VIEW_TYPE_ASSISTANT = 1;

    private List<Message> messages = new ArrayList<>();
    private final Markwon markwon;
    private OnMessageLongClickListener longClickListener;

    public interface OnMessageLongClickListener {
        void onLongClick(Message message, int position);
    }

    public ChatAdapter(Markwon markwon) {
        this.markwon = markwon;
    }

    public void setOnMessageLongClickListener(OnMessageLongClickListener listener) {
        this.longClickListener = listener;
    }

    public void setMessages(List<Message> messages) {
        this.messages = new ArrayList<>(messages);
        notifyDataSetChanged();
    }

    public void updateLastMessage(String content) {
        if (!messages.isEmpty()) {
            messages.get(messages.size() - 1).setContent(content);
            notifyItemChanged(messages.size() - 1);
        }
    }

    @Override
    public int getItemViewType(int position) {
        return "user".equals(messages.get(position).getRole()) ? VIEW_TYPE_USER : VIEW_TYPE_ASSISTANT;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == VIEW_TYPE_USER) {
            View view = inflater.inflate(R.layout.item_message_user, parent, false);
            return new UserViewHolder(view);
        } else {
            View view = inflater.inflate(R.layout.item_message_assistant, parent, false);
            return new AssistantViewHolder(view);
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Message message = messages.get(position);
        if (holder instanceof UserViewHolder) {
            ((UserViewHolder) holder).bind(message);
        } else {
            ((AssistantViewHolder) holder).bind(message);
        }
        holder.itemView.setOnLongClickListener(v -> {
            if (longClickListener != null) {
                longClickListener.onLongClick(message, position);
            }
            return true;
        });
    }

    @Override
    public int getItemCount() { return messages.size(); }

    class UserViewHolder extends RecyclerView.ViewHolder {
        TextView textContent;
        UserViewHolder(@NonNull View itemView) {
            super(itemView);
            textContent = itemView.findViewById(R.id.textContent);
        }
        void bind(Message message) {
            textContent.setText(message.getContent());
        }
    }

    class AssistantViewHolder extends RecyclerView.ViewHolder {
        TextView textContent;
        AssistantViewHolder(@NonNull View itemView) {
            super(itemView);
            textContent = itemView.findViewById(R.id.textContent);
        }
        void bind(Message message) {
            if (message.getContent() != null && !message.getContent().isEmpty()) {
                markwon.setMarkdown(textContent, message.getContent());
            } else {
                textContent.setText("...");
            }
        }
    }
}
