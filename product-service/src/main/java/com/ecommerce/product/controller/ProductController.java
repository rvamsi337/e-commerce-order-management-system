package com.ecommerce.product.controller;

import java.util.List;
import java.util.UUID;

import com.ecommerce.common.dto.ApiResponse;
import com.ecommerce.product.dto.ProductRequest;
import com.ecommerce.product.dto.ProductResponse;
import com.ecommerce.product.service.ProductService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
public class ProductController {
    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @PostMapping
    ApiResponse<ProductResponse> create(@RequestBody ProductRequest request) {
        return ApiResponse.success("Product created", productService.create(request));
    }

    @GetMapping
    ApiResponse<List<ProductResponse>> findAll() {
        return ApiResponse.success("Products fetched", productService.findAll());
    }

    @GetMapping("/{id}")
    ApiResponse<ProductResponse> findById(@PathVariable UUID id) {
        return ApiResponse.success("Product fetched", productService.findById(id));
    }
}
