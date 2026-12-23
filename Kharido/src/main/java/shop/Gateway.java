package shop;

import static shop.Store.check;

import com.fasterxml.jackson.databind.JsonNode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

@Component
class Gateway {
  private final String key = EnvLoader.get("RAZORPAY_KEY_ID"),
      secret = EnvLoader.get("RAZORPAY_KEY_SECRET"),
      webhook = EnvLoader.get("RAZORPAY_WEBHOOK_SECRET");
  final RestClient client;

  Gateway() {
    var factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(Duration.ofSeconds(4));
    factory.setReadTimeout(Duration.ofSeconds(8));
    client =
        RestClient.builder()
            .baseUrl("https://api.razorpay.com/v1")
            .requestFactory(factory)
            .defaultHeaders(
                h -> {
                  if (key != null && secret != null) h.setBasicAuth(key, secret);
                })
            .build();
  }

  String key() {
    return key;
  }

  boolean enabled() {
    return key != null
        && key.startsWith("rzp_test_")
        && secret != null
        && !secret.isBlank()
        && webhook != null
        && !webhook.isBlank();
  }

  static void verify(byte[] body, String signature, String secret) {
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
      if (MessageDigest.isEqual(mac.doFinal(body), HexFormat.of().parseHex(signature))) return;
    } catch (Exception ignored) {
    }
    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Signature rejected");
  }

  void checkout(String order, String payment, String signature) {
    check(enabled() && payment != null && payment.matches("pay_[A-Za-z0-9]+"), "Invalid payment");
    verify((order + "|" + payment).getBytes(StandardCharsets.UTF_8), signature, secret);
  }

  void webhook(byte[] body, String signature) {
    check(enabled(), "Test gateway disabled");
    verify(body, signature, webhook);
  }

  JsonNode call(String path, Map<String, Object> body) {
    check(enabled(), "Razorpay test keys have not been configured");
    try {
      return body == null
          ? client.get().uri(path).retrieve().body(JsonNode.class)
          : client
              .post()
              .uri(path)
              .contentType(MediaType.APPLICATION_JSON)
              .body(body)
              .retrieve()
              .body(JsonNode.class);
    } catch (Exception e) {
      throw new ResponseStatusException(
          HttpStatus.BAD_GATEWAY, "Payment provider unavailable. Check Orders before retrying.");
    }
  }

  String create(String order, int total) {
    JsonNode created =
        call("/orders", Map.of("amount", total * 100L, "currency", "INR", "receipt", order));
    String id = created.path("id").asText();
    check(id.matches("order_[A-Za-z0-9]+"), "Invalid gateway response");
    return id;
  }

  JsonNode payment(String id) {
    check(id.matches("pay_[A-Za-z0-9]+"), "Bad payment id");
    return call("/payments/" + id, null);
  }

  JsonNode refund(String payment, String receipt, int total) {
    var previous = call("/payments/" + payment + "/refunds", null);
    for (var item : previous.path("items"))
      if (receipt.equals(item.path("receipt").asText())) return item;
    return call(
        "/payments/" + payment + "/refund", Map.of("amount", total * 100L, "receipt", receipt));
  }
}
