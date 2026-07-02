package com.example.xiaovtask.ui.main;

import android.Manifest;
import android.app.Fragment;
import android.app.FragmentTransaction;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.view.View;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.widget.TooltipCompat;
import androidx.core.content.ContextCompat;

import com.example.xiaovtask.R;
import com.example.xiaovtask.constant.AppConstants;
import com.example.xiaovtask.ui.auth.AuthActivity;
import com.example.xiaovtask.ui.ask.AskVFragment;
import com.example.xiaovtask.ui.confirm.ConfirmFragment;
import com.example.xiaovtask.ui.home.HomeFragment;
import com.example.xiaovtask.ui.input.InputFragment;
import com.example.xiaovtask.ui.mine.MineFragment;
import com.example.xiaovtask.ui.task.TaskFragment;
import com.example.xiaovtask.model.RecognitionResult;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.di.ServiceLocator;
import com.example.xiaovtask.util.PermissionUtil;
import com.example.xiaovtask.util.WindowInsetsUtil;
import com.google.android.material.bottomnavigation.BottomNavigationView;

@SuppressWarnings("deprecation")
public class MainActivity extends ComponentActivity {
    private static final long NAV_ITEM_ANIMATION_DURATION_MS = 180L;
    private BottomNavigationView bottomNavigation;
    private int selectedNavItemId = R.id.navHome;
    private ActivityResultLauncher<String> notificationPermissionLauncher;
    private ActivityResultLauncher<String> microphonePermissionLauncher;
    private ActivityResultLauncher<Intent> reminderSettingsLauncher;
    private PermissionResultCallback microphonePermissionCallback;
    private boolean authReceiverRegistered;
    private final BroadcastReceiver authExpiredReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (AppConstants.ACTION_AUTH_EXPIRED.equals(intent.getAction())) {
                openAuthPage();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setupPermissionLaunchers();
        setContentView(R.layout.activity_main);
        WindowInsetsUtil.applySafeArea(this, findViewById(R.id.mainRoot));
        bindViews();
        setupNavigation();
        requestNotificationPermissionIfNeeded();
        restoreFutureReminders();
        if (savedInstanceState == null) {
            bottomNavigation.getMenu().findItem(R.id.navHome).setChecked(true);
            showFragment(new HomeFragment());
        } else {
            selectedNavItemId = savedInstanceState.getInt(
                    AppConstants.STATE_SELECTED_NAV_ITEM,
                    R.id.navHome
            );
            bottomNavigation.getMenu().findItem(selectedNavItemId).setChecked(true);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putInt(AppConstants.STATE_SELECTED_NAV_ITEM, selectedNavItemId);
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onStart() {
        super.onStart();
        IntentFilter filter = new IntentFilter(AppConstants.ACTION_AUTH_EXPIRED);
        ContextCompat.registerReceiver(
                this,
                authExpiredReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
        );
        authReceiverRegistered = true;
    }

    @Override
    protected void onStop() {
        if (authReceiverRegistered) {
            unregisterReceiver(authExpiredReceiver);
            authReceiverRegistered = false;
        }
        super.onStop();
    }

    private void setupPermissionLaunchers() {
        notificationPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                isGranted -> {
                    if (Boolean.TRUE.equals(isGranted)) {
                        restoreFutureReminders();
                    } else {
                        Toast.makeText(
                                this,
                                R.string.notification_permission_denied_hint,
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                }
        );
        microphonePermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                isGranted -> {
                    PermissionResultCallback callback = microphonePermissionCallback;
                    microphonePermissionCallback = null;
                    if (callback != null) {
                        callback.onResult(Boolean.TRUE.equals(isGranted));
                    }
                }
        );
        reminderSettingsLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (PermissionUtil.canShowNotifications(this)
                            && PermissionUtil.canScheduleExactAlarms(this)) {
                        restoreFutureReminders();
                    } else {
                        Toast.makeText(
                                this,
                                R.string.reminder_permission_still_missing,
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                }
        );
    }

    private void requestNotificationPermissionIfNeeded() {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.TIRAMISU) {
            return;
        }
        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED) {
            return;
        }
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
    }

