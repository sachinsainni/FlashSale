package com.appdeft.product;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;

public interface ProductRepository extends JpaRepository<Product, Long> {
    @Modifying(flushAutomatically = true)
    @Query("""
            update Product p
               set p.availableStock = p.availableStock - :quantity,
                   p.reservedStock = p.reservedStock + :quantity
             where p.id = :productId
               and p.availableStock >= :quantity
               and p.saleStartTime <= :now
               and p.saleEndTime >= :now
            """)
    int reserveStock(@Param("productId") Long productId, @Param("quantity") int quantity, @Param("now") LocalDateTime now);

    @Modifying(flushAutomatically = true)
    @Query("""
            update Product p
               set p.availableStock = p.availableStock + :quantity,
                   p.reservedStock = p.reservedStock - :quantity
             where p.id = :productId
               and p.reservedStock >= :quantity
            """)
    int releaseReservation(@Param("productId") Long productId, @Param("quantity") int quantity);

    @Modifying(flushAutomatically = true)
    @Query("""
            update Product p
               set p.reservedStock = p.reservedStock - :quantity
             where p.id = :productId
               and p.reservedStock >= :quantity
            """)
    int commitReservation(@Param("productId") Long productId, @Param("quantity") int quantity);
}
