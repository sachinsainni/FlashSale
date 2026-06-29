package com.appdeft.order;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<CustomerOrder, String> {
    boolean existsByUserIdAndProductId(Long userId, Long productId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from CustomerOrder o join fetch o.product where o.id = :id")
    Optional<CustomerOrder> findByIdForUpdate(@Param("id") String id);

    @Query("""
            select o from CustomerOrder o join fetch o.product
             where o.status in (com.appdeft.order.OrderStatus.PENDING, com.appdeft.order.OrderStatus.PAYMENT_PENDING)
               and o.expiresAt <= :now
            """)
    List<CustomerOrder> findExpirable(@Param("now") Instant now);
}
