package shop;

import static shop.Store.*;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.http.HttpSession;
import java.time.Instant;
import java.util.*;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;

@RestController
@RequestMapping("/api")
class ShippingClient {
  final Orders orders;
  private volatile String cachedToken;
  private volatile Instant tokenExpiry = Instant.EPOCH;

  ShippingClient(Orders orders) {
    this.orders = orders;
  }

  boolean enabled() {
    return Updates.set("SHIPROCKET_EMAIL") && Updates.set("SHIPROCKET_PASSWORD");
  }

  private synchronized String token() {
    if (cachedToken != null && Instant.now().isBefore(tokenExpiry)) return cachedToken;
    var res =
        RestClient.create()
            .post()
            .uri("https://apiv2.shiprocket.in/v1/external/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .body(
                Map.of(
                    "email", EnvLoader.get("SHIPROCKET_EMAIL"),
                    "password", EnvLoader.get("SHIPROCKET_PASSWORD")))
            .retrieve()
            .body(JsonNode.class);
    String tok = res == null ? "" : res.path("token").asText("");
    if (!tok.isBlank()) {
      cachedToken = tok;
      // Shiprocket tokens remain valid ~10 days; refresh conservatively every 24h
      tokenExpiry = Instant.now().plusSeconds(86400);
    }
    return tok;
  }

  @GetMapping("/shipping/estimate")
  Map<String, Object> estimate(
      @RequestParam String pin,
      @RequestParam(defaultValue = "0.5") double weight,
      @RequestParam(defaultValue = "false") boolean cod) {
    check(pin != null && pin.matches("[1-9]\\d{5}"), "Enter a valid 6-digit Indian PIN code");
    String pickup = EnvLoader.getOrDefault("SHIPROCKET_PICKUP_PIN", "560001");
    if (enabled()) {
      try {
        String tok = token();
        var res =
            RestClient.create()
                .get()
                .uri(
                    "https://apiv2.shiprocket.in/v1/external/courier/serviceability/"
                        + "?pickup_postcode={p}&delivery_postcode={d}&weight={w}&cod={c}",
                    pickup,
                    pin,
                    Math.max(0.2, Math.min(20.0, weight)),
                    cod ? 1 : 0)
                .header("Authorization", "Bearer " + tok)
                .retrieve()
                .body(JsonNode.class);
        JsonNode couriers = res == null ? null : res.path("data").path("available_courier_companies");
        if (couriers != null && couriers.isArray() && !couriers.isEmpty()) {
          JsonNode best = couriers.get(0);
          return Map.of(
              "pin", pin,
              "serviceable", true,
              "mode", "shiprocket",
              "courier", best.path("courier_name").asText("Courier"),
              "estimatedDays", best.path("estimated_delivery_days").asText("3-5"),
              "etd", best.path("etd").asText(""),
              "codAvailable", best.path("cod").asInt(1) == 1,
              "rate", Math.round(best.path("rate").asDouble(59)));
        }
      } catch (Exception ignored) {
      }
    }
    // Transparent deterministic fallback when Shiprocket credentials are unset or unreachable
    boolean metro =
        pin.startsWith("11")
            || pin.startsWith("40")
            || pin.startsWith("56")
            || pin.startsWith("60")
            || pin.startsWith("50")
            || pin.startsWith("70")
            || pin.startsWith("41");
    return Map.of(
        "pin", pin,
        "serviceable", true,
        "mode", "local-estimate",
        "courier", metro ? "Kharido Priority" : "Kharido Standard",
        "estimatedDays", metro ? "2-4" : "4-6",
        "codAvailable", true,
        "rate", 59);
  }

  @GetMapping("/orders/{id}/tracking")
  Map<String, Object> tracking(@PathVariable String id, HttpSession s) {
    var order = orders.detail(id, s);
    String awb = Objects.toString(order.get("tracking_number"), "").trim();
    if (enabled() && !awb.isEmpty()) {
      try {
        String tok = token();
        var res =
            RestClient.create()
                .get()
                .uri("https://apiv2.shiprocket.in/v1/external/courier/track/awb/{awb}", awb)
                .header("Authorization", "Bearer " + tok)
                .retrieve()
                .body(JsonNode.class);
        JsonNode data = res == null ? null : res.path("tracking_data");
        if (data != null && !data.isMissingNode()) {
          return Map.of(
              "mode", "shiprocket",
              "awb", awb,
              "carrier", Objects.toString(order.get("carrier"), "Shiprocket"),
              "status", data.path("shipment_track").path(0).path("current_status").asText(Objects.toString(order.get("status"), "")),
              "etd", data.path("etd").asText(""),
              "activities", data.path("shipment_track_activities"));
        }
      } catch (Exception ignored) {
      }
    }
    return Map.of(
        "mode", "local-events",
        "awb", awb,
        "carrier", Objects.toString(order.get("carrier"), ""),
        "status", Objects.toString(order.get("status"), ""),
        "events", order.get("events"));
  }
}
