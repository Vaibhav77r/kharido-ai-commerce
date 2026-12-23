package shop;

import static org.springframework.http.HttpStatus.*;
import static shop.Store.*;

import com.fasterxml.jackson.databind.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
class Orders {
  private static final Logger log = LoggerFactory.getLogger(Orders.class);
  final JdbcTemplate db;
  final Gateway gateway;
  final StripeGateway stripe;
  final ObjectMapper json;
  final Updates updates;
  final AuditService audit;

  Orders(
      JdbcTemplate db,
      Gateway gateway,
      StripeGateway stripe,
      ObjectMapper json,
      Updates updates,
      AuditService audit) {
    this.db = db;
    this.gateway = gateway;
    this.stripe = stripe;
    this.json = json;
    this.updates = updates;
    this.audit = audit;
  }

  boolean online() {
    return gateway.enabled();
  }

  boolean stripeOnline() {
    return stripe.enabled();
  }

  static final List<String> STEPS =
      List.of(
          "Pending",
          "Confirmed",
          "Processing",
          "Packed",
          "Shipped",
          "Out for Delivery",
          "Delivered");
  static final Set<String> CANCEL = Set.of("Pending", "Confirmed", "Processing", "Packed");

  static String uuid() {
    return UUID.randomUUID().toString();
  }

  record Item(int product, String label, int qty, int price, String name) {}

  record Quote(
      List<Item> lines,
      int subtotal,
      int discount,
      int delivery,
      int tax,
      int redeemed,
      int total,
      String coupon,
      String shippingMethod) {}

  record ShippingUpdate(String carrier, String trackingNumber, String estimatedDelivery) {}

  @PostMapping("/quote")
  Quote quote(@RequestBody Checkout request, HttpSession session) {
    return calculate(request, user(session), false);
  }

  Quote calculate(Checkout c, String email, boolean lock) {
    var lines = new ArrayList<>(c.items());
    check(!lines.isEmpty() && lines.size() <= 50 && !lines.contains(null), "Check basket");
    lines.sort(
        Comparator.comparingInt(Line::product).thenComparing(l -> Objects.toString(l.label(), "")));
    List<Item> items = new ArrayList<>();
    Set<String> unique = new HashSet<>();
    int subtotal = 0;
    for (var l : lines) {
      check(
          l.qty() >= 1
              && l.qty() <= 20
              && Catalog.valid(l.label(), 50)
              && unique.add(l.product() + "/" + l.label()),
          "Invalid or duplicate item");
      var rows =
          db.queryForList(
              "select name,"
                  + Catalog.SELL
                  + " as price,stock from products where active=true and id=?"
                  + (lock ? " for update" : ""),
              l.product());
      var variants =
          db.queryForList(
              "select stock from variants where product=? and label=?",
              Integer.class,
              l.product(),
              l.label());
      if (rows.isEmpty()
          || variants.isEmpty()
          || Math.min(variants.getFirst(), ((Number) rows.getFirst().get("stock")).intValue()) < l.qty())
        throw new ResponseStatusException(
            CONFLICT, "Item unavailable. Check stock and options in your cart.");
      var p = rows.getFirst();
      int price = ((Number) p.get("price")).intValue();
      subtotal += price * l.qty();
      check(subtotal <= 10000000, "Split large orders into smaller baskets");
      items.add(new Item(l.product(), l.label(), l.qty(), price, p.get("name").toString()));
    }
    String code = Objects.toString(c.coupon(), "").trim().toUpperCase(Locale.ROOT);
    int discount = 0;
    if (!code.isEmpty()) {
      var coupons =
          db.queryForList(
              "select percent_off, coalesce(max_discount,0) as max_discount,"
                  + " coalesce(usage_limit,0) as usage_limit, coalesce(used_count,0) as used_count"
                  + " from coupons where code=? and active=true and expires>current_timestamp and"
                  + " minimum<=?"
                  + (lock ? " for update" : ""),
              code,
              subtotal);
      check(!coupons.isEmpty(), "Coupon expired, unavailable or below minimum spend");
      var cp = coupons.getFirst();
      int usageLimit = ((Number) cp.get("usage_limit")).intValue();
      int usedCount = ((Number) cp.get("used_count")).intValue();
      check(usageLimit == 0 || usedCount < usageLimit, "Coupon usage limit reached");
      discount = subtotal * ((Number) cp.get("percent_off")).intValue() / 100;
      int maxDisc = ((Number) cp.get("max_discount")).intValue();
      if (maxDisc > 0) discount = Math.min(discount, maxDisc);
    }
    int points = c.points();
    check(points >= 0 && points <= subtotal - discount - 1, "Invalid rewards amount");
    if (points > 0)
      check(
          db.queryForObject("select points from members where email=?", Integer.class, email)
              >= points,
          "Not enough points");
    int net = subtotal - discount - points;
    String ship = c.shipping();
    int delivery = "Express".equals(ship) ? (net >= 4999 ? 0 : 149) : (net >= 999 ? 0 : 59);
    // Tax-inclusive portfolio prices. Extract an illustrative GST component.
    int tax = (int) Math.round(net * 18.0 / 118);
    return new Quote(items, subtotal, discount, delivery, tax, points, net + delivery, code, ship);
  }

