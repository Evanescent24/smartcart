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
public class OrderService {
    private final OrderRepository orders;
    private final CartItemRepository cart;
    private final CurrentUser current;
    private final PricingService pricing;
    private final WarehouseService warehouses;

    public OrderService(OrderRepository orders, CartItemRepository cart, CurrentUser current,
                        PricingService pricing, WarehouseService warehouses) {
        this.orders = orders; this.cart = cart; this.current = current; this.pricing = pricing; this.warehouses = warehouses;
    }

    @Transactional
    public OrderRes checkout(CheckoutReq r) {
        User u = current.get();
        List<CartItem> items = cart.findByUser(u);
        if (items.isEmpty()) throw new ApiException(HttpStatus.BAD_REQUEST, "Your cart is empty");

        Order order = new Order();
        order.setUser(u);
        order.setAddress(r.address().trim());
        BigDecimal total = BigDecimal.ZERO;

        for (CartItem ci : items) {
            Product p = ci.getProduct();
            if (!p.isActive() || p.getStock() < ci.getQuantity())
                throw new ApiException(HttpStatus.BAD_REQUEST, "Not enough stock for " + p.getName());
            String allocation = warehouses.allocate(p, ci.getQuantity(), "Sold (customer order)");

            OrderItem oi = new OrderItem();
            oi.setOrder(order); oi.setProduct(p); oi.setProductName(p.getName());
            oi.setPrice(p.getPrice()); oi.setQuantity(ci.getQuantity()); oi.setAllocation(allocation);
            order.getItems().add(oi);
            total = total.add(p.getPrice().multiply(BigDecimal.valueOf(ci.getQuantity())));
        }
        Quote q = pricing.quote(total, r.couponCode());
        order.setSubtotal(q.subtotal());
        order.setDiscount(q.discount());
        order.setShipping(q.shipping());
        order.setTotal(q.total());
        order.setCouponCode(q.couponCode());
        String pm = r.paymentMethod() == null ? "COD" : r.paymentMethod().toUpperCase();
        order.setPaymentMethod(List.of("COD", "UPI", "CARD").contains(pm) ? pm : "COD");
        order = orders.save(order);
        cart.deleteByUser(u);
        return toRes(order);
    }

    @Transactional(readOnly = true)
    public List<OrderRes> myOrders() {
        return orders.findByUserOrderByCreatedAtDesc(current.get()).stream().map(this::toRes).toList();
    }

    @Transactional(readOnly = true)
    public List<OrderRes> allOrders() {
        return orders.findAllByOrderByCreatedAtDesc().stream().map(this::toRes).toList();
    }

    @Transactional
    public OrderRes cancel(Long id) {
        Order o = orders.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));
        if (!o.getUser().getId().equals(current.get().getId()))
            throw new ApiException(HttpStatus.FORBIDDEN, "Not your order");
        if (o.getStatus() != OrderStatus.PENDING && o.getStatus() != OrderStatus.CONFIRMED)
            throw new ApiException(HttpStatus.BAD_REQUEST, "Order can no longer be cancelled");
        restock(o);
        o.setStatus(OrderStatus.CANCELLED);
        return toRes(orders.save(o));
    }

    @Transactional
    public OrderRes updateStatus(Long id, OrderStatus status) {
        Order o = orders.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));
        if (o.getStatus() == OrderStatus.CANCELLED || o.getStatus() == OrderStatus.DELIVERED)
            throw new ApiException(HttpStatus.BAD_REQUEST, "Order is already " + o.getStatus());
        if (status == OrderStatus.CANCELLED) restock(o);
        o.setStatus(status);
        return toRes(orders.save(o));
    }

    private void restock(Order o) {
        for (OrderItem oi : o.getItems()) warehouses.restore(oi, "Order #" + o.getId() + " cancelled");
    }

    private OrderRes toRes(Order o) {
        BigDecimal sub = o.getSubtotal() != null ? o.getSubtotal() : o.getTotal();
        return new OrderRes(o.getId(), o.getCreatedAt(), o.getStatus(), sub,
                o.getDiscount() != null ? o.getDiscount() : BigDecimal.ZERO,
                o.getShipping() != null ? o.getShipping() : BigDecimal.ZERO,
                o.getTotal(), o.getCouponCode(), o.getPaymentMethod() != null ? o.getPaymentMethod() : "COD",
                o.getAddress(), o.getUser().getName(),
                o.getItems().stream().map(i -> new OrderItemRes(i.getProduct() != null ? i.getProduct().getId() : null, i.getProductName(), i.getPrice(), i.getQuantity())).toList());
    }
}
