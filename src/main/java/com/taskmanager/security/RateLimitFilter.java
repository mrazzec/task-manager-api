package com.taskmanager.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.Refill;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Duration BUCKET_TTL = Duration.ofMinutes(15);
    private static final int MAX_IPS = 100_000;

    private final Cache<String, Bucket> authBuckets;
    private final Cache<String, Bucket> apiBuckets;
    private final int authRequestsPerMinute;
    private final int apiRequestsPerMinute;
    private final TrustedProxyChecker trustedProxyChecker;

    public RateLimitFilter(
            @Value("${rate-limit.auth.requests-per-minute:10}") int authRequestsPerMinute,
            @Value("${rate-limit.api.requests-per-minute:100}") int apiRequestsPerMinute,
            @Value("${rate-limit.trusted-proxy-ips:}") String trustedProxyIpsConfig) {
        this.authRequestsPerMinute = authRequestsPerMinute;
        this.apiRequestsPerMinute = apiRequestsPerMinute;
        List<String> config = StringUtils.hasText(trustedProxyIpsConfig)
                ? Arrays.stream(trustedProxyIpsConfig.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .collect(Collectors.toList())
                : List.of();
        this.trustedProxyChecker = new TrustedProxyChecker(config);
        this.authBuckets = Caffeine.newBuilder()
                .expireAfterAccess(BUCKET_TTL)
                .maximumSize(MAX_IPS)
                .build(key -> createBucket(authRequestsPerMinute));
        this.apiBuckets = Caffeine.newBuilder()
                .expireAfterAccess(BUCKET_TTL)
                .maximumSize(MAX_IPS)
                .build(key -> createBucket(apiRequestsPerMinute));
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain
    ) throws ServletException, IOException {

        String path = request.getRequestURI();
        if (!path.startsWith("/api/v1/")) {
            filterChain.doFilter(request, response);
            return;
        }

        String clientIp = getClientIp(request);
        boolean isAuth = path.startsWith("/api/v1/auth/");
        Cache<String, Bucket> cache = isAuth ? authBuckets : apiBuckets;
        Bucket bucket = cache.get(clientIp, k -> createBucket(isAuth ? authRequestsPerMinute : apiRequestsPerMinute));

        if (bucket.tryConsume(1)) {
            filterChain.doFilter(request, response);
        } else {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setContentType("application/json");
            response.getWriter().write("{\"status\":429,\"message\":\"Too many requests. Try again later.\"}");
        }
    }

    private Bucket createBucket(int requestsPerMinute) {
        Bandwidth limit = Bandwidth.classic(requestsPerMinute, Refill.greedy(requestsPerMinute, Duration.ofMinutes(1)));
        return Bucket.builder().addLimit(limit).build();
    }

    private String getClientIp(HttpServletRequest request) {
        String remoteAddr = request.getRemoteAddr() != null ? request.getRemoteAddr() : "unknown";
        if (!trustedProxyChecker.isTrusted(remoteAddr)) {
            return remoteAddr;
        }
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isBlank()) {
            return xForwardedFor.split(",")[0].trim();
        }
        return remoteAddr;
    }
}
