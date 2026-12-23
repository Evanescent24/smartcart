package com.smartcart.controller;

import com.smartcart.dto.Dtos.*;
import com.smartcart.model.StockLog;
import com.smartcart.service.WarehouseService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import java.util.*;

/** Endpoints for ADMIN and SELLER (warehouse staff). Sellers are limited to their own warehouse. */
@RestController
@RequestMapping("/api/staff")
public class StaffController {
    private final WarehouseService service;
    public StaffController(WarehouseService service) { this.service = service; }

    @GetMapping("/warehouses") public List<WarehouseRes> warehouses() { return service.list(); }
    @GetMapping("/warehouse-options") public List<Map<String, Object>> options() { return service.options(); }
    @GetMapping("/warehouses/{id}/stock") public List<StockRowRes> stock(@PathVariable Long id) { return service.rows(id); }
    @GetMapping("/warehouses/{id}/logs") public List<StockLog> logs(@PathVariable Long id) { return service.logs(id); }

    @PutMapping("/warehouses/{id}/stock/{productId}")
    public StockRowRes update(@PathVariable Long id, @PathVariable Long productId, @Valid @RequestBody StockUpdateReq r) {
        return service.update(id, productId, r);
    }

    @PostMapping("/transfer")
    public Map<String, String> transfer(@Valid @RequestBody TransferReq r) {
        service.transfer(r);
        return Map.of("message", "Transfer completed");
    }
}
