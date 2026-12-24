package com.smartcart.controller;

import com.smartcart.dto.Dtos.*;
import com.smartcart.service.InvoicePdfService;
import com.smartcart.service.OrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService service;
    private final InvoicePdfService invoicePdf;

    public OrderController(OrderService service, InvoicePdfService invoicePdf) {
        this.service = service;
        this.invoicePdf = invoicePdf;
    }

    @PostMapping("/checkout") public OrderRes checkout(@Valid @RequestBody CheckoutReq r) { return service.checkout(r); }
    @GetMapping public List<OrderRes> mine() { return service.myOrders(); }
    @PutMapping("/{id}/cancel") public OrderRes cancel(@PathVariable Long id) { return service.cancel(id); }

    @GetMapping(value = "/{id}/invoice.pdf", produces = MediaType.APPLICATION_PDF_VALUE)
    public ResponseEntity<byte[]> invoicePdf(@PathVariable Long id) {
        byte[] pdf = invoicePdf.generateInvoice(id);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=SmartCart-Invoice-" + id + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}
