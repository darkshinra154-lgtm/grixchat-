package com.darkshinra.amdarkchat.ui.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.darkshinra.amdarkchat.data.models.StoryItem;
import com.darkshinra.amdarkchat.R;

import java.util.ArrayList;
import java.util.List;

public class StoryAdapter extends RecyclerView.Adapter<StoryAdapter.VH> {
    public interface Listener {
        void onStoryClick(StoryItem s);
    }

    private final List<StoryItem> items = new ArrayList<>();
    private final Listener listener;

    public StoryAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submitList(List<StoryItem> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_story, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        StoryItem s = items.get(position);
        h.tvAuthor.setText(s.authorName != null && !s.authorName.isEmpty() ? s.authorName : "مستخدم");
        h.tvPreview.setText(s.textContent != null && !s.textContent.isEmpty() ? s.textContent : s.caption);
        h.itemView.setOnClickListener(v -> listener.onStoryClick(s));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView tvAuthor, tvPreview;

        VH(View v) {
            super(v);
            tvAuthor = v.findViewById(R.id.tv_story_author);
            tvPreview = v.findViewById(R.id.tv_story_preview);
        }
    }
}
