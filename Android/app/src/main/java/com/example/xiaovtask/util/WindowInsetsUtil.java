package com.example.xiaovtask.util;

import android.app.Activity;
import android.view.View;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

/** Applies edge-to-edge safe areas for system bars, display cutouts and the keyboard. */
public final class WindowInsetsUtil {
    private WindowInsetsUtil() {
    }

    public static void applySafeArea(Activity activity, View rootView) {
        WindowCompat.setDecorFitsSystemWindows(activity.getWindow(), false);
        int initialLeft = rootView.getPaddingLeft();
        int initialTop = rootView.getPaddingTop();
        int initialRight = rootView.getPaddingRight();
        int initialBottom = rootView.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(rootView, (view, windowInsets) -> {
            Insets safeArea = windowInsets.getInsets(
                    WindowInsetsCompat.Type.systemBars()
                            | WindowInsetsCompat.Type.displayCutout()
                            | WindowInsetsCompat.Type.ime()
            );
            view.setPadding(
                    initialLeft + safeArea.left,
                    initialTop + safeArea.top,
                    initialRight + safeArea.right,
                    initialBottom + safeArea.bottom
            );
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(rootView);
    }
}
