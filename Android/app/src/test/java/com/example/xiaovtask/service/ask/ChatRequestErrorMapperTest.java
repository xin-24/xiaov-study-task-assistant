package com.example.xiaovtask.service.ask;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.xiaovtask.constant.AppConstants;

import org.junit.Test;

import java.net.ConnectException;
import java.net.SocketTimeoutException;

public class ChatRequestErrorMapperTest {
    @Test
    public void timeoutIsReportedAsAnalysisTimeout() {
        assertEquals(
                AppConstants.ERROR_AI_ANALYSIS_TIMEOUT,
                ChatRequestErrorMapper.fromException(new SocketTimeoutException("timeout"))
        );
        assertFalse(ChatRequestErrorMapper.shouldTryNextEndpoint(
                new SocketTimeoutException("timeout")
        ));
    }

    @Test
    public void connectionFailureMayUseDevelopmentFallbackEndpoint() {
        ConnectException exception = new ConnectException("refused");

        assertEquals(
                AppConstants.ERROR_AI_NETWORK_UNAVAILABLE,
                ChatRequestErrorMapper.fromException(exception)
        );
        assertTrue(ChatRequestErrorMapper.shouldTryNextEndpoint(exception));
    }

    @Test
    public void structuredHttpFailuresKeepTheirMeaning() {
        assertEquals(
                AppConstants.ERROR_AI_RATE_LIMITED,
                ChatRequestErrorMapper.fromHttp(429, "MODEL_RATE_LIMITED")
        );
        assertEquals(
                AppConstants.ERROR_AI_BUSY,
                ChatRequestErrorMapper.fromHttp(503, "MODEL_BUSY")
        );
        assertEquals(
                AppConstants.ERROR_AI_ANALYSIS_TIMEOUT,
                ChatRequestErrorMapper.fromHttp(200, "AI_ANALYSIS_TIMEOUT")
        );
        assertEquals(
                AppConstants.ERROR_AI_OPERATION_CONFLICT,
                ChatRequestErrorMapper.fromHttp(200, "OPERATION_ID_CONFLICT")
        );
    }
}