  private void recordPayment(
      String purchaseId,
      String email,
      String provider,
      String gatewayOrder,
      String gatewayPayment,
      String refundId,
      int amount,
      String status,
      String methodDetail,
      String note) {
    try {
      db.update(
          "insert into payments(id,purchase,email,provider,gateway_order,gateway_payment,refund_id,"
              + "amount,currency,status,method_detail,event_note) values(?,?,?,?,?,?,?,?,'INR',?,?,?)",
          uuid(),
          purchaseId,
          email,
          provider,
          gatewayOrder,
          gatewayPayment,
          refundId,
          Math.max(0, amount),
          status,
          Objects.toString(methodDetail, ""),
          AuditService.trim(note, 240));
    } catch (Exception e) {
      log.warn("Could not record payment ledger entry for {}", purchaseId);
    }
  }

  @Transactional
  Map<String, String> buy(Checkout c, String email) {
    check(!email.equals("admin"), "Sign in with a customer account");
    check(
        c.key() != null && Catalog.valid(c.address(), 300) && c.address().trim().length() >= 8,
        "Provide a complete delivery address");
    boolean cod = "COD".equals(c.method()) || c.method() == null;
    boolean isRazorpay = "Razorpay".equals(c.method()) && online();
    boolean isStripe = "Stripe".equals(c.method()) && stripeOnline();
    check(
        cod || isRazorpay || isStripe,
        "Selected online payment gateway is not configured");
    String chosenMethod = cod ? "COD" : isStripe ? "Stripe" : "Razorpay";
    String request = c.key().toString();
    db.queryForList("select email from members where email=? for update", email);
    var prior =
        db.queryForList(
            "select id from purchases where email=? and request_key=?",
            String.class,
            email,
            request);
    if (!prior.isEmpty()) return Map.of("id", prior.getFirst());
    var quote = calculate(c, email, true);
    check(c.expected() == null || quote.total == c.expected(), "Price changed. Review your order.");
    String id = uuid();
    String txnId = uuid();
    Instant estDelivery =
        Instant.now().plus(Duration.ofDays("Express".equals(quote.shippingMethod) ? 2 : 4));
    db.update(
        "insert into"
            + " purchases(id,email,address,status,total,subtotal,discount,tax,delivery,coupon,redeemed,"
            + "method,payment,transaction_id,request_key,expires,shipping_method,estimated_delivery,updated)"
            + " values (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,current_timestamp)",
        id,
        email,
        c.address(),
        cod ? "Confirmed" : "Pending",
        quote.total,
        quote.subtotal,
        quote.discount,
        quote.tax,
        quote.delivery,
        quote.coupon,
        quote.redeemed,
        chosenMethod,
        cod ? "Due on delivery" : "Awaiting payment",
        txnId,
        request,
        cod ? null : Timestamp.from(Instant.now().plusSeconds(900)),
        quote.shippingMethod,
        Timestamp.from(estDelivery));
    if (!quote.coupon.isEmpty()) {
      db.update("update coupons set used_count=used_count+1 where code=?", quote.coupon);
    }
    if (c.points() > 0)
      db.update("update members set points=points-? where email=?", c.points(), email);
    for (var it : quote.lines) {
      check(
          db.update(
                  "update products set stock=stock-?,reserved=reserved+? where id=? and stock>=?",
                  it.qty,
                  cod ? 0 : it.qty,
                  it.product,
                  it.qty)
              == 1,
          "Insufficient stock");
      check(
          db.update(
                  "update variants set stock=stock-? where product=? and label=? and stock>=?",
                  it.qty,
                  it.product,
                  it.label,
                  it.qty)
              == 1,
          "Option sold out");
      db.update(
          "insert into order_lines values(?,?,?,?,?,?)",
          id,
          it.product,
          it.label,
          it.name,
          it.price,
          it.qty);
      var post =
          db.queryForMap(
              "select stock, coalesce(low_stock_threshold,5) as threshold from products where id=?",
              it.product);
      int remaining = ((Number) post.get("stock")).intValue();
      int threshold = ((Number) post.get("threshold")).intValue();
      if (remaining <= threshold) {
        log.warn("LOW_STOCK product={} name='{}' remaining={}", it.product, it.name, remaining);
      }
    }
    recordPayment(
        id,
        email,
        cod ? "COD" : "Razorpay",
        null,
        null,
        null,
        quote.total,
        cod ? "Due on delivery" : "Awaiting payment",
        quote.shippingMethod,
        cod ? "Order confirmed (Cash on delivery)" : "Inventory reserved for 15 minutes");
    event(id);
    return Map.of("id", id);
  }

