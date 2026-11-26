package com.bharatpal.flashsale.dto;
import com.bharatpal.flashsale.entity.Order;
import com.bharatpal.flashsale.entity.OrderStatus;
import java.math.BigDecimal;
import java.time.Instant;
public record OrderResponse(
        Long orderId, String idempotencyKey, String userId, Long productId,
        int quantity, BigDecimal unitPrice, BigDecimal totalAmount, OrderStatus status, Instant createdAt
) {
    public static OrderResponse from(Order o) {
        return new OrderResponse(o.getId(), o.getIdempotencyKey(), o.getUserId(), o.getProductId(),
                o.getQuantity(), o.getUnitPrice(), o.getTotalAmount(), o.getStatus(), o.getCreatedAt());
    }
}
