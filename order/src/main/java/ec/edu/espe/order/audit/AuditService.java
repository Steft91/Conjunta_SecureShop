package ec.edu.espe.order.audit;

import ec.edu.espe.order.entity.AuditEvent;
import ec.edu.espe.order.repository.AuditEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuditService {
    private final AuditEventRepository repository;

    public void orderCreated(UUID actorId, UUID orderId, String correlationId) {
        repository.save(new AuditEvent("order.created", actorId, orderId, safeCorrelationId(correlationId)));
    }

    public void accessDenied(UUID actorId, UUID orderId, String correlationId) {
        repository.save(new AuditEvent("order.access-denied", actorId, orderId, safeCorrelationId(correlationId)));
    }

    private String safeCorrelationId(String correlationId) {
        if (correlationId == null || correlationId.isBlank()) {
            return UUID.randomUUID().toString();
        }
        return correlationId.substring(0, Math.min(correlationId.length(), 64));
    }
}
