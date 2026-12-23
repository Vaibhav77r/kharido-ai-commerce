package shop;

import jakarta.servlet.http.HttpSession;
import java.awt.Color;
import java.io.*;
import java.text.NumberFormat;
import java.util.*;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
class Invoice {
  final Orders orders;

  private static final Color NAVY = new Color(15, 23, 42);
  private static final Color ORANGE = new Color(249, 115, 22);
  private static final Color SLATE = new Color(71, 85, 105);
  private static final Color LIGHT = new Color(241, 245, 249);
  private static final Color BORDER = new Color(226, 232, 240);
  private static final Color INK = new Color(17, 24, 39);

  Invoice(Orders orders) {
    this.orders = orders;
  }

  private static String safe(Object o) {
    return Objects.toString(o, "").replaceAll("[^ -~]", " ").trim();
  }

  private static String inr(Object amount) {
    long n = amount instanceof Number num ? num.longValue() : 0L;
    return "INR " + NumberFormat.getIntegerInstance(Locale.US).format(n);
  }

  private static List<String> wrap(String text, int maxChars) {
    List<String> out = new ArrayList<>();
    String s = safe(text);
    while (s.length() > maxChars) {
      int cut = s.lastIndexOf(' ', maxChars);
      if (cut <= 0) cut = maxChars;
      out.add(s.substring(0, cut).trim());
      s = s.substring(cut).trim();
    }
    if (!s.isEmpty()) out.add(s);
    if (out.isEmpty()) out.add("-");
    return out;
  }

