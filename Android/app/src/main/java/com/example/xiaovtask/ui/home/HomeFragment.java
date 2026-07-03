package com.example.xiaovtask.ui.home;

import android.app.Fragment;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.Observer;

import com.example.xiaovtask.R;
import com.example.xiaovtask.common.AppResult;
import com.example.xiaovtask.constant.ReasonCode;
import com.example.xiaovtask.constant.RiskLevel;
import com.example.xiaovtask.di.ServiceLocator;
import com.example.xiaovtask.model.LearningActionCard;
import com.example.xiaovtask.model.PlanningAdvice;
import com.example.xiaovtask.model.ProactivePrompt;
import com.example.xiaovtask.model.TaskRisk;
import com.example.xiaovtask.ui.main.MainActivity;
import com.example.xiaovtask.util.ProactivePromptTextFormatter;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

@SuppressWarnings("deprecation")
public class HomeFragment extends Fragment {
    private static final long MINUTE_MILLIS = 60_000L;

    private final Handler refreshHandler = new Handler(Looper.getMainLooper());
    private final Runnable minuteRefresh = this::refreshForCurrentMinute;
    private TextView greetingText;
    private TextView dateText;
    private TextView todoCountText;
    private TextView doingCountText;
    private TextView doneCountText;
    private TextView endedCountText;
    // 今日必须开始
    private LinearLayout mustStartList;
    private TextView mustStartEmpty;
    private TextView mustStartTitle;
    // 24小时截止
    private LinearLayout dueSoonList;
    private TextView dueSoonEmpty;
    private TextView dueSoonTitle;
    // 已逾期
    private LinearLayout overdueList;
    private TextView overdueEmpty;
    private TextView overdueTitle;
    // 风险雷达建议
    private LinearLayout adviceCard;
    private TextView adviceLevelText;
    private TextView adviceTaskTitleText;
    private TextView adviceReasonText;
    private Button adviceViewTaskButton;
    private Button adviceDismissButton;
    // M7 应用内关怀
    private LinearLayout careCard;
    private TextView careMessageText;
    private Button careOpenAskButton;

