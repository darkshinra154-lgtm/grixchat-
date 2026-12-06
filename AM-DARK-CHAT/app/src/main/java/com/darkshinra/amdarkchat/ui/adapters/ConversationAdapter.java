package com.darkshinra.amdarkchat.ui.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.darkshinra.amdarkchat.data.models.Conversation;
import com.darkshinra.amdarkchat.R;

public class ConversationAdapter extends ListAdapter<Conversation, ConversationAdapter.VH> {
    public interface Listener {
        void onConversationClick(Conversation c);
        void onConversationLongClick(Conversation c);
    }

    private final Listener listener;

    public ConversationAdapter(Listener listener) {
        super(DIFF);
        this.listener = listener;
    }

    private static final DiffUtil.ItemCallback<Conversation> DIFF = new DiffUtil.ItemCallback<Conversation>() {
        @Override
        public boolean areItemsTheSame(@NonNull Conversation a, @NonNull Conversation b) {
            return a.id.equals(b.id);
        }

        @Override
        public boolean areContentsTheSame(@NonNull Conversation a, @NonNull Conversation b) {
            return safeEq(a.title, b.title)
                    && safeEq(a.lastMessagePreview, b.lastMessagePreview)
                    && safeEq(a.lastMessageAt, b.lastMessageAt)
                    && a.unreadCount == b.unreadCount
                    && a.isPinned == b.isPinned
                    && a.isLocked == b.isLocked;
        }

        private boolean safeEq(String s1, String s2) {
            return s1 == null ? s2 == null : s1.equals(s2);
        }
    };

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_conversation, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Conversation c = getItem(position);
        h.tvTitle.setText(c.title != null && !c.title.isEmpty() ? c.title : "محادثة");
        h.tvPreview.setText(c.isLocked ? "محادثة مقفلة" : (c.lastMessagePreview == null ? "" : c.lastMessagePreview));
        h.tvTime.setText(formatShortTime(c.lastMessageAt));
        h.viewOnline.setVisibility(c.otherOnline ? View.VISIBLE : View.GONE);
        h.ivPinned.setVisibility(c.isPinned ? View.VISIBLE : View.GONE);
        h.ivLocked.setVisibility(c.isLocked ? View.VISIBLE : View.GONE);
        if (c.unreadCount > 0) {
            h.tvUnread.setVisibility(View.VISIBLE);
            h.tvUnread.setText(c.unreadCount > 99 ? "99+" : String.valueOf(c.unreadCount));
        } else {
            h.tvUnread.setVisibility(View.GONE);
        }
        h.itemView.setOnClickListener(v -> listener.onConversationClick(c));
        h.itemView.setOnLongClickListener(v -> {
            listener.onConversationLongClick(c);
            return true;
        });
    }

    private String formatShortTime(String iso) {
        if (iso == null || iso.length() < 16) return "";
        return iso.substring(11, 16);
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView tvTitle, tvPreview, tvTime, tvUnread;
        final View viewOnline;
        final ImageView ivPinned, ivLocked;

        VH(View v) {
            super(v);
            tvTitle = v.findViewById(R.id.tv_title);
            tvPreview = v.findViewById(R.id.tv_preview);
            tvTime = v.findViewById(R.id.tv_time);
            tvUnread = v.findViewById(R.id.tv_unread);
            viewOnline = v.findViewById(R.id.view_online_dot);
            ivPinned = v.findViewById(R.id.iv_pinned);
            ivLocked = v.findViewById(R.id.iv_locked);
        }
    }
}
