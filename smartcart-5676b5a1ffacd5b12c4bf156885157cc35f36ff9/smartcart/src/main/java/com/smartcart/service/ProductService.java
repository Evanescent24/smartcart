package com.smartcart.service;

import com.smartcart.dto.Dtos.*;
import com.smartcart.exception.ApiException;
import com.smartcart.model.*;
import com.smartcart.repository.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
public class ProductService {
    private final ProductRepository products;
    private final StockLogRepository logs;
    private final OrderItemRepository orderItems;
    private final WarehouseService warehouses;

    public ProductService(ProductRepository products, StockLogRepository logs, OrderItemRepository orderItems,
                          WarehouseService warehouses) {
        this.products = products; this.logs = logs; this.orderItems = orderItems; this.warehouses = warehouses;
    }

    public List<Product> search(String q, String category, String sort, java.math.BigDecimal min,
                                java.math.BigDecimal max, boolean inStock) {
        List<Product> list = new ArrayList<>(products.search(q == null ? "" : q.trim(), category == null ? "" : category));
        list.removeIf(p -> (min != null && p.getPrice().compareTo(min) < 0)
                || (max != null && p.getPrice().compareTo(max) > 0)
                || (inStock && p.getStock() <= 0));
        switch (sort == null ? "newest" : sort) {
            case "price_asc" -> list.sort(Comparator.comparing(Product::getPrice));
            case "price_desc" -> list.sort(Comparator.comparing(Product::getPrice).reversed());
            case "rating" -> list.sort(Comparator.comparingDouble(Product::getAvgRating)
                    .thenComparingInt(Product::getReviewCount).reversed());
            default -> { }
        }
        return list;
    }

    public Product get(Long id) {
        return products.findById(id).filter(Product::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found"));
    }

    public List<Product> recommendations(Long id) {
        Product p = get(id);
        return products.findTop4ByCategoryAndIdNotAndActiveTrueAndStockGreaterThan(p.getCategory(), id, 0);
    }

    /** Best sellers (by units sold); falls back to newest products when there are no sales yet. */
    @Cacheable("trending")
    public List<Product> trending() {
        List<Long> ids = orderItems.trendingProductIds(OrderStatus.CANCELLED, PageRequest.of(0, 4));
        List<Product> result = new ArrayList<>();
        for (Long id : ids) products.findById(id).filter(Product::isActive).ifPresent(result::add);
        if (result.isEmpty()) return products.findTop8ByActiveTrueOrderByIdDesc().stream().limit(4).toList();
        return result;
    }

    @Cacheable("categories")
    public List<String> categories() { return products.categories(); }
    public List<Product> all() { return products.findAllByOrderByIdDesc(); }
    public List<Product> lowStock() { return products.lowStock(); }

    @Transactional
    @CacheEvict(value = {"categories", "trending"}, allEntries = true)
    public Product create(ProductReq r) {
        Product p = new Product();
        apply(p, r);
        p.setStock(0);
        p = products.save(p);
        warehouses.receiveInitial(p.getId(), r.stock());
        return products.findById(p.getId()).orElse(p);
    }

    /** Stock is NOT edited here – it is managed per warehouse. */
    @Transactional
    @CacheEvict(value = {"categories", "trending"}, allEntries = true)
    public Product update(Long id, ProductReq r) {
        Product p = products.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found"));
        apply(p, r);
        return products.save(p);
    }

    @Transactional
    @CacheEvict(value = {"categories", "trending"}, allEntries = true)
    public void delete(Long id) {
        Product p = products.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found"));
        p.setActive(false);
        products.save(p);
    }

    @Transactional
    public Product setImage(Long id, String url) {
        Product p = products.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found"));
        p.setImageUrl(url);
        return products.save(p);
    }

    public List<StockLog> stockLogs() { return logs.findTop50ByOrderByCreatedAtDesc(); }

    private void apply(Product p, ProductReq r) {
        p.setName(r.name().trim());
        p.setDescription(r.description());
        p.setCategory(r.category().trim());
        p.setPrice(r.price());
        p.setReorderLevel(r.reorderLevel());
        p.setImageUrl(r.imageUrl() == null || r.imageUrl().isBlank() ? null : r.imageUrl().trim());
        p.setActive(true);
    }
}
