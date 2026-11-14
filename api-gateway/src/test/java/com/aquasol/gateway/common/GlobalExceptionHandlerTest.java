package com.aquasol.gateway.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.ConnectException;
import java.net.SocketTimeoutException;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.client.ResourceAccessException;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    private static MockHttpServletRequest requestWithId() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setAttribute(RequestIdFilter.ATTRIBUTE, "req-1");
        return request;
    }

    @Test
    void connectionRefusedGives503() {
        ResponseEntity<ApiError> response = handler.backendProblem(
                new ResourceAccessException("I/O error", new ConnectException("Connection refused")),
                requestWithId());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody().status()).isEqualTo(503);
        assertThat(response.getBody().requestId()).isEqualTo("req-1");
    }

    @Test
    void readTimeoutGives504() {
        ResponseEntity<ApiError> response = handler.backendProblem(
                new ResourceAccessException("I/O error", new SocketTimeoutException("Read timed out")),
                requestWithId());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.GATEWAY_TIMEOUT);
        assertThat(response.getBody().status()).isEqualTo(504);
    }

    @Test
    void plainIoExceptionGives503() {
        ResponseEntity<ApiError> response = handler.backendProblem(
                new java.io.IOException("connexion coupee"), requestWithId());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    void timeoutIsDetectedInNestedCauses() {
        Exception nested = new RuntimeException("x", new RuntimeException("y", new SocketTimeoutException()));

        assertThat(GlobalExceptionHandler.isTimeout(nested)).isTrue();
        assertThat(GlobalExceptionHandler.isTimeout(new RuntimeException("autre"))).isFalse();
    }
}
