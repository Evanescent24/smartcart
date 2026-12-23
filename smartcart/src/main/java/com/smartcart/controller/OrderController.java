package com.smartcart.controller;

import com.smartcart.dto.Dtos.*;
import com.smartcart.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService service;
    public OrderController(OrderService service) { this.service = service; }

    @PostMapping("/checkout") public OrderRes checkout(@Valid @RequestBody CheckoutReq r) { return service.checkout(r); }
    @GetMapping public List<OrderRes> mine() { return service.myOrders(); }
    @PutMapping("/{id}/cancel") public OrderRes cancel(@PathVariable Long id) { return service.cancel(id); }
}
