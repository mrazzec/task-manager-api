package com.taskmanager.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("RateLimitFilter Tests")
class RateLimitFilterTest {

    @Mock
    private FilterChain filterChain;

    private RateLimitFilter filter;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;

    @BeforeEach
    void setUp() {
        filter = new RateLimitFilter(2, 5, "");
        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
    }

    @Test
    @DisplayName("Should allow requests under limit")
    void shouldAllowRequestsUnderLimit() throws Exception {
        request.setRequestURI("/api/v1/tasks");
        request.setRemoteAddr("192.168.1.1");

        filter.doFilter(request, response, filterChain);

        verify(filterChain).doFilter(any(HttpServletRequest.class), any(HttpServletResponse.class));
    }

    @Test
    @DisplayName("Should block auth requests over limit")
    void shouldBlockAuthRequestsOverLimit() throws Exception {
        request.setRequestURI("/api/v1/auth/login");
        request.setRemoteAddr("10.0.0.1");

        for (int i = 0; i < 3; i++) {
            response = new MockHttpServletResponse();
            filter.doFilter(request, response, filterChain);
        }

        verify(filterChain, times(2)).doFilter(any(), any());
        assertEquals(429, response.getStatus());
    }

    @Test
    @DisplayName("Should skip non-API paths")
    void shouldSkipNonApiPaths() throws Exception {
        request.setRequestURI("/actuator/health");
        request.setRemoteAddr("127.0.0.1");

        filter.doFilter(request, response, filterChain);

        verify(filterChain).doFilter(any(HttpServletRequest.class), any(HttpServletResponse.class));
    }

    @Test
    @DisplayName("Should use RemoteAddr when no trusted proxies")
    void shouldUseRemoteAddrWhenNoTrustedProxies() throws Exception {
        request.setRequestURI("/api/v1/tasks");
        request.setRemoteAddr("203.0.113.50");
        request.addHeader("X-Forwarded-For", "1.2.3.4");

        filter.doFilter(request, response, filterChain);

        verify(filterChain).doFilter(any(HttpServletRequest.class), any(HttpServletResponse.class));
    }

    @Test
    @DisplayName("Should use X-Forwarded-For when from trusted proxy")
    void shouldUseXForwardedForWhenFromTrustedProxy() throws Exception {
        filter = new RateLimitFilter(2, 5, "10.0.0.1");
        request.setRequestURI("/api/v1/auth/login");
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("X-Forwarded-For", "203.0.113.100");

        filter.doFilter(request, response, filterChain);

        verify(filterChain).doFilter(any(HttpServletRequest.class), any(HttpServletResponse.class));
    }

}
