package ec.edu.espe.order.security;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@RequiredArgsConstructor
public class OrderWebConfig implements WebMvcConfigurer {
    private final OrderSecurityInterceptor securityInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(securityInterceptor)
                .addPathPatterns("/api/v1/orders/**")
                .excludePathPatterns(
                        "/api/v1/orders/health",
                        // Documentación OpenAPI/Swagger: pública para leerla. Las operaciones
                        // que se ejecutan desde Swagger siguen exigiendo el Bearer.
                        "/api/v1/orders/swagger-ui.html",
                        "/api/v1/orders/swagger-ui/**",
                        "/api/v1/orders/v3/api-docs",
                        "/api/v1/orders/v3/api-docs/**");
    }
}