    public void requestReminderPermission(String permissionToRequest) {
        if (permissionToRequest == null || permissionToRequest.trim().isEmpty()) {
            Toast.makeText(this, R.string.reminder_settings_unavailable, Toast.LENGTH_SHORT).show();
            return;
        }
        if (Manifest.permission.POST_NOTIFICATIONS.equals(permissionToRequest)) {
            requestNotificationPermissionIfNeeded();
            return;
        }
        Intent intent;
        if (AppConstants.ACTION_APP_NOTIFICATION_SETTINGS.equals(permissionToRequest)
                && android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O) {
            intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.parse("package:" + getPackageName()));
        } else if (AppConstants.ACTION_APP_NOTIFICATION_SETTINGS.equals(permissionToRequest)) {
            intent = new Intent(permissionToRequest);
            intent.putExtra(AppConstants.EXTRA_APP_PACKAGE, getPackageName());
        } else {
            intent = new Intent(permissionToRequest);
            intent.setData(Uri.parse("package:" + getPackageName()));
        }
        try {
            reminderSettingsLauncher.launch(intent);
        } catch (Exception exception) {
            Log.e(AppConstants.TAG, "无法打开提醒权限设置", exception);
            Toast.makeText(this, R.string.reminder_settings_unavailable, Toast.LENGTH_SHORT).show();
        }
    }

    public void requestMicrophonePermission(PermissionResultCallback callback) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
            callback.onResult(true);
            return;
        }
        microphonePermissionCallback = callback;
        microphonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO);
    }

    public interface PermissionResultCallback {
        void onResult(boolean granted);
    }

    private void restoreFutureReminders() {
        ServiceLocator.provideAppExecutors().networkIO(() ->
                ServiceLocator.provideReminderRestoreCoordinator()
                        .restoreFutureReminders(result -> {
                            if (result.getStatus() == AppResult.Status.ERROR) {
                                Log.e(AppConstants.TAG, "应用启动恢复提醒失败", result.getThrowable());
                            }
                        })
        );
    }

    private void bindViews() {
        bottomNavigation = findViewById(R.id.bottomNavigation);
    }

    private void setupNavigation() {
        bottomNavigation.setOnItemSelectedListener(item -> navigateToRoot(item.getItemId()));
        bottomNavigation.setOnItemReselectedListener(item -> navigateToRoot(item.getItemId()));
        setNavigationTooltips();
    }

    public void openInputPage() {
        showFragment(new InputFragment());
    }

    public void openConfirmPage(RecognitionResult result) {
        showFragment(ConfirmFragment.newInstance(result));
    }

    public void openTaskPage() {
        selectNavigationItem(R.id.navTask);
    }

    public void openAskVPage() {
        selectNavigationItem(R.id.navAskV);
    }

    private void openAuthPage() {
        Intent intent = new Intent(this, AuthActivity.class);
        intent.putExtra(AppConstants.EXTRA_AUTH_EXPIRED, true);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private boolean navigateToRoot(int itemId) {
        Fragment fragment = createRootFragment(itemId);
        if (fragment == null) {
            return false;
        }
        selectedNavItemId = itemId;
        showFragment(fragment);
        animateSelectedNavigationItem(itemId);
        return true;
    }

    private Fragment createRootFragment(int itemId) {
        if (itemId == R.id.navHome) {
            return new HomeFragment();
        }
        if (itemId == R.id.navTask) {
            return new TaskFragment();
        }
        if (itemId == R.id.navAskV) {
            return new AskVFragment();
        }
        if (itemId == R.id.navMine) {
            return new MineFragment();
        }
        return null;
    }

    private void selectNavigationItem(int itemId) {
        if (bottomNavigation.getSelectedItemId() == itemId) {
            navigateToRoot(itemId);
            return;
        }
        bottomNavigation.setSelectedItemId(itemId);
    }

    private void showFragment(Fragment fragment) {
        FragmentTransaction transaction = getFragmentManager().beginTransaction();
        transaction.setCustomAnimations(
                R.animator.fragment_enter_fade,
                R.animator.fragment_exit_fade
        );
        transaction.replace(R.id.fragmentContainer, fragment);
        transaction.commit();
    }

    private void setNavigationTooltips() {
        setNavigationTooltip(R.id.navHome, R.string.nav_home);
        setNavigationTooltip(R.id.navTask, R.string.nav_task);
        setNavigationTooltip(R.id.navAskV, R.string.nav_ask_v);
        setNavigationTooltip(R.id.navMine, R.string.nav_mine);
    }

    private void setNavigationTooltip(int itemId, int labelResId) {
        View itemView = bottomNavigation.findViewById(itemId);
        if (itemView != null) {
            TooltipCompat.setTooltipText(itemView, getString(labelResId));
        }
    }

    private void animateSelectedNavigationItem(int itemId) {
        View selectedItem = bottomNavigation.findViewById(itemId);
        if (selectedItem == null) {
            return;
        }
        selectedItem.animate().cancel();
        selectedItem.setScaleX(0.94f);
        selectedItem.setScaleY(0.94f);
        selectedItem.animate()
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(NAV_ITEM_ANIMATION_DURATION_MS)
                .start();
    }
}
