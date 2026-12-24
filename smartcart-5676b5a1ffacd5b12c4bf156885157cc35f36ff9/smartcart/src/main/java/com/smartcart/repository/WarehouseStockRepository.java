package com.smartcart.repository;

import com.smartcart.model.WarehouseStock;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import java.util.*;

public interface WarehouseStockRepository extends JpaRepository<WarehouseStock, Long> {
    List<WarehouseStock> findByWarehouse_Id(Long warehouseId);
    Optional<WarehouseStock> findByWarehouse_IdAndProduct_Id(Long warehouseId, Long productId);
    long countByWarehouse_IdAndQuantityGreaterThan(Long warehouseId, int qty);

    @Query("select coalesce(sum(s.quantity), 0) from WarehouseStock s where s.warehouse.id = :wid")
    Long sumQty(@Param("wid") Long warehouseId);

    @Query("select coalesce(sum(s.quantity), 0) from WarehouseStock s where s.product.id = :pid and s.warehouse.active = true")
    Long totalFor(@Param("pid") Long productId);

    @Query("select s from WarehouseStock s where s.product.id = :pid and s.quantity > 0 and s.warehouse.active = true order by s.quantity desc")
    List<WarehouseStock> available(@Param("pid") Long productId);
}
