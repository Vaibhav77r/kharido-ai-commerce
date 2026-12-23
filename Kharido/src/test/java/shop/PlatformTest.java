package shop;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;

@AutoConfigureMockMvc
@SpringBootTest(
    properties = "spring.datasource.url=jdbc:h2:mem:platform;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE")
class PlatformTest {
  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @Autowired JdbcTemplate db;
  @Autowired Orders orders;
  @Autowired Advisor advisor;

  private String csrf(MockHttpSession s) throws Exception {
    var r = mvc.perform(get("/api/session").session(s)).andExpect(status().isOk()).andReturn();
    return json.readTree(r.getResponse().getContentAsString()).get("token").asText();
  }

  @Test
  void healthAndNewsletterAndRateLimitHeaders() throws Exception {
    var s = new MockHttpSession();
    mvc.perform(get("/api/health"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"))
        .andExpect(jsonPath("$.ai").value("local-hybrid"));
    String tok = csrf(s);
    mvc.perform(
            post("/api/newsletter")
                .session(s)
                .header("X-CSRF-TOKEN", tok)
                .contentType("application/json")
                .content("{\"email\":\"deals@example.com\"}"))
        .andExpect(status().isOk())
        .andExpect(header().exists("X-RateLimit-Remaining"))
        .andExpect(jsonPath("$.subscribed").value(true));
    mvc.perform(
            post("/api/newsletter")
                .session(s)
                .header("X-CSRF-TOKEN", tok)
                .contentType("application/json")
                .content("{\"email\":\"deals@example.com\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.alreadySubscribed").value(true));
  }

  @Test
  void sentimentSummaryAndAiCompare() throws Exception {
    var res =
        mvc.perform(get("/api/products/13/summary"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.total").value(3))
            .andExpect(jsonPath("$.sentiment.positive").value(3))
            .andExpect(jsonPath("$.breakdown.length()").value(5))
            .andReturn();
    assertTrue(res.getResponse().getContentAsString().contains("Overwhelmingly positive"));

    var cmp = advisor.compare(new Advisor.CompareRequest(List.of(1, 3, 13)));
    assertNotNull(cmp.get("verdict"));
    assertNotNull(cmp.get("winners"));

    var fuzzy = advisor.recommend(new Advisor.Question("headphnes under 4000"));
    assertFalse(((List<?>) fuzzy.get("picks")).isEmpty());
  }

  @Test
  void expressShippingAndCouponCapAndReorder() throws Exception {
    var s = new MockHttpSession();
    String tok = csrf(s);
    mvc.perform(
            post("/api/register")
                .session(s)
                .header("X-CSRF-TOKEN", tok)
                .contentType("application/json")
                .content("{\"email\":\"shipper@demo.test\",\"password\":\"secure-pass-42\"}"))
        .andExpect(status().isOk());

    var stdQuote =
        orders.calculate(
            new Store.Checkout(
                UUID.randomUUID(),
                "123 Demo Street, Mumbai",
                null,
                List.of(new Store.Line(7, "Standard", 1)),
                "COD",
                "",
                0,
                null,
                "Standard"),
            "shipper@demo.test",
            false);
    assertEquals(59, stdQuote.delivery());

    var expQuote =
        orders.calculate(
            new Store.Checkout(
                UUID.randomUUID(),
                "123 Demo Street, Mumbai",
                null,
                List.of(new Store.Line(7, "Standard", 1)),
                "COD",
                "",
                0,
                null,
                "Express"),
            "shipper@demo.test",
            false);
    assertEquals(149, expQuote.delivery());

    var cappedQuote =
        orders.calculate(
            new Store.Checkout(
                UUID.randomUUID(),
                "123 Demo Street, Mumbai",
                null,
                List.of(new Store.Line(11, "Standard", 1)),
                "COD",
                "WELCOME15",
                0,
                null,
                "Express"),
            "shipper@demo.test",
            false);
    assertEquals(1500, cappedQuote.discount());
    assertEquals(0, cappedQuote.delivery());

    var created =
        orders.buy(
            new Store.Checkout(
                UUID.randomUUID(),
                "123 Demo Street, Mumbai",
                null,
                List.of(new Store.Line(7, "Standard", 1)),
                "COD",
                "",
                0,
                null,
                "Express"),
            "shipper@demo.test");
    String orderId = created.get("id");

    // Verify invoice PDF generates with new layout
    byte[] pdf =
        mvc.perform(get("/api/orders/" + orderId + "/invoice").session(s))
            .andExpect(status().isOk())
            .andExpect(content().contentType("application/pdf"))
            .andReturn()
            .getResponse()
            .getContentAsByteArray();
    assertTrue(pdf.length > 800);
    assertEquals('%', (char) pdf[0]);
    assertEquals('P', (char) pdf[1]);

    // Reorder restores line to customer's basket
    mvc.perform(post("/api/orders/" + orderId + "/reorder").session(s).header("X-CSRF-TOKEN", tok))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.added").value(1));
  }

  @Test
  void adminAnalyticsTransactionsAuditAndModeration() throws Exception {
    var admin = new MockHttpSession();
    admin.setAttribute("email", "admin");
    admin.setAttribute("role", "ADMIN");
    String tok = csrf(admin);

    var created =
        orders.buy(
            new Store.Checkout(
                UUID.randomUUID(),
                "42 Market Lane, Pune",
                null,
                List.of(new Store.Line(1, "Standard", 1)),
                "COD",
                "",
                0,
                null,
                "Standard"),
            "analytics@demo.test");
    String orderId = created.get("id");

    mvc.perform(
            post("/api/admin/orders/" + orderId + "/shipping")
                .session(admin)
                .header("X-CSRF-TOKEN", tok)
                .contentType("application/json")
                .content("{\"carrier\":\"BlueDart\",\"trackingNumber\":\"BD123456789\"}"))
        .andExpect(status().isOk());

    mvc.perform(get("/api/admin/analytics?days=7").session(admin))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.dailySeries.length()").value(7))
        .andExpect(jsonPath("$.grossRevenue").isNumber());

    mvc.perform(get("/api/admin/transactions").session(admin))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].provider").exists());

    mvc.perform(get("/api/admin/audit").session(admin))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].action").value("SHIPPING_UPDATE"));

    mvc.perform(get("/api/admin/orders/export").session(admin))
        .andExpect(status().isOk())
        .andExpect(content().string(org.hamcrest.Matchers.containsString("BlueDart")));

    // Hide a seeded review and confirm it is hidden from public reviews API
    Long reviewId =
        db.queryForObject("select id from reviews where product=13 limit 1", Long.class);
    mvc.perform(
            post("/api/admin/reviews/" + reviewId)
                .session(admin)
                .header("X-CSRF-TOKEN", tok)
                .contentType("application/json")
                .content("{\"action\":\"hide\"}"))
        .andExpect(status().isOk());
    var visible =
        mvc.perform(get("/api/products/13/reviews"))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    assertEquals(2, json.readTree(visible).size());

    // Restore review so other tests see all 3 seeded reviews
    mvc.perform(
            post("/api/admin/reviews/" + reviewId)
                .session(admin)
                .header("X-CSRF-TOKEN", tok)
                .contentType("application/json")
                .content("{\"action\":\"show\"}"))
        .andExpect(status().isOk());

    // Points clamping: negative delta never drops points below 0
    db.update("insert into members(email,hash,points) values('clamp@demo.test','x',5)");
    orders.reward(Map.of("email", "clamp@demo.test", "total", 50000), -1);
    Integer pts =
        db.queryForObject("select points from members where email='clamp@demo.test'", Integer.class);
    assertEquals(0, pts);
  }

  @Test
  void envLoaderAndShippingAndPincodeValidation() throws Exception {
    java.nio.file.Path tmp = java.nio.file.Files.createTempFile("kharido-env", ".env");
    try {
      java.nio.file.Files.writeString(
          tmp,
          "# comment line\n"
              + "TEST_KHARIDO_KEY=\"hello-world\"\n"
              + "export TEST_KHARIDO_QUOTED='single'\n");
      EnvLoader.clearCacheForTest();
      EnvLoader.parseFile(tmp);
      assertEquals("hello-world", EnvLoader.get("TEST_KHARIDO_KEY"));
      assertEquals("single", EnvLoader.get("TEST_KHARIDO_QUOTED"));
    } finally {
      EnvLoader.clearCacheForTest();
      java.nio.file.Files.deleteIfExists(tmp);
    }

    mvc.perform(get("/api/shipping/estimate?pin=400001"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.serviceable").value(true))
        .andExpect(jsonPath("$.pin").value("400001"));

    mvc.perform(get("/api/shipping/estimate?pin=012"))
        .andExpect(status().isBadRequest());

    mvc.perform(get("/api/address/pincode/bad"))
        .andExpect(status().isBadRequest());

    var s = new MockHttpSession();
    String tok = csrf(s);
    mvc.perform(
            post("/api/register")
                .session(s)
                .header("X-CSRF-TOKEN", tok)
                .contentType("application/json")
                .content("{\"email\":\"tracker@demo.test\",\"password\":\"secure-pass-42\"}"))
        .andExpect(status().isOk());
    var created =
        orders.buy(
            new Store.Checkout(
                UUID.randomUUID(),
                "12 Marine Drive, Mumbai",
                null,
                List.of(new Store.Line(7, "Standard", 1)),
                "COD",
                "",
                0,
                null,
                "Standard"),
            "tracker@demo.test");
    mvc.perform(get("/api/orders/" + created.get("id") + "/tracking").session(s))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.mode").value("local-events"))
        .andExpect(jsonPath("$.status").value("Confirmed"));
  }

  @Test
  void stripeSignatureVerificationAndReplayProtection() throws Exception {
    byte[] payload = "{\"id\":\"evt_test_1\",\"type\":\"checkout.session.completed\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
    String secret = "whsec_test_secret_123";
    long now = java.time.Instant.now().getEpochSecond();

    var mac = javax.crypto.Mac.getInstance("HmacSHA256");
    mac.init(new javax.crypto.spec.SecretKeySpec(secret.getBytes(java.nio.charset.StandardCharsets.UTF_8), "HmacSHA256"));
    mac.update((now + ".").getBytes(java.nio.charset.StandardCharsets.UTF_8));
    String sig = java.util.HexFormat.of().formatHex(mac.doFinal(payload));
    String header = "t=" + now + ",v1=" + sig;

    // Valid signature passes
    assertDoesNotThrow(() -> StripeGateway.verifySignature(payload, header, secret, now));

    // Wrong signature rejected
    assertThrows(
        org.springframework.web.server.ResponseStatusException.class,
        () -> StripeGateway.verifySignature(payload, "t=" + now + ",v1=deadbeef", secret, now));

    // Expired timestamp (>300s replay) rejected
    assertThrows(
        org.springframework.web.server.ResponseStatusException.class,
        () -> StripeGateway.verifySignature(payload, header, secret, now + 305));

    // Tampered payload rejected
    byte[] tampered = "{\"id\":\"evt_test_1\",\"type\":\"refund\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8);
    assertThrows(
        org.springframework.web.server.ResponseStatusException.class,
        () -> StripeGateway.verifySignature(tampered, header, secret, now));
  }
}
