package com.example.xiaovtask.service.ask;

import com.example.xiaovtask.constant.AppConstants;

import java.net.ConnectException;
import java.net.NoRouteToHostException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;

/** Converts transport/backend failures into stable codes that the UI can localize. */
public final class ChatRequestErrorMapper {
    private ChatRequestErrorMapper() {
    }

    public static String fromHttp(int responseCode, String backendCode) {
        if (responseCode == 504
                || AppConstants.ERROR_AI_ANALYSIS_TIMEOUT.equals(backendCode)) {
            return AppConstants.ERROR_AI_ANALYSIS_TIMEOUT;
        }
        if (responseCode == 429 || "MODEL_RATE_LIMITED".equals(backendCode)) {
            return AppConstants.ERROR_AI_RATE_LIMITED;
        }
        if (responseCode == 409 || "OPERATION_ID_CONFLICT".equals(backendCode)) {
            return AppConstants.ERROR_AI_OPERATION_CONFLICT;
        }
        if (responseCode == 503
                || "MODEL_BUSY".equals(backendCode)
                || "MODEL_NETWORK_ERROR".equals(backendCode)) {
            return AppConstants.ERROR_AI_BUSY;
        }
        return AppConstants.ERROR_AI_REQUEST_FAILED;
    }

    public static String fromException(Exception exception) {
        if (exception instanceof SocketTimeoutException) {
            return AppConstants.ERROR_AI_ANALYSIS_TIMEOUT;
        }
        if (isEndpointConnectionFailure(exception)) {
            return AppConstants.ERROR_AI_NETWORK_UNAVAILABLE;
        }
        return AppConstants.ERROR_AI_REQUEST_FAILED;
    }

    public static boolean shouldTryNextEndpoint(Exception exception) {
        return isEndpointConnectionFailure(exception);
    }

    private static boolean isEndpointConnectionFailure(Exception exception) {
        return exception instanceof UnknownHostException
                || exception instanceof ConnectException
                || exception instanceof NoRouteToHostException;
    }
}
