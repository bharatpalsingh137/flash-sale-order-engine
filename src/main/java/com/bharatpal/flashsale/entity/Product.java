package com.bharatpal.flashsale.entity;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
@Entity
@Table(name = "products")
public class Product {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true, length = 64)
    private String sku;
    @Column(nullable = false, length = 150)
    private String name;
    @Column(name = "base_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal basePrice;
    @Column(name = "total_stock", nullable = false)
    private int totalStock;
    @Column(name = "available_stock", nullable = false)
    private int availableStock;
    @Version @Column(nullable = false)
    private Long version = 0L;
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
    public Product() {}
    public Product(String sku, String name, BigDecimal basePrice, int totalStock) {
        this.sku = sku; this.name = name; this.basePrice = basePrice;
        this.totalStock = totalStock; this.availableStock = totalStock;
    }
    @PrePersist void onCreate() { Instant now = Instant.now(); this.createdAt = now; this.updatedAt = now; }
    @PreUpdate void onUpdate() { this.updatedAt = Instant.now(); }
    public void deductStock(int quantity) {
        if (quantity <= 0 || this.availableStock < quantity) {
            throw new IllegalStateException("Insufficient stock for product " + this.id);
        }
        this.availableStock -= quantity;
    }
    public Long getId() { return id; }
    public String getSku() { return sku; }
    public String getName() { return name; }
    public BigDecimal getBasePrice() { return basePrice; }
    public int getTotalStock() { return totalStock; }
    public int getAvailableStock() { return availableStock; }
    public Long getVersion() { return version; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
