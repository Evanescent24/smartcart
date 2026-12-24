package com.smartcart.controller;

import com.smartcart.dto.Dtos.*;
import com.smartcart.exception.ApiException;
import com.smartcart.model.*;
import com.smartcart.repository.*;
import com.smartcart.service.*;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@RestController
@RequestMapping("/api/admin")
public class AdminController {
    private final ProductService products;
    private final OrderService orders;
    private final OrderRepository orderRepo;
    private final OrderItemRepository itemRepo;
    private final UserRepository userRepo;
    private final ProductRepository productRepo;
    private final CouponRepository couponRepo;

    public AdminController(ProductService products, OrderService orders, OrderRepository orderRepo,
                           OrderItemRepository itemRepo, UserRepository userRepo, ProductRepository productRepo,
                           CouponRepository couponRepo) {
        this.products = products; this.orders = orders; this.orderRepo = orderRepo;
        this.itemRepo = itemRepo; this.userRepo = userRepo; this.productRepo = productRepo; this.couponRepo = couponRepo;
    }

    @GetMapping("/dashboard")
    public Map<String, Object> dashboard() {
        Map<String, Object> m = new LinkedHashMap<>();
        BigDecimal revenue = orderRepo.revenueExcluding(OrderStatus.CANCELLED);
        long totalOrders = orderRepo.count();
        long cancelled = orderRepo.countByStatus(OrderStatus.CANCELLED);
        long valid = totalOrders - cancelled;
        m.put("revenue", revenue);
        m.put("totalOrders", totalOrders);
        m.put("avgOrderValue", valid == 0 ? BigDecimal.ZERO : revenue.divide(BigDecimal.valueOf(valid), 2, java.math.RoundingMode.HALF_UP));
        m.put("totalProducts", productRepo.countByActiveTrue());
        m.put("totalUnits", productRepo.findAll().stream().filter(Product::isActive).mapToLong(Product::getStock).sum());
        m.put("totalCustomers", userRepo.countByRole(Role.CUSTOMER));
        m.put("lowStockCount", productRepo.lowStock().size());
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (OrderStatus s : OrderStatus.values()) byStatus.put(s.name(), orderRepo.countByStatus(s));
        m.put("ordersByStatus", byStatus);
        List<Map<String, Object>> top = new ArrayList<>();
        for (Object[] row : itemRepo.topSelling(OrderStatus.CANCELLED, PageRequest.of(0, 5)))
            top.add(Map.of("name", row[0], "sold", row[1]));
        m.put("topProducts", top);

        LocalDate today = LocalDate.now();
        Map<LocalDate, BigDecimal> perDay = new LinkedHashMap<>();
        for (int i = 6; i >= 0; i--) perDay.put(today.minusDays(i), BigDecimal.ZERO);
        for (Order o : orderRepo.findByCreatedAtAfter(LocalDateTime.now().minusDays(7).toLocalDate().atStartOfDay())) {
            if (o.getStatus() == OrderStatus.CANCELLED) continue;
            perDay.computeIfPresent(o.getCreatedAt().toLocalDate(), (d, v) -> v.add(o.getTotal()));
        }
        List<Map<String, Object>> days = new ArrayList<>();
        perDay.forEach((d, v) -> days.add(Map.of("date", d.toString(), "revenue", v)));
        m.put("revenueByDay", days);
        return m;
    }

    @GetMapping("/products") public List<Product> allProducts() { return products.all(); }
    @PostMapping("/products") public Product create(@Valid @RequestBody ProductReq r) { return products.create(r); }
    @PutMapping("/products/{id}") public Product update(@PathVariable Long id, @Valid @RequestBody ProductReq r) { return products.update(id, r); }
    @DeleteMapping("/products/{id}") public Map<String, String> delete(@PathVariable Long id) { products.delete(id); return Map.of("message", "Deleted"); }

    @GetMapping("/low-stock") public List<Product> lowStock() { return products.lowStock(); }
    @GetMapping("/stock-logs") public List<StockLog> logs() { return products.stockLogs(); }

    @GetMapping("/orders") public List<OrderRes> allOrders() { return orders.allOrders(); }
    @PutMapping("/orders/{id}/status") public OrderRes status(@PathVariable Long id, @Valid @RequestBody StatusReq r) { return orders.updateStatus(id, r.status()); }

    @GetMapping("/customers")
    public List<CustomerRes> customers() {
        List<CustomerRes> out = new ArrayList<>();
        for (User u : userRepo.findAll()) {
            if (u.getRole() != Role.CUSTOMER) continue;
            List<Order> os = orderRepo.findByUserOrderByCreatedAtDesc(u).stream()
                    .filter(o -> o.getStatus() != OrderStatus.CANCELLED).toList();
            BigDecimal spent = os.stream().map(Order::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
            out.add(new CustomerRes(u.getId(), u.getName(), u.getEmail(), os.size(), spent));
        }
        out.sort(Comparator.comparing(CustomerRes::spent).reversed());
        return out;
    }

    @GetMapping("/coupons") public List<Coupon> coupons() { return couponRepo.findAll(); }
    @PostMapping("/coupons")
    public Coupon addCoupon(@Valid @RequestBody CouponReq r) {
        String code = r.code().trim().toUpperCase();
        if (couponRepo.findByCodeIgnoreCase(code).isPresent()) throw new ApiException(HttpStatus.CONFLICT, "Coupon code already exists");
        Coupon c = new Coupon();
        c.setCode(code); c.setPercent(r.percent()); c.setMinOrder(r.minOrder()); c.setDescription(r.description());
        return couponRepo.save(c);
    }
    @PutMapping("/coupons/{id}/toggle")
    public Coupon toggleCoupon(@PathVariable Long id) {
        Coupon c = couponRepo.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Coupon not found"));
        c.setActive(!c.isActive());
        return couponRepo.save(c);
    }
}
