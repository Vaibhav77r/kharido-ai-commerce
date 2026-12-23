package shop;

import static shop.Store.*;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
class AuditService {
  private static final Logger log = LoggerFactory.getLogger(AuditService.class);
  final JdbcTemplate db;

  AuditService(JdbcTemplate db) {
    this.db = db;
  }

  void record(
      String actor,
      String action,
      String entityType,
      String entityId,
      String details,
      String ip) {
    try {
      String safeActor = trim(actor, 150);
      String safeDetails = trim(details, 500);
      db.update(
          "insert into audit_logs(actor, action, entity_type, entity_id, details, ip)"
              + " values(?,?,?,?,?,?)",
          safeActor,
          trim(action, 60),
          trim(entityType, 40),
          trim(entityId, 100),
          safeDetails,
          trim(ip, 64));
      log.info(
          "audit action={} entity={}:{} actor={}",
          action,
          entityType,
          entityId,
          safeActor);
    } catch (Exception e) {
      log.warn("Could not persist audit entry for {}", action);
    }
  }

  void record(HttpSession s, HttpServletRequest req, String action, String type, String id, String details) {
    String actor = s == null ? "system" : Objects.toString(s.getAttribute("email"), "anonymous");
    String ip = req == null ? "" : Objects.toString(req.getRemoteAddr(), "");
    record(actor, action, type, id, details, ip);
  }

  static String trim(String v, int max) {
    String s = Objects.toString(v, "");
    return s.length() > max ? s.substring(0, max) : s;
  }

  @GetMapping("/admin/audit")
  List<Map<String, Object>> logs(
      @RequestParam(defaultValue = "") String action,
      @RequestParam(defaultValue = "100") int limit,
      HttpSession s) {
    requireAdmin(s);
    int safeLimit = Math.max(1, Math.min(limit, 300));
    if (action == null || action.isBlank()) {
      return db.queryForList(
          "select id, actor, action, entity_type, entity_id, details, ip, created"
              + " from audit_logs order by id desc limit ?",
          safeLimit);
    }
    return db.queryForList(
        "select id, actor, action, entity_type, entity_id, details, ip, created"
            + " from audit_logs where upper(action)=upper(?) order by id desc limit ?",
        action.trim(),
        safeLimit);
  }

  record SubscribeRequest(String email) {}

  @PostMapping("/newsletter")
  Map<String, Object> subscribe(@RequestBody SubscribeRequest req) {
    String email = Objects.toString(req.email(), "").trim().toLowerCase(Locale.ROOT);
    check(
        email.length() <= 150 && email.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+"),
        "Enter a valid email address");
    boolean exists =
        !db.queryForList("select email from newsletter_subscribers where email=?", email).isEmpty();
    if (!exists) db.update("insert into newsletter_subscribers(email) values(?)", email);
    return Map.of(
        "subscribed",
        true,
        "alreadySubscribed",
        exists,
        "message",
        exists
            ? "You are already subscribed to Kharido deals."
            : "Subscribed! Deal alerts are saved for this store.");
  }
}
