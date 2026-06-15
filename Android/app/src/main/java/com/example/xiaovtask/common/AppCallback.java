package com.example.xiaovtask.common;

public interface AppCallback<T> {
    void onResult(AppResult<T> result);
}
