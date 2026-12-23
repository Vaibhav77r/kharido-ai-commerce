package shop;

import static org.junit.jupiter.api.Assertions.*;

import com.fasterxml.jackson.databind.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.web.server.ResponseStatusException;

@SpringBootTest(
    classes = {Store.class, PaymentTest.Config.class},
    properties =
        "spring.datasource.url=jdbc:h2:mem:payments;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE")
class PaymentTest {
  @TestConfiguration
  static class Config {
    @Bean
    @Primary
    Gateway testGateway() {
      return new Gateway() {
        @Override
        boolean enabled() {
          return true;
        }

        @Override
        String key() {
          return "test";
        }

        @Override
        String create(String id, int amount) {
          return "order_" + id.replace("-", "");
        }

        @Override
        void webhook(byte[] body, String signature) {
          verify(body, signature, "webhook_secret");
        }

        @Override
        void checkout(String order, String payment, String signature) {
          verify((order + "|" + payment).getBytes(), signature, "secret");
        }

        @Override
        JsonNode payment(String id) {
          return node;
        }

        @Override
        JsonNode refund(String pay, String receipt, int amount) {
          return new ObjectMapper()
              .valueToTree(
                  Map.of(
                      "amount",
                      amount * 100,
                      "payment_id",
                      pay,
                      "id",
                      "rfnd_123",
                      "status",
                      "processed"));
        }
      };
    }
  }

  @Autowired Orders service;
  @Autowired org.springframework.jdbc.core.JdbcTemplate db;
  @Autowired ObjectMapper mapper;
  static JsonNode node;
  MockHttpSession buyer, root;
  String id, gid, pid;
  int before;

  String sign(byte[] body, String secret) throws Exception {
    var mac = javax.crypto.Mac.getInstance("HmacSHA256");
    mac.init(new javax.crypto.spec.SecretKeySpec(secret.getBytes(), "HmacSHA256"));
    return HexFormat.of().formatHex(mac.doFinal(body));
  }

  int available() {
    return db.queryForObject("select stock from products where id=6", Integer.class);
  }

  @BeforeEach
  void setup() {
    buyer = new MockHttpSession();
    buyer.setAttribute("email", "buyer");
    root = new MockHttpSession();
    root.setAttribute("email", "admin");
    before = available();
    var req =
        new Store.Checkout(
            UUID.randomUUID(),
            "Test address",
            null,
            List.of(new Store.Line(6, "Standard", 1)),
            "Razorpay",
            "",
            0,
            1299);
    id = service.buy(req, "buyer").get("id");
    assertEquals(before - 1, available());
    gid = (String) service.start(id, buyer).get("order_id");
    pid = gid.replace("order_", "pay_");
    node =
        mapper.valueToTree(
            Map.of(
                "id",
                pid,
                "order_id",
                gid,
                "amount",
                129900,
                "currency",
                "INR",
                "status",
                "captured"));
  }

  Orders.Proof proof() throws Exception {
    return new Orders.Proof(pid, gid, sign((gid + "|" + pid).getBytes(), "secret"));
  }

  @Test
  void verifiedPaymentAndRefund() throws Exception {
    assertThrows(
        ResponseStatusException.class,
        () -> service.verify(id, new Orders.Proof(pid, gid, "bad"), buyer));
    service.verify(id, proof(), buyer);
    service.verify(id, proof(), buyer);
    assertEquals("Captured", service.detail(id, buyer).get("payment"));
    assertEquals(before - 1, available());
    service.transition(id, "Cancelled", "buyer", false, null);
    assertEquals("Refund Initiated", service.detail(id, buyer).get("status"));
    assertEquals(before, available());
    service.refund(id, new Orders.Reason(""), root);
    assertEquals("Refunded", service.detail(id, buyer).get("status"));
    assertThrows(
        ResponseStatusException.class, () -> service.refund(id, new Orders.Reason(""), root));
  }

  @Test
  void failureAndRetry() throws Exception {
    var payload =
        mapper.writeValueAsBytes(
            Map.of(
                "event", "payment.failed", "payload", Map.of("payment", Map.of("entity", node))));
    assertThrows(ResponseStatusException.class, () -> service.webhook("bad", pid, payload));
    assertEquals(before - 1, available());
    for (int i = 0; i < 2; i++) service.webhook(sign(payload, "webhook_secret"), pid, payload);
    assertEquals(before, available());
    assertEquals("Failed", service.detail(id, buyer).get("payment"));
  }

  @Test
  void expiryThenCapture() throws Exception {
    db.update("update purchases set expires=current_timestamp where id=?", id);
    service.expire();
    service.expire();
    assertEquals(before, available());
    service.verify(id, proof(), buyer);
    assertEquals("Refund Initiated", service.detail(id, buyer).get("status"));
    assertEquals(before, available());
  }

  @Test
  void wrongAmount() throws Exception {
    ((com.fasterxml.jackson.databind.node.ObjectNode) node).put("amount", 5);
    assertThrows(ResponseStatusException.class, () -> service.verify(id, proof(), buyer));
    assertEquals("Pending", service.detail(id, buyer).get("status"));
    service.transition(id, "Cancelled", "buyer", false, null);
  }
}
