package ec.edu.espe.order.service.impl;

import ec.edu.espe.order.dto.*;
import ec.edu.espe.order.entity.Order;
import ec.edu.espe.order.entity.OrderItem;
import ec.edu.espe.order.entity.OrderStatus;
import ec.edu.espe.order.exception.BussinessException;
import ec.edu.espe.order.integration.ProductServiceClient;
import ec.edu.espe.order.audit.AuditService;
import ec.edu.espe.order.repository.OrderRepository;
import ec.edu.espe.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private static final BigDecimal MAX_AMOUNT = new BigDecimal("999999999999.99");
    private final OrderRepository repository;
    private final ProductServiceClient productServiceClient;
    private final AuditService auditService;

    @Override
    @Transactional
    public OrderResponse create(CreateOrderRequest request, String authorization) {

        validateDistinctProducts(request.getItems());
        request.getItems().forEach(item -> productServiceClient.enrich(item, authorization));

        Order order = new Order();

        //validar el id del usuario
        order.setUserId(request.getUserId());
        order.setObservations(request.getObservations());

        for (CreateOrderItemRequest item : request.getItems()) {
            OrderItem orderItem = newItem(item);
            order.addItem(orderItem);
        }

        recalculate(order);

        Order savedOrder = repository.save(order);
        auditService.orderCreated(order.getUserId(), savedOrder.getId(), null);

        return toResponse(savedOrder);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OrderResponse> findAll(Pageable pageable) {
        return repository.findByDeletedAtIsNull(pageable).map(this::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<OrderResponse> findByUser(UUID userId, Pageable pageable) {
        return repository.findByUserIdAndDeletedAtIsNull(userId, pageable).map(this::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public OrderResponse findById(UUID id) {
        return toResponse(requireOrder(id));
    }

    @Override
    @Transactional
    public OrderResponse replace(UUID id, ReplaceOrderRequest request, String authorization) {
        Order order = requireOrder(id);
        requirePending(order);
        validateDistinctProducts(request.getItems());
        request.getItems().forEach(item -> productServiceClient.enrich(item, authorization));

        order.getItems().clear();
        for (CreateOrderItemRequest item : request.getItems()) {
            order.addItem(newItem(item));
        }
        order.setObservations(request.getObservations());
        recalculate(order);
        return toResponse(order);
    }

    @Override
    @Transactional
    public OrderResponse changeStatus(UUID id, UpdateOrderStatusRequest request) {
        Order order = requireOrder(id);
        OrderStatus nextStatus = request.getStatus();
        if (!isAllowedTransition(order.getStatus(), nextStatus)) {
            throw new BussinessException(HttpStatus.CONFLICT,
                    "Transición de estado no permitida: " + order.getStatus() + " -> " + nextStatus);
        }
        order.setStatus(nextStatus);
        order.touch();
        return toResponse(order);
    }

    @Override
    @Transactional
    public OrderResponse addItem(UUID orderId, CreateOrderItemRequest request, String authorization) {
        Order order = requireOrder(orderId);
        requirePending(order);
        productServiceClient.enrich(request, authorization);
        if (order.getItems().stream().anyMatch(item -> item.getProductId().equals(request.getProductId()))) {
            throw new BussinessException(HttpStatus.CONFLICT,
                    "No se puede repetir productId dentro de una orden; aumente quantity");
        }
        if (order.getItems().size() >= 100) {
            throw new BussinessException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "La orden no puede contener más de 100 ítems");
        }
        order.addItem(newItem(request));
        recalculate(order);
        return toResponse(order);
    }

    @Override
    @Transactional
    public OrderResponse changeItemQuantity(UUID orderId, UUID itemId, UpdateItemQuantityRequest request) {
        Order order = requireOrder(orderId);
        requirePending(order);
        OrderItem item = requireItem(order, itemId);
        item.setQuantity(request.getQuantity());
        item.setSubtotal(calculateLine(item.getUnitPrice(), item.getQuantity()));
        recalculate(order);
        return toResponse(order);
    }

    @Override
    @Transactional
    public OrderResponse removeItem(UUID orderId, UUID itemId) {
        Order order = requireOrder(orderId);
        requirePending(order);
        if (order.getItems().size() == 1) {
            throw new BussinessException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "Una orden debe conservar al menos un ítem");
        }
        order.removeItem(requireItem(order, itemId));
        recalculate(order);
        return toResponse(order);
    }

    @Override
    @Transactional
    public void softDelete(UUID id) {
        Order order = requireOrder(id);
        if (order.getStatus() == OrderStatus.COMPLETED) {
            throw new BussinessException(HttpStatus.CONFLICT,
                    "No se puede eliminar una orden completada");
        }
        order.setDeletedAt(java.time.Instant.now());
        order.touch();
    }

    @Override
    @Transactional(readOnly = true)
    public void assertAccess(UUID orderId, UUID actorId, boolean elevated) {
        if (elevated) {
            return;
        }
        Order order = requireOrder(orderId);
        if (!order.getUserId().equals(actorId)) {
            auditService.accessDenied(actorId, orderId, null);
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.FORBIDDEN,
                    "No puede operar sobre una orden de otra cuenta");
        }
    }


    //FUNCIONES AUXILIARES
    private Order requireOrder(UUID id) {
        return repository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new BussinessException(HttpStatus.NOT_FOUND, "Orden no encontrada"));
    }

    private OrderItem requireItem(Order order, UUID itemId) {
        return order.getItems().stream().filter(i -> itemId.equals(i.getId())).findFirst()
                .orElseThrow(() -> new BussinessException(HttpStatus.NOT_FOUND,
                        "El ítem no pertenece a la orden"));
    }

    private void requirePending(Order order) {
        if (order.getStatus() != OrderStatus.PENDING) {
            throw new BussinessException(HttpStatus.CONFLICT, "Solo se permiten cambios en órdenes PENDING");
        }
    }

    private boolean isAllowedTransition(OrderStatus current, OrderStatus next) {
        if (current == next) {
            return false;
        }
        return switch (current) {
            case PENDING -> next == OrderStatus.CONFIRMED || next == OrderStatus.CANCELLED;
            case CONFIRMED -> next == OrderStatus.COMPLETED || next == OrderStatus.CANCELLED;
            case COMPLETED, CANCELLED -> false;
        };
    }

    private void validateDistinctProducts(List<CreateOrderItemRequest> inputs) {
        Set<UUID> seen = new HashSet<>();
        for (CreateOrderItemRequest input : inputs) {
            if (!seen.add(input.getProductId())) {
                throw new BussinessException(HttpStatus.CONFLICT,
                        "No se puede repetir productId dentro de una orden; aumente quantity");
            }
        }
    }

    private OrderItem newItem(CreateOrderItemRequest input) {
        OrderItem item = new OrderItem();
        item.setProductId(input.getProductId());
        copyInputToItem(input, item);
        return item;
    }

    private void copyInputToItem(CreateOrderItemRequest input, OrderItem item) {
        item.setProductName(input.getProductName());
        item.setProductSku(input.getProductSku());
        item.setUnitPrice(input.getUnitPrice().setScale(2, RoundingMode.UNNECESSARY));
        item.setQuantity(input.getQuantity());
        item.setSubtotal(calculateLine(item.getUnitPrice(), item.getQuantity()));
    }

    private BigDecimal calculateLine(BigDecimal price, int quantity) {
        BigDecimal subtotal = price.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.UNNECESSARY);
        checkAmount(subtotal);
        return subtotal;
    }

    private void recalculate(Order order) {
        BigDecimal total = order.getItems().stream()
                .map(OrderItem::getSubtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.UNNECESSARY);
        checkAmount(total);
        order.setTotal(total);
        order.touch();
    }

    private void checkAmount(BigDecimal amount) {
        if (amount.compareTo(MAX_AMOUNT) > 0) {
            throw new BussinessException(HttpStatus.UNPROCESSABLE_ENTITY,
                    "El monto excede el máximo permitido DECIMAL(14,2)");
        }
    }

    //mapper
    private OrderResponse toResponse(Order order) {
        List<OrderItemResponse> items = order.getItems().stream()
                .map(i -> OrderItemResponse.builder()
                        .id(i.getId())
                        .productId(i.getProductId())
                        .productSku(i.getProductSku())
                        .productName(i.getProductName())
                        .unitPrice(i.getUnitPrice())
                        .quantity(i.getQuantity())
                        .subtotal(i.getSubtotal())
                        .build())
                .toList();
        return OrderResponse.builder()
                .id(order.getId())
                .userId(order.getUserId())
                .status(order.getStatus())
                .observations(order.getObservations())
                .total(order.getTotal())
                .version(order.getVersion())
                .createdAt(order.getCreatedAt())
                .updatedAt(order.getUpdatedAt())
                .items(items)
                .build();
    }

}
