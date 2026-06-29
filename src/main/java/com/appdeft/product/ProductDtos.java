package com.appdeft.product;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class ProductDtos {
    private ProductDtos() {
    }

    public record CreateProductRequest(
            @NotBlank String name,
            @NotNull @DecimalMin("0.01") BigDecimal price,
            @Min(1) int stock,
            @NotNull LocalDateTime saleStartTime,
            @NotNull LocalDateTime saleEndTime
    ) {
    }

    public record ProductResponse(
            Long id,
            String name,
            BigDecimal price,
            int stock,
            int availableStock,
            int reservedStock,
            LocalDateTime saleStartTime,
            LocalDateTime saleEndTime
    ) {
        public static ProductResponse from(Product product) {
            return new ProductResponse(
                    product.getId(),
                    product.getName(),
                    product.getPrice(),
                    product.getStock(),
                    product.getAvailableStock(),
                    product.getReservedStock(),
                    product.getSaleStartTime(),
                    product.getSaleEndTime()
            );
        }
    }
}
