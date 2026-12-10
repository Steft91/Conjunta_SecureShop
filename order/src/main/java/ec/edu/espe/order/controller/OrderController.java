package ec.edu.espe.order.controller;

import ec.edu.espe.order.dto.CreateOrderRequest;
import ec.edu.espe.order.dto.CreateOrderItemRequest;
import ec.edu.espe.order.dto.OrderResponse;
import ec.edu.espe.order.dto.ReplaceOrderRequest;
import ec.edu.espe.order.dto.UpdateItemQuantityRequest;
import ec.edu.espe.order.dto.UpdateOrderStatusRequest;
import ec.edu.espe.order.service.OrderService;
import ec.edu.espe.order.security.AuthenticatedUser;
import ec.edu.espe.order.security.OrderSecurityInterceptor;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;
import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/v1/orders")
@RequiredArgsConstructor
public class OrderController {
    private final OrderService service;

    @GetMapping("/health")
    public java.util.Map<String, String> health() {
        return java.util.Map.of("status", "ok", "service", "orders");
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse create(@Valid @RequestBody CreateOrderRequest request, HttpServletRequest servletRequest) {
        AuthenticatedUser user = currentUser(servletRequest);
        request.setUserId(user.userId());
        return service.create(request, servletRequest.getHeader("Authorization"));
    }

    @GetMapping
    public Page<OrderResponse> findAll(@PageableDefault(size = 20, sort = "createdAt",
            direction = Sort.Direction.DESC) Pageable pageable) {
        return service.findAll(pageable);
    }

    @GetMapping("/user/{userId}")
    public Page<OrderResponse> findByUser(@PathVariable UUID userId,
                                          @PageableDefault(size = 20, sort = "createdAt",
                                                  direction = Sort.Direction.DESC) Pageable pageable,
                                          HttpServletRequest servletRequest) {
        AuthenticatedUser user = currentUser(servletRequest);
        if (!user.userId().equals(userId) && !user.hasRole("ADMIN") && !user.hasRole("OPERADOR")) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.FORBIDDEN,
                    "No puede consultar órdenes de otra cuenta");
        }
        return service.findByUser(userId, pageable);
    }

    @GetMapping("/{id}")
    public OrderResponse findById(@PathVariable UUID id) {
        return service.findById(id);
    }

    @PutMapping("/{id}")
    public OrderResponse replace(@PathVariable UUID id,
                                 @Valid @RequestBody ReplaceOrderRequest request) {
        return service.replace(id, request);
    }

    @PatchMapping("/{id}/status")
    public OrderResponse changeStatus(@PathVariable UUID id,
                                      @Valid @RequestBody UpdateOrderStatusRequest request) {
        return service.changeStatus(id, request);
    }

    @PostMapping("/{orderId}/items")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse addItem(@PathVariable UUID orderId,
                                 @Valid @RequestBody CreateOrderItemRequest request) {
        return service.addItem(orderId, request);
    }

    @PatchMapping("/{orderId}/items/{itemId}")
    public OrderResponse changeItemQuantity(@PathVariable UUID orderId,
                                            @PathVariable UUID itemId,
                                            @Valid @RequestBody UpdateItemQuantityRequest request) {
        return service.changeItemQuantity(orderId, itemId, request);
    }

    @DeleteMapping("/{orderId}/items/{itemId}")
    public OrderResponse removeItem(@PathVariable UUID orderId,
                                    @PathVariable UUID itemId) {
        return service.removeItem(orderId, itemId);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id) {
        service.softDelete(id);
    }

    private AuthenticatedUser currentUser(HttpServletRequest request) {
        return (AuthenticatedUser) request.getAttribute(OrderSecurityInterceptor.CURRENT_USER);
    }
}