  List<Map<String, Object>> list(String user, boolean admin, String id) {
    var list =
        db.queryForList(
            "select * from purchases where (email=? or ?=true) "
                + (id == null ? "" : "and id=? ")
                + "order by created desc",
            id == null ? new Object[] {user, admin} : new Object[] {user, admin, id});
    if (id != null && list.isEmpty())
      throw new ResponseStatusException(NOT_FOUND, "Order not found");
    var byId = new HashMap<Object, Map<String, Object>>();
    for (var o : list) {
      o.put("lines", new ArrayList<>());
      o.put("events", new ArrayList<>());
      byId.put(o.get("id"), o);
    }
    if (!list.isEmpty())
      for (String table : List.of("order_lines", "events")) {
        var rows =
            db.queryForList(
                "select t.* from "
                    + table
                    + " t join purchases o on t.purchase=o.id where (o.email=? or ?=true) "
                    + (id == null ? "" : "and o.id=? ")
                    + (table.equals("events") ? "order by t.id" : "order by t.product"),
                id == null ? new Object[] {user, admin} : new Object[] {user, admin, id});
        for (var r : rows) {
          var order = byId.get(r.get("purchase"));
          if (order != null) ((List) order.get(table.equals("events") ? "events" : "lines")).add(r);
        }
      }
    return list;
  }

  @GetMapping("/orders/{id}")
  Map<String, Object> detail(@PathVariable String id, HttpSession s) {
    return list(user(s), admin(s), id).getFirst();
  }

  @PostMapping("/orders/{id}/reorder")
  @Transactional
  Map<String, Object> reorder(@PathVariable String id, HttpSession s) {
    String email = user(s);
    var order = list(email, admin(s), id).getFirst();
    check(email.equals(order.get("email")), "Can only reorder your own orders");
    @SuppressWarnings("unchecked")
    var lines = (List<Map<String, Object>>) order.get("lines");
    int added = 0;
    int skipped = 0;
    Timestamp now = Timestamp.from(Instant.now());
    for (var l : lines) {
      int product = ((Number) l.get("product")).intValue();
      String label = Objects.toString(l.get("label"), "Standard");
      int qty = ((Number) l.get("qty")).intValue();
      var pRows = db.queryForList("select stock from products where id=? and active=true", product);
      var vRows = db.queryForList("select stock from variants where product=? and label=?", Integer.class, product, label);
      if (pRows.isEmpty() || vRows.isEmpty()) {
        skipped++;
        continue;
      }
      int available = Math.min(((Number) pRows.getFirst().get("stock")).intValue(), vRows.getFirst());
      if (available <= 0) {
        skipped++;
        continue;
      }
      var existing =
          db.queryForList(
              "select qty from basket where email=? and product=? and label=?",
              Integer.class,
              email,
              product,
              label);
      int nextQty = Math.min(20, Math.min(available, (existing.isEmpty() ? 0 : existing.getFirst()) + qty));
      if (existing.isEmpty()) {
        db.update(
            "insert into basket(email,product,label,qty,updated) values(?,?,?,?,?)",
            email,
            product,
            label,
            nextQty,
            now);
      } else {
        db.update(
            "update basket set qty=?, updated=? where email=? and product=? and label=?",
            nextQty,
            now,
            email,
            product,
            label);
      }
      added++;
    }
    return Map.of("added", added, "skipped", skipped);
  }

  @PostMapping("/admin/orders/{id}/shipping")
  @Transactional
  void updateShipping(
      @PathVariable String id, @RequestBody ShippingUpdate body, HttpSession s, HttpServletRequest req) {
    requireAdmin(s);
    lock(id);
    String carrier = Objects.toString(body.carrier(), "").trim();
    String tracking = Objects.toString(body.trackingNumber(), "").trim();
    check(carrier.length() <= 60 && tracking.length() <= 80, "Carrier or tracking number too long");
    Timestamp est =
        Catalog.valid(body.estimatedDelivery(), 40)
            ? Timestamp.from(Instant.parse(body.estimatedDelivery()))
            : null;
    if (est != null) {
      db.update(
          "update purchases set carrier=?,tracking_number=?,estimated_delivery=?,updated=current_timestamp where id=?",
          carrier,
          tracking,
          est,
          id);
    } else {
      db.update(
          "update purchases set carrier=?,tracking_number=?,updated=current_timestamp where id=?",
          carrier,
          tracking,
          id);
    }
    audit.record(s, req, "SHIPPING_UPDATE", "ORDER", id, carrier + " " + tracking);
    updates.afterCommit();
  }

