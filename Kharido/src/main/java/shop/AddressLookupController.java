package shop;

import static shop.Store.check;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestClient;

@RestController
@RequestMapping("/api")
class AddressLookupController {

  @GetMapping("/address/pincode/{pin}")
  Map<String, Object> lookup(@PathVariable String pin) {
    check(pin != null && pin.matches("[1-9]\\d{5}"), "Enter a valid 6-digit Indian PIN code");

    // 1. Prefer Google Maps Geocoding API when GOOGLE_MAPS_API_KEY is configured
    if (Updates.set("GOOGLE_MAPS_API_KEY")) {
      try {
        var res =
            RestClient.create()
                .get()
                .uri(
                    "https://maps.googleapis.com/maps/api/geocode/json?address={pin},India&key={key}",
                    pin,
                    EnvLoader.get("GOOGLE_MAPS_API_KEY"))
                .retrieve()
                .body(JsonNode.class);
        if (res != null && "OK".equals(res.path("status").asText())) {
          JsonNode first = res.path("results").path(0);
          String city = "";
          String state = "";
          String area = "";
          for (JsonNode c : first.path("address_components")) {
            String t = c.path("types").toString();
            if (t.contains("locality") || (city.isEmpty() && t.contains("administrative_area_level_2")))
              city = c.path("long_name").asText("");
            if (t.contains("administrative_area_level_1")) state = c.path("long_name").asText("");
            if (area.isEmpty() && (t.contains("sublocality") || t.contains("neighborhood")))
              area = c.path("long_name").asText("");
          }
          if (!city.isEmpty() || !state.isEmpty()) {
            return Map.of(
                "pin", pin,
                "found", true,
                "source", "google-maps",
                "area", area,
                "city", city,
                "state", state,
                "formatted", first.path("formatted_address").asText(""));
          }
        }
      } catch (Exception ignored) {
      }
    }

    // 2. Key-free public India Post PIN lookup fallback
    try {
      var res =
          RestClient.create()
              .get()
              .uri("https://api.postalpincode.in/pincode/{pin}", pin)
              .retrieve()
              .body(JsonNode.class);
      if (res != null && res.isArray() && !res.isEmpty()) {
        JsonNode entry = res.get(0);
        if ("Success".equals(entry.path("Status").asText())) {
          JsonNode po = entry.path("PostOffice").path(0);
          String area = po.path("Name").asText("");
          String city = po.path("District").asText("");
          String state = po.path("State").asText("");
          return Map.of(
              "pin", pin,
              "found", true,
              "source", "india-post",
              "area", area,
              "city", city,
              "state", state,
              "formatted", String.join(", ", List.of(area, city, state).stream().filter(s -> !s.isEmpty()).toList()));
        }
      }
    } catch (Exception ignored) {
    }

    return Map.of(
        "pin", pin,
        "found", false,
        "source", "offline",
        "message", "Could not auto-detect city/state right now. Enter address manually.");
  }
}
