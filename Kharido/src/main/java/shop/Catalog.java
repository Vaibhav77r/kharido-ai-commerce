package shop;

import static shop.Store.*;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api")
class Catalog {
  final JdbcTemplate db;
  final StringRedisTemplate redis;
  final MediaStorage media;
  final AuditService audit;

  Catalog(JdbcTemplate db, StringRedisTemplate redis, MediaStorage media, AuditService audit) {
    this.db = db;
    this.redis = redis;
    this.media = media;
    this.audit = audit;
  }

  static final String SELL =
      "case when deal_until>current_timestamp then cast(floor(price*(100-coalesce(deal_percent,10))/100.0) as integer) else price end";

  List<Map<String, Object>> list(boolean all) {
    return list(all, 0, 0);
  }

  List<Map<String, Object>> list(boolean all, int size, int page) {
    var rows =
        db.queryForList(
            "select p.*, "
                + SELL
                + " as selling, coalesce(r.rating,0) as rating,coalesce(r.votes,0) as votes,"
                + " coalesce(b.sales,0) as sales from products p left join (select"
                + " product,round(avg(stars),1) rating,count(*) votes from reviews where"
                + " hidden=false group by product) r on r.product=p.id left join (select"
                + " product,sum(qty) sales from order_lines l join purchases o on l.purchase=o.id"
                + " where status in ('Confirmed','Processing','Packed','Shipped','Out for"
                + " Delivery','Delivered') group by product) b on b.product=p.id "
                + (all ? "" : "where p.active=true")
                + " order by p.id"
                + (size > 0 ? " limit ? offset ?" : ""),
            size > 0 ? new Object[] {size, (long) page * size} : new Object[] {});
    if (rows.isEmpty()) return rows;
    String pageFilter =
        size > 0
            ? " where product in (" + String.join(",", Collections.nCopies(rows.size(), "?")) + ")"
            : "";
    Object[] ids = size > 0 ? rows.stream().map(p -> p.get("id")).toArray() : new Object[] {};
    Map<Integer, Map<String, Object>> index = new HashMap<>();
    for (var p : rows) {
      index.put(((Number) p.get("id")).intValue(), p);
      p.put("base", p.get("price"));
      p.put("price", p.remove("selling"));
      p.put("images", new ArrayList<>());
      p.put("variants", new ArrayList<>());
    }
    for (var photo :
        db.queryForList("select * from photos" + pageFilter + " order by position_no", ids)) {
      var p = index.get(((Number) photo.get("product")).intValue());
      if (p != null) ((List) p.get("images")).add(photo.get("url"));
    }
    for (var v : db.queryForList("select * from variants" + pageFilter + " order by label", ids)) {
      var p = index.get(((Number) v.get("product")).intValue());
      if (p != null) ((List) p.get("variants")).add(v);
    }
    return rows;
  }

