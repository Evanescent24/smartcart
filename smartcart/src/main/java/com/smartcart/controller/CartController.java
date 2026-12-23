package com.smartcart.controller;

import com.smartcart.dto.Dtos.*;
import com.smartcart.service.*;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cart")
public class CartController {
    private final CartService service;
    private final PricingService pricing;
    public CartController(CartService service, PricingService pricing) { this.service = service; this.pricing = pricing; }

    @GetMapping public CartRes view() { return service.view(); }
    @GetMapping("/quote") public Quote quote(@RequestParam(defaultValue = "") String coupon) {
        return pricing.quote(service.view().total(), coupon);
    }
    @PostMapping public CartRes add(@Valid @RequestBody CartAddReq r) { return service.add(r); }
    @PutMapping("/{id}") public CartRes qty(@PathVariable Long id, @Valid @RequestBody QtyReq r) { return service.setQty(id, r.quantity()); }
    @DeleteMapping("/{id}") public CartRes remove(@PathVariable Long id) { return service.remove(id); }
}
