package shop;

import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.*;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.*;
import org.springframework.util.*;
import org.springframework.web.client.RestClient;
import org.springframework.web.socket.*;
import org.springframework.web.socket.config.annotation.*;
import org.springframework.web.socket.handler.TextWebSocketHandler;

@Component
@EnableWebSocket
class Updates extends TextWebSocketHandler implements WebSocketConfigurer {
  private static final Logger log = LoggerFactory.getLogger(Updates.class);
  final Set<WebSocketSession> sockets = java.util.concurrent.ConcurrentHashMap.newKeySet();
  final JdbcTemplate db;
  final JavaMailSender mail;

  Updates(JdbcTemplate db, JavaMailSender mail) {
    this.db = db;
    this.mail = mail;
  }

  public void registerWebSocketHandlers(WebSocketHandlerRegistry r) {
    r.addHandler(this, "/updates");
  }

  public void afterConnectionEstablished(WebSocketSession s) {
    sockets.add(s);
  }

  public void afterConnectionClosed(WebSocketSession s, CloseStatus status) {
    sockets.remove(s);
  }

  void afterCommit() {
    if (!TransactionSynchronizationManager.isSynchronizationActive()) {
      broadcast();
      return;
    }
    TransactionSynchronizationManager.registerSynchronization(
        new TransactionSynchronization() {
          public void afterCommit() {
            broadcast();
          }
        });
  }

  private void broadcast() {
    for (var socket : sockets) {
      try {
        if (!socket.isOpen()) {
          sockets.remove(socket);
          continue;
        }
        synchronized (socket) {
          socket.sendMessage(new TextMessage("refresh"));
        }
      } catch (Exception e) {
        sockets.remove(socket);
      }
    }
  }

  static boolean set(String v) {
    return EnvLoader.isSet(v);
  }

  boolean mailConfigured() {
    return set("RESEND_API_KEY") || set("SMTP_HOST");
  }

  void send(String to, String subject, String text) {
    if (set("RESEND_API_KEY")) {
      String from =
          set("RESEND_FROM")
              ? EnvLoader.get("RESEND_FROM")
              : set("SMTP_FROM") ? EnvLoader.get("SMTP_FROM") : "Kharido <onboarding@resend.dev>";
      RestClient.create()
          .post()
          .uri("https://api.resend.com/emails")
          .header("Authorization", "Bearer " + EnvLoader.get("RESEND_API_KEY").trim())
          .contentType(MediaType.APPLICATION_JSON)
          .body(Map.of("from", from, "to", List.of(to), "subject", subject, "text", text))
          .retrieve()
          .toBodilessEntity();
      return;
    }
    var msg = new SimpleMailMessage();
    msg.setTo(to);
    msg.setSubject(subject);
    msg.setText(text);
    msg.setFrom(set("SMTP_FROM") ? EnvLoader.get("SMTP_FROM") : EnvLoader.get("SMTP_USER"));
    mail.send(msg);
  }

  @Scheduled(fixedDelay = 25000)
  public void dispatch() {
    boolean sms = set("TWILIO_SID") && set("TWILIO_TOKEN") && set("TWILIO_FROM");
    if (!mailConfigured() && !sms) return;
    for (var e :
        db.queryForList(
            "select e.id,e.purchase,e.status,o.email,m.mobile from events e join purchases o on"
                + " o.id=e.purchase join members m on m.email=o.email where e.sent=false and"
                + " e.attempts<4 order by e.id limit 20")) {
      db.update("update events set attempts=attempts+1 where id=?", e.get("id"));
      String text =
          "Kharido order " + e.get("purchase").toString().substring(0, 8) + " · " + e.get("status");
      try {
        if (mailConfigured())
          send(
              (String) e.get("email"),
              text,
              text + ". Open My Orders in Kharido to track your shipment or download your invoice.");
        String mobile = Objects.toString(e.get("mobile"), "");
        if (sms && mobile.matches("\\+91[6-9]\\d{9}")) {
          var form = new LinkedMultiValueMap<String, String>();
          form.add("To", mobile);
          form.add("From", EnvLoader.get("TWILIO_FROM"));
          form.add("Body", text);
          RestClient.create()
              .post()
              .uri(
                  "https://api.twilio.com/2010-04-01/Accounts/"
                      + EnvLoader.get("TWILIO_SID")
                      + "/Messages.json")
              .headers(
                  h -> h.setBasicAuth(EnvLoader.get("TWILIO_SID"), EnvLoader.get("TWILIO_TOKEN")))
              .body(form)
              .retrieve()
              .toBodilessEntity();
        }
        db.update("update events set sent=true where id=?", e.get("id"));
      } catch (Exception ignored) {
        log.warn("Notification delivery deferred for event {}", e.get("id"));
      }
    }
  }
}
