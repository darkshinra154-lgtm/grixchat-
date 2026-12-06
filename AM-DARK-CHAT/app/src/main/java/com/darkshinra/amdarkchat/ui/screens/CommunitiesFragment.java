package com.darkshinra.amdarkchat.ui.screens;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.darkshinra.amdarkchat.data.models.ChannelItem;
import com.darkshinra.amdarkchat.data.repositories.SocialRepository;
import com.darkshinra.amdarkchat.ui.adapters.ChannelAdapter;
import com.darkshinra.amdarkchat.utils.ResultCallback;
import com.darkshinra.amdarkchat.R;

import java.util.List;

public class CommunitiesFragment extends Fragment {
    private SocialRepository repo;
    private ChannelAdapter adapter;
    private SwipeRefreshLayout swipe;
    private TextView tvEmpty;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_communities, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        repo = new SocialRepository(requireContext());
        swipe = view.findViewById(R.id.swipe_channels);
        tvEmpty = view.findViewById(R.id.tv_empty_channels);
        RecyclerView rv = view.findViewById(R.id.rv_channels);

        adapter = new ChannelAdapter(new ChannelAdapter.Listener() {
            @Override
            public void onOpenChannel(ChannelItem ch) {
                Intent i = new Intent(requireContext(), ChannelDetailActivity.class);
                i.putExtra("channel_title", ch.title);
                i.putExtra("conversation_id", ch.conversationId);
                startActivity(i);
            }

            @Override
            public void onToggleFollow(ChannelItem ch) {
                ch.isFollowing = !ch.isFollowing;
                ch.followerCount += ch.isFollowing ? 1 : -1;
                adapter.notifyDataSetChanged();
                Toast.makeText(requireContext(), ch.isFollowing ? "تمت متابعة القناة" : "تم إلغاء المتابعة", Toast.LENGTH_SHORT).show();
            }
        });
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        rv.setAdapter(adapter);
        swipe.setOnRefreshListener(this::loadChannels);
    }

    @Override
    public void onResume() {
        super.onResume();
        loadChannels();
    }

    private void loadChannels() {
        swipe.setRefreshing(true);
        repo.loadChannels(new ResultCallback<List<ChannelItem>>() {
            @Override
            public void onSuccess(List<ChannelItem> data) {
                if (!isAdded()) return;
                swipe.setRefreshing(false);
                adapter.submitList(data);
                tvEmpty.setVisibility(data.isEmpty() ? View.VISIBLE : View.GONE);
            }

            @Override
            public void onError(String message, int httpCode) {
                if (!isAdded()) return;
                swipe.setRefreshing(false);
                tvEmpty.setVisibility(View.VISIBLE);
            }
        });
    }
}
