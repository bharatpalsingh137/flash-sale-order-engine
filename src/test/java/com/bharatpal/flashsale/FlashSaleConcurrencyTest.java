package com.bharatpal.flashsale;
import com.bharatpal.flashsale.dto.CreateProductRequest;
import com.bharatpal.flashsale.dto.OrderResponse;
import com.bharatpal.flashsale.dto.PlaceOrderRequest;
import com.bharatpal.flashsale.dto.ProductResponse;
import com.bharatpal.flashsale.entity.Product;
import com.bharatpal.flashsale.exception.InsufficientStockException;
import com.bharatpal.flashsale.repository.OrderRepository;
import com.bharatpal.flashsale.repository.ProductRepository;
import com.bharatpal.flashsale.service.OrderProvisioningService;
import com.bharatpal.flashsale.service.ProductService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import static org.assertj.core.api.Assertions.assertThat;
@SpringBootTest
class FlashSaleConcurrencyTest {
    @Autowired private ProductService productService;
    @Autowired private OrderProvisioningService orderProvisioningService;
    @Autowired private ProductRepository productRepository;
    @Autowired private OrderRepository orderRepository;
    @Test
    void hundredConcurrentBuyersForTenUnitsResultsInZeroOverselling() throws InterruptedException {
        int totalStock = 10;
        int concurrentBuyers = 100;
        ProductResponse created = productService.createProduct(new CreateProductRequest(
                "FLASH-SKU-" + UUID.randomUUID().toString().substring(0, 8),
                "Limited Edition Mechanical Keyboard", new BigDecimal("100.00"), totalStock));
        ExecutorService executor = Executors.newFixedThreadPool(concurrentBuyers);
        CountDownLatch readyLatch = new CountDownLatch(concurrentBuyers);
        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch doneLatch = new CountDownLatch(concurrentBuyers);
        AtomicInteger confirmedCount = new AtomicInteger(0);
        AtomicInteger outOfStockCount = new AtomicInteger(0);
        AtomicInteger unexpectedErrors = new AtomicInteger(0);
        List<OrderResponse> successfulOrders = Collections.synchronizedList(new ArrayList<>());
        for (int i = 0; i < concurrentBuyers; i++) {
            final int buyerIdx = i;
            executor.submit(() -> {
                readyLatch.countDown();
                try {
                    startGate.await();
                    OrderResponse response = orderProvisioningService.placeOrder(new PlaceOrderRequest(
                            "idem-" + created.id() + "-" + buyerIdx, "user-" + buyerIdx, created.id(), 1));
                    successfulOrders.add(response);
                    confirmedCount.incrementAndGet();
                } catch (InsufficientStockException ex) {
                    outOfStockCount.incrementAndGet();
                } catch (Exception ex) {
                    unexpectedErrors.incrementAndGet();
                } finally {
                    doneLatch.countDown();
                }
            });
        }
        readyLatch.await();
        startGate.countDown();
        doneLatch.await();
        executor.shutdown();
        Product updatedProduct = productRepository.findById(created.id()).orElseThrow();
        assertThat(unexpectedErrors.get()).isZero();
        assertThat(confirmedCount.get()).isEqualTo(totalStock);
        assertThat(outOfStockCount.get()).isEqualTo(concurrentBuyers - totalStock);
        assertThat(updatedProduct.getAvailableStock()).isZero();
        assertThat(orderRepository.countByProductId(created.id())).isEqualTo(totalStock);
        successfulOrders.sort(Comparator.comparing(OrderResponse::orderId));
        assertThat(successfulOrders.get(successfulOrders.size() - 1).unitPrice())
                .isGreaterThan(successfulOrders.get(0).unitPrice());
    }
    @Test
    void idempotentRetryReturnsSameOrderWithoutDoubleDeductingStock() {
        ProductResponse created = productService.createProduct(new CreateProductRequest(
                "IDEM-SKU-" + UUID.randomUUID().toString().substring(0, 8),
                "Noise Cancelling Headphones", new BigDecimal("250.00"), 5));
        String sharedKey = "retry-key-" + UUID.randomUUID();
        PlaceOrderRequest request = new PlaceOrderRequest(sharedKey, "user-42", created.id(), 2);
        OrderResponse first = orderProvisioningService.placeOrder(request);
        OrderResponse retry = orderProvisioningService.placeOrder(request);
        Product updated = productRepository.findById(created.id()).orElseThrow();
        assertThat(retry.orderId()).isEqualTo(first.orderId());
        assertThat(updated.getAvailableStock()).isEqualTo(3);
        assertThat(orderRepository.countByProductId(created.id())).isEqualTo(1);
    }
}
