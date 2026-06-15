package com.example.xiaovtask.ui.home;

import android.app.Fragment;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;

import com.example.xiaovtask.R;
import com.example.xiaovtask.ui.main.MainActivity;

@SuppressWarnings("deprecation")
public class HomeFragment extends Fragment {
    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_home, container, false);
        Button inputButton = view.findViewById(R.id.openInputButton);
        inputButton.setOnClickListener(button -> ((MainActivity) getActivity()).openInputPage());
        return view;
    }
}
