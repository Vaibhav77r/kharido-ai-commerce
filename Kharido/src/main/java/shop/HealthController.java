package shop;

import static shop.Store.requireAdmin;

import jakarta.servlet.http.HttpSession;
import java.lang.management.ManagementFactory;
import java.util.*;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
class HealthController {
  final JdbcTemplate db;
  final StringRedisTemplate redis;
  final Gateway gateway;
  final Advisor advisor;
  final MediaStorage media;
  final ShippingClient shipping;
  final StripeGateway stripe;

  HealthController(
      JdbcTemplate db,
      StringRedisTemplate redis,
      Gateway gateway,
      Advisor advisor,
      MediaStorage media,
      ShippingClient shipping,
      StripeGateway stripe) {
    this.db = db;
    this.redis = redis;
    this.gateway = gateway;
    this.advisor = advisor;
    this.media = media;
    this.shipping = shipping;
    this.stripe = stripe;
  }

  @GetMapping("/health")
  ResponseEntity<Map<String, Object>> health() {
    boolean dbOk = false;
    String dbEngine = "unknown";
    try {
      Integer ping = db.queryForObject("select 1", Integer.class);
      dbOk = Integer.valueOf(1).equals(ping);
      dbEngine =
          db.execute(
              (org.springframework.jdbc.core.ConnectionCallback<String>)
                  con -> con.getMetaData().getDatabaseProductName());
    } catch (Exception ignored) {
    }
    String redisState = "disabled";
    if (Updates.set("REDIS_URL")) {
      try {
        var pong = redis.getConnectionFactory().getConnection().ping();
        redisState = "PONG".equalsIgnoreCase(pong) ? "up" : "degraded";
      } catch (Exception e) {
        redisState = "down";
      }
    }
    long uptimeSec = ManagementFactory.getRuntimeMXBean().getUptime() / 1000;
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("status", dbOk ? "UP" : "DOWN");
    body.put("database", dbOk ? "UP (" + dbEngine + ")" : "DOWN");
    body.put("redis", redisState);
    String payMode =
        (gateway.enabled() && stripe.enabled())
            ? "stripe+razorpay_test"
            : stripe.enabled()
                ? "stripe_test_ready"
                : gateway.enabled() ? "razorpay_test_ready" : "cod_only";
    body.put("payments", payMode);
    body.put("ai", advisor.activeProvider());
    body.put("storage", media.activeProvider());
    body.put("shipping", shipping.enabled() ? "shiprocket" : "local-estimate");
    body.put("envFileLoaded", EnvLoader.fileLoaded());
    body.put("uptimeSeconds", uptimeSec);
    body.put("java", System.getProperty("java.version"));
    return ResponseEntity.status(dbOk ? 200 : 503).body(body);
  }

  @GetMapping("/admin/integrations")
  Map<String, Object> integrations(HttpSession s) {
    requireAdmin(s);
    List<Map<String, Object>> services = new ArrayList<>();
    services.add(
        item(
            "Stripe Payments (Test Mode)",
            stripe.enabled(),
            stripe.enabled()
                ? "Test mode active (sk_test_) — no PAN required"
                : "Needs STRIPE_SECRET_KEY (sk_test_...) and STRIPE_WEBHOOK_SECRET (whsec_...)",
            "payments"));
    services.add(
        item(
            "Razorpay Payments",
            gateway.enabled(),
            gateway.enabled() ? "Test mode active (rzp_test_)" : "Needs RAZORPAY_KEY_ID, RAZORPAY_KEY_SECRET, RAZORPAY_WEBHOOK_SECRET",
            "payments"));
    services.add(
        item(
            "AI Shopping Assistant",
            !advisor.activeProvider().equals("local-hybrid"),
            "Active engine: " + advisor.activeProvider(),
            "ai"));
    services.add(
        item(
            "Redis Cache",
            Updates.set("REDIS_URL"),
            Updates.set("REDIS_URL") ? "Configured via REDIS_URL" : "Optional — using direct DB rankings",
            "cache"));
    services.add(
        item(
            "Email Delivery",
            Updates.set("RESEND_API_KEY") || Updates.set("SMTP_HOST"),
            Updates.set("RESEND_API_KEY")
                ? "Resend API configured"
                : Updates.set("SMTP_HOST") ? "SMTP STARTTLS configured" : "Set RESEND_API_KEY or SMTP_* vars",
            "email"));
    services.add(
        item(
            "SMS Notifications",
            Updates.set("TWILIO_SID") && Updates.set("TWILIO_TOKEN") && Updates.set("TWILIO_FROM"),
            Updates.set("TWILIO_SID") ? "Twilio configured" : "Optional — set TWILIO_SID, TWILIO_TOKEN, TWILIO_FROM",
            "sms"));
    services.add(
        item(
            "Image Storage",
            media.activeProvider().equals("cloudinary"),
            media.activeProvider().equals("cloudinary")
                ? "Cloudinary active"
                : "Database binary storage active (optional Cloudinary env vars)",
            "storage"));
    services.add(
        item(
            "Google Sign-In",
            Updates.set("GOOGLE_CLIENT_ID"),
            Updates.set("GOOGLE_CLIENT_ID") ? "OAuth client ID configured" : "Optional — set GOOGLE_CLIENT_ID",
            "auth"));
    services.add(
        item(
            "Shiprocket Shipping",
            shipping.enabled(),
            shipping.enabled()
                ? "Live courier serviceability & AWB tracking active"
                : "Optional — using local metro/standard ETA rules",
            "shipping"));
    services.add(
        item(
            "Google Maps Geocoding",
            Updates.set("GOOGLE_MAPS_API_KEY"),
            Updates.set("GOOGLE_MAPS_API_KEY")
                ? "Google Geocoding API active for PIN auto-fill"
                : "Using key-free India Post PIN lookup fallback",
            "maps"));
    services.add(
        item(
            ".env Auto-Loader",
            EnvLoader.fileLoaded(),
            EnvLoader.fileLoaded()
                ? "Loaded " + EnvLoader.loadedFileName() + " (OS env vars take precedence)"
                : "No .env file found in working directory — reading OS env vars",
            "config"));
    return Map.of("services", services);
  }

  private Map<String, Object> item(String name, boolean configured, String detail, String group) {
    return Map.of("name", name, "configured", configured, "detail", detail, "group", group);
  }
}
