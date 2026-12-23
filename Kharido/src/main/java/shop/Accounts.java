package shop;

import static shop.Catalog.valid;
import static shop.Store.*;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;

@RestController
@RequestMapping("/api")
class Accounts {
  final JdbcTemplate db;
  final Updates updates;
  final AuditService audit;
  final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder();

  Accounts(JdbcTemplate db, Updates updates, AuditService audit) {
    this.db = db;
    this.updates = updates;
    this.audit = audit;
  }

  record Profile(String name, String mobile) {}

  record Access(String email, boolean active, boolean staff, String role) {}

  record Address(String id, String label, String location, String pin, String phone) {}

  record Saved(List<Line> lines, List<Integer> likes) {}

  record Reset(String email, String password, String token) {}

  record Google(String credential) {}

  record RemindRequest(String email) {}

  record ReviewAction(String action) {}

  @PostMapping("/google")
  @Transactional
  void google(@RequestBody Google g, HttpServletRequest req) {
    check(Updates.set("GOOGLE_CLIENT_ID") && valid(g.credential, 4096), "Google is not configured");
    JsonNode identity;
    try {
      identity =
          RestClient.create()
              .get()
              .uri("https://oauth2.googleapis.com/tokeninfo?id_token={token}", g.credential)
              .retrieve()
              .body(JsonNode.class);
    } catch (Exception e) {
      throw new org.springframework.web.server.ResponseStatusException(
          org.springframework.http.HttpStatus.UNAUTHORIZED, "Google identity rejected");
    }
    String email = identity.path("email").asText().toLowerCase(Locale.ROOT);
    check(
        EnvLoader.get("GOOGLE_CLIENT_ID").equals(identity.path("aud").asText())
            && identity.path("email_verified").asBoolean()
            && Set.of("accounts.google.com", "https://accounts.google.com")
                .contains(identity.path("iss").asText())
            && identity.path("exp").asLong() > Instant.now().getEpochSecond()
            && email.contains("@")
            && valid(email, 150),
        "Invalid identity");
    if (db.queryForList("select email from members where email=?", email).isEmpty()) {
      db.update(
          "insert into members(email,hash,referral,role,email_verified) values(?,?,?,'CUSTOMER',true)",
          email,
          bcrypt.encode(Orders.uuid()),
          Orders.uuid().substring(0, 12));
    } else {
      db.update("update members set email_verified=true where email=?", email);
    }
    audit.record(email, "GOOGLE_LOGIN", "MEMBER", email, "Signed in via Google Identity", req.getRemoteAddr());
    begin(req, email, db);
  }