  @GetMapping("/admin/transactions")
  List<Map<String, Object>> transactions(HttpSession s) {
    requireAdmin(s);
    return db.queryForList("select * from payments order by created desc limit 200");
  }

  private static String csvSafe(Object o) {
    String s = Objects.toString(o, "").replace("\"", "\"\"");
    if (!s.isEmpty() && "=+-@\t\r".indexOf(s.charAt(0)) >= 0) s = "'" + s;
    return "\"" + s + "\"";
  }

  @GetMapping(value = "/admin/orders/export", produces = "text/csv")
  ResponseEntity<byte[]> exportCsv(HttpSession s) {
    requireAdmin(s);
    var rows =
        db.queryForList(
            "select id,created,email,status,method,payment,shipping_method,subtotal,discount,"
                + "redeemed,delivery,tax,total,coupon,carrier,tracking_number from purchases order by created desc");
    var sb = new StringBuilder();
    sb.append("OrderID,Created,Customer,Status,Method,Payment,Shipping,Subtotal,Discount,Rewards,Delivery,Tax,Total,Coupon,Carrier,Tracking\n");
    for (var r : rows) {
      sb.append(
          String.join(
              ",",
              csvSafe(r.get("id")),
              csvSafe(r.get("created")),
              csvSafe(r.get("email")),
              csvSafe(r.get("status")),
              csvSafe(r.get("method")),
              csvSafe(r.get("payment")),
              csvSafe(r.get("shipping_method")),
              csvSafe(r.get("subtotal")),
              csvSafe(r.get("discount")),
              csvSafe(r.get("redeemed")),
              csvSafe(r.get("delivery")),
              csvSafe(r.get("tax")),
              csvSafe(r.get("total")),
              csvSafe(r.get("coupon")),
              csvSafe(r.get("carrier")),
              csvSafe(r.get("tracking_number"))));
      sb.append('\n');
    }
    return ResponseEntity.ok()
        .header("Content-Disposition", "attachment; filename=kharido-orders.csv")
        .body(sb.toString().getBytes(StandardCharsets.UTF_8));
  }

  Map<String, Object> lock(String id) {
    var rows = db.queryForList("select * from purchases where id=? for update", id);
    if (rows.isEmpty()) throw new ResponseStatusException(NOT_FOUND, "Order not found");
    return rows.getFirst();
  }

  void event(String id) {
    db.update(
        "insert into events(purchase,status,payment) select id,status,payment from purchases where"
            + " id=?",
        id);
    updates.afterCommit();
  }

  void inventory(String id, boolean restore, boolean held) {
    for (var it :
        db.queryForList("select * from order_lines where purchase=? order by product,label", id)) {
      int q = ((Number) it.get("qty")).intValue();
      db.update(
          "update products set stock=stock+?,reserved=reserved-? where id=?",
          restore ? q : 0,
          held ? q : 0,
          it.get("product"));
      if (restore)
        db.update(
            "update variants set stock=stock+? where product=? and label=?",
            q,
            it.get("product"),
            it.get("label"));
    }
  }

  void release(Map<String, Object> o, String reason) {
    String id = o.get("id").toString();
    boolean paid = "Captured".equals(o.get("payment"));
    inventory(id, true, "Pending".equals(o.get("status")));
    db.update(
        "update members set points=points+? where email=?", o.get("redeemed"), o.get("email"));
    db.update(
        "update purchases set status='Cancelled',payment=?,expires=null,updated=current_timestamp where id=?",
        paid ? "Refund due" : reason,
        id);
    recordPayment(
        id,
        Objects.toString(o.get("email"), ""),
        Objects.toString(o.get("method"), "COD"),
        (String) o.get("gateway_order"),
        (String) o.get("gateway_payment"),
        null,
        ((Number) o.get("total")).intValue(),
        paid ? "Refund due" : reason,
        "",
        "Order cancelled / released (" + reason + ")");
    event(id);
    if (paid) initiate(id);
  }

