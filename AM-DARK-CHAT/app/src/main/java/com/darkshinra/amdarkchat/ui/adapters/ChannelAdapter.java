package com.darkshinra.amdarkchat.ui.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.darkshinra.amdarkchat.data.models.ChannelItem;
import com.darkshinra.amdarkchat.R;

import java.util.ArrayList;
import java.util.List;

public class ChannelAdapter extends RecyclerView.Adapter<ChannelAdapter.VH> {
    public interface Listener {
        void onOpenChannel(ChannelItem ch);
        void onToggleFollow(ChannelItem ch);
    }

    private final List<ChannelItem> items = new ArrayList<>();
    private final Listener listener;

    public ChannelAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submitList(List<ChannelItem> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_channel, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        ChannelItem ch = items.get(position);
        h.tvTitle.setText(ch.title + (ch.isVerified ? " ✓" : ""));
        h.tvDesc.setText(ch.description);
        h.tvFollowers.setText(ch.followerCount + " متابع");
        h.btnFollow.setText(ch.isFollowing ? R.string.btn_following : R.string.btn_follow);
        h.btnFollow.setOnClickListener(v -> listener.onToggleFollow(ch));
        h.itemView.setOnClickListener(v -> listener.onOpenChannel(ch));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView tvTitle, tvDesc, tvFollowers;
        final Button btnFollow;

        VH(View v) {
            super(v);
            tvTitle = v.findViewById(R.id.tv_channel_title);
            tvDesc = v.findViewById(R.id.tv_channel_desc);
            tvFollowers = v.findViewById(R.id.tv_channel_followers);
            btnFollow = v.findViewById(R.id.btn_follow_channel);
        }
    }
}
