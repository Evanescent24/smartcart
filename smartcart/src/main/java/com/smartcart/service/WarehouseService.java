package com.smartcart.service;

import com.smartcart.dto.Dtos.*;
import com.smartcart.exception.ApiException;
import com.smartcart.model.*;
import com.smartcart.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

/**
 * The warehouse is the source of truth for inventory.
 * Product.stock is always the sum of the quantities held in active warehouses,
 * so any change made here shows up on the storefront immediately.
 */
@Service
public class WarehouseService {
    private final WarehouseRepository warehouses;
    private final WarehouseStockRepository stocks;
    private final ProductRepository products;
    private final StockLogRepository logs;
    private final CurrentUser current;

    public WarehouseService(WarehouseRepository warehouses, WarehouseStockRepository stocks, ProductRepository products,
                            StockLogRepository logs, CurrentUser current) {
        this.warehouses = warehouses; this.stocks = stocks; this.products = products; this.logs = logs; this.current = current;
    }

    // ------------------------------------------------------------ views
    @Transactional(readOnly = true)
    public List<WarehouseRes> list() {
        User u = current.get();
        List<WarehouseRes> out = new ArrayList<>();
        for (Warehouse w : warehouses.findAll()) {
            if (u.getRole() == Role.SELLER && !w.getId().equals(u.getWarehouseId())) continue;
            out.add(toRes(w));
        }
        return out;
    }

