package shop;

import static org.springframework.http.HttpStatus.*;

import jakarta.servlet.http.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@SpringBootApplication
@org.springframework.scheduling.annotation.EnableScheduling
@RestController
@RequestMapping("/api")
public class Store {
  public static void main(String[] args) {
    EnvLoader.load();
    SpringApplication.run(Store.class, args);
  }

  @Bean
  SecurityFilterChain security(HttpSecurity http) throws Exception {
    return http.csrf(c -> c.ignoringRequestMatchers("/api/payments/webhook", "/api/payments/stripe/webhook"))
        .headers(
            h ->
                h.contentTypeOptions(c -> {})
                    .frameOptions(f -> f.deny())
                    .referrerPolicy(
                        r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN))
                    .permissionsPolicyHeader(
                        p -> p.policy("camera=(), microphone=(), geolocation=(self)"))
                    .contentSecurityPolicy(
                        csp ->
                            csp.policyDirectives(
                                "default-src 'self'; "
                                    + "script-src 'self' https://checkout.razorpay.com https://accounts.google.com; "
                                    + "style-src 'self' 'unsafe-inline' https://accounts.google.com; "
                                    + "img-src 'self' data: blob: https://res.cloudinary.com https://lh3.googleusercontent.com https://*.razorpay.com; "
                                    + "font-src 'self' data:; "
                                    + "frame-src 'self' https://api.razorpay.com https://checkout.razorpay.com https://accounts.google.com; "
                                    + "connect-src 'self' ws: wss: https://api.razorpay.com https://lumberjack.razorpay.com https://accounts.google.com; "
                                    + "object-src 'none'; base-uri 'self'; frame-ancestors 'none'")))
        .authorizeHttpRequests(a -> a.anyRequest().permitAll())
        .build();
  }

  final JdbcTemplate db;
  final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
  final Orders orders;
  final Catalog catalog;
  final AuditService audit;
  final Updates updates;
  final Advisor advisor;
  final MediaStorage media;

  Store(
      JdbcTemplate db,
      Orders orders,
      Catalog catalog,
      AuditService audit,
      Updates updates,
      Advisor advisor,
      MediaStorage media) {
    this.db = db;
    this.orders = orders;
    this.catalog = catalog;
    this.audit = audit;
    this.updates = updates;
    this.advisor = advisor;
    this.media = media;
  }

  record Login(String email, String password, String referral) {}

  record Line(int product, String label, int qty) {}

  record Checkout(
      UUID key,
      String address,
      TreeMap<Integer, Integer> cart,
      List<Line> lines,
      String method,
      String coupon,
      int points,
      Integer expected,
      String shippingMethod) {
    Checkout(UUID key, String address, TreeMap<Integer, Integer> cart) {
      this(key, address, cart, null, "COD", null, 0, null, "Standard");
    }

    Checkout(
        UUID key,
        String address,
        TreeMap<Integer, Integer> cart,
        List<Line> lines,
        String method,
        String coupon,
        int points,
        Integer expected) {
      this(key, address, cart, lines, method, coupon, points, expected, "Standard");
    }

    List<Line> items() {
      if (lines != null) return lines;
      check(cart != null && !cart.containsValue(null), "Invalid cart");
      return cart.entrySet().stream()
          .map(e -> new Line(e.getKey(), "Standard", e.getValue()))
          .toList();
    }

    String shipping() {
      return "Express".equalsIgnoreCase(shippingMethod) ? "Express" : "Standard";
    }
  }

  record Change(String status) {}

  record Stock(int stock) {}

  record VerifyEmail(String token) {}

  static void check(boolean ok, String message) {
    if (!ok) throw new ResponseStatusException(BAD_REQUEST, message);
  }

  static String user(HttpSession s) {
    String u = (String) s.getAttribute("email");
    if (u == null) throw new ResponseStatusException(UNAUTHORIZED, "Sign in first");
    return u;
  }

  static boolean admin(HttpSession s) {
    return "admin".equals(s.getAttribute("email"))
        || Boolean.TRUE.equals(s.getAttribute("staff"))
        || "ADMIN".equals(s.getAttribute("role"))
        || "STAFF".equals(s.getAttribute("role"));
  }

  static boolean sellerOrAdmin(HttpSession s) {
    return admin(s) || "SELLER".equals(s.getAttribute("role"));
  }

  static void requireAdmin(HttpSession s) {
    if (!admin(s)) throw new ResponseStatusException(FORBIDDEN, "Admin only");
  }

  static boolean constantTimeEquals(String a, String b) {
    if (a == null || b == null || b.isBlank()) return false;
    return MessageDigest.isEqual(
        a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
  }

  @ExceptionHandler(ResponseStatusException.class)
  org.springframework.http.ResponseEntity<?> error(ResponseStatusException e) {
    return org.springframework.http.ResponseEntity.status(e.getStatusCode())
        .body(Map.of("message", Objects.toString(e.getReason(), "Request rejected")));
  }

  @GetMapping("/session")
  Map<String, Object> session(HttpSession s, CsrfToken token) {
    Map<String, Object> res = new LinkedHashMap<>();
    String email = Objects.toString(s.getAttribute("email"), "");
    res.put("email", email);
    res.put("token", token.getToken());
    res.put("admin", admin(s));
    res.put("root", "admin".equals(email));
    res.put("role", email.isEmpty() ? "" : "admin".equals(email) ? "ADMIN" : Objects.toString(s.getAttribute("role"), "CUSTOMER"));
    res.put("razorpay", orders.online());
    res.put("stripe", orders.stripeOnline());
    res.put("google", EnvLoader.getOrDefault("GOOGLE_CLIENT_ID", ""));
    res.put("mail", updates.mailConfigured());
    res.put("aiMode", advisor.activeProvider());
    res.put("storage", media.activeProvider());
    return res;
  }

  @PostMapping("/{action:login|register}")
  void login(@PathVariable String action, @RequestBody Login l, HttpServletRequest req) {
    String email = Objects.toString(l.email(), "").trim().toLowerCase(Locale.ROOT);
    String pass = Objects.toString(l.password(), "");
    check(
        pass.length() >= 8 && pass.getBytes(StandardCharsets.UTF_8).length <= 72,
        "Use 8–72 password bytes");
    if (action.equals("register")) {
      check(
          email.length() <= 150 && email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"),
          "Enter a valid email");
      try {
        String inviter = null;
        if (l.referral != null && !l.referral.isBlank()) {
          var refs =
              db.queryForList(
                  "select email from members where referral=? and active=true",
                  String.class,
                  l.referral.trim());
          check(!refs.isEmpty(), "Referral code not found");
          inviter = refs.getFirst();
        }
        String verifyCode = updates.mailConfigured() ? Orders.uuid() : null;
        db.update(
            "insert into members(email,hash,referral,invited_by,role,email_verified,verify_token_hash,verify_expires)"
                + " values(?,?,?,?,'CUSTOMER',false,?,?)",
            email,
            encoder.encode(pass),
            UUID.randomUUID().toString().substring(0, 12),
            inviter,
            verifyCode == null ? null : Accounts.sha256(verifyCode),
            verifyCode == null ? null : Timestamp.from(Instant.now().plusSeconds(86400)));
        if (verifyCode != null) {
          try {
            updates.send(
                email,
                "Verify your Kharido email",
                "Welcome to Kharido! Enter this verification code in My Account within 24 hours: "
                    + verifyCode);
          } catch (Exception ignored) {
          }
        }
        audit.record(email, "USER_REGISTER", "MEMBER", email, "New customer registered", req.getRemoteAddr());
      } catch (org.springframework.dao.DuplicateKeyException e) {
        throw new ResponseStatusException(CONFLICT, "Email already registered");
      }
    } else {
      boolean valid =
          email.equals("admin")
              ? constantTimeEquals(pass, EnvLoader.get("ADMIN_PASSWORD"))
              : db
                  .queryForList(
                      "select hash from members where email=? and active=true", String.class, email)
                  .stream()
                  .anyMatch(h -> encoder.matches(pass, h));
      if (!valid) {
        audit.record(email, "LOGIN_FAILED", "MEMBER", email, "Invalid credentials attempt", req.getRemoteAddr());
      }
      check(valid, "Invalid credentials");
      audit.record(email, "USER_LOGIN", "MEMBER", email, email.equals("admin") ? "Admin login" : "Member login", req.getRemoteAddr());
    }
    begin(req, email, db);
  }

  @PostMapping("/verify-email")
  @Transactional
  Map<String, Object> verifyEmail(@RequestBody VerifyEmail v, HttpSession s) {
    String email = user(s);
    check(Catalog.valid(v.token(), 80), "Enter the verification code");
    var rows =
        db.queryForList(
            "select email from members where email=? and verify_token_hash=? and"
                + " verify_expires>current_timestamp for update",
            String.class,
            email,
            Accounts.sha256(v.token().trim()));
    check(!rows.isEmpty(), "Verification code is invalid or expired");
    db.update(
        "update members set email_verified=true, verify_token_hash=null, verify_expires=null"
            + " where email=?",
        email);
    return Map.of("verified", true);
  }

  @PostMapping("/resend-verification")
  @Transactional
  Map<String, Object> resendVerification(HttpSession s) {
    String email = user(s);
    check(!"admin".equals(email), "Admin account does not require email verification");
    check(updates.mailConfigured(), "Email verification requires SMTP or Resend configuration");
    String code = Orders.uuid();
    db.update(
        "update members set verify_token_hash=?, verify_expires=? where email=?",
        Accounts.sha256(code),
        Timestamp.from(Instant.now().plusSeconds(86400)),
        email);
    updates.send(
        email,
        "Verify your Kharido email",
        "Your Kharido verification code (valid 24 hours): " + code);
    return Map.of("sent", true);
  }

  static void begin(HttpServletRequest req, String email, JdbcTemplate db) {
    var session = req.getSession();
    session.setAttribute("email", email);
    session.removeAttribute("staff");
    session.removeAttribute("role");
    if (!"admin".equals(email)) {
      var info = db.queryForMap("select staff,role,revision,active from members where email=?", email);
      check(Boolean.TRUE.equals(info.get("active")), "Account inactive");
      boolean staff = Boolean.TRUE.equals(info.get("staff"));
      String role = Objects.toString(info.get("role"), staff ? "STAFF" : "CUSTOMER");
      session.setAttribute("staff", staff || "STAFF".equals(role) || "ADMIN".equals(role));
      session.setAttribute("role", role);
      session.setAttribute("revision", info.get("revision"));
    } else {
      session.setAttribute("role", "ADMIN");
    }
    req.changeSessionId();
  }

  @PostMapping("/signout")
  void logout(HttpSession s) {
    s.invalidate();
  }

  @GetMapping("/products")
  List<Map<String, Object>> products() {
    return catalog.list(false);
  }

  @GetMapping(value = "/products", params = "page")
  List<Map<String, Object>> page(
      @RequestParam int page, @RequestParam(defaultValue = "20") int size) {
    check(page >= 0 && size > 0 && size <= 100, "Invalid page");
    return catalog.list(false, size, page);
  }

  @PostMapping("/stock/{id}")
  @Transactional
  void stock(@PathVariable int id, @RequestBody Stock value, HttpSession s) {
    requireAdmin(s);
    check(value.stock >= 0 && value.stock <= 100000, "Invalid stock");
    db.queryForList("select id from products where id=? for update", id);
    var variants = db.queryForList("select label from variants where product=?", String.class, id);
    check(variants.size() == 1, "Edit variant quantities from inventory");
    db.update("update products set stock=? where id=?", value.stock, id);
    db.update("update variants set stock=? where product=?", value.stock, id);
    audit.record(
        Objects.toString(s.getAttribute("email"), "admin"),
        "STOCK_UPDATE",
        "PRODUCT",
        String.valueOf(id),
        "Updated stock to " + value.stock,
        "");
  }

  @PostMapping("/orders")
  Map<String, String> buy(@RequestBody Checkout order, HttpSession s) {
    return orders.buy(order, user(s));
  }

  @GetMapping("/orders")
  List<Map<String, Object>> orders(HttpSession s) {
    return orders.list(user(s), admin(s), null);
  }

  @PostMapping("/orders/{id}")
  void change(@PathVariable String id, @RequestBody Change change, HttpSession s) {
    orders.transition(id, change.status, user(s), admin(s), null);
  }
}
