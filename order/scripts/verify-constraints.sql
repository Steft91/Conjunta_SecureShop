-- Ejecutar con una orden existente para demostrar el CHECK de MySQL.
-- El INSERT debe fallar y no debe crear una fila en order_items.
INSERT INTO order_items
    (id, order_id, product_id, product_name, product_sku, unit_price, quantity, subtotal)
VALUES
    (UUID(), (SELECT id FROM orders LIMIT 1), UUID(), 'Prueba inválida', 'CHECK-INVALIDO', 10.00, 0, 0.00);