  void initiate(String id) {
    var o = lock(id);
    db.update(
        "update purchases set status='Refund Initiated',payment='Refund pending',updated=current_timestamp where id=?",
        id);
    recordPayment(
        id,
        Objects.toString(o.get("email"), ""),
        Objects.toString(o.get("method"), "COD"),
        (String) o.get("gateway_order"),
        (String) o.get("gateway_payment"),
        null,
        ((Number) o.get("total")).intValue(),
        "Refund pending",
        "",
        "Refund initiated");
    event(id);
  }

  record Reason(String reason) {}

  @PostMapping("/orders/{id}/return")
  @Transactional
  void requestReturn(@PathVariable String id, @RequestBody Reason request, HttpSession s) {
    var o = lock(id);
    check(
        user(s).equals(o.get("email"))
            && "Delivered".equals(o.get("status"))
            && o.get("return_reason") == null
            && Catalog.valid(request.reason, 500),
        "Cannot request return");
    db.update("update purchases set return_reason=?,updated=current_timestamp where id=?", request.reason, id);
    db.update(
        "insert into events(purchase,status,payment) select id,'Return requested',payment from"
            + " purchases where id=?",
        id);
    updates.afterCommit();
  }

  @Transactional
  void transition(String id, String next, String actor, boolean admin, String reference) {
    var o = lock(id);
    String status = (String) o.get("status");
    String owner = (String) o.get("email");
    if ("Cancelled".equals(next)) {
      check((admin || owner.equals(actor)) && CANCEL.contains(status), "Cannot cancel this order");
      release(o, "Cancelled");
      if (admin) audit.record(actor, "ORDER_CANCEL", "ORDER", id, "Cancelled by admin", "");
      return;
    }
    if (!admin) throw new ResponseStatusException(FORBIDDEN, "Administrator required");
    if ("Refund Initiated".equals(next)) {
      check(
          status.equals("Delivered") && o.get("return_reason") != null, "Return must be requested");
      inventory(id, true, false);
      if (!"Legacy".equals(o.get("method"))) reward(o, -1);
      db.update("update members set points=points+? where email=?", o.get("redeemed"), owner);
      db.update("update purchases set returned=true,updated=current_timestamp where id=?", id);
      initiate(id);
      audit.record(actor, "RETURN_RECEIVED", "ORDER", id, "Restocked and initiated refund", "");
      return;
    }
    int index = STEPS.indexOf(status);
    check(
        index > 0 && index < STEPS.size() - 1 && STEPS.get(index + 1).equals(next),
        "Invalid transition");
    if (next.equals("Delivered")) {
      if ("COD".equals(o.get("method"))) {
        db.update("update purchases set payment='Collected' where id=?", id);
        recordPayment(
            id,
            owner,
            "COD",
            null,
            null,
            null,
            ((Number) o.get("total")).intValue(),
            "Collected",
            "Cash on delivery",
            "Marked delivered & COD collected");
      }
      if (!"Legacy".equals(o.get("method"))) reward(o, 1);
    }
    db.update("update purchases set status=?,updated=current_timestamp where id=?", next, id);
    event(id);
    audit.record(actor, "ORDER_STATUS", "ORDER", id, status + " -> " + next, "");
  }

  void reward(Map<String, Object> o, int factor) {
    String buyer = (String) o.get("email");
    int delta = factor * (((Number) o.get("total")).intValue() / 100);
    db.update(
        "update members set points=case when points+?<0 then 0 else points+? end where email=?",
        delta,
        delta,
        buyer);
    int refDelta = 25 * factor;
    db.update(
        "update members set points=case when points+?<0 then 0 else points+? end where email="
            + "(select invited_by from members where email=?)",
        refDelta,
        refDelta,
        buyer);
  }

  @PostMapping("/orders/{id}/payment")
  @Transactional
  Map<String, Object> start(@PathVariable String id, HttpSession s) {
    var o = lock(id);
    check(
        user(s).equals(o.get("email"))
            && "Pending".equals(o.get("status"))
            && online()
            && ((Timestamp) o.get("expires")).toInstant().isAfter(Instant.now()),
        "Payment expired or unavailable");
    String gatewayOrder = (String) o.get("gateway_order");
    int amount = ((Number) o.get("total")).intValue();
    if (gatewayOrder == null) {
      gatewayOrder = gateway.create(id, amount);
      db.update("update purchases set gateway_order=?,updated=current_timestamp where id=?", gatewayOrder, id);
      recordPayment(
          id,
          Objects.toString(o.get("email"), ""),
          "Razorpay",
          gatewayOrder,
          null,
          null,
          amount,
          "Order created",
          "",
          "Razorpay order created server-side");
    }
    return Map.of(
        "order_id", gatewayOrder, "key", gateway.key(), "amount", amount * 100L, "currency", "INR");
  }

