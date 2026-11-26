package com.bharatpal.flashsale.service;
import com.bharatpal.flashsale.dto.CreateProductRequest;
import com.bharatpal.flashsale.dto.ProductResponse;
import com.bharatpal.flashsale.entity.Product;
import com.bharatpal.flashsale.exception.ResourceNotFoundException;
import com.bharatpal.flashsale.repository.OrderRepository;
import com.bharatpal.flashsale.repository.ProductRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
@Service
public class ProductService {
    private static final Logger log = LoggerFactory.getLogger(ProductService.class);
    private static final String CACHE_PREFIX = "flashsale:product:";
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;
    private final DynamicPricingService pricingService;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final long cacheTtlSeconds;
    private final long velocityWindowSeconds;
    public ProductService(ProductRepository productRepository, OrderRepository orderRepository,
                          DynamicPricingService pricingService, StringRedisTemplate redisTemplate,
                          ObjectMapper objectMapper,
                          @Value("${flashsale.cache.product-ttl-seconds:30}") long cacheTtlSeconds,
                          @Value("${flashsale.pricing.velocity-window-seconds:60}") long velocityWindowSeconds) {
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.pricingService = pricingService;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.cacheTtlSeconds = cacheTtlSeconds;
        this.velocityWindowSeconds = velocityWindowSeconds;
    }
    @Transactional
    public ProductResponse createProduct(CreateProductRequest request) {
        Product saved = productRepository.save(new Product(
                request.sku(), request.name(), request.basePrice(), request.totalStock()));
        ProductResponse response = toProductResponse(saved, 0L);
        cacheProduct(response);
        return response;
    }
    @Transactional(readOnly = true)
    public ProductResponse getProductById(Long productId) {
        String cacheKey = CACHE_PREFIX + productId;
        try {
            String cachedJson = redisTemplate.opsForValue().get(cacheKey);
            if (cachedJson != null) return objectMapper.readValue(cachedJson, ProductResponse.class);
        } catch (Exception ex) {
            log.warn("Redis read failed for {}, falling back to PostgreSQL", cacheKey, ex);
        }
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));
        long recentUnits = orderRepository.sumRecentQuantityOrdered(
                productId, Instant.now().minusSeconds(velocityWindowSeconds));
        ProductResponse response = toProductResponse(product, recentUnits);
        cacheProduct(response);
        return response;
    }
    @Transactional(readOnly = true)
    public List<ProductResponse> listAllProducts() {
        Instant windowStart = Instant.now().minusSeconds(velocityWindowSeconds);
        return productRepository.findAll().stream()
                .map(p -> toProductResponse(p, orderRepository.sumRecentQuantityOrdered(p.getId(), windowStart)))
                .toList();
    }
    public void evictProductCache(Long productId) {
        try {
            redisTemplate.delete(CACHE_PREFIX + productId);
        } catch (Exception ex) {
            log.warn("Cache evict failed for product {}", productId, ex);
        }
    }
    private void cacheProduct(ProductResponse response) {
        try {
            redisTemplate.opsForValue().set(CACHE_PREFIX + response.id(),
                    objectMapper.writeValueAsString(response), Duration.ofSeconds(cacheTtlSeconds));
        } catch (Exception ex) {
            log.warn("Cache write failed for product {}", response.id(), ex);
        }
    }
    private ProductResponse toProductResponse(Product product, long recentUnits) {
        BigDecimal dynamicPrice = pricingService.calculateDynamicPrice(
                product.getBasePrice(), product.getTotalStock(), product.getAvailableStock(), recentUnits);
        return new ProductResponse(product.getId(), product.getSku(), product.getName(),
                product.getBasePrice(), dynamicPrice, product.getTotalStock(), product.getAvailableStock());
    }
}
