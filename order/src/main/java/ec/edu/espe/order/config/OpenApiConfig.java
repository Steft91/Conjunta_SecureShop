package ec.edu.espe.order.config;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import org.springframework.context.annotation.Configuration;

/**
 * Declara el esquema Bearer en OpenAPI para que Swagger UI muestre "Authorize" y envíe
 * {@code Authorization: Bearer <token>} en cada operación protegida.
 */
@Configuration
@OpenAPIDefinition(
        info = @Info(title = "SecureShop - Servicio de Órdenes", version = "v1",
                description = "Creación y consulta de órdenes. Requiere un access token emitido por User Service."),
        security = @SecurityRequirement(name = OpenApiConfig.BEARER))
@SecurityScheme(name = OpenApiConfig.BEARER, type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class OpenApiConfig {
    public static final String BEARER = "bearerAuth";
}