  record Proof(String razorpay_payment_id, String razorpay_order_id, String razorpay_signature) {}

  @PostMapping("/orders/{id}/verify")
  @Transactional
  void verify(@PathVariable String id, @RequestBody Proof p, HttpSession s) {
    var o = lock(id);
    String g = (String) o.get("gateway_order");
    check(
        user(s).equals(o.get("email")) && g != null && g.equals(p.razorpay_order_id),
        "Payment mismatch");
    gateway.checkout(g, p.razorpay_payment_id, p.razorpay_signature);
    var pay = gateway.payment(p.razorpay_payment_id);
    check(p.razorpay_payment_id.equals(pay.path("id").asText()), "Transaction mismatch");
    capture(o, pay);
  }

  private void capture(Map<String, Object> o, JsonNode pay) {
    String id = (String) o.get("id"), pid = pay.path("id").asText();
    check(
        pid.matches("pay_[A-Za-z0-9]+")
            && pay.path("order_id").asText().equals(o.get("gateway_order"))
            && pay.path("amount").asLong() == ((Number) o.get("total")).longValue() * 100L
            && "INR".equals(pay.path("currency").asText())
            && "captured".equals(pay.path("status").asText()),
        "Payment has not been captured for this order");
    if (pid.equals(o.get("gateway_payment"))) return;
    check(o.get("gateway_payment") == null, "Payment already recorded");
    boolean late = "Cancelled".equals(o.get("status"));
    if (!late && ((Timestamp) o.get("expires")).toInstant().isBefore(Instant.now())) {
      release(o, "Expired");
      late = true;
    }
    db.update("update purchases set gateway_payment=?,expires=null,updated=current_timestamp where id=?", pid, id);
    String methodDetail = pay.path("method").asText("");
    recordPayment(
        id,
        Objects.toString(o.get("email"), ""),
        "Razorpay",
        (String) o.get("gateway_order"),
        pid,
        null,
        ((Number) o.get("total")).intValue(),
        late ? "Late capture" : "Captured",
        methodDetail,
        late ? "Captured after reservation expiry — refund queued" : "Verified Razorpay capture");
    if (late) {
      initiate(id);
      return;
    }
    inventory(id, false, true);
    db.update("update purchases set status='Confirmed',payment='Captured',updated=current_timestamp where id=?", id);
    String ref = pay.path("token_id").asText("");
    if (ref.matches("token_[a-zA-Z0-9]+")
        && db.queryForList(
                "select * from payment_refs where email=? and reference_id=?", o.get("email"), ref)
            .isEmpty())
      db.update("insert into payment_refs values(?,?,?)", o.get("email"), ref, "Razorpay");
    event(id);
  }

  @PostMapping("/payments/webhook")
  @Transactional
  void webhook(
      @RequestHeader("X-Razorpay-Signature") String signature,
      @RequestHeader("X-Razorpay-Event-Id") String eid,
      @RequestBody byte[] data)
      throws Exception {
    gateway.webhook(data, signature);
    check(Catalog.valid(eid, 160), "Missing event id");
    JsonNode body = json.readTree(data),
        pay = body.path("payload").path("payment").path("entity"),
        refund = body.path("payload").path("refund").path("entity");
    String kind = body.path("event").asText();
    if (!Set.of("payment.captured", "payment.failed", "refund.processed", "refund.failed")
        .contains(kind)) return;
    boolean isRefund = kind.startsWith("refund.");
    var rows =
        db.queryForList(
            "select * from purchases where "
                + (isRefund ? "gateway_payment" : "gateway_order")
                + "=? for update",
            isRefund ? refund.path("payment_id").asText() : pay.path("order_id").asText());
    check(!rows.isEmpty(), "Unrecognized gateway order");
    var o = rows.getFirst();
    String id = o.get("id").toString();
    if (!db.queryForList("select event_id from webhook_log where event_id=?", eid).isEmpty())
      return;
    if (kind.equals("payment.captured")) capture(o, pay);
    if (kind.equals("payment.failed") && "Pending".equals(o.get("status"))) release(o, "Failed");
    if (isRefund && "Refund Initiated".equals(o.get("status"))) {
      check(
          refund.path("amount").asLong() == ((Number) o.get("total")).longValue() * 100L,
          "Refund amount mismatch");
      if (kind.equals("refund.processed")) finalRefund(id, refund.path("id").asText());
      else {
        db.update("update purchases set payment='Refund failed',updated=current_timestamp where id=?", id);
        recordPayment(
            id,
            Objects.toString(o.get("email"), ""),
            "Razorpay",
            (String) o.get("gateway_order"),
            (String) o.get("gateway_payment"),
            refund.path("id").asText(),
            ((Number) o.get("total")).intValue(),
            "Refund failed",
            "",
            "Webhook reported refund.failed");
        event(id);
      }
    }
    db.update("insert into webhook_log(event_id) values(?)", eid);
  }

