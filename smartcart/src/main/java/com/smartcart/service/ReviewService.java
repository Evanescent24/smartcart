package com.smartcart.service;

import com.smartcart.dto.Dtos.*;
import com.smartcart.exception.ApiException;
import com.smartcart.model.*;
import com.smartcart.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
public class ReviewService {
    private final ReviewRepository reviews;
    private final ProductRepository products;
    private final OrderItemRepository orderItems;
    private final CurrentUser current;

    public ReviewService(ReviewRepository reviews, ProductRepository products, OrderItemRepository orderItems, CurrentUser current) {
        this.reviews = reviews; this.products = products; this.orderItems = orderItems; this.current = current;
    }

    public List<ReviewRes> forProduct(Long productId) {
        return reviews.findByProductIdOrderByCreatedAtDesc(productId).stream().map(this::toRes).toList();
    }

    @Transactional
    public ReviewRes add(ReviewReq r) {
        User u = current.get();
        Product p = products.findById(r.productId()).filter(Product::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found"));
        Review rv = reviews.findByProductIdAndUserId(p.getId(), u.getId()).orElseGet(Review::new);
        rv.setProductId(p.getId());
        rv.setUserId(u.getId());
        rv.setUserName(u.getName());
        rv.setRating(r.rating());
        rv.setComment(r.comment() == null ? "" : r.comment().trim());
        rv.setVerified(orderItems.existsByOrder_User_IdAndProduct_IdAndOrder_StatusNot(u.getId(), p.getId(), OrderStatus.CANCELLED));
        rv.setCreatedAt(java.time.LocalDateTime.now());
        rv = reviews.save(rv);
        recompute(p);
        return toRes(rv);
    }

    public void recompute(Product p) {
        List<Review> list = reviews.findByProductIdOrderByCreatedAtDesc(p.getId());
        double avg = list.stream().mapToInt(Review::getRating).average().orElse(0);
        p.setAvgRating(Math.round(avg * 10.0) / 10.0);
        p.setReviewCount(list.size());
        products.save(p);
    }

    private ReviewRes toRes(Review r) {
        return new ReviewRes(r.getId(), r.getUserName(), r.getRating(), r.getComment(), r.isVerified(), r.getCreatedAt());
    }
}
