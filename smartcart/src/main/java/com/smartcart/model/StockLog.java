package com.smartcart.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity @Table(name = "stock_logs")
@Getter @Setter @NoArgsConstructor
public class StockLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long productId;
    private String productName;
    private int changeQty;
    /** Total stock of the product (all warehouses) after this change. */
    private int stockAfter;
    private String reason;
    private LocalDateTime createdAt = LocalDateTime.now();
    private Long warehouseId;
    private String warehouseName;
    private Integer warehouseQty;
    private String updatedBy;

    public StockLog(Product p, Warehouse w, int change, int warehouseQty, String reason, String by) {
        this.productId = p.getId();
        this.productName = p.getName();
        this.changeQty = change;
        this.stockAfter = p.getStock();
        this.reason = reason;
        this.warehouseId = w.getId();
        this.warehouseName = w.getName();
        this.warehouseQty = warehouseQty;
        this.updatedBy = by;
    }
}