  @GetMapping(value = "/api/orders/{id}/invoice", produces = "application/pdf")
  ResponseEntity<byte[]> pdf(@PathVariable UUID id, HttpSession s) throws IOException {
    var o = orders.detail(id.toString(), s);
    Store.check(!"Pending".equals(o.get("status")), "Awaiting payment");

    try (var doc = new PDDocument();
        var bytes = new ByteArrayOutputStream()) {
      var fontReg = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
      var fontBold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);

      var page = new PDPage(PDRectangle.A4);
      doc.addPage(page);
      float w = page.getMediaBox().getWidth();
      float margin = 42f;
      float innerW = w - margin * 2;

      var cs = new PDPageContentStream(doc, page);
      try {
        // Header banner
        cs.setNonStrokingColor(NAVY);
        cs.addRect(0, 742, w, 100);
        cs.fill();

        // Brand accent strip
        cs.setNonStrokingColor(ORANGE);
        cs.addRect(0, 738, w, 4);
        cs.fill();

        drawText(cs, fontBold, 26, Color.WHITE, margin, 796, "Kharido");
        drawText(cs, fontReg, 9.5f, new Color(203, 213, 225), margin, 777, "AI-POWERED MARKETPLACE  |  ORDER RECEIPT");
        drawTextRight(cs, fontBold, 14, Color.WHITE, w - margin, 798, "TAX INVOICE");
        drawTextRight(cs, fontReg, 9.5f, new Color(203, 213, 225), w - margin, 780, "INV-" + id.toString().substring(0, 8).toUpperCase(Locale.ROOT));
        drawTextRight(cs, fontReg, 9, new Color(203, 213, 225), w - margin, 764, "Date: " + safe(o.get("created")).substring(0, Math.min(10, safe(o.get("created")).length())));

        float y = 710;

        // Status & order reference bar
        cs.setNonStrokingColor(LIGHT);
        cs.addRect(margin, y - 34, innerW, 44);
        cs.fill();
        cs.setStrokingColor(BORDER);
        cs.addRect(margin, y - 34, innerW, 44);
        cs.stroke();

        float colW = innerW / 4f;
        drawMeta(cs, fontBold, fontReg, margin + 12, y - 10, "ORDER ID", "#" + id.toString().substring(0, 8).toUpperCase(Locale.ROOT));
        drawMeta(cs, fontBold, fontReg, margin + colW + 8, y - 10, "STATUS", safe(o.get("status")));
        drawMeta(cs, fontBold, fontReg, margin + colW * 2 + 8, y - 10, "PAYMENT", safe(o.get("method")) + " / " + safe(o.get("payment")));
        drawMeta(cs, fontBold, fontReg, margin + colW * 3 + 8, y - 10, "SHIPPING", safe(o.get("shipping_method")).isEmpty() ? "Standard" : safe(o.get("shipping_method")));

        y -= 62;

        // Sold by & Deliver to
        drawText(cs, fontBold, 9, ORANGE, margin, y, "SOLD BY");
        drawText(cs, fontBold, 10.5f, INK, margin, y - 15, "Kharido Commerce Pvt. Ltd. (Demo)");
        drawText(cs, fontReg, 9, SLATE, margin, y - 29, "Bengaluru, Karnataka 560001, India");
        drawText(cs, fontReg, 9, SLATE, margin, y - 42, "Support: demo@kharido.example");

        float rightCol = margin + innerW * 0.52f;
        drawText(cs, fontBold, 9, ORANGE, rightCol, y, "DELIVER TO");
        drawText(cs, fontBold, 10, INK, rightCol, y - 15, safe(o.get("email")));
        List<String> addrLines = wrap(safe(o.get("address")), 44);
        float ay = y - 29;
        for (String line : addrLines.stream().limit(3).toList()) {
          drawText(cs, fontReg, 9, SLATE, rightCol, ay, line);
          ay -= 13;
        }

        String tracking = safe(o.get("tracking_number"));
        if (!tracking.isEmpty()) {
          drawText(cs, fontReg, 8.5f, SLATE, rightCol, ay - 2, "Tracking: " + safe(o.get("carrier")) + " " + tracking);
        }

        y -= 82;

        // Table header
        cs.setNonStrokingColor(NAVY);
        cs.addRect(margin, y - 22, innerW, 24);
        cs.fill();
        drawText(cs, fontBold, 8.8f, Color.WHITE, margin + 10, y - 14, "ITEM");
        drawText(cs, fontBold, 8.8f, Color.WHITE, margin + 235, y - 14, "OPTION");
        drawTextRight(cs, fontBold, 8.8f, Color.WHITE, margin + 355, y - 14, "QTY");
        drawTextRight(cs, fontBold, 8.8f, Color.WHITE, margin + 430, y - 14, "UNIT PRICE");
        drawTextRight(cs, fontBold, 8.8f, Color.WHITE, w - margin - 10, y - 14, "AMOUNT");
        y -= 24;

        @SuppressWarnings("unchecked")
        var items = (List<Map<String, Object>>) o.get("lines");
        boolean stripe = false;
        for (var line : items) {
          if (y < 180) {
            cs.close();
            page = new PDPage(PDRectangle.A4);
            doc.addPage(page);
            cs = new PDPageContentStream(doc, page);
            y = 780;
          }
          int qty = ((Number) line.get("qty")).intValue();
          int price = ((Number) line.get("price")).intValue();
          String name = safe(line.get("name"));
          if (name.length() > 36) name = name.substring(0, 35) + "...";
          String opt = safe(line.get("label"));
          if (opt.length() > 16) opt = opt.substring(0, 15) + "...";

          if (stripe) {
            cs.setNonStrokingColor(LIGHT);
            cs.addRect(margin, y - 24, innerW, 24);
            cs.fill();
          }
          cs.setStrokingColor(BORDER);
          cs.moveTo(margin, y - 24);
          cs.lineTo(w - margin, y - 24);
          cs.stroke();

          drawText(cs, fontReg, 9.5f, INK, margin + 10, y - 15, name);
          drawText(cs, fontReg, 9, SLATE, margin + 235, y - 15, opt);
          drawTextRight(cs, fontReg, 9.5f, INK, margin + 355, y - 15, String.valueOf(qty));
          drawTextRight(cs, fontReg, 9.5f, SLATE, margin + 430, y - 15, inr(price));
          drawTextRight(cs, fontBold, 9.5f, INK, w - margin - 10, y - 15, inr((long) price * qty));
          y -= 24;
          stripe = !stripe;
        }

        // Totals box
        y -= 18;
        float boxW = 240f;
        float bx = w - margin - boxW;
        drawSummaryRow(cs, fontReg, bx, boxW, y, "Subtotal", inr(o.get("subtotal")), SLATE);
        y -= 17;
        long discount = o.get("discount") instanceof Number n ? n.longValue() : 0L;
        if (discount > 0) {
          String ccode = safe(o.get("coupon"));
          drawSummaryRow(cs, fontReg, bx, boxW, y, "Coupon" + (ccode.isEmpty() ? "" : " (" + ccode + ")"), "- " + inr(discount), new Color(19, 116, 84));
          y -= 17;
        }
        long redeemed = o.get("redeemed") instanceof Number n ? n.longValue() : 0L;
        if (redeemed > 0) {
          drawSummaryRow(cs, fontReg, bx, boxW, y, "Rewards redeemed", "- " + inr(redeemed), new Color(19, 116, 84));
          y -= 17;
        }
        long del = o.get("delivery") instanceof Number n ? n.longValue() : 0L;
        drawSummaryRow(cs, fontReg, bx, boxW, y, "Delivery", del == 0 ? "FREE" : inr(del), SLATE);
        y -= 17;
        drawSummaryRow(cs, fontReg, bx, boxW, y, "Est. GST included (18%)", inr(o.get("tax")), SLATE);
        y -= 26;

        cs.setNonStrokingColor(NAVY);
        cs.addRect(bx - 10, y - 9, boxW + 20, 28);
        cs.fill();
        drawText(cs, fontBold, 11, Color.WHITE, bx, y + 1, "TOTAL");
        drawTextRight(cs, fontBold, 12, Color.WHITE, bx + boxW, y + 1, inr(o.get("total")));

        // Transaction reference on left
        String txn = safe(o.get("gateway_payment"));
        if (txn.isEmpty()) txn = safe(o.get("transaction_id"));
        drawText(cs, fontBold, 8.5f, SLATE, margin, y + 52, "TRANSACTION REFERENCE");
        drawText(cs, fontReg, 8.8f, INK, margin, y + 38, txn.isEmpty() ? "Legacy order" : txn);
        String refund = safe(o.get("refund_id"));
        if (!refund.isEmpty()) {
          drawText(cs, fontReg, 8.5f, new Color(180, 60, 30), margin, y + 24, "Refund Ref: " + refund);
        }

        // Footer
        cs.setStrokingColor(BORDER);
        cs.moveTo(margin, 72);
        cs.lineTo(w - margin, 72);
        cs.stroke();
        drawText(cs, fontBold, 8.5f, INK, margin, 56, "Portfolio Demonstration Receipt");
        drawText(cs, fontReg, 8, SLATE, margin, 43, "Generated by Kharido for demonstration purposes only. Not valid for GST input tax credit or commercial billing.");
        drawText(cs, fontReg, 8, SLATE, margin, 31, "Full order ID: " + id + "  |  Check live payment and delivery status in My Orders.");
      } finally {
        cs.close();
      }
      doc.save(bytes);
      return ResponseEntity.ok()
          .header("Content-Disposition", "attachment; filename=Kharido-" + id + ".pdf")
          .body(bytes.toByteArray());
    }
  }

  private void drawText(
      PDPageContentStream cs, PDFont font, float size, Color color, float x, float y, String text)
      throws IOException {
    cs.beginText();
    cs.setFont(font, size);
    cs.setNonStrokingColor(color);
    cs.newLineAtOffset(x, y);
    cs.showText(safe(text));
    cs.endText();
  }

  private void drawTextRight(
      PDPageContentStream cs, PDFont font, float size, Color color, float rightX, float y, String text)
      throws IOException {
    String clean = safe(text);
    float width = font.getStringWidth(clean) / 1000f * size;
    drawText(cs, font, size, color, rightX - width, y, clean);
  }

  private void drawMeta(
      PDPageContentStream cs, PDFont bold, PDFont reg, float x, float y, String label, String val)
      throws IOException {
    drawText(cs, bold, 7.2f, SLATE, x, y, label);
    drawText(cs, bold, 9.2f, INK, x, y - 14, val.length() > 22 ? val.substring(0, 19) + "..." : val);
  }

  private void drawSummaryRow(
      PDPageContentStream cs, PDFont font, float x, float width, float y, String label, String value, Color color)
      throws IOException {
    drawText(cs, font, 9.5f, SLATE, x, y, label);
    drawTextRight(cs, font, 9.5f, color, x + width, y, value);
  }
}
