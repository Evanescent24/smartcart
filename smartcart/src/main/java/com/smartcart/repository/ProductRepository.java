package com.smartcart.repository;

import com.smartcart.model.Product;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface ProductRepository extends JpaRepository<Product, Long> {
    @Query("select p from Product p where p.active = true " +
           "and lower(p.name) like lower(concat('%', :q, '%')) " +
           "and (:c = '' or p.category = :c) order by p.id desc")
    List<Product> search(@Param("q") String q, @Param("c") String category);

    @Query("select distinct p.category from Product p where p.active = true order by p.category")
    List<String> categories();

    @Query("select p from Product p where p.active = true and p.stock <= p.reorderLevel order by p.stock asc")
    List<Product> lowStock();

    long countByActiveTrue();

    List<Product> findTop4ByCategoryAndIdNotAndActiveTrueAndStockGreaterThan(String category, Long id, int stock);
    List<Product> findAllByOrderByIdDesc();
    List<Product> findTop8ByActiveTrueOrderByIdDesc();
}
