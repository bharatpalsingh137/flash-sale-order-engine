package com.bharatpal.flashsale.service;
import com.bharatpal.flashsale.dto.OrderResponse;
import com.bharatpal.flashsale.dto.PlaceOrderRequest;
import com.bharatpal.flashsale.entity.Order;
import com.bharatpal.flashsale.exception.LockAcquisitionException;
import com.bharatpal.flashsale.repository.OrderRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
@Service
public class OrderProvisioningService {
    private static final String LOCK_PREFIX = "flashsale:lock:product:";
    private final RedisDistributedLock distributedLock;
    private final OrderTransactionExecutor transactionExecutor;
    private final OrderRepository orderRepository;
    private final ProductService productService;
    private final long lockTtlMillis;
    private final long lockWaitMillis;
    public OrderProvisioningService(RedisDistributedLock distributedLock, OrderTransactionExecutor transactionExecutor,
                                    OrderRepository orderRepository, ProductService productService,
                                    @Value("${flashsale.lock.ttl-ms:5000}") long lockTtlMillis,
                                    @Value("${flashsale.lock.wait-ms:3000}") long lockWaitMillis) {
        this.distributedLock = distributedLock;
        this.transactionExecutor = transactionExecutor;
        this.orderRepository = orderRepository;
        this.productService = productService;
        this.lockTtlMillis = lockTtlMillis;
        this.lockWaitMillis = lockWaitMillis;
    }
    public OrderResponse placeOrder(PlaceOrderRequest request) {
        Optional<Order> existing = orderRepository.findByIdempotencyKey(request.idempotencyKey());
        if (existing.isPresent()) return OrderResponse.from(existing.get());
        String lockKey = LOCK_PREFIX + request.productId();
        String lockToken = UUID.randomUUID().toString();
        if (!distributedLock.tryLock(lockKey, lockToken, lockTtlMillis, lockWaitMillis)) {
            throw new LockAcquisitionException("High traffic on product " + request.productId() + ". Please retry shortly.");
        }
        try {
            OrderResponse response = transactionExecutor.executeProvisioning(request);
            productService.evictProductCache(request.productId());
            return response;
        } finally {
            distributedLock.unlock(lockKey, lockToken);
        }
    }
    public List<OrderResponse> getOrdersByUser(String userId) {
        return orderRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(OrderResponse::from).toList();
    }
}
