package com.darkshinra.amdarkchat.ui.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.darkshinra.amdarkchat.data.models.Message;
import com.darkshinra.amdarkchat.utils.ValidationUtils;
import com.darkshinra.amdarkchat.R;

public class MessageAdapter extends ListAdapter<Message, MessageAdapter.MsgVH> {
    private static final int TYPE_OUT = 1;
    private static final int TYPE_IN = 2;

    public interface Listener {
        void onMessageLongClick(Message m);
        void onMediaClick(Message m);
    }

    private final String myUserId;
    private final Listener listener;

    public MessageAdapter(String myUserId, Listener listener) {
        super(DIFF);
        this.myUserId = myUserId;
        this.listener = listener;
    }

    private static final DiffUtil.ItemCallback<Message> DIFF = new DiffUtil.ItemCallback<Message>() {
        @Override
        public boolean areItemsTheSame(@NonNull Message a, @NonNull Message b) {
            String ka = (a.clientMsgId != null && !a.clientMsgId.isEmpty()) ? a.clientMsgId : a.id;
            String kb = (b.clientMsgId != null && !b.clientMsgId.isEmpty()) ? b.clientMsgId : b.id;
            return ka.equals(kb);
        }

        @Override
        public boolean areContentsTheSame(@NonNull Message a, @NonNull Message b) {
            return safeEq(a.body, b.body)
                    && safeEq(a.localSyncStatus, b.localSyncStatus)
                    && safeEq(a.deletedForAllAt, b.deletedForAllAt)
                    && safeEq(a.editedAt, b.editedAt)
                    && safeEq(a.reactionsSummary, b.reactionsSummary);
        }

        private boolean safeEq(String s1, String s2) {
            return s1 == null ? s2 == null : s1.equals(s2);
        }
    };

    @Override
    public int getItemViewType(int position) {
        Message m = getItem(position);
        return myUserId.equals(m.senderId) ? TYPE_OUT : TYPE_IN;
    }

    @NonNull
    @Override
    public MsgVH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        int layout = viewType == TYPE_OUT ? R.layout.item_message_outgoing : R.layout.item_message_incoming;
        View v = LayoutInflater.from(parent.getContext()).inflate(layout, parent, false);
        return new MsgVH(v, viewType == TYPE_OUT);
    }

    @Override
    public void onBindViewHolder(@NonNull MsgVH h, int position) {
        Message m = getItem(position);
        boolean deleted = m.deletedForAllAt != null && !m.deletedForAllAt.isEmpty();

        if (deleted) {
            h.tvBody.setText("تم حذف هذه الرسالة");
        } else if (m.isViewOnce) {
            h.tvBody.setText("🔒 وسائط للعرض لمرة واحدة (اضغط للمعاينة)");
        } else if (!"text".equals(m.messageType) && (m.body == null || m.body.isEmpty())) {
            h.tvBody.setText(labelForType(m.messageType));
        } else {
            h.tvBody.setText(ValidationUtils.formatChatText(m.body));
        }

        if (m.replyToId != null && !m.replyToId.isEmpty()) {
            h.tvReplyQuote.setVisibility(View.VISIBLE);
            h.tvReplyQuote.setText(m.replyPreview != null && !m.replyPreview.isEmpty() ? m.replyPreview : "رد على رسالة");
        } else {
            h.tvReplyQuote.setVisibility(View.GONE);
        }

        if (m.reactionsSummary != null && !m.reactionsSummary.isEmpty()) {
            h.tvReactions.setVisibility(View.VISIBLE);
            h.tvReactions.setText(m.reactionsSummary);
        } else {
            h.tvReactions.setVisibility(View.GONE);
        }

        String time = m.createdAt != null && m.createdAt.length() >= 16 ? m.createdAt.substring(11, 16) : "";
        String edited = m.editedAt != null && !m.editedAt.isEmpty() ? " • معدّلة" : "";
        String starred = m.isStarred ? " ★" : "";
        h.tvMeta.setText(time + edited + starred);

        if (h.isOutgoing && h.ivTick != null) {
            String st = m.localSyncStatus == null ? "sent" : m.localSyncStatus;
            if ("pending".equals(st)) {
                h.ivTick.setImageResource(R.drawable.ic_check_single_16);
                h.ivTick.setColorFilter(ContextCompat.getColor(h.itemView.getContext(), R.color.tick_default));
            } else if ("failed".equals(st)) {
                h.ivTick.setImageResource(R.drawable.ic_check_single_16);
                h.ivTick.setColorFilter(ContextCompat.getColor(h.itemView.getContext(), R.color.status_danger));
            } else if ("read".equals(st)) {
                h.ivTick.setImageResource(R.drawable.ic_check_double_16);
                h.ivTick.setColorFilter(ContextCompat.getColor(h.itemView.getContext(), R.color.tick_read));
            } else {
                h.ivTick.setImageResource(R.drawable.ic_check_double_16);
                h.ivTick.setColorFilter(ContextCompat.getColor(h.itemView.getContext(), R.color.tick_default));
            }
        }

        h.itemView.setOnLongClickListener(v -> {
            listener.onMessageLongClick(m);
            return true;
        });
        h.itemView.setOnClickListener(v -> {
            if (!"text".equals(m.messageType)) {
                listener.onMediaClick(m);
            }
        });
    }

    private String labelForType(String type) {
        switch (type) {
            case "image": return "📷 صورة مرفقة";
            case "video": return "🎥 فيديو مرفق";
            case "voice_note": return "🎤 رسالة صوتية";
            case "file": return "📎 ملف مرفق";
            case "location": return "📍 موقع مشارَك";
            case "poll": return "📊 استطلاع رأي";
            case "event": return "📅 حدث مجموعة";
            default: return "رسالة";
        }
    }

    static class MsgVH extends RecyclerView.ViewHolder {
        final boolean isOutgoing;
        final TextView tvBody, tvReplyQuote, tvReactions, tvMeta;
        final ImageView ivTick;

        MsgVH(View v, boolean isOutgoing) {
            super(v);
            this.isOutgoing = isOutgoing;
            tvBody = v.findViewById(R.id.tv_msg_body);
            tvReplyQuote = v.findViewById(R.id.tv_reply_quote);
            tvReactions = v.findViewById(R.id.tv_reactions);
            tvMeta = v.findViewById(R.id.tv_msg_meta);
            ivTick = v.findViewById(R.id.iv_tick);
        }
    }
}
