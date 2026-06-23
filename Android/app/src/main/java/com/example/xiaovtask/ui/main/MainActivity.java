package com.example.xiaovtask.ui.main;

import android.app.Activity;
import android.app.Fragment;
import android.app.FragmentTransaction;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import com.example.xiaovtask.R;
import com.example.xiaovtask.ui.ask.AskVFragment;
import com.example.xiaovtask.ui.confirm.ConfirmFragment;
import com.example.xiaovtask.ui.home.HomeFragment;
import com.example.xiaovtask.ui.input.InputFragment;
import com.example.xiaovtask.ui.mine.MineFragment;
import com.example.xiaovtask.ui.task.TaskFragment;
import com.example.xiaovtask.model.RecognitionResult;

@SuppressWarnings("deprecation")
public class MainActivity extends Activity {
    private TextView homeNav;
    private TextView taskNav;
    private TextView askVNav;
    private TextView mineNav;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        bindViews();
        setupNavigation();
        if (savedInstanceState == null) {
            showFragment(new HomeFragment(), R.id.navHome);
        }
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
