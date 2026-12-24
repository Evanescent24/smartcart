package com.smartcart.config;

import com.smartcart.model.*;
import com.smartcart.repository.*;
import com.smartcart.service.ReviewService;
import com.smartcart.service.WarehouseService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import java.math.BigDecimal;

@Component
public class DataSeeder implements CommandLineRunner {
    private final UserRepository users;
    private final ProductRepository products;
    private final CouponRepository coupons;
    private final ReviewRepository reviews;
    private final ReviewService reviewService;
    private final WarehouseRepository warehouseRepo;
    private final WarehouseService warehouseService;
    private final PasswordEncoder encoder;
    private int seq = 0;
    private Warehouse hyd, wgl;

    public DataSeeder(UserRepository users, ProductRepository products, CouponRepository coupons, ReviewRepository reviews,
                      ReviewService reviewService, WarehouseRepository warehouseRepo, WarehouseService warehouseService,
                      PasswordEncoder encoder) {
        this.users = users; this.products = products; this.coupons = coupons; this.reviews = reviews;
        this.reviewService = reviewService; this.warehouseRepo = warehouseRepo; this.warehouseService = warehouseService;
        this.encoder = encoder;
    }

    @Override
    public void run(String... args) {
        if (warehouseRepo.count() == 0) {
            hyd = warehouse("Hyderabad Central Warehouse", "HYD-01", "Hyderabad", "Plot 14, Medchal Industrial Area, Hyderabad", 5000);
            wgl = warehouse("Warangal Warehouse", "WGL-01", "Warangal", "Survey 82, Hanamkonda Logistics Park, Warangal", 2500);
        } else {
            var all = warehouseRepo.findAll();
            hyd = all.get(0);
            wgl = all.size() > 1 ? all.get(1) : all.get(0);
        }
        if (users.count() == 0) {
            user("Admin", "admin@smartcart.com", "Admin@123", Role.ADMIN, null);
            user("Demo Customer", "customer@smartcart.com", "Customer@123", Role.CUSTOMER, null);
            user("Ravi (Hyderabad Seller)", "seller@smartcart.com", "Seller@123", Role.SELLER, hyd.getId());
            user("Meena (Warangal Seller)", "seller2@smartcart.com", "Seller@123", Role.SELLER, wgl.getId());
        }
        if (coupons.count() == 0) {
            coupon("WELCOME10", 10, "0", "10% off your order");
            coupon("SMART20", 20, "2000", "20% off on orders above ₹2000");
        }
        if (products.count() == 0) {
            p("Wireless Headphones", "Electronics", "2499", 25, 5, "Bluetooth 5.3, 30-hour battery, deep bass.", "headphones");
            p("Smart Watch Series 5", "Electronics", "3999", 4, 5, "Heart-rate, SpO2 and sleep tracking, AMOLED display.", "smartwatch");
            p("Power Bank 20000mAh", "Electronics", "1599", 40, 8, "Fast charging, dual USB-C ports.", "powerbank");
            p("Cotton Casual T-Shirt", "Fashion", "499", 100, 15, "100% breathable cotton, regular fit.", "tshirt");
            p("Denim Jacket", "Fashion", "1899", 12, 5, "Classic blue washed denim jacket.", "denim,jacket");
            p("Running Shoes", "Sports", "2199", 30, 6, "Lightweight mesh upper with cushioned sole.", "running,shoes");
            p("Yoga Mat", "Sports", "699", 3, 5, "6mm anti-slip eco-friendly mat.", "yoga,mat");
            p("Ceramic Coffee Mug Set", "Home", "799", 50, 10, "Set of 4 microwave-safe ceramic mugs.", "coffee,mug");
            p("LED Desk Lamp", "Home", "1199", 18, 5, "Touch dimmer, 3 colour modes, USB charging port.", "desk,lamp");
            p("Java: The Complete Reference", "Books", "899", 20, 5, "Comprehensive guide to Java programming.", "programming,book");
            p("Clean Code", "Books", "649", 2, 5, "A handbook of agile software craftsmanship.", "book,code");
            p("Organic Almonds 500g", "Grocery", "449", 60, 10, "Premium California almonds, no preservatives.", "almonds");
            p("Spider-Man Strawberry Gift Box", "Grocery", "599", 15, 5, "Limited-edition chocolate-dipped strawberries decorated with Spider-Man web art and marshmallows.", "strawberry,gift");
        }
    }

    private Warehouse warehouse(String name, String code, String city, String address, int capacity) {
        Warehouse w = new Warehouse();
        w.setName(name); w.setCode(code); w.setCity(city); w.setAddress(address); w.setCapacity(capacity);
        return warehouseRepo.save(w);
    }

    private void user(String name, String email, String pass, Role role, Long warehouseId) {
        User u = new User();
        u.setName(name); u.setEmail(email); u.setPassword(encoder.encode(pass)); u.setRole(role); u.setWarehouseId(warehouseId);
        users.save(u);
    }

    private void coupon(String code, int pct, String min, String desc) {
        Coupon c = new Coupon();
        c.setCode(code); c.setPercent(pct); c.setMinOrder(new BigDecimal(min)); c.setDescription(desc);
        coupons.save(c);
    }

    private static final String[] NAMES = {"Ananya", "Rahul", "Priya", "Karthik", "Sneha", "Arjun"};
    private static final String[] TEXT = {"Great quality, totally worth it!", "Good value for money.", "Exactly as described, fast delivery.",
            "Loved it, would buy again.", "Decent product, packaging could be better."};
    private static final int[] RATES = {5, 4, 5, 4, 3, 5, 4};

    private void p(String name, String cat, String price, int stock, int reorder, String desc, String imageKeywords) {
        Product p = new Product();
        p.setName(name); p.setCategory(cat); p.setPrice(new BigDecimal(price));
        p.setStock(0); p.setReorderLevel(reorder); p.setDescription(desc);
        p.setImageUrl("https://loremflickr.com/640/480/" + imageKeywords + "?lock=" + (100 + seq));
        Long pid = products.save(p).getId();

        // split stock across the two warehouses (~2/3 Hyderabad, ~1/3 Warangal)
        int inHyd = (stock * 2 + 2) / 3, inWgl = stock - inHyd;
        if (inHyd > 0) warehouseService.addStock(hyd, pid, inHyd, "Initial stock", "System");
        if (inWgl > 0) warehouseService.addStock(wgl, pid, inWgl, "Initial stock", "System");

        Product fresh = products.findById(pid).orElseThrow();
        for (int i = 0; i < 3; i++) {
            Review r = new Review();
            r.setProductId(pid);
            r.setUserId(-1L - seq);
            r.setUserName(NAMES[(seq + i) % NAMES.length]);
            r.setRating(RATES[(seq + i) % RATES.length]);
            r.setComment(TEXT[(seq + i) % TEXT.length]);
            r.setVerified(i != 2);
            reviews.save(r);
        }
        seq++;
        reviewService.recompute(fresh);
    }
}
