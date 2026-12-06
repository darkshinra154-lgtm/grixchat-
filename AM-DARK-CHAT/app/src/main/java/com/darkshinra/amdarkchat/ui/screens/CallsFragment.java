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

import com.darkshinra.amdarkchat.data.models.CallRecord;
import com.darkshinra.amdarkchat.data.repositories.SocialRepository;
import com.darkshinra.amdarkchat.ui.adapters.CallLogAdapter;
import com.darkshinra.amdarkchat.utils.ResultCallback;
import com.darkshinra.amdarkchat.R;

import java.util.List;

public class CallsFragment extends Fragment {
    private SocialRepository repo;
    private CallLogAdapter adapter;
    private SwipeRefreshLayout swipe;
    private TextView tvEmpty;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_calls, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        repo = new SocialRepository(requireContext());
        swipe = view.findViewById(R.id.swipe_calls);
        tvEmpty = view.findViewById(R.id.tv_empty_calls);
        RecyclerView rv = view.findViewById(R.id.rv_call_logs);

        adapter = new CallLogAdapter(rec -> {
            Intent i = new Intent(requireContext(), CallActivity.class);
            i.putExtra("conversation_id", rec.conversationId);
            i.putExtra("call_type", rec.callType);
            i.putExtra("peer_name", "إعادة الاتصال");
            startActivity(i);
        });
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        rv.setAdapter(adapter);
        swipe.setOnRefreshListener(this::loadLogs);
    }

    @Override
    public void onResume() {
        super.onResume();
        loadLogs();
    }

    private void loadLogs() {
        swipe.setRefreshing(true);
        repo.loadCallLogs(new ResultCallback<List<CallRecord>>() {
            @Override
            public void onSuccess(List<CallRecord> data) {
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