  static String sha256(String token) {
    try {
      return HexFormat.of()
          .formatHex(
              MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
  }

  static String hash(String token) {
    return sha256(token);
  }

  @PostMapping("/reset")
  @Transactional
  void reset(@RequestBody Reset r) {
    check(updates.mailConfigured(), "Email reset requires SMTP or Resend configuration");
    if (r.token != null && !r.token.isBlank()) {
      check(
          valid(r.password, 72)
              && r.password.length() >= 8
              && r.password.getBytes(StandardCharsets.UTF_8).length <= 72,
          "Use 8 to 72 password bytes");
      var rows =
          db.queryForList(
              "select email from resets where token_hash=? and expires>current_timestamp for"
                  + " update",
              String.class,
              sha256(r.token.trim()));
      check(!rows.isEmpty(), "Code expired or invalid");
      db.update(
          "update members set hash=?,revision=revision+1 where email=?",
          bcrypt.encode(r.password),
          rows.getFirst());
      db.update("delete from resets where email=?", rows.getFirst());
      audit.record(rows.getFirst(), "PASSWORD_RESET", "MEMBER", rows.getFirst(), "Password changed via reset token", "");
    } else {
      check(valid(r.email, 150), "Enter your email");
      String email = r.email.strip().toLowerCase(Locale.ROOT);
      if (db.queryForList("select email from members where email=? and active=true", email)
          .isEmpty()) return;
      String code = Orders.uuid();
      db.update("delete from resets where email=?", email);
      db.update(
          "insert into resets values(?,?,?)",
          sha256(code),
          email,
          Timestamp.from(Instant.now().plusSeconds(900)));
      updates.send(
          email,
          "Kharido password reset",
          "Enter this code within 15 minutes to reset your password. " + code);
    }
  }

  @GetMapping("/me")
  Map<String, Object> profile(HttpSession s) {
    String email = user(s);
    if (email.equals("admin"))
      return Map.of("profile", Map.of("display_name", "Store admin", "role", "ADMIN", "email_verified", true));
    var account =
        db.queryForMap(
            "select email,display_name,mobile,points,referral,role,email_verified,created from"
                + " members where email=?",
            email);
    if (account.get("referral") == null) {
      db.update(
          "update members set referral=? where email=? and referral is null",
          Orders.uuid().substring(0, 12),
          email);
      account.put(
          "referral",
          db.queryForObject("select referral from members where email=?", String.class, email));
    }
    return Map.of(
        "profile",
        account,
        "addresses",
        db.queryForList("select * from addresses where email=? order by label", email),
        "lines",
        db.queryForList(
            "select b.product,b.label,b.qty from basket b join products p on b.product=p.id where"
                + " b.email=? and p.active=true order by b.product,b.label",
            email),
        "likes",
        db.queryForList("select product from wishlist where email=?", Integer.class, email),
        "recent",
        db.queryForList(
            "select product from visits where email=? order by viewed desc limit 16",
            Integer.class,
            email),
        "bought",
        db.queryForList(
            "select l.product from order_lines l join purchases o on o.id=l.purchase where"
                + " o.email=? and o.status not in ('Cancelled','Pending','Refunded','Refund"
                + " Initiated') order by o.created desc limit 60",
            Integer.class,
            email),
        "references",
        db
            .queryForList("select provider,reference_id from payment_refs where email=?", email)
            .stream()
            .map(
                m ->
                    "Razorpay •••• "
                        + m.get("reference_id").toString().replaceFirst(".*(?=.{4}$)", ""))
            .toList(),
        "notifications",
        db.queryForList(
            "select e.id,e.purchase,e.status,e.payment,e.seen,e.created from events e join"
                + " purchases o on o.id=e.purchase where o.email=? order by e.id desc limit 40",
            email));
  }

  @PostMapping("/me")
  void profile(@RequestBody Profile p, HttpSession s) {
    check(
        valid(p.name, 80)
            && p.mobile != null
            && (p.mobile.isBlank() || p.mobile.matches("\\+91[6-9]\\d{9}")),
        "Enter your name and optional +91 phone number");
    db.update(
        "update members set display_name=?,mobile=? where email=?", p.name, p.mobile, user(s));
  }

  @PostMapping("/addresses")
  void address(@RequestBody Address a, HttpSession s) {
    check(
        valid(a.label, 32)
            && valid(a.location, 210)
            && a.location.trim().length() >= 8
            && a.pin != null
            && a.phone != null
            && a.phone.matches("[6-9]\\d{9}")
            && a.pin.matches("[1-9]\\d{5}"),
        "Enter complete address, PIN and 10-digit mobile");
    String u = user(s);
    if (a.id == null)
      db.update(
          "insert into addresses values(?,?,?,?,?,?)",
          Orders.uuid(),
          u,
          a.label,
          a.location,
          a.pin,
          a.phone);
    else
      check(
          db.update(
                  "update addresses set label=?,location=?,pin=?,phone=? where email=? and id=?",
                  a.label,
                  a.location,
                  a.pin,
                  a.phone,
                  u,
                  a.id)
              == 1,
          "Unknown address");
  }

  @PostMapping("/addresses/{id}/delete")
  void delete(@PathVariable UUID id, HttpSession s) {
    db.update("delete from addresses where id=? and email=?", id.toString(), user(s));
  }

  @PostMapping("/seen")
  void seen(HttpSession s) {
    db.update(
        "update events set seen=true where purchase in(select id from purchases where email=?)",
        user(s));
  }

  @PostMapping("/visit/{id}")
  @Transactional
  void visit(@PathVariable int id, HttpSession s) {
    String email = user(s);
    if ("admin".equals(email)) return;
    if (db.queryForList("select id from products where id=?", id).isEmpty()) return;
    db.update("delete from visits where email=? and product=?", email, id);
    db.update("insert into visits(email,product) values(?,?)", email, id);
  }

  @PostMapping("/saved")
  @Transactional
  void saved(@RequestBody Saved saved, HttpSession s) {
    String email = user(s);
    if ("admin".equals(email)) return;
    check(
        saved.lines != null
            && saved.lines.size() <= 50
            && saved.likes != null
            && saved.likes.size() <= 500,
        "Too many items");
    db.queryForList("select email from members where email=? for update", email);
    db.update("delete from basket where email=?", email);
    db.update("delete from wishlist where email=?", email);
    Map<String, Line> merged = new LinkedHashMap<>();
    for (var item : saved.lines) {
      if (item == null || item.qty() < 1 || !valid(item.label(), 50)) continue;
      String k = item.product() + "/" + item.label();
      int nextQty = Math.min(20, (merged.containsKey(k) ? merged.get(k).qty() : 0) + item.qty());
      merged.put(k, new Line(item.product(), item.label(), nextQty));
    }
    Timestamp now = Timestamp.from(Instant.now());
    for (var item : merged.values()) {
      boolean exists =
          !db.queryForList(
                  "select product from variants where product=? and label=?",
                  item.product(),
                  item.label())
              .isEmpty();
      if (exists) {
        db.update(
            "insert into basket(email,product,label,qty,updated) values(?,?,?,?,?)",
            email,
            item.product(),
            item.label(),
            item.qty(),
            now);
      }
    }
    for (Integer id : new HashSet<>(saved.likes)) {
      if (id != null && !db.queryForList("select id from products where id=?", id).isEmpty()) {
        db.update("insert into wishlist values(?,?)", email, id);
      }
    }
  }

  @PostMapping("/admin/access")
  void access(@RequestBody Access a, HttpSession s, HttpServletRequest req) {
    check("admin".equals(user(s)), "Only the store owner can change access");
    String role =
        a.role() != null && !a.role().isBlank()
            ? a.role().trim().toUpperCase(Locale.ROOT)
            : (a.staff() ? "STAFF" : "CUSTOMER");
    check(Set.of("CUSTOMER", "STAFF", "SELLER", "ADMIN").contains(role), "Invalid role");
    boolean staffFlag = a.staff() || "STAFF".equals(role) || "ADMIN".equals(role);
    check(
        db.update(
                "update members set staff=?,role=?,active=?,revision=revision+1 where email=?",
                staffFlag,
                role,
                a.active(),
                a.email())
            == 1,
        "Unknown member");
    audit.record(
        s,
        req,
        "ACCESS_UPDATE",
        "MEMBER",
        a.email(),
        "role=" + role + ", active=" + a.active());
  }

  @GetMapping("/admin/abandoned-carts")
  List<Map<String, Object>> abandonedCarts(HttpSession s) {
    requireAdmin(s);
    var rows =
        db.queryForList(
            "select b.email, count(*) as line_count, sum(b.qty) as unit_count,"
                + " sum(b.qty * ("
                + Catalog.SELL
                + ")) as cart_value, max(b.updated) as last_updated,"
                + " (select count(*) from abandoned_cart_reminders r where r.email=b.email) as reminders_sent"
                + " from basket b join products p on b.product=p.id where p.active=true"
                + " group by b.email order by last_updated desc");
    return rows;
  }

  @PostMapping("/admin/abandoned-carts/remind")
  @Transactional
  Map<String, Object> remindCart(@RequestBody RemindRequest r, HttpSession s, HttpServletRequest req) {
    requireAdmin(s);
    check(valid(r.email(), 150), "Select a customer");
    var items =
        db.queryForList(
            "select p.name, b.qty, ("
                + Catalog.SELL
                + ") as price from basket b join products p on b.product=p.id"
                + " where b.email=? and p.active=true",
            r.email());
    check(!items.isEmpty(), "Cart is empty");
    int value = 0;
    int units = 0;
    var summary = new StringBuilder();
    for (var it : items) {
      int q = ((Number) it.get("qty")).intValue();
      int pr = ((Number) it.get("price")).intValue();
      units += q;
      value += q * pr;
      summary.append("- ").append(q).append(" x ").append(it.get("name")).append(" (INR ").append(pr).append(")\n");
    }
    String channel = updates.mailConfigured() ? "email" : "none";
    String status = "skipped_no_mail";
    if (updates.mailConfigured()) {
      updates.send(
          r.email(),
          "Still thinking it over? Your Kharido cart is waiting",
          "You left " + units + " item(s) worth INR " + value + " in your Kharido cart:\n\n"
              + summary
              + "\nComplete checkout while stock lasts.");
      status = "sent";
    }
    db.update(
        "insert into abandoned_cart_reminders(email,item_count,cart_value,channel,status) values(?,?,?,?,?)",
        r.email(),
        units,
        value,
        channel,
        status);
    audit.record(s, req, "CART_REMINDER", "MEMBER", r.email(), "status=" + status + ", value=" + value);
    return Map.of(
        "status",
        status,
        "channel",
        channel,
        "message",
        "sent".equals(status)
            ? "Recovery reminder sent via email."
            : "Logged reminder. Configure SMTP_HOST or RESEND_API_KEY to send actual emails.");
  }

  @GetMapping("/admin/reviews")
  List<Map<String, Object>> allReviews(HttpSession s) {
    requireAdmin(s);
    return db.queryForList(
        "select r.id, r.product, p.name as product_name, r.author, r.email, r.stars, r.body,"
            + " r.sentiment, r.hidden, r.helpful_votes, r.created,"
            + " case when r.email is null then false else true end as verified"
            + " from reviews r join products p on r.product=p.id order by r.id desc limit 200");
  }

  @PostMapping("/admin/reviews/{id}")
  @Transactional
  void moderateReview(
      @PathVariable long id, @RequestBody ReviewAction a, HttpSession s, HttpServletRequest req) {
    requireAdmin(s);
    String act = Objects.toString(a.action(), "").toLowerCase(Locale.ROOT);
    switch (act) {
      case "hide" -> check(db.update("update reviews set hidden=true where id=?", id) == 1, "Review not found");
      case "show" -> check(db.update("update reviews set hidden=false where id=?", id) == 1, "Review not found");
      case "delete" -> check(db.update("delete from reviews where id=?", id) == 1, "Review not found");
      default -> check(false, "Invalid review action");
    }
    audit.record(s, req, "REVIEW_" + act.toUpperCase(Locale.ROOT), "REVIEW", String.valueOf(id), "Moderation action: " + act);
  }

  @GetMapping("/together/{id}")
  List<Integer> together(@PathVariable int id) {
    return db.queryForList(
        "select b.product from order_lines a join order_lines b on a.purchase=b.purchase join"
            + " purchases o on o.id=a.purchase where a.product=? and b.product<>? and o.status in"
            + " ('Confirmed','Processing','Packed','Shipped','Out for Delivery','Delivered') group"
            + " by b.product order by count(distinct b.purchase) desc limit 5",
        Integer.class,
        id,
        id);
  }
}
