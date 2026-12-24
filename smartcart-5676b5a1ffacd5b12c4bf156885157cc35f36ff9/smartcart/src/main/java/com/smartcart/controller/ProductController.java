package com.smartcart.controller;

import com.smartcart.dto.Dtos.ReviewRes;
import com.smartcart.model.Product;
import com.smartcart.service.*;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/products")
public class ProductController {
    private final ProductService service;
    private final ReviewService reviews;
    private final QrCodeService qrCode;

    public ProductController(ProductService service, ReviewService reviews, QrCodeService qrCode) {
        this.service = service;
        this.reviews = reviews;
        this.qrCode = qrCode;
    }

    @GetMapping
    public List<Product> list(@RequestParam(defaultValue = "") String q,
                              @RequestParam(defaultValue = "") String category,
                              @RequestParam(defaultValue = "newest") String sort,
                              @RequestParam(required = false) BigDecimal min,
                              @RequestParam(required = false) BigDecimal max,
                              @RequestParam(defaultValue = "false") boolean inStock) {
        return service.search(q, category, sort, min, max, inStock);
    }
    /** Lightweight stock levels, polled by the storefront so warehouse updates appear live. */
    @GetMapping("/live-stock")
    public List<Map<String, Object>> liveStock() {
        return service.all().stream().filter(Product::isActive)
                .map(p -> Map.<String, Object>of("id", p.getId(), "stock", p.getStock(), "reorderLevel", p.getReorderLevel())).toList();
    }
    @GetMapping("/categories") public List<String> categories() { return service.categories(); }
    @GetMapping("/trending") public List<Product> trending() { return service.trending(); }
    @GetMapping("/{id}") public Product get(@PathVariable Long id) { return service.get(id); }
    @GetMapping("/{id}/recommendations") public List<Product> recs(@PathVariable Long id) { return service.recommendations(id); }
    @GetMapping("/{id}/reviews") public List<ReviewRes> reviews(@PathVariable Long id) { return reviews.forProduct(id); }

    @GetMapping(value = "/{id}/qr", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> qr(@PathVariable Long id) {
        Product p = service.get(id);
        String payload = "SmartCart | " + p.getName() + " (" + p.getCategory() + ") | INR " + p.getPrice() + " | Product #" + p.getId();
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .body(qrCode.generatePng(payload, 240));
    }
}
