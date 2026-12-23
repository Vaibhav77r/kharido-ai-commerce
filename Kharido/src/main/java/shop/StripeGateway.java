package shop;

import static shop.Store.check;

import com.fasterxml.jackson.databind.JsonNode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

@Component
class StripeGateway {
  private static final long MAX_TOLERANCE_SECONDS = 300L;
  private final String secretKey = EnvLoader.get("STRIPE_SECRET_KEY");
  private final String webhookSecret = EnvLoader.get("STRIPE_WEBHOOK_SECRET");
  final RestClient client;

  StripeGateway() {
    var factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(Duration.ofSeconds(5));
    factory.setReadTimeout(Duration.ofSeconds(10));
    client =
        RestClient.builder()
            .baseUrl("https://api.stripe.com/v1")
            .requestFactory(factory)
            .defaultHeaders(
                h -> {
                  if (secretKey != null && !secretKey.isBlank()) {
                    h.setBearerAuth(secretKey.trim());
                  }
                })
            .build();
  }

  boolean enabled() {
    return secretKey != null
        && secretKey.trim().startsWith("sk_test_")
        && webhookSecret != null
        && !webhookSecret.isBlank();
  }

  static void verifySignature(byte[] payload, String header, String secret, long nowEpochSeconds) {
    if (header == null || header.isBlank() || secret == null || secret.isBlank()) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Missing Stripe signature");
    }
    String timestamp = null;
    List<String> signatures = new ArrayList<>();
    for (String part : header.split(",")) {
      String[] kv = part.trim().split("=", 2);
      if (kv.length != 2) continue;
      if ("t".equals(kv[0])) timestamp = kv[1].trim();
      else if ("v1".equals(kv[0])) signatures.add(kv[1].trim());
    }
    if (timestamp == null || signatures.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Malformed Stripe signature");
    }
    long ts;
    try {
      ts = Long.parseLong(timestamp);
    } catch (NumberFormatException e) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Invalid Stripe timestamp");
    }
    if (Math.abs(nowEpochSeconds - ts) > MAX_TOLERANCE_SECONDS) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Expired Stripe webhook signature");
    }
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(secret.trim().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
      mac.update((timestamp + ".").getBytes(StandardCharsets.UTF_8));
      byte[] expected = mac.doFinal(payload);
      for (String sig : signatures) {
        try {
          if (MessageDigest.isEqual(expected, HexFormat.of().parseHex(sig))) return;
        } catch (IllegalArgumentException ignored) {
        }
      }
    } catch (Exception ignored) {
    }
    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Stripe signature rejected");
  }

  void verifyWebhook(byte[] payload, String header) {
    check(enabled(), "Stripe test gateway disabled");
    verifySignature(payload, header, webhookSecret, Instant.now().getEpochSecond());
  }

  JsonNode createCheckoutSession(String orderId, int amountInr, String email, String baseUrl) {
    check(enabled(), "Stripe test credentials are not configured");
    String safeBase =
        (baseUrl != null && (baseUrl.startsWith("http://") || baseUrl.startsWith("https://")))
            ? baseUrl.replaceAll("/+$", "")
            : "http://localhost:8080";
    MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
    form.add("mode", "payment");
    form.add("client_reference_id", orderId);
    form.add("metadata[order_id]", orderId);
    if (email != null && email.contains("@")) form.add("customer_email", email);
    form.add(
        "success_url",
        safeBase + "/?stripe_session={CHECKOUT_SESSION_ID}#orders/" + orderId);
    form.add("cancel_url", safeBase + "/#orders/" + orderId);
    form.add("line_items[0][quantity]", "1");
    form.add("line_items[0][price_data][currency]", "inr");
    form.add("line_items[0][price_data][unit_amount]", String.valueOf(amountInr * 100L));
    form.add("line_items[0][price_data][product_data][name]", "Kharido Order #" + orderId.substring(0, 8));
    try {
      JsonNode created =
          client
              .post()
              .uri("/checkout/sessions")
              .contentType(MediaType.APPLICATION_FORM_URLENCODED)
              .body(form)
              .retrieve()
              .body(JsonNode.class);
      String id = created == null ? "" : created.path("id").asText("");
      check(id.startsWith("cs_test_"), "Unexpected Stripe session response");
      return created;
    } catch (ResponseStatusException e) {
      throw e;
    } catch (Exception e) {
      throw new ResponseStatusException(
          HttpStatus.BAD_GATEWAY, "Stripe provider unavailable. Check Orders before retrying.");
    }
  }

  JsonNode fetchSession(String sessionId) {
    check(enabled() && sessionId != null && sessionId.matches("cs_test_[A-Za-z0-9_]+"), "Invalid Stripe session");
    try {
      return client.get().uri("/checkout/sessions/" + sessionId).retrieve().body(JsonNode.class);
    } catch (Exception e) {
      throw new ResponseStatusException(
          HttpStatus.BAD_GATEWAY, "Could not verify Stripe session right now.");
    }
  }

  JsonNode refund(String paymentIntentId, int amountInr, String orderId) {
    check(enabled() && paymentIntentId != null && paymentIntentId.startsWith("pi_"), "Invalid Stripe payment intent");
    MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
    form.add("payment_intent", paymentIntentId);
    form.add("amount", String.valueOf(amountInr * 100L));
    form.add("metadata[order_id]", orderId);
    try {
      return client
          .post()
          .uri("/refunds")
          .contentType(MediaType.APPLICATION_FORM_URLENCODED)
          .header("Idempotency-Key", "refund-" + orderId)
          .body(form)
          .retrieve()
          .body(JsonNode.class);
    } catch (Exception e) {
      throw new ResponseStatusException(
          HttpStatus.BAD_GATEWAY, "Stripe refund unavailable. Retry later.");
    }
  }
}
