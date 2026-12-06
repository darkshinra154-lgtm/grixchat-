package com.darkshinra.amdarkchat.ui.screens;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.darkshinra.amdarkchat.data.models.StoryItem;
import com.darkshinra.amdarkchat.data.repositories.SocialRepository;
import com.darkshinra.amdarkchat.ui.adapters.StoryAdapter;
import com.darkshinra.amdarkchat.utils.ResultCallback;
import com.darkshinra.amdarkchat.R;

import java.util.List;

public class StatusFragment extends Fragment {
    private SocialRepository repo;
    private StoryAdapter adapter;
    private SwipeRefreshLayout swipe;
    private TextView tvEmpty;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_status, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        repo = new SocialRepository(requireContext());
        swipe = view.findViewById(R.id.swipe_status);
        tvEmpty = view.findViewById(R.id.tv_empty_stories);
        RecyclerView rv = view.findViewById(R.id.rv_stories);

        adapter = new StoryAdapter(story -> {
            Intent i = new Intent(requireContext(), StatusViewerActivity.class);
            i.putExtra("author", story.authorName);
            i.putExtra("text", story.textContent);
            i.putExtra("bg_color", story.bgColor);
            i.putExtra("expires_at", story.expiresAt);
            startActivity(i);
        });
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        rv.setAdapter(adapter);

        view.findViewById(R.id.btn_my_status).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), StatusEditorActivity.class)));
        swipe.setOnRefreshListener(this::loadStories);
    }

    @Override
    public void onResume() {
        super.onResume();
        loadStories();
    }

    private void loadStories() {
        swipe.setRefreshing(true);
        repo.loadStories(new ResultCallback<List<StoryItem>>() {
            @Override
            public void onSuccess(List<StoryItem> data) {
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
