package ec.edu.espe.order;

import ec.edu.espe.order.entity.Order;
import ec.edu.espe.order.entity.OrderItem;
import ec.edu.espe.order.repository.OrderRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class OrderIntegrityIntegrationTest {

    @Autowired
    private OrderRepository repository;

    @Test
    void revierteLaTransaccionCuandoLaBaseRechazaUnItemInvalido() {
        Order order = new Order();
        order.setUserId(UUID.randomUUID());
        order.setTotal(new BigDecimal("10.00"));

        OrderItem invalidItem = new OrderItem();
        invalidItem.setProductId(UUID.randomUUID());
        invalidItem.setProductName("Producto inválido");
        invalidItem.setProductSku("INVALIDO");
        invalidItem.setUnitPrice(new BigDecimal("10.00"));
        invalidItem.setQuantity(0);
        invalidItem.setSubtotal(BigDecimal.ZERO);
        order.addItem(invalidItem);

        assertThatThrownBy(() -> repository.saveAndFlush(order))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThat(repository.count()).isZero();
    }
}