  record StripeVerify(String session_id) {}

  @PostMapping("/orders/{id}/stripe")
  @Transactional
  Map<String, Object> startStripe(@PathVariable String id, HttpSession s, HttpServletRequest req) {
    var o = lock(id);
    check(
        user(s).equals(o.get("email"))
            && "Pending".equals(o.get("status"))
            && "Stripe".equals(o.get("method"))
            && stripeOnline()
            && ((Timestamp) o.get("expires")).toInstant().isAfter(Instant.now()),
        "Stripe payment expired or unavailable");
    String origin = req.getScheme() + "://" + req.getServerName()
        + ((req.getServerPort() == 80 || req.getServerPort() == 443) ? "" : ":" + req.getServerPort());
    String existingSession = (String) o.get("gateway_order");
    if (existingSession != null && existingSession.startsWith("cs_test_")) {
      var fetched = stripe.fetchSession(existingSession);
      String existingUrl = fetched.path("url").asText("");
      if (!existingUrl.isBlank()) {
        return Map.of("session_id", existingSession, "url", existingUrl);
      }
    }
    int amount = ((Number) o.get("total")).intValue();
    var created = stripe.createCheckoutSession(id, amount, Objects.toString(o.get("email"), ""), origin);
    String sid = created.path("id").asText();
    String url = created.path("url").asText("");
    db.update("update purchases set gateway_order=?,updated=current_timestamp where id=?", sid, id);
    recordPayment(
        id,
        Objects.toString(o.get("email"), ""),
        "Stripe",
        sid,
        null,
        null,
        amount,
        "Session created",
        "Stripe Checkout",
        "Stripe Checkout test session created");
    return Map.of("session_id", sid, "url", url);
  }

  @PostMapping("/orders/{id}/stripe/verify")
  @Transactional
  void verifyStripe(@PathVariable String id, @RequestBody StripeVerify body, HttpSession s) {
    var o = lock(id);
    String stored = (String) o.get("gateway_order");
    check(
        user(s).equals(o.get("email"))
            && "Stripe".equals(o.get("method"))
            && stored != null
            && stored.equals(body.session_id()),
        "Stripe session mismatch");
    var session = stripe.fetchSession(stored);
    captureStripe(o, session);
  }

  private void captureStripe(Map<String, Object> o, JsonNode session) {
    String id = (String) o.get("id");
    String pi = session.path("payment_intent").asText("");
    check(
        session.path("id").asText("").equals(o.get("gateway_order"))
            && id.equals(session.path("client_reference_id").asText(""))
            && session.path("amount_total").asLong() == ((Number) o.get("total")).longValue() * 100L
            && "inr".equalsIgnoreCase(session.path("currency").asText(""))
            && "paid".equalsIgnoreCase(session.path("payment_status").asText(""))
            && pi.startsWith("pi_"),
        "Stripe payment has not been completed for this order");
    if (pi.equals(o.get("gateway_payment"))) return;
    check(o.get("gateway_payment") == null, "Payment already recorded");
    boolean late = "Cancelled".equals(o.get("status"));
    if (!late && o.get("expires") != null && ((Timestamp) o.get("expires")).toInstant().isBefore(Instant.now())) {
      release(o, "Expired");
      late = true;
    }
    db.update("update purchases set gateway_payment=?,expires=null,updated=current_timestamp where id=?", pi, id);
    recordPayment(
        id,
        Objects.toString(o.get("email"), ""),
        "Stripe",
        (String) o.get("gateway_order"),
        pi,
        null,
        ((Number) o.get("total")).intValue(),
        late ? "Late capture" : "Captured",
        "Stripe Checkout",
        late ? "Captured after reservation expiry — refund queued" : "Verified Stripe test payment");
    if (late) {
      initiate(id);
      return;
    }
    inventory(id, false, true);
    db.update("update purchases set status='Confirmed',payment='Captured',updated=current_timestamp where id=?", id);
    event(id);
  }

