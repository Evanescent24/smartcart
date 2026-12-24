package com.smartcart.controller;

import com.smartcart.dto.Dtos.*;
import com.smartcart.exception.ApiException;
import com.smartcart.model.*;
import com.smartcart.repository.*;
import com.smartcart.service.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** ADMIN-only: warehouses, seller accounts and product image upload. */
@RestController
@RequestMapping("/api/admin")
public class AdminWarehouseController {
    private static final Set<String> EXT = Set.of("jpg", "jpeg", "png", "webp", "gif");
    private final WarehouseService warehouses;
    private final WarehouseRepository warehouseRepo;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final ProductService products;

    public AdminWarehouseController(WarehouseService warehouses, WarehouseRepository warehouseRepo, UserRepository users,
                                    PasswordEncoder encoder, ProductService products) {
        this.warehouses = warehouses; this.warehouseRepo = warehouseRepo; this.users = users;
        this.encoder = encoder; this.products = products;
    }

    @PostMapping("/warehouses") public Warehouse create(@Valid @RequestBody WarehouseReq r) { return warehouses.create(r); }
    @PutMapping("/warehouses/{id}") public Warehouse update(@PathVariable Long id, @Valid @RequestBody WarehouseReq r) { return warehouses.update(id, r); }
    @PutMapping("/warehouses/{id}/toggle") public Warehouse toggle(@PathVariable Long id) { return warehouses.toggle(id); }

    @GetMapping("/sellers")
    public List<SellerRes> sellers() {
        Map<Long, String> names = new HashMap<>();
        warehouseRepo.findAll().forEach(w -> names.put(w.getId(), w.getName()));
        return users.findAll().stream().filter(u -> u.getRole() == Role.SELLER)
                .map(u -> new SellerRes(u.getId(), u.getName(), u.getEmail(), u.getWarehouseId(), names.get(u.getWarehouseId()))).toList();
    }

    @PostMapping("/sellers")
    public SellerRes addSeller(@Valid @RequestBody SellerReq r) {
        String email = r.email().trim().toLowerCase();
        if (users.existsByEmail(email)) throw new ApiException(HttpStatus.CONFLICT, "Email already registered");
        Warehouse w = warehouseRepo.findById(r.warehouseId()).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Warehouse not found"));
        User u = new User();
        u.setName(r.name().trim()); u.setEmail(email); u.setPassword(encoder.encode(r.password()));
        u.setRole(Role.SELLER); u.setWarehouseId(w.getId());
        users.save(u);
        return new SellerRes(u.getId(), u.getName(), u.getEmail(), w.getId(), w.getName());
    }

    @PostMapping("/products/{id}/image")
    public Product uploadImage(@PathVariable Long id, @RequestParam("file") MultipartFile file) throws IOException {
        String original = file.getOriginalFilename() == null ? "" : file.getOriginalFilename().toLowerCase();
        String ext = original.contains(".") ? original.substring(original.lastIndexOf('.') + 1) : "";
        if (file.isEmpty() || !EXT.contains(ext) || file.getContentType() == null || !file.getContentType().startsWith("image/"))
            throw new ApiException(HttpStatus.BAD_REQUEST, "Please upload a JPG, PNG, WEBP or GIF image");
        Path dir = Paths.get("uploads", "products");
        Files.createDirectories(dir);
        String name = id + "-" + UUID.randomUUID().toString().substring(0, 8) + "." + ext;
        Files.copy(file.getInputStream(), dir.resolve(name), StandardCopyOption.REPLACE_EXISTING);
        return products.setImage(id, "/uploads/products/" + name);
    }
}
