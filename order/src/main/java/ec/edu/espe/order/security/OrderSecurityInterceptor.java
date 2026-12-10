package ec.edu.espe.order.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Component
@RequiredArgsConstructor
public class OrderSecurityInterceptor implements HandlerInterceptor {
    public static final String CURRENT_USER = "order.current-user";
    private final UserServiceClient userServiceClient;
    private final ConcurrentHashMap<UUID, Window> windows = new ConcurrentHashMap<>();

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        try {
            AuthenticatedUser user = userServiceClient.authenticate(request.getHeader(HttpHeaders.AUTHORIZATION));
            if (!allowedByRateLimit(user.userId())) {
                response.setStatus(429);
                return false;
            }
            request.setAttribute(CURRENT_USER, user);
            return true;
        } catch (SecurityException exception) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return false;
        } catch (IllegalStateException exception) {
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            return false;
        }
    }

    private boolean allowedByRateLimit(UUID userId) {
        long now = Instant.now().toEpochMilli();
        Window window = windows.compute(userId, (key, current) -> {
            if (current == null || now - current.startedAt() >= 60_000) {
                return new Window(now, 1);
            }
            return new Window(current.startedAt(), current.count() + 1);
        });
        return window.count() <= 60;
    }

    private record Window(long startedAt, int count) {
    }
}