    private HomeViewModel homeViewModel;
    private Observer<AppResult<HomeDashboardState>> homeObserver;
    private Observer<Boolean> adviceLoadFailedObserver;
    private Observer<Boolean> careLoadFailedObserver;
    private boolean adviceDismissed;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_home, container, false);
        bindViews(view);
        setupViewModel();
        setupNavigation(view);
        setupGreetingAndDate();
        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        if (homeViewModel != null) {
            homeViewModel.loadHome();
        }
        scheduleMinuteRefresh();
    }

    @Override
    public void onPause() {
        refreshHandler.removeCallbacks(minuteRefresh);
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        refreshHandler.removeCallbacks(minuteRefresh);
        if (homeViewModel != null && homeObserver != null) {
            homeViewModel.getHomeResult().removeObserver(homeObserver);
        }
        if (homeViewModel != null && adviceLoadFailedObserver != null) {
            homeViewModel.getAdviceLoadFailed().removeObserver(adviceLoadFailedObserver);
        }
        if (homeViewModel != null && careLoadFailedObserver != null) {
            homeViewModel.getCareLoadFailed().removeObserver(careLoadFailedObserver);
        }
        super.onDestroyView();
    }

    private void refreshForCurrentMinute() {
        if (isAdded() && homeViewModel != null) {
            homeViewModel.loadHome();
            setupGreetingAndDate();
        }
        scheduleMinuteRefresh();
    }

    private void scheduleMinuteRefresh() {
        refreshHandler.removeCallbacks(minuteRefresh);
        if (!isAdded() || !isResumed()) {
            return;
        }
        long now = System.currentTimeMillis();
        long delay = MINUTE_MILLIS - now % MINUTE_MILLIS + 50L;
        refreshHandler.postDelayed(minuteRefresh, delay);
    }

    private void bindViews(View view) {
        greetingText = view.findViewById(R.id.homeGreetingText);
        dateText = view.findViewById(R.id.homeDateText);
        todoCountText = view.findViewById(R.id.homeTodoCountText);
        doingCountText = view.findViewById(R.id.homeDoingCountText);
        doneCountText = view.findViewById(R.id.homeDoneCountText);
        endedCountText = view.findViewById(R.id.homeEndedCountText);
        mustStartList = view.findViewById(R.id.homeMustStartList);
        mustStartEmpty = view.findViewById(R.id.homeMustStartEmpty);
        mustStartTitle = view.findViewById(R.id.homeMustStartTitle);
        dueSoonList = view.findViewById(R.id.homeDueSoonList);
        dueSoonEmpty = view.findViewById(R.id.homeDueSoonEmpty);
        dueSoonTitle = view.findViewById(R.id.homeDueSoonTitle);
        overdueList = view.findViewById(R.id.homeOverdueList);
        overdueEmpty = view.findViewById(R.id.homeOverdueEmpty);
        overdueTitle = view.findViewById(R.id.homeOverdueTitle);
        adviceCard = view.findViewById(R.id.homeAdviceCard);
        adviceLevelText = view.findViewById(R.id.homeAdviceLevelText);
        adviceTaskTitleText = view.findViewById(R.id.homeAdviceTaskTitleText);
        adviceReasonText = view.findViewById(R.id.homeAdviceReasonText);
        adviceViewTaskButton = view.findViewById(R.id.homeAdviceViewTaskButton);
        adviceDismissButton = view.findViewById(R.id.homeAdviceDismissButton);
        careCard = view.findViewById(R.id.homeCareCard);
        careMessageText = view.findViewById(R.id.homeCareMessageText);
        careOpenAskButton = view.findViewById(R.id.homeCareOpenAskButton);
    }

    private void setupViewModel() {
        homeViewModel = new HomeViewModel(
                ServiceLocator.provideTaskRepository(),
                ServiceLocator.providePlanningRepository(),
                ServiceLocator.provideProactivePromptRepository()
        );
        homeObserver = this::renderHomeResult;
        homeViewModel.getHomeResult().observeForever(homeObserver);
        adviceLoadFailedObserver = failed -> {
            if (Boolean.TRUE.equals(failed) && getActivity() != null) {
                Toast.makeText(getActivity(), R.string.home_advice_load_error, Toast.LENGTH_SHORT).show();
            }
        };
        homeViewModel.getAdviceLoadFailed().observeForever(adviceLoadFailedObserver);
        careLoadFailedObserver = failed -> {
            if (Boolean.TRUE.equals(failed) && getActivity() != null) {
                Toast.makeText(getActivity(), R.string.home_care_load_error, Toast.LENGTH_SHORT).show();
            }
        };
        homeViewModel.getCareLoadFailed().observeForever(careLoadFailedObserver);
    }

    private void setupNavigation(View view) {
        Button inputButton = view.findViewById(R.id.openInputButton);
        inputButton.setOnClickListener(button -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openInputPage();
            }
        });
        adviceViewTaskButton.setOnClickListener(button -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openTaskPage();
            }
        });
        adviceDismissButton.setOnClickListener(button -> {
            adviceDismissed = true;
            adviceCard.setVisibility(View.GONE);
        });
        careOpenAskButton.setOnClickListener(button -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openAskVPage();
            }
        });
    }

    private void setupGreetingAndDate() {
        Calendar cal = Calendar.getInstance();
        int hour = cal.get(Calendar.HOUR_OF_DAY);
        int greetingRes;
        if (hour < 6) {
            greetingRes = R.string.home_greeting_late;
        } else if (hour < 12) {
            greetingRes = R.string.home_greeting_morning;
        } else if (hour < 14) {
            greetingRes = R.string.home_greeting_noon;
        } else if (hour < 18) {
            greetingRes = R.string.home_greeting_afternoon;
        } else {
            greetingRes = R.string.home_greeting_evening;
        }
        if (greetingText != null) {
            greetingText.setText(greetingRes);
        }
        if (dateText != null) {
            Locale locale = Locale.getDefault();
            String date = new SimpleDateFormat(
                    getString(R.string.home_date_pattern),
                    locale
            ).format(cal.getTime());
            String weekday = cal.getDisplayName(Calendar.DAY_OF_WEEK, Calendar.SHORT, locale);
            dateText.setText(getString(R.string.home_date_format, date, weekday == null ? "" : weekday));
        }
    }

    private void renderHomeResult(AppResult<HomeDashboardState> result) {
        if (result.getStatus() == AppResult.Status.LOADING) {
            return;
        }
        if (result.getStatus() == AppResult.Status.SUCCESS) {
            HomeDashboardState state = result.getData() == null ? HomeDashboardState.empty() : result.getData();
            renderHomeState(state);
            return;
        }
        if (getActivity() != null) {
            Toast.makeText(getActivity(), R.string.home_load_error, Toast.LENGTH_SHORT).show();
        }
        renderHomeState(HomeDashboardState.empty());
    }

    private void renderHomeState(HomeDashboardState state) {
        renderPlanningAdvice(state.getPlanningAdvice());
        renderCarePrompt(state.getProactivePrompt());
        // 统计数字
        todoCountText.setText(String.valueOf(state.getTodoCount()));
        doingCountText.setText(String.valueOf(state.getDoingCount()));
        doneCountText.setText(String.valueOf(state.getDoneCount()));
        endedCountText.setText(String.valueOf(state.getEndedCount()));
        // 三个行动分组
        renderTaskGroup(mustStartList, mustStartEmpty, mustStartTitle,
                state.getMustStartToday(), R.string.home_must_start_count_format);
        renderTaskGroup(dueSoonList, dueSoonEmpty, dueSoonTitle,
                state.getDueIn24Hours(), R.string.home_due_soon_count_format);
        renderTaskGroup(overdueList, overdueEmpty, overdueTitle,
                state.getOverdue(), R.string.home_overdue_count_format);
    }

    private void renderCarePrompt(ProactivePrompt prompt) {
        if (prompt == null) {
            careCard.setVisibility(View.GONE);
            return;
        }
        careCard.setVisibility(View.VISIBLE);
        careMessageText.setText(ProactivePromptTextFormatter.format(getActivity(), prompt));
    }

    private void renderPlanningAdvice(PlanningAdvice advice) {
        if (adviceDismissed || advice == null || advice.getPrimaryRecommendation() == null) {
            adviceCard.setVisibility(View.GONE);
            return;
        }
        TaskRisk taskRisk = advice.getPrimaryRecommendation();
        adviceCard.setVisibility(View.VISIBLE);
        adviceLevelText.setText(getRiskLevelLabel(taskRisk.getLevel()));
        adviceLevelText.setTextColor(getRiskLevelColor(taskRisk.getLevel()));
        adviceTaskTitleText.setText(getString(
                R.string.home_advice_task_title_format,
                taskRisk.getTask().getTitle()
        ));
        adviceReasonText.setText(formatRiskReasons(taskRisk));
    }

    private String getRiskLevelLabel(String level) {
        if (RiskLevel.CRITICAL.equals(level)) {
            return getString(R.string.home_advice_level_critical);
        }
        if (RiskLevel.HIGH.equals(level)) {
            return getString(R.string.home_advice_level_high);
        }
        return getString(R.string.home_advice_level_attention);
    }

    private int getRiskLevelColor(String level) {
        if (RiskLevel.CRITICAL.equals(level)) {
            return ContextCompat.getColor(getActivity(), R.color.color_danger);
        }
        if (RiskLevel.HIGH.equals(level)) {
            return ContextCompat.getColor(getActivity(), R.color.color_warning);
        }
        return ContextCompat.getColor(getActivity(), R.color.color_primary);
    }

    private String formatRiskReasons(TaskRisk taskRisk) {
        StringBuilder text = new StringBuilder();
        for (String reasonCode : taskRisk.getReasonCodes()) {
            String reasonText = getReasonText(reasonCode);
            if (reasonText == null) {
                continue;
            }
            if (text.length() > 0) {
                text.append(getString(R.string.home_advice_reason_separator));
            }
            text.append(reasonText);
        }
        return text.length() == 0 ? getString(R.string.home_advice_reason_general) : text.toString();
    }

    private String getReasonText(String reasonCode) {
        if (ReasonCode.PAST_DEADLINE.equals(reasonCode)) {
            return getString(R.string.home_advice_reason_past_deadline);
        }
        if (ReasonCode.DUE_WITHIN_24_HOURS.equals(reasonCode)) {
            return getString(R.string.home_advice_reason_due_within_24_hours);
        }
        if (ReasonCode.DUE_WITHIN_72_HOURS.equals(reasonCode)) {
            return getString(R.string.home_advice_reason_due_within_72_hours);
        }
        if (ReasonCode.PAST_LATEST_START_TIME.equals(reasonCode)) {
            return getString(R.string.home_advice_reason_past_latest_start_time);
        }
        if (ReasonCode.SUBTASKS_INCOMPLETE.equals(reasonCode)) {
            return getString(R.string.home_advice_reason_subtasks_incomplete);
        }
        if (ReasonCode.URGENT_NOTICE.equals(reasonCode)) {
            return getString(R.string.home_advice_reason_urgent_notice);
        }
        return null;
    }

    private void renderTaskGroup(LinearLayout listContainer, TextView emptyView,
                                  TextView titleView, List<LearningActionCard> tasks,
                                  @StringRes int titleFormatRes) {
        listContainer.removeAllViews();
        if (tasks == null || tasks.isEmpty()) {
            emptyView.setVisibility(View.VISIBLE);
            titleView.setText(getString(titleFormatRes, 0));
            return;
        }
        emptyView.setVisibility(View.GONE);
        titleView.setText(getString(titleFormatRes, tasks.size()));

        for (int i = 0; i < Math.min(tasks.size(), 3); i++) {
            LearningActionCard task = tasks.get(i);
            View itemView = createTaskItemView(listContainer, task, i);
            listContainer.addView(itemView);
        }
        if (tasks.size() > 3) {
            TextView moreText = new TextView(getActivity());
            moreText.setText(getString(R.string.home_more_tasks_format, tasks.size() - 3));
            moreText.setTextAppearance(R.style.TextAppearance_XiaoV_Caption);
            moreText.setPadding(
                    0,
                    getResources().getDimensionPixelSize(R.dimen.spacing_8),
                    0,
                    0
            );
            listContainer.addView(moreText);
        }
    }

    private View createTaskItemView(LinearLayout parent, LearningActionCard task, int index) {
        View row = LayoutInflater.from(getActivity()).inflate(
                R.layout.item_home_task_compact,
                parent,
                false
        );
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        if (index > 0) {
            rowParams.topMargin = getResources().getDimensionPixelSize(R.dimen.spacing_6);
        }
        row.setLayoutParams(rowParams);

        TextView titleText = row.findViewById(R.id.homeCompactTaskTitle);
        TextView courseText = row.findViewById(R.id.homeCompactTaskCourse);
        TextView remainingText = row.findViewById(R.id.homeCompactTaskRemaining);
        titleText.setText(task.getTitle());
        if (task.getCourse() != null && !task.getCourse().isEmpty()) {
            courseText.setText(task.getCourse());
            courseText.setVisibility(View.VISIBLE);
        } else {
            courseText.setVisibility(View.GONE);
        }

        String remainingTime = formatRemainingTime(task.getDeadline());
        remainingText.setText(remainingTime);
        remainingText.setTextColor(ContextCompat.getColor(
                getActivity(),
                isOverdue(task.getDeadline()) ? R.color.color_danger : R.color.color_text_secondary
        ));
        row.setContentDescription(getString(
                R.string.home_task_content_description_format,
                task.getTitle(),
                remainingTime
        ));

        row.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openTaskPage();
            }
        });

        return row;
    }

    private String formatRemainingTime(long deadline) {
        long now = System.currentTimeMillis();
        long remainingMillis = deadline - now;
        if (remainingMillis <= 0) {
            return getString(R.string.home_due_overdue);
        }
        if (isSameDay(now, deadline)) {
            long hours = TimeUnit.MILLISECONDS.toHours(remainingMillis);
            if (hours <= 0) {
                long minutes = Math.max(1, TimeUnit.MILLISECONDS.toMinutes(remainingMillis));
                return getString(R.string.home_due_minutes, minutes);
            }
            return getString(R.string.home_due_hours, hours);
        }
        long remainingDays = (remainingMillis + TimeUnit.DAYS.toMillis(1) - 1) / TimeUnit.DAYS.toMillis(1);
        if (remainingDays <= 1) {
            return getString(R.string.home_due_tomorrow);
        }
        return getString(R.string.home_due_days, remainingDays);
    }

    private boolean isOverdue(long deadline) {
        return deadline < System.currentTimeMillis();
    }

    private boolean isSameDay(long firstTime, long secondTime) {
        Calendar firstCalendar = Calendar.getInstance();
        firstCalendar.setTimeInMillis(firstTime);
        Calendar secondCalendar = Calendar.getInstance();
        secondCalendar.setTimeInMillis(secondTime);
        return firstCalendar.get(Calendar.YEAR) == secondCalendar.get(Calendar.YEAR)
                && firstCalendar.get(Calendar.DAY_OF_YEAR) == secondCalendar.get(Calendar.DAY_OF_YEAR);
    }

}