    /** Active warehouses (id, name, code) – used for transfer / restock drop-downs. */
    public List<Map<String, Object>> options() {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Warehouse w : warehouses.findByActiveTrueOrderByIdAsc())
            out.add(Map.of("id", w.getId(), "name", w.getName(), "code", w.getCode()));
        return out;
    }

    @Transactional(readOnly = true)
    public List<StockRowRes> rows(Long wid) {
        assertAccess(wid);
        warehouses.findById(wid).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Warehouse not found"));
        Map<Long, Integer> qty = new HashMap<>();
        for (WarehouseStock s : stocks.findByWarehouse_Id(wid)) qty.put(s.getProduct().getId(), s.getQuantity());
        List<StockRowRes> out = new ArrayList<>();
        for (Product p : products.findAllByOrderByIdDesc()) {
            if (!p.isActive()) continue;
            out.add(new StockRowRes(p.getId(), p.getName(), p.getCategory(), p.getImageUrl(),
                    qty.getOrDefault(p.getId(), 0), p.getReorderLevel(), p.getStock()));
        }
        return out;
    }

    public List<StockLog> logs(Long wid) {
        assertAccess(wid);
        return this.logs.findTop50ByWarehouseIdOrderByCreatedAtDesc(wid);
    }

    // ------------------------------------------------------------ staff actions
    @Transactional
    public StockRowRes update(Long wid, Long pid, StockUpdateReq r) {
        assertAccess(wid);
        Warehouse w = warehouses.findById(wid).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Warehouse not found"));
        if (!w.isActive()) throw new ApiException(HttpStatus.BAD_REQUEST, "This warehouse is disabled");
        Product p = products.findById(pid).filter(Product::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found"));
        WarehouseStock ws = stocks.findByWarehouse_IdAndProduct_Id(wid, pid).orElseGet(() -> {
            WarehouseStock n = new WarehouseStock(); n.setWarehouse(w); n.setProduct(p); n.setQuantity(0); return n;
        });
        int old = ws.getQuantity();
        int updated;
        String mode = r.mode().trim().toUpperCase();
        if (mode.equals("SET")) updated = r.quantity();
        else if (mode.equals("ADD")) updated = old + r.quantity();
        else throw new ApiException(HttpStatus.BAD_REQUEST, "Mode must be SET or ADD");
        if (updated < 0) throw new ApiException(HttpStatus.BAD_REQUEST, "Stock cannot go below zero (currently " + old + ")");
        long unitsAfter = stocks.sumQty(wid) - old + updated;
        if (unitsAfter > w.getCapacity())
            throw new ApiException(HttpStatus.BAD_REQUEST, "Warehouse capacity exceeded (capacity " + w.getCapacity() + " units)");
        if (updated == old) return rowOf(p, ws);
        ws.setQuantity(updated);
        stocks.save(ws);
        syncTotal(p);
        String reason = r.reason() == null || r.reason().isBlank() ? "Stock update" : r.reason().trim();
        logs.save(new StockLog(p, w, updated - old, updated, reason, current.get().getName()));
        return rowOf(p, ws);
    }

    @Transactional
    public void transfer(TransferReq r) {
        if (r.fromWarehouseId().equals(r.toWarehouseId()))
            throw new ApiException(HttpStatus.BAD_REQUEST, "Source and destination must be different");
        assertAccess(r.fromWarehouseId());
        Warehouse from = warehouses.findById(r.fromWarehouseId()).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Source warehouse not found"));
        Warehouse to = warehouses.findById(r.toWarehouseId()).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Destination warehouse not found"));
        if (!from.isActive() || !to.isActive()) throw new ApiException(HttpStatus.BAD_REQUEST, "Both warehouses must be active");
        Product p = products.findById(r.productId()).filter(Product::isActive)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Product not found"));
        WarehouseStock src = stocks.findByWarehouse_IdAndProduct_Id(from.getId(), p.getId())
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "No stock of this product in " + from.getName()));
        if (src.getQuantity() < r.quantity())
            throw new ApiException(HttpStatus.BAD_REQUEST, "Only " + src.getQuantity() + " available in " + from.getName());
        if (stocks.sumQty(to.getId()) + r.quantity() > to.getCapacity())
            throw new ApiException(HttpStatus.BAD_REQUEST, to.getName() + " does not have enough free capacity");
        WarehouseStock dst = stocks.findByWarehouse_IdAndProduct_Id(to.getId(), p.getId()).orElseGet(() -> {
            WarehouseStock n = new WarehouseStock(); n.setWarehouse(to); n.setProduct(p); n.setQuantity(0); return n;
        });
        src.setQuantity(src.getQuantity() - r.quantity());
        dst.setQuantity(dst.getQuantity() + r.quantity());
        stocks.save(src); stocks.save(dst);
        String by = current.get().getName();
        logs.save(new StockLog(p, from, -r.quantity(), src.getQuantity(), "Transfer to " + to.getName(), by));
        logs.save(new StockLog(p, to, r.quantity(), dst.getQuantity(), "Transfer from " + from.getName(), by));
    }

    // ------------------------------------------------------------ admin actions
    @Transactional
    public Warehouse create(WarehouseReq r) {
        String code = r.code().trim().toUpperCase();
        if (warehouses.existsByCodeIgnoreCase(code)) throw new ApiException(HttpStatus.CONFLICT, "Warehouse code already exists");
        Warehouse w = new Warehouse();
        w.setName(r.name().trim()); w.setCode(code); w.setCity(r.city().trim());
        w.setAddress(r.address()); w.setCapacity(r.capacity());
        return warehouses.save(w);
    }

    @Transactional
    public Warehouse update(Long id, WarehouseReq r) {
        Warehouse w = warehouses.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Warehouse not found"));
        long units = stocks.sumQty(id);
        if (r.capacity() < units) throw new ApiException(HttpStatus.BAD_REQUEST, "Capacity cannot be lower than current stock (" + units + " units)");
        w.setName(r.name().trim()); w.setCity(r.city().trim()); w.setAddress(r.address()); w.setCapacity(r.capacity());
        return warehouses.save(w);
    }

    @Transactional
    public Warehouse toggle(Long id) {
        Warehouse w = warehouses.findById(id).orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Warehouse not found"));
        w.setActive(!w.isActive());
        warehouses.save(w);
        for (WarehouseStock s : stocks.findByWarehouse_Id(id)) syncTotal(s.getProduct());
        return w;
    }

    // ------------------------------------------------------------ used by checkout / seeding
    /** Takes units out of the warehouses (largest stock first). Returns the allocation, e.g. "1:3,2:2". */
    @Transactional
    public String allocate(Product p, int qty, String reason) {
        record Take(Warehouse w, int qty, int left) {}
        List<Take> takes = new ArrayList<>();
        int remaining = qty;
        StringBuilder alloc = new StringBuilder();
        for (WarehouseStock s : stocks.available(p.getId())) {
            if (remaining == 0) break;
            int take = Math.min(remaining, s.getQuantity());
            s.setQuantity(s.getQuantity() - take);
            stocks.save(s);
            remaining -= take;
            if (alloc.length() > 0) alloc.append(',');
            alloc.append(s.getWarehouse().getId()).append(':').append(take);
            takes.add(new Take(s.getWarehouse(), take, s.getQuantity()));
        }
        if (remaining > 0) throw new ApiException(HttpStatus.BAD_REQUEST, "Not enough stock for " + p.getName());
        syncTotal(p);
        for (Take t : takes) logs.save(new StockLog(p, t.w(), -t.qty(), t.left(), reason, "Customer order"));
        return alloc.toString();
    }

    /** Puts units of a cancelled order line back into the warehouses they came from. */
    @Transactional
    public void restore(OrderItem oi, String reason) {
        Product p = oi.getProduct();
        if (p == null) return;
        String alloc = oi.getAllocation();
        if (alloc == null || alloc.isBlank()) {
            Warehouse w = warehouses.findFirstByActiveTrueOrderByIdAsc().orElse(null);
            if (w != null) addStock(w, p.getId(), oi.getQuantity(), reason, "System");
            return;
        }
        for (String part : alloc.split(",")) {
            String[] a = part.split(":");
            Warehouse w = warehouses.findById(Long.parseLong(a[0])).orElse(null);
            if (w != null) addStock(w, p.getId(), Integer.parseInt(a[1]), reason, "System");
        }
    }

    /** Puts the initial stock of a new product into the first active warehouse. */
    @Transactional
    public void receiveInitial(Long productId, int qty) {
        if (qty <= 0) return;
        Warehouse w = warehouses.findFirstByActiveTrueOrderByIdAsc()
                .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Create a warehouse first"));
        addStock(w, productId, qty, "Initial stock", current.get().getName());
    }

    /** Adds units to a warehouse without access/capacity checks (system use). */
    @Transactional
    public void addStock(Warehouse w, Long productId, int qty, String reason, String by) {
        Product p = products.findById(productId).orElseThrow();
        WarehouseStock ws = stocks.findByWarehouse_IdAndProduct_Id(w.getId(), productId).orElseGet(() -> {
            WarehouseStock n = new WarehouseStock(); n.setWarehouse(w); n.setProduct(p); n.setQuantity(0); return n;
        });
        ws.setQuantity(ws.getQuantity() + qty);
        stocks.save(ws);
        syncTotal(p);
        logs.save(new StockLog(p, w, qty, ws.getQuantity(), reason, by));
    }

    // ------------------------------------------------------------ helpers
    private void syncTotal(Product p) {
        p.setStock(stocks.totalFor(p.getId()).intValue());
        products.save(p);
    }

    private void assertAccess(Long wid) {
        User u = current.get();
        if (u.getRole() == Role.ADMIN) return;
        if (u.getRole() == Role.SELLER && wid.equals(u.getWarehouseId())) return;
        throw new ApiException(HttpStatus.FORBIDDEN, "You can only manage your own warehouse");
    }

    private StockRowRes rowOf(Product p, WarehouseStock ws) {
        return new StockRowRes(p.getId(), p.getName(), p.getCategory(), p.getImageUrl(), ws.getQuantity(), p.getReorderLevel(), p.getStock());
    }

    private WarehouseRes toRes(Warehouse w) {
        long units = stocks.sumQty(w.getId());
        double util = w.getCapacity() == 0 ? 0 : Math.round(units * 1000.0 / w.getCapacity()) / 10.0;
        return new WarehouseRes(w.getId(), w.getName(), w.getCode(), w.getCity(), w.getAddress(), w.getCapacity(),
                w.isActive(), units, stocks.countByWarehouse_IdAndQuantityGreaterThan(w.getId(), 0), util);
    }
}
