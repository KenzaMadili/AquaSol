package com.aquasol.gateway.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicReference;

import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestIdFilterTest {

    private final RequestIdFilter filter = new RequestIdFilter();

    /** Execute le filtre et renvoie l'en-tete X-Request-Id tel que le verra la suite de la chaine. */
    private String run(MockHttpServletRequest request, MockHttpServletResponse response) throws Exception {
        AtomicReference<String> seen = new AtomicReference<>();
        MockFilterChain chain = new MockFilterChain() {
            @Override
            public void doFilter(jakarta.servlet.ServletRequest req, jakarta.servlet.ServletResponse res) {
                seen.set(((HttpServletRequest) req).getHeader(RequestIdFilter.HEADER));
            }
        };
        filter.doFilter(request, response, chain);
        return seen.get();
    }

    @Test
    void keepsValidClientRequestId() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Request-Id", "client-42");
        MockHttpServletResponse response = new MockHttpServletResponse();

        assertThat(run(request, response)).isEqualTo("client-42");
        assertThat(response.getHeader("X-Request-Id")).isEqualTo("client-42");
        assertThat(RequestIdFilter.idOf(request)).isEqualTo("client-42");
    }

    @Test
    void generatesIdWhenMissing() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        String id = run(request, response);

        assertThat(id).isNotBlank().hasSize(36); // UUID
        assertThat(response.getHeader("X-Request-Id")).isEqualTo(id);
    }

    @Test
    void replacesUnsafeClientRequestId() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Request-Id", "mauvais id\r\nX-Injecte: oui");
        MockHttpServletResponse response = new MockHttpServletResponse();

        String id = run(request, response);

        assertThat(id).hasSize(36).doesNotContain(" ");
    }
}
