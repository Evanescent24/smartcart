package com.smartcart.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity @Table(name = "reviews")
@Getter @Setter @NoArgsConstructor
public class Review {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long productId;
    private Long userId;
    private String userName;
    private int rating;
    @Column(length = 500)
    private String comment;
    private boolean verified;
    private LocalDateTime createdAt = LocalDateTime.now();
}
