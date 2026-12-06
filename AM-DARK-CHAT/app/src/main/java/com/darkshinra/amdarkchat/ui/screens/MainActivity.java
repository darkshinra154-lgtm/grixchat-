package com.darkshinra.amdarkchat.ui.screens;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import androidx.viewpager2.widget.ViewPager2;

import com.darkshinra.amdarkchat.data.remote.SupabaseRestService;
import com.darkshinra.amdarkchat.data.repositories.ChatRepository;
import com.darkshinra.amdarkchat.security.SecureTokenStore;
import com.darkshinra.amdarkchat.utils.AppExecutors;
import com.darkshinra.amdarkchat.utils.InsetUtils;
import com.darkshinra.amdarkchat.R;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.List;

public class MainActivity extends AppCompatActivity {
    private ViewPager2 viewPager;
    private BottomNavigationView bottomNav;
    private TextView tvOfflineBanner;
    private FloatingActionButton fabPrimary;
    private ConnectivityManager connectivityManager;
    private ConnectivityManager.NetworkCallback networkCallback;

    private final ActivityResultLauncher<String> notifPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> {});

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        InsetUtils.enableEdgeToEdge(this, findViewById(R.id.root_main));

        if (SecureTokenStore.getInstance(this).getActiveAccount() == null) {
            startActivity(new Intent(this, SignInActivity.class));
            finish();
            return;
        }

        tvOfflineBanner = findViewById(R.id.tv_offline_banner);
        viewPager = findViewById(R.id.view_pager);
        bottomNav = findViewById(R.id.bottom_nav);
        fabPrimary = findViewById(R.id.fab_primary);

        setupTabs();
        setupToolbarActions();
        requestNotificationPermissionIfNeeded();
        registerNetworkMonitor();
        setPresence(true);
    }

    private void setupTabs() {
        viewPager.setAdapter(new FragmentStateAdapter(this) {
            @NonNull
            @Override
            public Fragment createFragment(int position) {
                switch (position) {
                    case 1: return new StatusFragment();
                    case 2: return new CommunitiesFragment();
                    case 3: return new CallsFragment();
                    default: return new ChatsFragment();
                }
            }

            @Override
            public int getItemCount() {
                return 4;
            }
        });

        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_chats) viewPager.setCurrentItem(0, true);
            else if (id == R.id.nav_status) viewPager.setCurrentItem(1, true);
            else if (id == R.id.nav_communities) viewPager.setCurrentItem(2, true);
            else if (id == R.id.nav_calls) viewPager.setCurrentItem(3, true);
            return true;
        });

        viewPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                int[] ids = {R.id.nav_chats, R.id.nav_status, R.id.nav_communities, R.id.nav_calls};
                bottomNav.setSelectedItemId(ids[position]);
            }
        });

        fabPrimary.setOnClickListener(v -> {
            int tab = viewPager.getCurrentItem();
            if (tab == 1) {
                startActivity(new Intent(this, StatusEditorActivity.class));
            } else {
                startActivity(new Intent(this, UserSearchActivity.class));
            }
        });
    }

    private void setupToolbarActions() {
        findViewById(R.id.btn_camera_shortcut).setOnClickListener(v ->
                startActivity(new Intent(this, StatusEditorActivity.class)));
        findViewById(R.id.btn_search).setOnClickListener(v ->
                startActivity(new Intent(this, UserSearchActivity.class)));
        findViewById(R.id.btn_more_menu).setOnClickListener(this::showMoreMenu);
    }

    private void showMoreMenu(View anchor) {
        PopupMenu popup = new PopupMenu(this, anchor);
        popup.getMenu().add(0, 1, 0, R.string.action_new_group);
        popup.getMenu().add(0, 2, 1, R.string.action_profile);
        popup.getMenu().add(0, 3, 2, "تبديل الحساب / إضافة حساب");
        popup.getMenu().add(0, 4, 3, R.string.action_settings);
        popup.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 1:
                    startActivity(new Intent(this, CreateGroupActivity.class));
                    return true;
                case 2:
                    startActivity(new Intent(this, ProfileActivity.class));
                    return true;
                case 3:
                    showAccountSwitcher();
                    return true;
                case 4:
                    startActivity(new Intent(this, SettingsActivity.class));
                    return true;
                default:
                    return false;
            }
        });
        popup.show();
    }

    private void showAccountSwitcher() {
        List<SecureTokenStore.StoredAccount> accounts = SecureTokenStore.getInstance(this).loadAllAccounts();
        String[] labels = new String[accounts.size() + 1];
        for (int i = 0; i < accounts.size(); i++) {
            SecureTokenStore.StoredAccount a = accounts.get(i);
            labels[i] = (a.fullName != null && !a.fullName.isEmpty() ? a.fullName : a.email) + " (" + a.email + ")";
        }
        labels[accounts.size()] = "+ إضافة حساب جديد";

        new AlertDialog.Builder(this)
                .setTitle("الحسابات على هذا الجهاز")
                .setItems(labels, (d, which) -> {
                    if (which == accounts.size()) {
                        startActivity(new Intent(this, SignInActivity.class));
                    } else {
                        SecureTokenStore.getInstance(this).switchActiveAccount(accounts.get(which).userId);
                        Toast.makeText(this, "تم التبديل إلى " + labels[which], Toast.LENGTH_SHORT).show();
                        recreate();
                    }
                })
                .show();
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    private void registerNetworkMonitor() {
        connectivityManager = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        if (connectivityManager == null) return;
        updateOfflineBanner(isNetworkAvailable());

        networkCallback = new ConnectivityManager.NetworkCallback() {
            @Override
            public void onAvailable(@NonNull Network network) {
                runOnUiThread(() -> {
                    updateOfflineBanner(true);
                    new ChatRepository(MainActivity.this).flushOutbox(null);
                });
            }

            @Override
            public void onLost(@NonNull Network network) {
                runOnUiThread(() -> updateOfflineBanner(false));
            }
        };
        connectivityManager.registerDefaultNetworkCallback(networkCallback);
    }

    private boolean isNetworkAvailable() {
        if (connectivityManager == null) return true;
        Network active = connectivityManager.getActiveNetwork();
        if (active == null) return false;
        NetworkCapabilities caps = connectivityManager.getNetworkCapabilities(active);
        return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    private void updateOfflineBanner(boolean online) {
        if (tvOfflineBanner != null) {
            tvOfflineBanner.setVisibility(online ? View.GONE : View.VISIBLE);
        }
    }

    private void setPresence(boolean online) {
        SecureTokenStore.StoredAccount acc = SecureTokenStore.getInstance(this).getActiveAccount();
        if (acc == null) return;
        AppExecutors.getInstance().networkIO().execute(() ->
                new SupabaseRestService(this).updatePresence(acc.userId, online));
    }

    @Override
    protected void onDestroy() {
        if (connectivityManager != null && networkCallback != null) {
            try {
                connectivityManager.unregisterNetworkCallback(networkCallback);
            } catch (Exception ignored) {}
        }
        setPresence(false);
        super.onDestroy();
    }
}
