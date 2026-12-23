package com.smartcart.service;

import com.smartcart.exception.ApiException;
import com.smartcart.model.*;
import com.smartcart.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class WishlistService {
    private final WishItemRepository wish;
    private final ProductRepository products;
    private final CurrentUser current;

    public WishlistService(WishItemRepository wish, ProductRepository products, CurrentUser current) {
        this.wish = wish; this.products = products; this.current = current;
    }

    @Transactional(readOnly = true)
    public List<Product> list() {
        return wish.findByUser(current.get()).stream().map(WishItem::getProduct).filter(Product::isActive).toList();
    }

    @Transactional
    public boolean toggle(Long productId) {
        User u = current.get();
        Product p = products.findById(productId).filter(Product::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found"));
        var existing = wish.findByUserAndProduct(u, p);
        if (existing.isPresent()) { wish.delete(existing.get()); return false; }
        WishItem w = new WishItem(); w.setUser(u); w.setProduct(p); wish.save(w);
        return true;
    }
}
