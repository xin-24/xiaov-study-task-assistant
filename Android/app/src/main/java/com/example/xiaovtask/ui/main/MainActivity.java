package com.example.xiaovtask.ui.main;

import android.Manifest;
import android.app.Fragment;
import android.app.FragmentTransaction;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.ComponentActivity;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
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

@SuppressWarnings("deprecation")
public class MainActivity extends ComponentActivity {
    private TextView homeNav;
    private TextView taskNav;
    private TextView askVNav;
    private TextView mineNav;
    private ActivityResultLauncher<String> notificationPermissionLauncher;
    private ActivityResultLauncher<Intent> reminderSettingsLauncher;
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
        setupReminderPermissionLaunchers();
        setContentView(R.layout.activity_main);
        bindViews();
        setupNavigation();
        requestNotificationPermissionIfNeeded();
        restoreFutureReminders();
        if (savedInstanceState == null) {
            showFragment(new HomeFragment(), R.id.navHome);
        }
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

    private void setupReminderPermissionLaunchers() {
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
        homeNav = findViewById(R.id.navHome);
        taskNav = findViewById(R.id.navTask);
        askVNav = findViewById(R.id.navAskV);
        mineNav = findViewById(R.id.navMine);
    }

    private void setupNavigation() {
        homeNav.setOnClickListener(view -> showFragment(new HomeFragment(), view.getId()));
        taskNav.setOnClickListener(view -> showFragment(new TaskFragment(), view.getId()));
        askVNav.setOnClickListener(view -> showFragment(new AskVFragment(), view.getId()));
        mineNav.setOnClickListener(view -> showFragment(new MineFragment(), view.getId()));
    }

    public void openInputPage() {
        showFragment(new InputFragment(), 0);
    }

    public void openConfirmPage(RecognitionResult result) {
        showFragment(ConfirmFragment.newInstance(result), 0);
    }

    public void openTaskPage() {
        showFragment(new TaskFragment(), R.id.navTask);
    }

    public void openAskVPage() {
        showFragment(new AskVFragment(), R.id.navAskV);
    }

    private void openAuthPage() {
        Intent intent = new Intent(this, AuthActivity.class);
        intent.putExtra(AppConstants.EXTRA_AUTH_EXPIRED, true);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void showFragment(Fragment fragment, int selectedNavId) {
        FragmentTransaction transaction = getFragmentManager().beginTransaction();
        transaction.replace(R.id.fragmentContainer, fragment);
        transaction.commit();
        updateSelectedNav(selectedNavId);
    }

    private void updateSelectedNav(int selectedNavId) {
        updateNavItem(homeNav, selectedNavId == R.id.navHome);
        updateNavItem(taskNav, selectedNavId == R.id.navTask);
        updateNavItem(askVNav, selectedNavId == R.id.navAskV);
        updateNavItem(mineNav, selectedNavId == R.id.navMine);
    }

    private void updateNavItem(TextView item, boolean selected) {
        item.setSelected(selected);
        int color = getColor(selected ? R.color.primary : R.color.text_secondary);
        item.setTextColor(color);
        item.setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        item.setCompoundDrawableTintList(ColorStateList.valueOf(color));
    }
}
