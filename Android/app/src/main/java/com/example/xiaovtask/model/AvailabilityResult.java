package com.example.xiaovtask.model;

public class AvailabilityResult {
    public enum Status {
        AVAILABLE,
        PERMISSION_DENIED,
        FEATURE_UNAVAILABLE
    }

    private final Status status;
    private final String permissionToRequest;
    private final String message;

    public AvailabilityResult(Status status, String permissionToRequest, String message) {
        this.status = status;
        this.permissionToRequest = permissionToRequest;
        this.message = message;
    }

    public static AvailabilityResult available() {
        return new AvailabilityResult(Status.AVAILABLE, null, null);
    }

    public Status getStatus() {
        return status;
    }

    public String getPermissionToRequest() {
        return permissionToRequest;
    }

    public String getMessage() {
        return message;
    }
}
