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
import ec.edu.espe.order.audit.AuditService;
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
    private final AuditService auditService;

    @GetMapping("/health")
    public java.util.Map<String, String> health() {
        return java.util.Map.of("status", "ok", "service", "orders");
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse create(@Valid @RequestBody CreateOrderRequest request, HttpServletRequest servletRequest) {
        AuthenticatedUser user = currentUser(servletRequest);
        requireCreatePermission(user);
        request.setUserId(user.userId());
        return service.create(request, servletRequest.getHeader("Authorization"));
    }

    @GetMapping
    public Page<OrderResponse> findAll(@PageableDefault(size = 20, sort = "createdAt",
            direction = Sort.Direction.DESC) Pageable pageable, HttpServletRequest servletRequest) {
        AuthenticatedUser user = currentUser(servletRequest);
        if (!user.hasRole("ADMIN") && !user.hasRole("OPERADOR")) {
            auditService.accessDenied(user.userId(), null, servletRequest.getHeader("X-Request-Id"));
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Solo operadores y administradores pueden listar todas las órdenes");
        }
        return service.findAll(pageable);
    }

    @GetMapping("/user/{userId}")
    public Page<OrderResponse> findByUser(@PathVariable UUID userId,
                                          @PageableDefault(size = 20, sort = "createdAt",
                                                  direction = Sort.Direction.DESC) Pageable pageable,
                                          HttpServletRequest servletRequest) {
        AuthenticatedUser user = currentUser(servletRequest);
        if (!user.userId().equals(userId) && !user.hasRole("ADMIN") && !user.hasRole("OPERADOR")) {
            auditService.accessDenied(user.userId(), null, servletRequest.getHeader("X-Request-Id"));
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.FORBIDDEN,
                    "No puede consultar órdenes de otra cuenta");
        }
        return service.findByUser(userId, pageable);
    }

    @GetMapping("/{id}")
    public OrderResponse findById(@PathVariable UUID id, HttpServletRequest servletRequest) {
        assertAccess(id, currentUser(servletRequest), servletRequest);
        return service.findById(id);
    }

    @PutMapping("/{id}")
    public OrderResponse replace(@PathVariable UUID id,
                                 @Valid @RequestBody ReplaceOrderRequest request,
                                 HttpServletRequest servletRequest) {
        assertAccess(id, currentUser(servletRequest), servletRequest);
        return service.replace(id, request, servletRequest.getHeader("Authorization"));
    }

    @PatchMapping("/{id}/status")
    public OrderResponse changeStatus(@PathVariable UUID id,
                                      @Valid @RequestBody UpdateOrderStatusRequest request,
                                      HttpServletRequest servletRequest) {
        assertAccess(id, currentUser(servletRequest), servletRequest);
        return service.changeStatus(id, request);
    }

    @PostMapping("/{orderId}/items")
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse addItem(@PathVariable UUID orderId,
                                 @Valid @RequestBody CreateOrderItemRequest request,
                                 HttpServletRequest servletRequest) {
        assertAccess(orderId, currentUser(servletRequest), servletRequest);
        return service.addItem(orderId, request, servletRequest.getHeader("Authorization"));
    }

    @PatchMapping("/{orderId}/items/{itemId}")
    public OrderResponse changeItemQuantity(@PathVariable UUID orderId,
                                            @PathVariable UUID itemId,
                                            @Valid @RequestBody UpdateItemQuantityRequest request,
                                            HttpServletRequest servletRequest) {
        assertAccess(orderId, currentUser(servletRequest), servletRequest);
        return service.changeItemQuantity(orderId, itemId, request);
    }

    @DeleteMapping("/{orderId}/items/{itemId}")
    public OrderResponse removeItem(@PathVariable UUID orderId,
                                    @PathVariable UUID itemId,
                                    HttpServletRequest servletRequest) {
        assertAccess(orderId, currentUser(servletRequest), servletRequest);
        return service.removeItem(orderId, itemId);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id, HttpServletRequest servletRequest) {
        assertAccess(id, currentUser(servletRequest), servletRequest);
        service.softDelete(id);
    }

    private AuthenticatedUser currentUser(HttpServletRequest request) {
        return (AuthenticatedUser) request.getAttribute(OrderSecurityInterceptor.CURRENT_USER);
    }

    private void assertAccess(UUID orderId, AuthenticatedUser user, HttpServletRequest request) {
        service.assertAccess(orderId, user.userId(), user.hasRole("ADMIN") || user.hasRole("OPERADOR"));
    }

    private void requireCreatePermission(AuthenticatedUser user) {
        if (!user.hasRole("CLIENTE") && !user.hasRole("ADMIN") && !user.hasRole("OPERADOR")) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.FORBIDDEN,
                    "No posee permiso para crear órdenes");
        }
    }
}
