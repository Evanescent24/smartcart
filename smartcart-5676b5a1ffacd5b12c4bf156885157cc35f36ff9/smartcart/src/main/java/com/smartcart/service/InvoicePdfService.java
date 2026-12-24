package com.smartcart.service;

import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import com.smartcart.exception.ApiException;
import com.smartcart.model.*;
import com.smartcart.repository.OrderRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;

@Service
public class InvoicePdfService {
    private final OrderRepository orders;
    private final CurrentUser current;
    private final QrCodeService qrCode;

    public InvoicePdfService(OrderRepository orders, CurrentUser current, QrCodeService qrCode) {
        this.orders = orders;
        this.current = current;
        this.qrCode = qrCode;
    }

    @Transactional(readOnly = true)
    public byte[] generateInvoice(Long orderId) {
        Order o = orders.findById(orderId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Order not found"));
        User u = current.get();
        if (u.getRole() != Role.ADMIN && !o.getUser().getId().equals(u.getId())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Not your order");
        }

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 22, new Color(79, 70, 229));
            Font subFont = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.GRAY);
            Font boldFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, Color.BLACK);
            Font normalFont = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.DARK_GRAY);
            Font headFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.WHITE);

            // Header with QR Code
            PdfPTable header = new PdfPTable(2);
            header.setWidthPercentage(100);
            header.setWidths(new float[]{3f, 1f});

            PdfPCell left = new PdfPCell();
            left.setBorder(Rectangle.NO_BORDER);
            left.addElement(new Paragraph("SmartCart", titleFont));
            left.addElement(new Paragraph("Tax Invoice  |  Order #" + o.getId(), boldFont));
            left.addElement(new Paragraph("Date: " + o.getCreatedAt().format(DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a")), subFont));
            left.addElement(new Paragraph("Status: " + o.getStatus() + "  |  Payment: " + (o.getPaymentMethod() != null ? o.getPaymentMethod() : "COD"), subFont));
            header.addCell(left);

            PdfPCell right = new PdfPCell();
            right.setBorder(Rectangle.NO_BORDER);
            right.setHorizontalAlignment(Element.ALIGN_RIGHT);
            byte[] qrBytes = qrCode.generatePng("SmartCart Order #" + o.getId() + " | Total INR " + o.getTotal() + " | " + o.getStatus(), 110);
            Image qrImg = Image.getInstance(qrBytes);
            qrImg.scaleToFit(85, 85);
            qrImg.setAlignment(Element.ALIGN_RIGHT);
            right.addElement(qrImg);
            header.addCell(right);
            doc.add(header);

            doc.add(new Paragraph(" "));
            doc.add(new Paragraph("Billed To: " + o.getUser().getName(), boldFont));
            doc.add(new Paragraph("Delivery Address: " + (o.getAddress() != null ? o.getAddress() : "-"), normalFont));
            doc.add(new Paragraph(" "));

            // Items table
            PdfPTable tbl = new PdfPTable(4);
            tbl.setWidthPercentage(100);
            tbl.setWidths(new float[]{4f, 1f, 1.5f, 1.5f});

            Color hdrBg = new Color(79, 70, 229);
            for (String h : new String[]{"Item", "Qty", "Price (INR)", "Amount (INR)"}) {
                PdfPCell c = new PdfPCell(new Phrase(h, headFont));
                c.setBackgroundColor(hdrBg);
                c.setPadding(8);
                if (!h.equals("Item")) c.setHorizontalAlignment(Element.ALIGN_RIGHT);
                tbl.addCell(c);
            }

            for (OrderItem i : o.getItems()) {
                BigDecimal amt = i.getPrice().multiply(BigDecimal.valueOf(i.getQuantity()));
                addCell(tbl, i.getProductName(), normalFont, Element.ALIGN_LEFT);
                addCell(tbl, String.valueOf(i.getQuantity()), normalFont, Element.ALIGN_RIGHT);
                addCell(tbl, String.format("%.2f", i.getPrice()), normalFont, Element.ALIGN_RIGHT);
                addCell(tbl, String.format("%.2f", amt), normalFont, Element.ALIGN_RIGHT);
            }
            doc.add(tbl);

            // Totals
            doc.add(new Paragraph(" "));
            BigDecimal sub = o.getSubtotal() != null ? o.getSubtotal() : o.getTotal();
            BigDecimal disc = o.getDiscount() != null ? o.getDiscount() : BigDecimal.ZERO;
            BigDecimal ship = o.getShipping() != null ? o.getShipping() : BigDecimal.ZERO;

            Paragraph summary = new Paragraph();
            summary.setAlignment(Element.ALIGN_RIGHT);
            summary.add(new Phrase("Subtotal: INR " + String.format("%.2f", sub) + "\n", normalFont));
            if (disc.signum() > 0) {
                summary.add(new Phrase("Discount (" + o.getCouponCode() + "): -INR " + String.format("%.2f", disc) + "\n", normalFont));
            }
            summary.add(new Phrase("Shipping: " + (ship.signum() > 0 ? "INR " + String.format("%.2f", ship) : "FREE") + "\n", normalFont));
            summary.add(new Phrase("Grand Total: INR " + String.format("%.2f", o.getTotal()), FontFactory.getFont(FontFactory.HELVETICA_BOLD, 14, new Color(79, 70, 229))));
            doc.add(summary);

            doc.add(new Paragraph(" "));
            Paragraph foot = new Paragraph("Thank you for shopping with SmartCart! Scan the QR code above to verify order details.", subFont);
            foot.setAlignment(Element.ALIGN_CENTER);
            doc.add(foot);

            doc.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not generate PDF invoice");
        }
    }

    private void addCell(PdfPTable tbl, String val, Font font, int align) {
        PdfPCell c = new PdfPCell(new Phrase(val, font));
        c.setPadding(7);
        c.setHorizontalAlignment(align);
        c.setBorderColor(new Color(226, 232, 240));
        tbl.addCell(c);
    }
}
