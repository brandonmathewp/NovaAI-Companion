package com.nova.ai.ui.adapter;

import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.nova.ai.R;
import com.nova.ai.data.model.ConversationBranch;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class BranchListAdapter extends RecyclerView.Adapter<BranchListAdapter.BranchViewHolder> {
    private List<ConversationBranch> branches = new ArrayList<>();
    private java.util.Map<String, String> personaNames = new java.util.HashMap<>();
    private OnBranchClickListener clickListener;

    public interface OnBranchClickListener {
        void onClick(ConversationBranch branch);
    }

    public void setOnBranchClickListener(OnBranchClickListener listener) {
        this.clickListener = listener;
    }

    public void setBranches(List<ConversationBranch> branches) {
        this.branches = new ArrayList<>(branches);
        notifyDataSetChanged();
    }

    public void setPersonaNames(java.util.Map<String, String> names) {
        this.personaNames = names;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public BranchViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_branch, parent, false);
        return new BranchViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull BranchViewHolder holder, int position) {
        ConversationBranch branch = branches.get(position);
        holder.textTitle.setText(branch.getTitle() != null ? branch.getTitle() : "Untitled");

        String personaName = personaNames.get(branch.getPersonaId());
        holder.textPersona.setText(personaName != null ? personaName : "No persona");

        String date = DateFormat.format("MMM dd, yyyy", new Date(branch.getUpdatedAt())).toString();
        holder.textTimestamp.setText(date);

        if (branch.getParentBranchId() != null) {
            holder.textBranched.setVisibility(View.VISIBLE);
            holder.textBranched.setText("Branched conversation");
        } else {
            holder.textBranched.setVisibility(View.GONE);
        }

        holder.itemView.setOnClickListener(v -> {
            if (clickListener != null) clickListener.onClick(branch);
        });
    }

    @Override
    public int getItemCount() { return branches.size(); }

    static class BranchViewHolder extends RecyclerView.ViewHolder {
        TextView textTitle, textPersona, textTimestamp, textBranched;
        BranchViewHolder(@NonNull View itemView) {
            super(itemView);
            textTitle = itemView.findViewById(R.id.textTitle);
            textPersona = itemView.findViewById(R.id.textPersona);
            textTimestamp = itemView.findViewById(R.id.textTimestamp);
            textBranched = itemView.findViewById(R.id.textBranched);
        }
    }
}
