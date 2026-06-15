package com.example.xiaovtask.ui.mine;

import android.app.Fragment;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.lifecycle.Observer;

import com.example.xiaovtask.R;
import com.example.xiaovtask.di.ServiceLocator;

@SuppressWarnings("deprecation")
public class MineFragment extends Fragment {
    private TextView mineInfoText;
    private MineViewModel viewModel;
    private Observer<String> mineObserver;

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_mine, container, false);
        mineInfoText = view.findViewById(R.id.mineInfoText);
        viewModel = new MineViewModel(ServiceLocator.provideAppContext());
        mineObserver = mineInfoText::setText;
        viewModel.getMineInfo().observeForever(mineObserver);
        viewModel.loadInfo();
        return view;
    }

    @Override
    public void onDestroyView() {
        if (viewModel != null && mineObserver != null) {
            viewModel.getMineInfo().removeObserver(mineObserver);
        }
        super.onDestroyView();
    }
}
