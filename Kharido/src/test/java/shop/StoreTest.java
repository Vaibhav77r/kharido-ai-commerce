package shop;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.web.server.ResponseStatusException;

@org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
@SpringBootTest(
    properties = "spring.datasource.url=jdbc:h2:mem:test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE")
class StoreTest {
  @Autowired Store store;
  @Autowired org.springframework.jdbc.core.JdbcTemplate db;
  @Autowired Advisor advisor;

  MockHttpSession session(String name) {
    var s = new MockHttpSession();
    s.setAttribute("email", name);
    return s;
  }

  Store.Checkout order(Map<Integer, Integer> cart) {
    return new Store.Checkout(UUID.randomUUID(), "Example street", new TreeMap<>(cart));
  }

  int stock(int id) {
    return db.queryForObject("select stock from products where id=?", Integer.class, id);
  }

  @Test
  void raceForFinalItem() throws Exception {
    db.update("update products set stock=1 where id=1");
    var start = new CyclicBarrier(2);
    try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
      Callable<Boolean> task =
          () -> {
            var s = session(UUID.randomUUID().toString());
            start.await();
            try {
              store.buy(order(Map.of(1, 1)), s);
              return true;
            } catch (ResponseStatusException e) {
              assertEquals(409, e.getStatusCode().value());
              return false;
            }
          };
      var a = executor.submit(task);
      var b = executor.submit(task);
      assertNotEquals(a.get(), b.get());
      assertEquals(0, stock(1));
    }
  }

  @Test
  void retryOwnershipAndRestock() {
    var s = session("owner");
    var o = order(Map.of(2, 2));
    var first = store.buy(o, s);
    assertEquals(first, store.buy(o, s));
    assertEquals(18, stock(2));
    String id = first.get("id");
    var cancel = new Store.Change("Cancelled");
    assertThrows(ResponseStatusException.class, () -> store.change(id, cancel, session("other")));
    store.change(id, cancel, s);
    assertEquals(20, stock(2));
    assertThrows(ResponseStatusException.class, () -> store.change(id, cancel, s));
    assertThrows(ResponseStatusException.class, () -> store.stock(2, new Store.Stock(1), s));
  }

  @Test
  void rollback() {
    assertThrows(
        ResponseStatusException.class,
        () -> store.buy(order(Map.of(3, 2, 999, 1)), session("test")));
    assertEquals(20, stock(3));
  }

  @Test
  void intent() {
    assertEquals("Cameras", new IntentModel().predict(Set.of("filming", "pictures")).orElseThrow());
  }

  @Test
  void budget() {
    var response = advisor.recommend(new Advisor.Question("earbuds under ₹1,800"));
    assertTrue(response.get("picks").toString().contains("Air Mini"));
    assertEquals(List.of(), advisor.recommend(new Advisor.Question("under 100")).get("picks"));
  }

  @Autowired org.springframework.test.web.servlet.MockMvc mvc;
  @Autowired com.fasterxml.jackson.databind.ObjectMapper json;

  @Test
  void sessionCsrfAndAccess() throws Exception {
    var res = mvc.perform(get("/api/session")).andExpect(status().isOk()).andReturn();
    String token = json.readTree(res.getResponse().getContentAsString()).get("token").asText();
    var session = (MockHttpSession) res.getRequest().getSession();
    String account = "{\"email\":\"api@demo.test\",\"password\":\"example-pass-93\"}";
    mvc.perform(
            post("/api/register").session(session).contentType("application/json").content(account))
        .andExpect(status().isForbidden());
    mvc.perform(
            post("/api/register")
                .session(session)
                .header("X-CSRF-TOKEN", token)
                .contentType("application/json")
                .content(account))
        .andExpect(status().isOk());
    mvc.perform(get("/api/admin").session(session)).andExpect(status().isForbidden());
    mvc.perform(get("/api/orders")).andExpect(status().isUnauthorized());
    mvc.perform(get("/api/me").session(session)).andExpect(status().isOk());
    db.update("update members set active=false,revision=revision+1 where email='api@demo.test'");
    mvc.perform(get("/api/me").session(session)).andExpect(status().isUnauthorized());
  }

  @Test
  void snapshotsAndOwnership() {
    var s = session("buyer-2");
    var o =
        new Store.Checkout(
            UUID.randomUUID(),
            "Test Address",
            null,
            List.of(new Store.Line(5, "Standard", 1)),
            "COD",
            "KHARIDO10",
            0,
            1980);
    String id = store.buy(o, s).get("id");
    var snapshot = store.orders(s).getFirst();
    assertEquals(1980, snapshot.get("total"));
    assertEquals(219, snapshot.get("discount"));
    assertEquals(0, store.orders(session("buyer-3")).size());
    assertThrows(
        ResponseStatusException.class, () -> store.change(id, new Store.Change("Processing"), s));
    assertThrows(
        ResponseStatusException.class,
        () -> store.change(id, new Store.Change("Delivered"), session("admin")));
  }

  @Test
  void wrongPriceCannotCommit() {
    var o =
        new Store.Checkout(
            UUID.randomUUID(),
            "Test Address",
            null,
            List.of(new Store.Line(7, "Standard", 1)),
            "COD",
            "",
            0,
            1);
    assertThrows(ResponseStatusException.class, () -> store.buy(o, session("buyer-4")));
    assertEquals(20, stock(7));
  }
}
