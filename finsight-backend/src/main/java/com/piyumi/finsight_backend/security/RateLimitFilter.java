package com.piyumi.finsight_backend.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Duration;
import java.util.Set;

/**
 * Limits sign-in attempts per IP address, and AI calls (which use the Gemini quota) per user.
 * Counts live in memory, so each server instance keeps its own.
 */
@Component
public class RateLimitFilter extends OncePerRequestFilter {

    // Not /refresh: it's high-frequency by design
    private static final Set<String> AUTH_PATHS = Set.of("/api/auth/login", "/api/auth/register");

    private final int authPerMinute;
    private final int aiPerMinute;
    private final int aiPerDay;

    // A bucket unused for a day is full again, so it can be dropped
    private final Cache<String, Bucket> buckets = Caffeine.newBuilder()
            .expireAfterAccess(Duration.ofDays(1))
            .maximumSize(100_000)
            .build();

    public RateLimitFilter(@Value("${app.rate-limit.auth-per-minute}") int authPerMinute,
                           @Value("${app.rate-limit.ai-per-minute}") int aiPerMinute,
                           @Value("${app.rate-limit.ai-per-day}") int aiPerDay) {
        this.authPerMinute = authPerMinute;
        this.aiPerMinute = aiPerMinute;
        this.aiPerDay = aiPerDay;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String path = request.getRequestURI();
        var user = SecurityContextHolder.getContext().getAuthentication();

        if (AUTH_PATHS.contains(path)) {
            Bucket bucket = buckets.get("ip:" + request.getRemoteAddr(), k -> Bucket.builder()
                    .addLimit(limit(authPerMinute, Duration.ofMinutes(1)))
                    .build());
            if (!bucket.tryConsume(1)) {
                reject(response, "Too many attempts. Please try again in a minute.");
                return;
            }
        } else if (user != null && (path.startsWith("/api/ai/") || path.equals("/api/import/preview"))) {
            Bucket bucket = buckets.get("ai:" + user.getName(), k -> Bucket.builder()
                    .addLimit(limit(aiPerMinute, Duration.ofMinutes(1)))
                    .addLimit(limit(aiPerDay, Duration.ofDays(1)))
                    .build());
            if (!bucket.tryConsume(1)) {
                reject(response, "You've reached the AI usage limit. Please try again later.");
                return;
            }
        }
        filterChain.doFilter(request, response);
    }

    private static Bandwidth limit(int requests, Duration period) {
        return Bandwidth.builder().capacity(requests).refillGreedy(requests, period).build();
    }

    private static void reject(HttpServletResponse response, String message) throws IOException {
        response.setStatus(429);
        response.setContentType("application/json");
        response.getWriter().write(
                "{\"status\":429,\"error\":\"TOO_MANY_REQUESTS\",\"message\":\"" + message + "\"}");
    }
}
