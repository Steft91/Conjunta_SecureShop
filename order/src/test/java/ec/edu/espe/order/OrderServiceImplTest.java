package ec.edu.espe.order;

import ec.edu.espe.order.dto.CreateOrderItemRequest;
import ec.edu.espe.order.dto.CreateOrderRequest;
import ec.edu.espe.order.dto.OrderResponse;
import ec.edu.espe.order.dto.UpdateOrderStatusRequest;
import ec.edu.espe.order.entity.Order;
import ec.edu.espe.order.entity.OrderStatus;
import ec.edu.espe.order.exception.BussinessException;
import ec.edu.espe.order.repository.OrderRepository;
import ec.edu.espe.order.integration.ProductServiceClient;
import ec.edu.espe.order.audit.AuditService;
import ec.edu.espe.order.service.impl.OrderServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceImplTest {

    @Mock
    private OrderRepository repository;

    @Mock
    private ProductServiceClient productServiceClient;

    @Mock
    private AuditService auditService;

    @InjectMocks
    private OrderServiceImpl service;

    @Test
    void creaOrdenCalculandoSubtotalYTotalEnElServidor() {
        CreateOrderRequest request = requestWithItem(new BigDecimal("19.90"), 3);
        when(repository.save(any(Order.class))).thenAnswer(invocation -> invocation.getArgument(0));

        OrderResponse response = service.create(request, null);

        assertThat(response.getStatus()).isEqualTo(OrderStatus.PENDING);
        assertThat(response.getTotal()).isEqualByComparingTo("59.70");
        assertThat(response.getItems()).hasSize(1);
        assertThat(response.getItems().getFirst().getSubtotal()).isEqualByComparingTo("59.70");
        verify(repository).save(any(Order.class));
    }

    @Test
    void rechazaProductosRepetidosEnUnaOrden() {
        CreateOrderRequest request = requestWithItem(new BigDecimal("10.00"), 1);
        CreateOrderItemRequest duplicate = request.getItems().getFirst();
        request.setItems(List.of(duplicate, duplicate));

        assertThatThrownBy(() -> service.create(request, null))
                .isInstanceOf(BussinessException.class)
                .extracting("status")
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void permiteTransicionDePendienteAConfirmada() {
        UUID orderId = UUID.randomUUID();
        Order order = new Order();
        order.setStatus(OrderStatus.PENDING);
        when(repository.findByIdAndDeletedAtIsNull(orderId)).thenReturn(Optional.of(order));

        UpdateOrderStatusRequest request = new UpdateOrderStatusRequest();
        request.setStatus(OrderStatus.CONFIRMED);

        OrderResponse response = service.changeStatus(orderId, request);

        assertThat(response.getStatus()).isEqualTo(OrderStatus.CONFIRMED);
    }

    @Test
    void rechazaTransicionDesdeOrdenCompletada() {
        UUID orderId = UUID.randomUUID();
        Order order = new Order();
        order.setStatus(OrderStatus.COMPLETED);
        when(repository.findByIdAndDeletedAtIsNull(orderId)).thenReturn(Optional.of(order));

        UpdateOrderStatusRequest request = new UpdateOrderStatusRequest();
        request.setStatus(OrderStatus.CANCELLED);

        assertThatThrownBy(() -> service.changeStatus(orderId, request))
                .isInstanceOf(BussinessException.class)
                .hasMessageContaining("Transición de estado no permitida");
    }

    @Test
    void devuelve404CuandoLaOrdenNoExiste() {
        UUID orderId = UUID.randomUUID();
        when(repository.findByIdAndDeletedAtIsNull(orderId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findById(orderId))
                .isInstanceOf(BussinessException.class)
                .extracting("status")
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void revierteLaCreacionSiProductosFallaAntesDeGuardar() {
        CreateOrderRequest request = requestWithItem(new BigDecimal("10.00"), 1);
        doThrow(new BussinessException(HttpStatus.SERVICE_UNAVAILABLE, "Productos no disponible"))
                .when(productServiceClient).enrich(any(CreateOrderItemRequest.class), any());

        assertThatThrownBy(() -> service.create(request, "Bearer token"))
                .isInstanceOf(BussinessException.class)
                .extracting("status")
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        verify(repository, never()).save(any(Order.class));
    }

    private CreateOrderRequest requestWithItem(BigDecimal price, int quantity) {
        CreateOrderItemRequest item = new CreateOrderItemRequest();
        item.setProductId(UUID.randomUUID());
        item.setProductSku("PROD-001");
        item.setProductName("Producto de prueba");
        item.setUnitPrice(price);
        item.setQuantity(quantity);

        CreateOrderRequest request = new CreateOrderRequest();
        request.setUserId(UUID.randomUUID());
        request.setItems(List.of(item));
        return request;
    }
}
