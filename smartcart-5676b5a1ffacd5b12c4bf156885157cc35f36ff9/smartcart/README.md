# SmartCart – Smart E-Commerce & Warehouse Inventory Management System

Java 17 · Spring Boot 3 · Spring Security (JWT) · JPA/Hibernate · MySQL · HTML/CSS/JS

## Run
```
mysql -u root -p -e "DROP DATABASE IF EXISTS smartcart; CREATE DATABASE smartcart;"
# set spring.datasource.password in src/main/resources/application.properties
mvn spring-boot:run
```
Open http://localhost:8080  (staff portal: http://localhost:8080/#/staff)

| Role | Login | Access |
|------|-------|--------|
| Admin | admin@smartcart.com / Admin@123 | everything, all warehouses |
| Seller (Hyderabad) | seller@smartcart.com / Seller@123 | only HYD-01 stock |
| Seller (Warangal) | seller2@smartcart.com / Seller@123 | only WGL-01 stock |
| Customer | customer@smartcart.com / Customer@123 | shop |

## Warehouse module (backend of the storefront stock)
- Stock lives per warehouse (`warehouse_stock`). `Product.stock` = sum of ACTIVE warehouses, so every change shows up in the shop.
- Seller/Admin: set / add / remove quantity, transfer between warehouses, capacity check, full movement log (who, when, why).
- Orders deduct from warehouses (largest stock first) and cancellations return units to the same warehouses.
- Storefront polls `/api/products/live-stock` every 8 s, so seller updates appear without a reload.
- Admin: create/edit/disable warehouses, create seller accounts, upload product photos (stored in ./uploads).

## Images
No icons/emoji: product, category and hero images are photos. Seed data uses keyword photos (loremflickr.com);
for exact photos, upload your own per product in Admin > Products > Edit.

## REST API (summary)
Public: GET /api/products[?q,category,sort,min,max,inStock], /live-stock, /trending, /{id}, /{id}/reviews
Customer: /api/cart, /api/orders, /api/wishlist, /api/reviews, /api/coupons
Staff (ADMIN+SELLER): GET /api/staff/warehouses, /warehouse-options, /warehouses/{id}/stock, /warehouses/{id}/logs;
  PUT /api/staff/warehouses/{id}/stock/{productId} {mode: SET|ADD, quantity, reason}; POST /api/staff/transfer
Admin: /api/admin/** (dashboard, products, product image upload, warehouses, sellers, orders, customers, coupons)
