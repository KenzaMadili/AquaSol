package com.aquasol.gateway.security;

import static java.nio.charset.StandardCharsets.UTF_8;

import java.io.IOException;
import java.time.Instant;

import com.aquasol.gateway.common.RequestIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

/** 401 au format JSON uniforme (token absent, invalide ou expire). */
public class JsonAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private static final String MESSAGE = "Authentification requise : token JWT absent, invalide ou expire";

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response, AuthenticationException e)
            throws IOException {
        String requestId = RequestIdFilter.idOf(request);
        String body = "{\"timestamp\":\"" + Instant.now() + "\",\"status\":401,\"error\":\"Unauthorized\","
                + "\"message\":\"" + MESSAGE + "\",\"details\":{},\"requestId\":"
                + (requestId == null ? "null" : "\"" + requestId + "\"") + "}";
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getOutputStream().write(body.getBytes(UTF_8));
    }
}
