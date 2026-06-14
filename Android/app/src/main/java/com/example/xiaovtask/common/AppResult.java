package com.example.xiaovtask.common;

public class AppResult<T> {
    public enum Status {
        SUCCESS,
        ERROR,
        LOADING,
        EMPTY
    }

    private final Status status;
    private final T data;
    private final String message;
    private final Throwable throwable;

    private AppResult(Status status, T data, String message, Throwable throwable) {
        this.status = status;
        this.data = data;
        this.message = message;
        this.throwable = throwable;
    }

    public static <T> AppResult<T> success(T data) {
        return new AppResult<>(Status.SUCCESS, data, null, null);
    }

    public static <T> AppResult<T> error(String message, Throwable throwable) {
        return new AppResult<>(Status.ERROR, null, message, throwable);
    }

    public static <T> AppResult<T> loading() {
        return new AppResult<>(Status.LOADING, null, null, null);
    }

    public static <T> AppResult<T> empty(String message) {
        return new AppResult<>(Status.EMPTY, null, message, null);
    }

    public static <T, R> AppResult<T> emptyOrForward(AppResult<R> result) {
        if (result.getStatus() == Status.LOADING) {
            return AppResult.loading();
        }
        if (result.getStatus() == Status.EMPTY) {
            return AppResult.empty(result.getMessage());
        }
        return AppResult.error(result.getMessage(), result.getThrowable());
    }

    public Status getStatus() {
        return status;
    }

    public T getData() {
        return data;
    }

    public String getMessage() {
        return message;
    }

    public Throwable getThrowable() {
        return throwable;
    }
}
