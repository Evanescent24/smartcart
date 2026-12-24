package com.smartcart.model;

import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;

@Entity @Table(name = "coupons")
@Getter @Setter @NoArgsConstructor
public class Coupon {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, unique = true)
    private String code;
    private int percent;
    @Column(precision = 12, scale = 2)
    private BigDecimal minOrder = BigDecimal.ZERO;
    private String description;
    private boolean active = true;
}
