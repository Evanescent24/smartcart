package com.smartcart.repository;

import com.smartcart.model.*;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {
    @Query("select oi.productName, sum(oi.quantity) from OrderItem oi " +
           "where oi.order.status <> :s group by oi.productName order by sum(oi.quantity) desc")
    List<Object[]> topSelling(@Param("s") OrderStatus s, Pageable p);

    @Query("select oi.product.id from OrderItem oi " +
           "where oi.product is not null and oi.order.status <> :s " +
           "group by oi.product.id order by sum(oi.quantity) desc")
    List<Long> trendingProductIds(@Param("s") OrderStatus s, Pageable p);

    boolean existsByOrder_User_IdAndProduct_IdAndOrder_StatusNot(Long userId, Long productId, OrderStatus status);
}