  @PostMapping("/payments/stripe/webhook")
  @Transactional
  void stripeWebhook(
      @RequestHeader("Stripe-Signature") String signature,
      @RequestBody byte[] data)
      throws Exception {
    stripe.verifyWebhook(data, signature);
    JsonNode body = json.readTree(data);
    String eid = body.path("id").asText("");
    check(Catalog.valid(eid, 160), "Missing Stripe event id");
    String type = body.path("type").asText("");
    if (!Set.of("checkout.session.completed", "checkout.session.expired").contains(type)) return;
    if (!db.queryForList("select event_id from webhook_log where event_id=?", eid).isEmpty()) return;
    JsonNode obj = body.path("data").path("object");
    String sid = obj.path("id").asText("");
    var rows = db.queryForList("select * from purchases where gateway_order=? for update", sid);
    if (!rows.isEmpty()) {
      var o = rows.getFirst();
      if ("checkout.session.completed".equals(type)) captureStripe(o, obj);
      else if ("checkout.session.expired".equals(type) && "Pending".equals(o.get("status")))
        release(o, "Expired");
    }
    db.update("insert into webhook_log(event_id) values(?)", eid);
  }

  @PostMapping("/admin/refunds/{id}")
  @Transactional
  void refund(@PathVariable String id, @RequestBody Reason receipt, HttpSession s) {
    requireAdmin(s);
    var o = lock(id);
    check("Refund Initiated".equals(o.get("status")), "Refund not pending");
    String actor = Objects.toString(s.getAttribute("email"), "admin");
    if ("Stripe".equals(o.get("method"))) {
      var r = stripe.refund((String) o.get("gateway_payment"), ((Number) o.get("total")).intValue(), id);
      String rid = r.path("id").asText("");
      String rstat = r.path("status").asText("");
      check(r.path("amount").asLong() == ((Number) o.get("total")).longValue() * 100L, "Refund mismatch");
      if ("succeeded".equals(rstat)) finalRefund(id, rid);
      else {
        String status = "failed".equals(rstat) ? "Refund failed" : "Refund processing";
        db.update(
            "update purchases set refund_id=?,payment=?,updated=current_timestamp where id=?",
            rid,
            status,
            id);
        recordPayment(
            id,
            Objects.toString(o.get("email"), ""),
            "Stripe",
            (String) o.get("gateway_order"),
            (String) o.get("gateway_payment"),
            rid,
            ((Number) o.get("total")).intValue(),
            status,
            "Stripe Refund",
            "Stripe refund status: " + rstat);
        event(id);
      }
      audit.record(actor, "REFUND_STRIPE", "ORDER", id, "re=" + rid + " status=" + rstat, "");
    } else if ("Razorpay".equals(o.get("method"))) {
      var r = gateway.refund((String) o.get("gateway_payment"), id, ((Number) o.get("total")).intValue());
      check(
          r.path("amount").asLong() == ((Number) o.get("total")).longValue() * 100L
              && r.path("payment_id").asText().equals(o.get("gateway_payment")),
          "Refund mismatch");
      if ("processed".equals(r.path("status").asText())) finalRefund(id, r.path("id").asText());
      else {
        String status = "failed".equals(r.path("status").asText()) ? "Refund failed" : "Refund processing";
        db.update(
            "update purchases set refund_id=?,payment=?,updated=current_timestamp where id=?",
            r.path("id").asText(),
            status,
            id);
        recordPayment(
            id,
            Objects.toString(o.get("email"), ""),
            "Razorpay",
            (String) o.get("gateway_order"),
            (String) o.get("gateway_payment"),
            r.path("id").asText(),
            ((Number) o.get("total")).intValue(),
            status,
            "",
            "Gateway refund check");
        event(id);
      }
      audit.record(actor, "REFUND_RAZORPAY", "ORDER", id, "rfnd=" + r.path("id").asText(), "");
    } else {
      check(Catalog.valid(receipt.reason, 80), "Enter the external refund receipt");
      finalRefund(id, receipt.reason);
      audit.record(actor, "REFUND_COD", "ORDER", id, "receipt=" + receipt.reason, "");
    }
  }

  void finalRefund(String id, String ref) {
    var o = lock(id);
    db.update(
        "update purchases set refund_id=?,status='Refunded',payment='Refunded',updated=current_timestamp where id=?",
        ref,
        id);
    recordPayment(
        id,
        Objects.toString(o.get("email"), ""),
        Objects.toString(o.get("method"), "COD"),
        (String) o.get("gateway_order"),
        (String) o.get("gateway_payment"),
        ref,
        ((Number) o.get("total")).intValue(),
        "Refunded",
        "",
        "Refund completed (" + ref + ")");
    event(id);
  }

  @Transactional
  @org.springframework.scheduling.annotation.Scheduled(fixedDelay = 30000)
  public void expire() {
    for (var o :
        db.queryForList(
            "select * from purchases where status='Pending' and expires<=current_timestamp order by"
                + " id for update"))
      release(o, "Expired");
  }
}
