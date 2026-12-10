package ec.edu.espe.order.security;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.UUID;

@Component
public class UserServiceClient {
    private final RestClient client;

    public UserServiceClient(@Value("${services.users.url:http://users:3001}") String baseUrl) {
        this.client = RestClient.builder().baseUrl(baseUrl).build();
    }

    public AuthenticatedUser authenticate(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw new SecurityException("Se requiere una credencial Bearer");
        }
        try {
            UserResponse response = client.get()
                    .uri("/api/v1/auth/me")
                    .header(HttpHeaders.AUTHORIZATION, authorization)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (request, result) -> {
                        throw new SecurityException("Credencial inválida o acceso denegado");
                    })
                    .body(UserResponse.class);
            if (response == null || response.userId() == null) {
                throw new SecurityException("Respuesta de identidad inválida");
            }
            return new AuthenticatedUser(UUID.fromString(response.userId()), response.username(),
                    response.email(), response.roles() == null ? List.of() : response.roles());
        } catch (SecurityException exception) {
            throw exception;
        } catch (IllegalArgumentException | RestClientException exception) {
            throw new IllegalStateException("El servicio de usuarios no está disponible", exception);
        }
    }

    private record UserResponse(@JsonProperty("userId") String userId,
                                String username,
                                String email,
                                List<String> roles) {
    }
}
