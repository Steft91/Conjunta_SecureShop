package ec.edu.espe.order.service;

import ec.edu.espe.order.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface OrderService {
    OrderResponse create(CreateOrderRequest request, String authorization);
    Page<OrderResponse> findAll(Pageable pageable);
    Page<OrderResponse> findByUser(UUID userId, Pageable pageable);
    OrderResponse findById(UUID id);
    OrderResponse replace(UUID id, ReplaceOrderRequest request, String authorization);
    OrderResponse changeStatus(UUID id, UpdateOrderStatusRequest request);
    OrderResponse addItem(UUID orderId, CreateOrderItemRequest request, String authorization);
    OrderResponse changeItemQuantity(UUID orderId, UUID itemId, UpdateItemQuantityRequest request);
    OrderResponse removeItem(UUID orderId, UUID itemId);
    void softDelete(UUID id);
    void assertAccess(UUID orderId, UUID actorId, boolean elevated);
    //completar estudiantes :) x bonificación
}
