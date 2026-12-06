package com.darkshinra.amdarkchat.ui.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.darkshinra.amdarkchat.data.models.CallRecord;
import com.darkshinra.amdarkchat.R;

import java.util.ArrayList;
import java.util.List;

public class CallLogAdapter extends RecyclerView.Adapter<CallLogAdapter.VH> {
    public interface Listener {
        void onRecall(CallRecord rec);
    }

    private final List<CallRecord> items = new ArrayList<>();
    private final Listener listener;

    public CallLogAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submitList(List<CallRecord> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_call_log, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        CallRecord c = items.get(position);
        h.tvPeer.setText("video".equals(c.callType) ? "مكالمة فيديو" : "مكالمة صوتية");
        h.tvMeta.setText(c.status + " • " + (c.createdAt != null && c.createdAt.length() >= 16 ? c.createdAt.substring(0, 16).replace("T", " ") : ""));
        h.ivType.setImageResource("video".equals(c.callType) ? R.drawable.ic_call_video_24 : R.drawable.ic_calls_24);
        h.itemView.setOnClickListener(v -> listener.onRecall(c));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView tvPeer, tvMeta;
        final ImageView ivType;

        VH(View v) {
            super(v);
            tvPeer = v.findViewById(R.id.tv_call_peer);
            tvMeta = v.findViewById(R.id.tv_call_meta);
            ivType = v.findViewById(R.id.iv_call_type);
        }
    }
}
