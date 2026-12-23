package com.smartcart.controller;

import com.smartcart.dto.Dtos.*;
import com.smartcart.model.*;
import com.smartcart.repository.CouponRepository;
import com.smartcart.service.*;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api")
public class ShopExtrasController {
    private final WishlistService wishlist;
    private final ReviewService reviews;
    private final CouponRepository coupons;

    public ShopExtrasController(WishlistService wishlist, ReviewService reviews, CouponRepository coupons) {
        this.wishlist = wishlist; this.reviews = reviews; this.coupons = coupons;
    }

    @GetMapping("/wishlist") public List<Product> wishlist() { return wishlist.list(); }
    @PostMapping("/wishlist/{productId}") public Map<String, Boolean> toggle(@PathVariable Long productId) {
        return Map.of("wished", wishlist.toggle(productId));
    }
    @PostMapping("/reviews") public ReviewRes review(@Valid @RequestBody ReviewReq r) { return reviews.add(r); }
    @GetMapping("/coupons") public List<Coupon> activeCoupons() { return coupons.findByActiveTrue(); }
}
