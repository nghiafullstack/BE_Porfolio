package org.example.be_porfolio.Security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.HashMap;
import java.util.Map;

/** Giới hạn số request theo IP, lưu trong RAM (đủ cho 1 instance). */
@Component
public class RateLimiter {

    private static final int MAX_KEYS = 10_000;

    private record Window(long startedAt, int count) {}

    private final Map<String, Window> windows = new HashMap<>();
    private final String clientIpHeader;

    // Header này client tự ghi được nếu gọi thẳng vào app, nên mặc định để trống và dùng getRemoteAddr()
    public RateLimiter(@Value("${app.client-ip-header}") String clientIpHeader) {
        this.clientIpHeader = clientIpHeader;
    }

    public void check(String action, HttpServletRequest request, int limit, long windowMs) {
        String ip = StringUtils.hasText(clientIpHeader) ? request.getHeader(clientIpHeader) : null;
        if (!StringUtils.hasText(ip)) {
            ip = request.getRemoteAddr();
        }
        if (!tryAcquire(action + "|" + ip, limit, windowMs, System.currentTimeMillis())) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Thử lại sau ít phút");
        }
    }

    synchronized boolean tryAcquire(String key, int limit, long windowMs, long now) {
        if (windows.size() >= MAX_KEYS && !windows.containsKey(key)) {
            windows.values().removeIf(w -> now - w.startedAt() >= windowMs);
            if (windows.size() >= MAX_KEYS) {
                return false;
            }
        }
        Window w = windows.get(key);
        if (w == null || now - w.startedAt() >= windowMs) {
            w = new Window(now, 0);
        }
        if (w.count() >= limit) {
            return false;
        }
        windows.put(key, new Window(w.startedAt(), w.count() + 1));
        return true;
    }
}
