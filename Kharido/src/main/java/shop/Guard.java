package shop;

import jakarta.servlet.http.*;
import java.util.*;
import java.util.concurrent.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.*;
import org.springframework.web.servlet.config.annotation.*;

@RestControllerAdvice
class Guard implements HandlerInterceptor, WebMvcConfigurer {
  private static final Logger log = LoggerFactory.getLogger(Guard.class);
  private static final int MAX_TRACKED_KEYS = 5000;
  final JdbcTemplate db;

  Guard(JdbcTemplate db) {
    this.db = db;
  }

  record Bucket(long windowStart, int count) {}

  private final Map<String, Bucket> limits = new ConcurrentHashMap<>();

  @org.springframework.scheduling.annotation.Scheduled(fixedDelay = 60000)
  public void reset() {
    long cutoff = System.currentTimeMillis() - 60_000L;
    limits.entrySet().removeIf(e -> e.getValue().windowStart() < cutoff);
  }

  public void addInterceptors(InterceptorRegistry r) {
    r.addInterceptor(this)
        .addPathPatterns("/api/**")
        .excludePathPatterns("/api/payments/webhook", "/api/payments/stripe/webhook", "/api/images/**", "/api/health");
  }

  public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) {
    String path = req.getRequestURI().substring(req.getContextPath().length());
    int max =
        path.matches("/api/(login|register|google|reset|verify-email|resend-verification)")
            ? 20
            : path.startsWith("/api/advice") ? 40 : 600;
    String key = req.getRemoteAddr() + ":" + max;
    long now = System.currentTimeMillis();
    if (limits.size() > MAX_TRACKED_KEYS && !limits.containsKey(key)) reset();
    Bucket updated =
        limits.compute(
            key,
            (k, prev) -> {
              if (prev == null || now - prev.windowStart() >= 60_000L) return new Bucket(now, 1);
              return new Bucket(prev.windowStart(), prev.count() + 1);
            });
    res.setIntHeader("X-RateLimit-Limit", max);
    res.setIntHeader("X-RateLimit-Remaining", Math.max(0, max - updated.count()));
    if (updated.count() > max) {
      res.setIntHeader("Retry-After", 60);
      throw new ResponseStatusException(
          HttpStatus.TOO_MANY_REQUESTS, "Slow down and try again in a minute");
    }
    var session = req.getSession(false);
    if (session != null
        && session.getAttribute("revision") != null
        && !"admin".equals(session.getAttribute("email"))) {
      var revisions =
          db.queryForList(
              "select revision from members where email=? and active=true",
              Integer.class,
              session.getAttribute("email"));
      if (revisions.isEmpty() || !revisions.getFirst().equals(session.getAttribute("revision"))) {
        session.invalidate();
        throw new ResponseStatusException(
            HttpStatus.UNAUTHORIZED, "Your session changed. Please reload.");
      }
    }
    if (path.startsWith("/api/admin/") || path.equals("/api/admin")) {
      if (session == null || !Store.admin(session))
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Admin access required");
    }
    return true;
  }

  @ExceptionHandler(ResponseStatusException.class)
  ResponseEntity<?> handle(ResponseStatusException e) {
    return ResponseEntity.status(e.getStatusCode())
        .body(Map.of("message", Objects.toString(e.getReason(), "Request rejected")));
  }

  @ExceptionHandler({
    org.springframework.dao.DataIntegrityViolationException.class,
    org.springframework.dao.EmptyResultDataAccessException.class,
    org.springframework.http.converter.HttpMessageNotReadableException.class,
    MissingRequestHeaderException.class,
    IllegalArgumentException.class,
    java.time.DateTimeException.class,
    org.springframework.web.multipart.MaxUploadSizeExceededException.class
  })
  ResponseEntity<?> invalid(Exception e) {
    return ResponseEntity.badRequest()
        .body(Map.of("message", "Check the submitted fields and try again."));
  }

  @ExceptionHandler(Exception.class)
  ResponseEntity<?> unexpected(Exception e) {
    log.error("Unhandled API error: {}", e.getClass().getSimpleName());
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
        .body(Map.of("message", "Something went wrong. Please retry."));
  }
}
