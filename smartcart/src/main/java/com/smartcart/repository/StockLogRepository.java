package com.smartcart.repository;

import com.smartcart.model.StockLog;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface StockLogRepository extends JpaRepository<StockLog, Long> {
    List<StockLog> findTop50ByOrderByCreatedAtDesc();
    List<StockLog> findTop50ByWarehouseIdOrderByCreatedAtDesc(Long warehouseId);
}
