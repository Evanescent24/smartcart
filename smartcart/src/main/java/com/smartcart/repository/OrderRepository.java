package com.smartcart.repository;

import com.smartcart.model.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.util.List;

public interface OrderRepository extends JpaRepository<Order, Long> {
    List<Order> findByUserOrderByCreatedAtDesc(User user);
    List<Order> findAllByOrderByCreatedAtDesc();
    long countByStatus(OrderStatus status);
    List<Order> findByCreatedAtAfter(java.time.LocalDateTime t);

    @Query("select coalesce(sum(o.total), 0) from Order o where o.status <> :s")
    BigDecimal revenueExcluding(@Param("s") OrderStatus s);
}
