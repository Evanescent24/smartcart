package com.smartcart.repository;

import com.smartcart.model.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.*;

public interface WishItemRepository extends JpaRepository<WishItem, Long> {
    List<WishItem> findByUser(User user);
    Optional<WishItem> findByUserAndProduct(User user, Product product);
}
