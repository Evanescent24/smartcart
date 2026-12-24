package com.smartcart.service;

import com.smartcart.dto.Dtos.Quote;
import com.smartcart.exception.ApiException;
import com.smartcart.model.Coupon;
import com.smartcart.repository.CouponRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
public class PricingService {
    public static final BigDecimal FREE_SHIPPING_ABOVE = new BigDecimal("999");
    public static final BigDecimal SHIPPING_FEE = new BigDecimal("49");
    private final CouponRepository coupons;

    public PricingService(CouponRepository coupons) { this.coupons = coupons; }

    public Quote quote(BigDecimal subtotal, String code) {
        BigDecimal discount = BigDecimal.ZERO;
        String applied = null, msg = null;
        if (code != null && !code.isBlank()) {
            Coupon c = coupons.findByCodeIgnoreCase(code.trim()).filter(Coupon::isActive)
                    .orElseThrow(() -> new ApiException(HttpStatus.BAD_REQUEST, "Invalid or expired coupon"));
            if (subtotal.compareTo(c.getMinOrder()) < 0)
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "Add items worth ₹" + c.getMinOrder().toPlainString() + " or more to use " + c.getCode());
            discount = subtotal.multiply(BigDecimal.valueOf(c.getPercent()))
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            applied = c.getCode();
            msg = c.getPercent() + "% off applied";
        }
        BigDecimal after = subtotal.subtract(discount);
        BigDecimal shipping = (subtotal.signum() == 0 || after.compareTo(FREE_SHIPPING_ABOVE) >= 0)
                ? BigDecimal.ZERO : SHIPPING_FEE;
        return new Quote(subtotal, discount, shipping, after.add(shipping), applied, msg, FREE_SHIPPING_ABOVE);
    }
}
