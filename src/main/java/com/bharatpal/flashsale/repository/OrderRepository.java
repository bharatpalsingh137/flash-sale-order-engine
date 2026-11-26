package com.bharatpal.flashsale.repository;
import com.bharatpal.flashsale.entity.Order;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
public interface OrderRepository extends JpaRepository<Order, Long> {
    Optional<Order> findByIdempotencyKey(String idempotencyKey);
    List<Order> findByUserIdOrderByCreatedAtDesc(String userId);
    long countByProductId(Long productId);
    @Query("SELECT COALESCE(SUM(o.quantity), 0) FROM Order o WHERE o.productId = :productId AND o.createdAt >= :since")
    long sumRecentQuantityOrdered(@Param("productId") Long productId, @Param("since") Instant since);
}
