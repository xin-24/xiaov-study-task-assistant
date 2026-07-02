package com.example.xiaovtask.util;

import android.animation.Animator;
import android.animation.AnimatorInflater;
import android.view.View;

import com.example.xiaovtask.R;

/** Starts and stops the shared lightweight loading pulse without retaining a View. */
public final class LoadingAnimationUtil {
    private LoadingAnimationUtil() {
    }

    public static Animator startPulse(View targetView) {
        Animator animator = AnimatorInflater.loadAnimator(
                targetView.getContext(),
                R.animator.loading_pulse
        );
        animator.setTarget(targetView);
        animator.start();
        return animator;
    }

    public static void stopPulse(Animator animator, View targetView) {
        if (animator != null) {
            animator.cancel();
        }
        if (targetView != null) {
            targetView.setAlpha(1f);
        }
    }
}
