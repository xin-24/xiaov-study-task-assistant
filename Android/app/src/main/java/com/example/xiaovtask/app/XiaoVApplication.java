package com.example.xiaovtask.app;

import android.app.Application;

import com.example.xiaovtask.di.ServiceLocator;

public class XiaoVApplication extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        ServiceLocator.init(this);
    }
}