  @GetMapping("/products/{id}")
  Map<String, Object> detail(@PathVariable int id) {
    return list(false).stream()
        .filter(p -> ((Number) p.get("id")).intValue() == id)
        .findFirst()
        .orElseThrow(
            () ->
                new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Product not found"));
  }

  @GetMapping("/products/{id}/reviews")
  List<Map<String, Object>> reviews(@PathVariable int id) {
    return db.queryForList(
        "select id,stars,body,author,sentiment,helpful_votes,created,case when email is null then"
            + " false else true end verified from reviews where product=? and hidden=false order"
            + " by id desc",
        id);
  }

  @PostMapping("/products/{id}/reviews/{reviewId}/helpful")
  Map<String, Object> helpful(@PathVariable int id, @PathVariable long reviewId) {
    check(
        db.update(
                "update reviews set helpful_votes=helpful_votes+1 where id=? and product=? and"
                    + " hidden=false",
                reviewId,
                id)
            == 1,
        "Review not found");
    Integer votes =
        db.queryForObject("select helpful_votes from reviews where id=?", Integer.class, reviewId);
    return Map.of("helpful_votes", votes == null ? 0 : votes);
  }

  record Review(int stars, String body) {}

  @PostMapping("/products/{id}/reviews")
  @Transactional
  void review(@PathVariable int id, @RequestBody Review r, HttpSession s) {
    String owner = user(s);
    check(r.stars >= 1 && r.stars <= 5 && valid(r.body, 800), "Choose stars and write a review");
    check(
        !db.queryForList(
                "select o.id from purchases o join order_lines l on l.purchase=o.id where product=?"
                    + " and email=? and status='Delivered'",
                id,
                owner)
            .isEmpty(),
        "Only delivered purchases can be reviewed");
    String name =
        db.queryForObject("select display_name from members where email=?", String.class, owner);
    String sentiment = SentimentService.classify(r.stars, r.body.trim());
    db.update("delete from reviews where product=? and email=?", id, owner);
    db.update(
        "insert into reviews(product,email,author,stars,body,sentiment) values(?,?,?,?,?,?)",
        id,
        owner,
        (name == null || name.isBlank()) ? "Verified buyer" : name,
        r.stars,
        r.body.trim(),
        sentiment);
  }

  static boolean valid(String value, int max) {
    return value != null && !value.isBlank() && value.length() <= max;
  }

  @PostMapping(value = "/admin/images", consumes = "multipart/form-data")
  Map<String, String> upload(@RequestParam MultipartFile file, HttpSession s, HttpServletRequest req)
      throws Exception {
    requireAdmin(s);
    String url = media.upload(file);
    audit.record(s, req, "IMAGE_UPLOAD", "MEDIA", url, "Uploaded via " + media.activeProvider());
    return Map.of("url", url, "storage", media.activeProvider());
  }

  @GetMapping(value = "/images/{key}", produces = "image/png")
  ResponseEntity<byte[]> image(@PathVariable UUID key) {
    return ResponseEntity.ok()
        .cacheControl(CacheControl.maxAge(Duration.ofDays(30)))
        .body(
            db.queryForObject("select bytes from media where id=?", byte[].class, key.toString()));
  }

  record Variant(String label, int stock) {}

  record Product(
      Integer id,
      String name,
      String category,
      String brand,
      String details,
      String specs,
      int price,
      int mrp,
      String deadline,
      List<String> images,
      List<Variant> variants,
      String subcategory,
      Integer deal_percent,
      Integer low_stock_threshold) {
    Product(
        Integer id,
        String name,
        String category,
        String brand,
        String details,
        String specs,
        int price,
        int mrp,
        String deadline,
        List<String> images,
        List<Variant> variants) {
      this(id, name, category, brand, details, specs, price, mrp, deadline, images, variants, "", 10, 5);
    }
  }

  @PostMapping("/admin/products")
  @Transactional
  Map<String, Integer> save(@RequestBody Product p, HttpSession s, HttpServletRequest req) {
    requireAdmin(s);
    check(
        valid(p.name, 120)
            && valid(p.category, 50)
            && valid(p.brand, 50)
            && valid(p.details, 500)
            && p.specs != null
            && p.specs.length() <= 900
            && p.price > 10
            && p.price <= 1000000
            && p.mrp >= p.price
            && p.images != null
            && !p.images.isEmpty()
            && p.images.size() <= 8
            && p.variants != null
            && !p.variants.isEmpty()
            && p.variants.size() <= 20,
        "Check prices, images and variants");
    int dealPct = p.deal_percent == null ? 10 : Math.max(0, Math.min(80, p.deal_percent));
    int threshold =
        p.low_stock_threshold == null ? 5 : Math.max(0, Math.min(1000, p.low_stock_threshold));
    String subcat = Objects.toString(p.subcategory, "").trim();
    check(subcat.length() <= 60, "Subcategory too long");
    int total = 0;
    var labels = new HashSet<String>();
    for (var v : p.variants) {
      check(
          valid(v.label, 50) && labels.add(v.label) && v.stock >= 0 && v.stock <= 100000,
          "Invalid or duplicate option");
      total += v.stock;
    }
    for (String url : p.images) check(media.validUrl(url), "Upload a valid product photo");
    taxonomy("categories", p.category);
    taxonomy("brands", p.brand);
    int id =
        p.id == null ? db.queryForObject("select nextval('product_seq')", Integer.class) : p.id;
    if (p.id == null) db.update("insert into products(id) values(?)", id);
    var locked = db.queryForMap("select reserved from products where id=? for update", id);
    check(((Number) locked.get("reserved")).intValue() == 0, "Wait for pending checkouts to finish");
    var until = valid(p.deadline, 40) ? Timestamp.from(Instant.parse(p.deadline)) : null;
    db.update(
        "update products set"
            + " name=?,category=?,subcategory=?,brand=?,details=?,specs=?,price=?,mrp=?,stock=?,"
            + "deal_until=?,deal_percent=?,low_stock_threshold=? where id=?",
        p.name,
        p.category,
        subcat,
        p.brand,
        p.details,
        p.specs,
        p.price,
        p.mrp,
        total,
        until,
        dealPct,
        threshold,
        id);
    db.update("delete from photos where product=?", id);
    int j = 0;
    for (String img : p.images) db.update("insert into photos values(?,?,?)", id, j++, img);
    for (String old :
        db.queryForList("select label from variants where product=?", String.class, id)) {
      if (!labels.contains(old)) {
        check(
            db.queryForList("select product from order_lines where product=? and label=?", id, old)
                .isEmpty(),
            "An ordered option must be retained. Set stock to zero.");
        db.update("delete from basket where product=? and label=?", id, old);
        db.update("delete from variants where product=? and label=?", id, old);
      }
    }
    for (var v : p.variants)
      if (db.update("update variants set stock=? where product=? and label=?", v.stock, id, v.label)
          == 0) db.update("insert into variants values(?,?,?)", id, v.label, v.stock);
    audit.record(
        s,
        req,
        p.id == null ? "PRODUCT_CREATE" : "PRODUCT_UPDATE",
        "PRODUCT",
        String.valueOf(id),
        p.name + " (INR " + p.price + ", stock " + total + ")");
    return Map.of("id", id);
  }

  record Taxonomy(String type, String name, String rename) {}

  @PostMapping("/admin/taxonomy")
  @Transactional
  void manage(@RequestBody Taxonomy t, HttpSession s, HttpServletRequest req) {
    requireAdmin(s);
    check(Set.of("brand", "category").contains(t.type) && valid(t.name, 50), "Choose a name");
    String table = t.type.equals("brand") ? "brands" : "categories";
    if (t.rename == null) {
      taxonomy(table, t.name);
      audit.record(s, req, "TAXONOMY_ADD", t.type.toUpperCase(Locale.ROOT), t.name, "Added " + t.type);
      return;
    }
    if (!t.rename.isBlank()) {
      check(valid(t.rename, 50) && !t.rename.equals(t.name), "Enter a different name");
      taxonomy(table, t.rename);
      db.update("update products set " + t.type + "=? where " + t.type + "=?", t.rename, t.name);
      audit.record(s, req, "TAXONOMY_RENAME", t.type.toUpperCase(Locale.ROOT), t.name, "Renamed to " + t.rename);
    }
    check(
        db.queryForList("select id from products where " + t.type + "=?", t.name).isEmpty(),
        "This name is still in use");
    db.update("delete from " + table + " where name=?", t.name);
    if (t.rename.isBlank()) {
      audit.record(s, req, "TAXONOMY_DELETE", t.type.toUpperCase(Locale.ROOT), t.name, "Deleted unused " + t.type);
    }
  }

  private void taxonomy(String table, String name) {
    if (db.queryForList("select name from " + table + " where name=?", name).isEmpty())
      db.update("insert into " + table + " values(?)", name);
  }

  record Bulk(List<Integer> ids, String action, String deadline, Integer percent) {}

  @PostMapping("/admin/bulk")
  @Transactional
  void bulk(@RequestBody Bulk b, HttpSession s, HttpServletRequest req) {
    requireAdmin(s);
    check(b.ids != null && !b.ids.isEmpty() && b.ids.size() <= 200, "Select products");
    int dealPct = b.percent == null ? 10 : Math.max(1, Math.min(80, b.percent));
    for (int id : new TreeSet<>(b.ids))
      switch (b.action) {
        case "Archive", "Restore" ->
            db.update("update products set active=? where id=?", b.action.equals("Restore"), id);
        case "Sale", "End sale" ->
            db.update(
                "update products set deal_until=?, deal_percent=? where id=?",
                b.action.equals("Sale") ? Timestamp.from(Instant.parse(b.deadline)) : null,
                b.action.equals("Sale") ? dealPct : 10,
                id);
        default -> check(false, "Invalid action");
      }
    audit.record(
        s,
        req,
        "BULK_" + b.action.toUpperCase(Locale.ROOT).replace(' ', '_'),
        "PRODUCT",
        b.ids.size() + " items",
        "ids=" + b.ids.stream().limit(10).toList());
  }

  record Coupon(
      String code,
      int percent,
      int minimum,
      String expires,
      boolean active,
      String description,
      Integer max_discount,
      Integer usage_limit) {}

  @PostMapping("/admin/coupons")
  @Transactional
  void coupon(@RequestBody Coupon c, HttpSession s, HttpServletRequest req) {
    requireAdmin(s);
    check(
        c.code != null
            && c.code.matches("[A-Z0-9_-]{3,30}")
            && c.minimum >= 0
            && c.percent >= 1
            && c.percent <= 80,
        "Invalid coupon");
    var until = Timestamp.from(Instant.parse(c.expires));
    String desc = Objects.toString(c.description, "").trim();
    if (desc.length() > 140) desc = desc.substring(0, 140);
    int maxDisc = c.max_discount == null ? 0 : Math.max(0, c.max_discount);
    int limit = c.usage_limit == null ? 0 : Math.max(0, c.usage_limit);
    if (db.update(
            "update coupons set percent_off=?,minimum=?,expires=?,active=?,description=?,"
                + "max_discount=?,usage_limit=? where code=?",
            c.percent,
            c.minimum,
            until,
            c.active,
            desc,
            maxDisc,
            limit,
            c.code)
        == 0)
      db.update(
          "insert into coupons(code,percent_off,minimum,expires,active,description,max_discount,usage_limit,used_count)"
              + " values(?,?,?,?,?,?,?,?,0)",
          c.code,
          c.percent,
          c.minimum,
          until,
          c.active,
          desc,
          maxDisc,
          limit);
    audit.record(
        s,
        req,
        "COUPON_SAVE",
        "COUPON",
        c.code,
        c.percent + "% off min INR " + c.minimum + " active=" + c.active);
  }

  @GetMapping("/admin")
  Map<String, Object> dashboard(HttpSession s) {
    requireAdmin(s);
    return Map.of(
        "products",
        list(true),
        "coupons",
        db.queryForList("select * from coupons order by code"),
        "customers",
        db.queryForList(
            "select email,display_name,points,active,staff,role,email_verified,created from members"
                + " order by email"),
        "categories",
        db.queryForList("select name from categories order by name", String.class),
        "brands",
        db.queryForList("select name from brands order by name", String.class),
        "subcategories",
        db.queryForList(
            "select distinct subcategory from products where subcategory<>'' order by subcategory",
            String.class));
  }

  @GetMapping("/admin/low-stock")
  List<Map<String, Object>> lowStock(HttpSession s) {
    requireAdmin(s);
    return db.queryForList(
        "select id, name, category, brand, stock, reserved, low_stock_threshold from products"
            + " where active=true and stock <= coalesce(low_stock_threshold, 5) order by stock asc");
  }

  @GetMapping("/admin/analytics")
  Map<String, Object> analytics(
      @RequestParam(defaultValue = "7") int days, HttpSession s) {
    requireAdmin(s);
    int window = days == 30 ? 30 : 7;
    var allOrders =
        db.queryForList("select id,email,status,payment,method,total,created from purchases");
    var allLines =
        db.queryForList(
            "select l.purchase, l.product, l.qty, l.price, p.category, o.status, o.payment, o.created"
                + " from order_lines l join purchases o on o.id=l.purchase join products p on p.id=l.product");
    long deliveredRev = 0;
    long grossRev = 0;
    int pendingOrders = 0;
    int returnQueue = 0;
    Map<String, Integer> statusCounts = new LinkedHashMap<>();
    Map<String, Long> methodTotals = new LinkedHashMap<>();
    Map<String, Integer> customerValidOrders = new HashMap<>();
    Set<String> validStatuses = Set.of("Confirmed", "Processing", "Packed", "Shipped", "Out for Delivery", "Delivered");

    for (var o : allOrders) {
      String st = Objects.toString(o.get("status"), "");
      String pay = Objects.toString(o.get("payment"), "");
      String method = Objects.toString(o.get("method"), "Unknown");
      long tot = o.get("total") instanceof Number n ? n.longValue() : 0L;
      statusCounts.merge(st, 1, Integer::sum);
      if (Set.of("Pending", "Confirmed", "Processing", "Packed").contains(st)) pendingOrders++;
      if ("Refund Initiated".equals(st)) returnQueue++;
      if (validStatuses.contains(st)) {
        grossRev += tot;
        methodTotals.merge(method, tot, Long::sum);
        customerValidOrders.merge(Objects.toString(o.get("email"), ""), 1, Integer::sum);
      }
      if ("Delivered".equals(st) && Set.of("Collected", "Captured").contains(pay)) {
        deliveredRev += tot;
      }
    }

    LocalDate today = LocalDate.now();
    Map<LocalDate, Long> dayRev = new LinkedHashMap<>();
    Map<LocalDate, Integer> dayOrders = new LinkedHashMap<>();
    for (int i = window - 1; i >= 0; i--) {
      LocalDate d = today.minusDays(i);
      dayRev.put(d, 0L);
      dayOrders.put(d, 0);
    }
    for (var o : allOrders) {
      if (!(o.get("created") instanceof Timestamp ts)) continue;
      LocalDate d = ts.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
      if (!dayOrders.containsKey(d)) continue;
      dayOrders.merge(d, 1, Integer::sum);
      String st = Objects.toString(o.get("status"), "");
      if (validStatuses.contains(st)) {
        dayRev.merge(d, o.get("total") instanceof Number n ? n.longValue() : 0L, Long::sum);
      }
    }
    List<Map<String, Object>> series = new ArrayList<>();
    for (var d : dayOrders.keySet()) {
      series.add(
          Map.of(
              "date", d.toString(),
              "revenue", dayRev.getOrDefault(d, 0L),
              "orders", dayOrders.getOrDefault(d, 0)));
    }

    Map<String, Long> categoryRev = new LinkedHashMap<>();
    for (var l : allLines) {
      if (!validStatuses.contains(Objects.toString(l.get("status"), ""))) continue;
      String cat = Objects.toString(l.get("category"), "Other");
      long amt = ((Number) l.get("qty")).longValue() * ((Number) l.get("price")).longValue();
      categoryRev.merge(cat, amt, Long::sum);
    }
    List<Map<String, Object>> categories =
        categoryRev.entrySet().stream()
            .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
            .map(e -> Map.<String, Object>of("category", e.getKey(), "revenue", e.getValue()))
            .toList();

    Integer lowStockCount =
        db.queryForObject(
            "select count(*) from products where active=true and stock <= coalesce(low_stock_threshold, 5)",
            Integer.class);
    Integer newsletterCount =
        db.queryForObject("select count(*) from newsletter_subscribers", Integer.class);
    Integer pendingReturns =
        db.queryForObject(
            "select count(*) from purchases where status='Delivered' and return_reason is not null and returned=false",
            Integer.class);

    int repeatBuyers =
        (int) customerValidOrders.values().stream().filter(c -> c > 1).count();

    Map<String, Object> result = new LinkedHashMap<>();
    result.put("deliveredRevenue", deliveredRev);
    result.put("grossRevenue", grossRev);
    result.put("pendingOrders", pendingOrders);
    result.put("returnQueue", returnQueue + (pendingReturns == null ? 0 : pendingReturns));
    result.put("lowStockCount", lowStockCount == null ? 0 : lowStockCount);
    result.put("newsletterCount", newsletterCount == null ? 0 : newsletterCount);
    result.put("repeatBuyers", repeatBuyers);
    result.put("statusCounts", statusCounts);
    result.put("methodTotals", methodTotals);
    result.put("dailySeries", series);
    result.put("categoryRevenue", categories);
    return result;
  }

  @GetMapping("/offers")
  List<Map<String, Object>> offers() {
    return db.queryForList(
        "select code,percent_off,minimum,expires,description,max_discount,usage_limit,used_count"
            + " from coupons where active=true and expires>current_timestamp and (usage_limit=0 or"
            + " used_count<usage_limit) order by minimum");
  }

  @GetMapping("/trends")
  List<Integer> trend() {
    boolean cache = Updates.set("REDIS_URL");
    if (cache)
      try {
        var ids = redis.opsForValue().get("kharido:trending");
        if (ids != null && !ids.isBlank())
          return Arrays.stream(ids.split(",")).map(Integer::valueOf).toList();
      } catch (Exception ignored) {
      }
    var ids =
        db.queryForList(
            "select product from visits where viewed>? group by product order by count(*) desc,"
                + " max(viewed) desc limit 16",
            Integer.class,
            Timestamp.from(Instant.now().minus(Duration.ofDays(7))));
    if (cache && !ids.isEmpty())
      try {
        redis
            .opsForValue()
            .set(
                "kharido:trending",
                String.join(",", ids.stream().map(Object::toString).toList()),
                Duration.ofSeconds(60));
      } catch (Exception ignored) {
      }
    return ids;
  }
}
