package com.smartcart.model;

import jakarta.persistence.*;
import lombok.*;

@Entity @Table(name = "warehouses")
@Getter @Setter @NoArgsConstructor
public class Warehouse {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private String name;
    @Column(nullable = false, unique = true)
    private String code;
    private String city;
    private String address;
    private int capacity = 1000;
    private boolean active = true;
}
