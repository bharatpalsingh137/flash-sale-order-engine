package com.bharatpal.flashsale.service;
import com.bharatpal.flashsale.dto.OrderResponse;
import com.bharatpal.flashsale.dto.PlaceOrderRequest;
import com.bharatpal.flashsale.entity.Order;
import com.bharatpal.flashsale.entity.OrderStatus;
import com.bharatpal.flashsale.entity.Product;
import com.bharatpal.flashsale.exception.InsufficientStockException;
import com.bharatpal.flashsale.exception.ResourceNotFoundException;
import com.bharatpal.flashsale.repository.OrderRepository;
import com.bharatpal.flashsale.repository.ProductRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
@Service
public class OrderTransactionExecutor {
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final DynamicPricingService pricingService;
    private final long velocityWindowSeconds;
    public OrderTransactionExecutor(ProductRepository productRepository, OrderRepository orderRepository,
                                    DynamicPricingService pricingService,
                                    @Value("${flashsale.pricing.velocity-window-seconds:60}") long velocityWindowSeconds) {
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.pricingService = pricingService;
        this.velocityWindowSeconds = velocityWindowSeconds;
    }
    @Transactional
    public OrderResponse executeProvisioning(PlaceOrderRequest request) {
        Optional<Order> existing = orderRepository.findByIdempotencyKey(request.idempotencyKey());
        if (existing.isPresent()) return OrderResponse.from(existing.get());
        Product product = productRepository.findByIdForUpdate(request.productId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + request.productId()));
        if (product.getAvailableStock() < request.quantity()) {
            throw new InsufficientStockException("Insufficient stock for product " + product.getId()
                    + ". Requested: " + request.quantity() + ", Available: " + product.getAvailableStock());
        }
        long recentUnits = orderRepository.sumRecentQuantityOrdered(
                product.getId(), Instant.now().minusSeconds(velocityWindowSeconds));
        BigDecimal unitPrice = pricingService.calculateDynamicPrice(
                product.getBasePrice(), product.getTotalStock(), product.getAvailableStock(), recentUnits);
        BigDecimal totalAmount = unitPrice.multiply(BigDecimal.valueOf(request.quantity()));
        product.deductStock(request.quantity());
        productRepository.save(product);
        Order savedOrder = orderRepository.save(new Order(
                request.idempotencyKey(), request.userId(), product.getId(),
                request.quantity(), unitPrice, totalAmount, OrderStatus.CONFIRMED));
        return OrderResponse.from(savedOrder);
    }
}
