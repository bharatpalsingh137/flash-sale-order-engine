package com.bharatpal.flashsale.entity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
@Entity
@Table(name = "orders")
public class Order {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "idempotency_key", nullable = false, unique = true, length = 128)
    private String idempotencyKey;
    @Column(name = "user_id", nullable = false, length = 64)
    private String userId;
    @Column(name = "product_id", nullable = false)
    private Long productId;
    @Column(nullable = false)
    private int quantity;
    @Column(name = "unit_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;
    @Column(name = "total_amount", nullable = false, precision = 12, scale = 2)
    private BigDecimal totalAmount;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 32)
    private OrderStatus status;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    public Order() {}
    public Order(String idempotencyKey, String userId, Long productId, int quantity,
                 BigDecimal unitPrice, BigDecimal totalAmount, OrderStatus status) {
        this.idempotencyKey = idempotencyKey; this.userId = userId; this.productId = productId;
        this.quantity = quantity; this.unitPrice = unitPrice; this.totalAmount = totalAmount; this.status = status;
    }
    @PrePersist void onCreate() { this.createdAt = Instant.now(); }
    public Long getId() { return id; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public String getUserId() { return userId; }
    public Long getProductId() { return productId; }
    public int getQuantity() { return quantity; }
    public BigDecimal getUnitPrice() { return unitPrice; }
    public BigDecimal getTotalAmount() { return totalAmount; }
    public OrderStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
}
