package com.darkshinra.amdarkchat.ui.adapters;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.darkshinra.amdarkchat.data.models.UserProfile;
import com.darkshinra.amdarkchat.R;

import java.util.ArrayList;
import java.util.List;

public class UserSearchAdapter extends RecyclerView.Adapter<UserSearchAdapter.VH> {
    public interface Listener {
        void onUserSelected(UserProfile user);
    }

    private final List<UserProfile> items = new ArrayList<>();
    private final Listener listener;

    public UserSearchAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submitList(List<UserProfile> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_user_result, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        UserProfile u = items.get(position);
        h.tvName.setText(u.fullName != null && !u.fullName.isEmpty() ? u.fullName : u.username);
        h.tvHandle.setText("@" + u.username);
        h.itemView.setOnClickListener(v -> listener.onUserSelected(u));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView tvName, tvHandle;

        VH(View v) {
            super(v);
            tvName = v.findViewById(R.id.tv_user_name);
            tvHandle = v.findViewById(R.id.tv_user_handle);
        }
    }
}
