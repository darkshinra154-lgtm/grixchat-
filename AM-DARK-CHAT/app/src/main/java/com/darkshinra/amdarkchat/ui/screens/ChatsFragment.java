package com.darkshinra.amdarkchat.ui.screens;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.darkshinra.amdarkchat.data.models.Conversation;
import com.darkshinra.amdarkchat.data.repositories.ChatRepository;
import com.darkshinra.amdarkchat.security.AppLockManager;
import com.darkshinra.amdarkchat.ui.adapters.ConversationAdapter;
import com.darkshinra.amdarkchat.utils.ResultCallback;
import com.darkshinra.amdarkchat.R;
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.List;

public class ChatsFragment extends Fragment {
    private ChatRepository repo;
    private ConversationAdapter adapter;
    private SwipeRefreshLayout swipe;
    private View layoutEmpty;
    private TextView tvEmpty;
    private Button btnRetry;
    private final List<Conversation> allConversations = new ArrayList<>();
    private int currentFilterId = R.id.chip_all;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_chats, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        repo = new ChatRepository(requireContext());

        swipe = view.findViewById(R.id.swipe_chats);
        layoutEmpty = view.findViewById(R.id.layout_empty_chats);
        tvEmpty = view.findViewById(R.id.tv_empty_chats);
        btnRetry = view.findViewById(R.id.btn_retry_chats);
        RecyclerView rv = view.findViewById(R.id.rv_conversations);
        ChipGroup chips = view.findViewById(R.id.chip_group_filters);

        adapter = new ConversationAdapter(new ConversationAdapter.Listener() {
            @Override
            public void onConversationClick(Conversation c) {
                openConversation(c);
            }

            @Override
            public void onConversationLongClick(Conversation c) {
                showConversationActions(c);
            }
        });
        rv.setLayoutManager(new LinearLayoutManager(requireContext()));
        rv.setAdapter(adapter);

        chips.setOnCheckedChangeListener((group, checkedId) -> {
            currentFilterId = checkedId;
            applyFilter();
        });

        swipe.setOnRefreshListener(this::loadData);
        btnRetry.setOnClickListener(v -> loadData());
    }

    @Override
    public void onResume() {
        super.onResume();
        loadData();
    }

    private void loadData() {
        swipe.setRefreshing(true);
        repo.loadConversations(new ResultCallback<List<Conversation>>() {
            @Override
            public void onSuccess(List<Conversation> data) {
                if (!isAdded()) return;
                swipe.setRefreshing(false);
                allConversations.clear();
                allConversations.addAll(data);
                applyFilter();
            }

            @Override
            public void onError(String message, int httpCode) {
                if (!isAdded()) return;
                swipe.setRefreshing(false);
                if (allConversations.isEmpty()) {
                    layoutEmpty.setVisibility(View.VISIBLE);
                    tvEmpty.setText(message != null ? message : getString(R.string.err_network));
                    btnRetry.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    private void applyFilter() {
        List<Conversation> filtered = new ArrayList<>();
        for (Conversation c : allConversations) {
            boolean lockedLocal = AppLockManager.getInstance(requireContext()).isChatLocked(c.id);
            c.isLocked = c.isLocked || lockedLocal;
            if (currentFilterId == R.id.chip_archived) {
                if (c.isArchived) filtered.add(c);
            } else {
                if (c.isArchived) continue;
                if (currentFilterId == R.id.chip_unread && c.unreadCount <= 0) continue;
                if (currentFilterId == R.id.chip_favorites && !c.isFavorite) continue;
                if (currentFilterId == R.id.chip_groups && !"group".equals(c.type)) continue;
                filtered.add(c);
            }
        }
        adapter.submitList(filtered);
        layoutEmpty.setVisibility(filtered.isEmpty() ? View.VISIBLE : View.GONE);
        if (filtered.isEmpty()) {
            tvEmpty.setText(R.string.empty_chats);
            btnRetry.setVisibility(View.GONE);
        }
    }

    private void openConversation(Conversation c) {
        if (c.isLocked) {
            Intent lock = new Intent(requireContext(), AppLockActivity.class);
            lock.putExtra("mode", "unlock_chat");
            lock.putExtra("conversation_id", c.id);
            lock.putExtra("chat_title", c.title);
            lock.putExtra("chat_type", c.type);
            lock.putExtra("other_user_id", c.otherUserId);
            startActivity(lock);
            return;
        }
        Intent i = new Intent(requireContext(), ChatActivity.class);
        i.putExtra("conversation_id", c.id);
        i.putExtra("chat_title", c.title);
        i.putExtra("chat_type", c.type);
        i.putExtra("other_user_id", c.otherUserId);
        startActivity(i);
    }

    private void showConversationActions(Conversation c) {
        String[] actions = {
                c.isPinned ? "إلغاء التثبيت" : "تثبيت المحادثة",
                c.isArchived ? "إلغاء الأرشفة" : "أرشفة المحادثة",
                c.isFavorite ? "إزالة من المفضلة" : "إضافة للمفضلة",
                c.isLocked ? "إلغاء قفل المحادثة" : "قفل المحادثة برمز"
        };
        new AlertDialog.Builder(requireContext())
                .setTitle(c.title)
                .setItems(actions, (d, which) -> {
                    if (which == 0) updateFlag(c, "is_pinned", !c.isPinned);
                    else if (which == 1) updateFlag(c, "is_archived", !c.isArchived);
                    else if (which == 2) updateFlag(c, "is_favorite", !c.isFavorite);
                    else if (which == 3) {
                        boolean newLock = !c.isLocked;
                        AppLockManager.getInstance(requireContext()).toggleChatLocked(c.id, newLock);
                        updateFlag(c, "is_locked", newLock);
                    }
                })
                .show();
    }

    private void updateFlag(Conversation c, String field, boolean value) {
        repo.toggleConversationFlag(c.id, field, value, new ResultCallback<Boolean>() {
            @Override
            public void onSuccess(Boolean data) {
                loadData();
            }

            @Override
            public void onError(String message, int httpCode) {
                Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show();
            }
        });
    }
}
