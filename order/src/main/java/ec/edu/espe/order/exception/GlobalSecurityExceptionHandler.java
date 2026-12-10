package ec.edu.espe.order.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

@RestControllerAdvice
public class GlobalSecurityExceptionHandler {
    @ExceptionHandler(SecurityException.class)
    public ResponseEntity<ApiError> unauthorized(SecurityException exception, HttpServletRequest request) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(ApiError.builder()
                .timestamp(java.time.Instant.now())
                .status(401)
                .error(HttpStatus.UNAUTHORIZED.getReasonPhrase())
                .message("Credencial inválida o ausente")
                .path(request.getRequestURI())
                .fieldErrors(Map.of())
                .build());
    }
}
