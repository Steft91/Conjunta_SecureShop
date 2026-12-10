package ec.edu.espe.order.integration;

import com.fasterxml.jackson.annotation.JsonProperty;
import ec.edu.espe.order.dto.CreateOrderItemRequest;
import ec.edu.espe.order.exception.BussinessException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.http.client.SimpleClientHttpRequestFactory;

import java.math.BigDecimal;
import java.util.UUID;

@Component
public class ProductServiceClient {
    private final RestClient client;

    public ProductServiceClient(@Value("${services.products.url:http://products:8000}") String baseUrl,
                                @Value("${services.products.connect-timeout-ms:1000}") int connectTimeoutMs,
                                @Value("${services.products.read-timeout-ms:1000}") int readTimeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeoutMs);
        factory.setReadTimeout(readTimeoutMs);
        this.client = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
    }

    public CatalogProduct getProduct(UUID productId, String authorization) {
        try {
            CatalogProduct product = client.get()
                    .uri("/api/v1/products/{id}", productId)
                    .header(HttpHeaders.AUTHORIZATION, authorization == null ? "" : authorization)
                    .retrieve()
                    .onStatus(HttpStatusCode::is4xxClientError, (request, response) -> {
                        throw new BussinessException(HttpStatus.UNPROCESSABLE_ENTITY,
                                "El producto no existe o no está disponible");
                    })
                    .onStatus(HttpStatusCode::is5xxServerError, (request, response) -> {
                        throw unavailable();
                    })
                    .body(CatalogProduct.class);
            if (product == null || product.id() == null || product.precioVenta() == null
                    || product.precioVenta().signum() <= 0 || !product.estado()) {
                throw new BussinessException(HttpStatus.UNPROCESSABLE_ENTITY,
                        "Product Service devolvió un producto inválido");
            }
            return product;
        } catch (BussinessException exception) {
            throw exception;
        } catch (RestClientException exception) {
            // Conexión rechazada, timeout o respuesta ilegible: error temporal, sin detalles internos.
            throw unavailable();
        }
    }

    private static BussinessException unavailable() {
        return new BussinessException(HttpStatus.SERVICE_UNAVAILABLE,
                "El servicio de productos no está disponible temporalmente");
    }

    public void enrich(CreateOrderItemRequest input, String authorization) {
        CatalogProduct product = getProduct(input.getProductId(), authorization);
        input.setProductSku(product.sku());
        input.setProductName(product.nombre());
        input.setUnitPrice(product.precioVenta());
    }

    public record CatalogProduct(UUID id,
                                 String sku,
                                 String nombre,
                                 @JsonProperty("precio_venta") BigDecimal precioVenta,
                                 boolean estado) {
    }
}
