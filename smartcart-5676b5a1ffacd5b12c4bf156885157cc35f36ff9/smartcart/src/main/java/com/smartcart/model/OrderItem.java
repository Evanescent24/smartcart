package com.smartcart.model;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;

@Entity @Table(name = "order_items")
@Getter @Setter @NoArgsConstructor
public class OrderItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    private Order order;
    @ManyToOne(fetch = FetchType.LAZY)
    private Product product;
    private String productName;
    @Column(precision = 12, scale = 2)
    private BigDecimal price;
    private int quantity;
    /** Which warehouses fulfilled this line, e.g. "1:3,2:2" (warehouseId:qty). */
    private String allocation;
}
