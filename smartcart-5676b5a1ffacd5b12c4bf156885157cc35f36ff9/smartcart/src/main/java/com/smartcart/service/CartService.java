package com.smartcart.service;

import com.smartcart.dto.Dtos.*;
import com.smartcart.exception.ApiException;
import com.smartcart.model.*;
import com.smartcart.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.List;

@Service
public class CartService {
    private final CartItemRepository cart;
    private final ProductRepository products;
    private final CurrentUser current;

    public CartService(CartItemRepository cart, ProductRepository products, CurrentUser current) {
        this.cart = cart; this.products = products; this.current = current;
    }

    @Transactional(readOnly = true)
    public CartRes view() {
        List<CartItemRes> items = cart.findByUser(current.get()).stream().map(this::toRes).toList();
        BigDecimal total = items.stream().map(i -> i.price().multiply(BigDecimal.valueOf(i.quantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new CartRes(items, total);
    }

    @Transactional
    public CartRes add(CartAddReq r) {
        User u = current.get();
        Product p = products.findById(r.productId()).filter(Product::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found"));
        CartItem item = cart.findByUserAndProduct(u, p).orElseGet(() -> {
            CartItem c = new CartItem(); c.setUser(u); c.setProduct(p); c.setQuantity(0); return c;
        });
        int qty = item.getQuantity() + r.quantity();
        if (qty > p.getStock()) throw new ApiException(HttpStatus.BAD_REQUEST, "Only " + p.getStock() + " in stock");
        item.setQuantity(qty);
        cart.save(item);
        return view();
    }

    @Transactional
    public CartRes setQty(Long itemId, int qty) {
        CartItem item = owned(itemId);
        if (qty > item.getProduct().getStock())
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only " + item.getProduct().getStock() + " in stock");
        item.setQuantity(qty);
        cart.save(item);
        return view();
    }

    @Transactional
    public CartRes remove(Long itemId) {
        cart.delete(owned(itemId));
        return view();
    }

    private CartItem owned(Long itemId) {
        CartItem item = cart.findById(itemId).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Cart item not found"));
        if (!item.getUser().getId().equals(current.get().getId()))
            throw new ApiException(HttpStatus.FORBIDDEN, "Not your cart");
        return item;
    }

    private CartItemRes toRes(CartItem c) {
        Product p = c.getProduct();
        return new CartItemRes(c.getId(), p.getId(), p.getName(), p.getCategory(), p.getPrice(),
                c.getQuantity(), p.getStock(), p.getImageUrl());
    }
}
