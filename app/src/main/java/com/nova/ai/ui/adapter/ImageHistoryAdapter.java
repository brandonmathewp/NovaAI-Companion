package com.nova.ai.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.nova.ai.R;
import com.nova.ai.data.model.ImageHistoryEntry;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

public class ImageHistoryAdapter extends RecyclerView.Adapter<ImageHistoryAdapter.ImageViewHolder> {
    private List<ImageHistoryEntry> entries = new ArrayList<>();
    private OnReuseClickListener reuseListener;
    private OnDeleteClickListener deleteListener;

    public interface OnReuseClickListener {
        void onReuse(ImageHistoryEntry entry);
    }

    public interface OnDeleteClickListener {
        void onDelete(ImageHistoryEntry entry);
    }

    public void setOnReuseClickListener(OnReuseClickListener listener) {
        this.reuseListener = listener;
    }

    public void setOnDeleteClickListener(OnDeleteClickListener listener) {
        this.deleteListener = listener;
    }

    public void setEntries(List<ImageHistoryEntry> entries) {
        this.entries = new ArrayList<>(entries);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ImageViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_image_history, parent, false);
        return new ImageViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ImageViewHolder holder, int position) {
        ImageHistoryEntry entry = entries.get(position);
        holder.textPrompt.setText(entry.getPrompt());
        holder.textParams.setText("Seed: " + entry.getSeed() + " | Enhance: " + entry.isEnhance());

        if (entry.getLocalFilePath() != null) {
            Glide.with(holder.imageThumb.getContext())
                    .load(new File(entry.getLocalFilePath()))
                    .centerCrop()
                    .placeholder(R.drawable.ic_image)
                    .into(holder.imageThumb);
        }

        holder.btnReuse.setOnClickListener(v -> {
            if (reuseListener != null) reuseListener.onReuse(entry);
        });
        holder.btnDelete.setOnClickListener(v -> {
            if (deleteListener != null) deleteListener.onDelete(entry);
        });
    }

    @Override
    public int getItemCount() { return entries.size(); }

    static class ImageViewHolder extends RecyclerView.ViewHolder {
        ImageView imageThumb;
        TextView textPrompt, textParams;
        View btnReuse, btnDelete;
        ImageViewHolder(@NonNull View itemView) {
            super(itemView);
            imageThumb = itemView.findViewById(R.id.imageThumb);
            textPrompt = itemView.findViewById(R.id.textPrompt);
            textParams = itemView.findViewById(R.id.textParams);
            btnReuse = itemView.findViewById(R.id.btnReuse);
            btnDelete = itemView.findViewById(R.id.btnDelete);
        }
    }
}
