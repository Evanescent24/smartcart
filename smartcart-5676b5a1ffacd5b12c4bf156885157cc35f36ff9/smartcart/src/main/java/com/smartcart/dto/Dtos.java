package com.smartcart.dto;

import com.smartcart.model.OrderStatus;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class Dtos {
    public record RegisterReq(@NotBlank String name, @NotBlank @Email String email,
                              @NotBlank @Size(min = 6, message = "Password must be at least 6 characters") String password) {}
    public record LoginReq(@NotBlank String email, @NotBlank String password) {}
    public record AuthRes(String token, String name, String email, String role, Long warehouseId) {}

    public record ProductReq(@NotBlank String name, String description, @NotBlank String category,
                             @NotNull @DecimalMin("0.0") BigDecimal price, @Min(0) int stock,
                             @Min(0) int reorderLevel, String imageUrl) {}

    public record CartAddReq(@NotNull Long productId, @Min(1) int quantity) {}
    public record QtyReq(@Min(1) int quantity) {}
    public record CheckoutReq(@NotBlank(message = "Delivery address is required") String address,
                              String paymentMethod, String couponCode) {}
    public record StatusReq(@NotNull OrderStatus status) {}

    public record CartItemRes(Long id, Long productId, String name, String category, BigDecimal price,
                              int quantity, int stock, String imageUrl) {}
    public record CartRes(List<CartItemRes> items, BigDecimal total) {}
    public record Quote(BigDecimal subtotal, BigDecimal discount, BigDecimal shipping, BigDecimal total,
                        String couponCode, String message, BigDecimal freeShippingAbove) {}

    public record OrderItemRes(Long productId, String name, BigDecimal price, int quantity) {}
    public record OrderRes(Long id, LocalDateTime createdAt, OrderStatus status, BigDecimal subtotal, BigDecimal discount,
                           BigDecimal shipping, BigDecimal total, String couponCode, String paymentMethod,
                           String address, String customer, List<OrderItemRes> items) {}

    public record ReviewReq(@NotNull Long productId, @Min(1) @Max(5) int rating, @Size(max = 500) String comment) {}
    public record ReviewRes(Long id, String userName, int rating, String comment, boolean verified, LocalDateTime createdAt) {}

    public record CouponReq(@NotBlank String code, @Min(1) @Max(90) int percent,
                            @NotNull @DecimalMin("0") BigDecimal minOrder, String description) {}
    public record CustomerRes(Long id, String name, String email, long orders, BigDecimal spent) {}

    // ---- warehouse ----
    public record WarehouseReq(@NotBlank String name, @NotBlank String code, @NotBlank String city,
                               String address, @Min(1) int capacity) {}
    public record WarehouseRes(Long id, String name, String code, String city, String address, int capacity,
                               boolean active, long units, long skus, double utilization) {}
    public record StockRowRes(Long productId, String name, String category, String imageUrl, int quantity,
                              int reorderLevel, int totalStock) {}
    /** mode: SET (absolute quantity) or ADD (delta, may be negative). */
    public record StockUpdateReq(@NotBlank String mode, int quantity, String reason) {}
    public record TransferReq(@NotNull Long fromWarehouseId, @NotNull Long toWarehouseId,
                              @NotNull Long productId, @Min(1) int quantity) {}
    public record SellerReq(@NotBlank String name, @NotBlank @Email String email,
                            @NotBlank @Size(min = 6, message = "Password must be at least 6 characters") String password,
                            @NotNull Long warehouseId) {}
    public record SellerRes(Long id, String name, String email, Long warehouseId, String warehouseName) {}
}
