package com.appdeft.product;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.appdeft.common.BusinessException;

@Service
public class ProductService {
    private final ProductRepository repository;

    public ProductService(ProductRepository repository) {
        this.repository = repository;
    }

    @Transactional
    @CacheEvict(cacheNames = "products", allEntries = true)
    public ProductDtos.ProductResponse create(ProductDtos.CreateProductRequest request) {
        if (!request.saleEndTime().isAfter(request.saleStartTime())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "saleEndTime must be after saleStartTime");
        }
        Product product = repository.save(new Product(
                request.name(),
                request.price(),
                request.stock(),
                request.saleStartTime(),
                request.saleEndTime()
        ));
        return ProductDtos.ProductResponse.from(product);
    }

    @Transactional(readOnly = true)
    @Cacheable(cacheNames = "products", key = "#id")
    public ProductDtos.ProductResponse get(Long id) {
        return ProductDtos.ProductResponse.from(repository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "Product not found")));
    }
}
