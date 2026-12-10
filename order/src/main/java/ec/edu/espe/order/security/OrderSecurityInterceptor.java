package ec.edu.espe.order.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
@RequiredArgsConstructor
public class OrderSecurityInterceptor implements HandlerInterceptor {
    public static final String CURRENT_USER = "order.current-user";
    private final UserServiceClient userServiceClient;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        try {
            AuthenticatedUser user = userServiceClient.authenticate(request.getHeader(HttpHeaders.AUTHORIZATION));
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
}
