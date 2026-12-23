package shop;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import org.springframework.web.bind.annotation.*;

@RestController
class Advisor {
  final Catalog catalog;
  final IntentModel model = new IntentModel();
  final ObjectMapper json;
  final HttpClient http =
      HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
  private final Map<String, double[]> embeddingCache = new ConcurrentHashMap<>();

  Advisor(Catalog catalog, ObjectMapper json) {
    this.catalog = catalog;
    this.json = json;
  }

  record Question(String query, List<Map<String, String>> history) {
    Question(String query) {
      this(query, null);
    }
  }

  record CompareRequest(List<Integer> ids) {}

  static final Pattern BUDGET_MAX =
      Pattern.compile("(under|below|up to|max|within|less than) *₹? *(\\d+(?:\\.\\d+)?)(k?)");
  static final Pattern BUDGET_MIN =
      Pattern.compile("(above|over|more than|min|at least|from) *₹? *(\\d+(?:\\.\\d+)?)(k?)");
  static final Pattern BUDGET_RANGE =
      Pattern.compile("between *₹? *(\\d+(?:\\.\\d+)?)(k?) *(and|to|-) *₹? *(\\d+(?:\\.\\d+)?)(k?)");

  static final Set<String> STOP =
      Set.of(
          "", "a", "an", "i", "me", "the", "is", "are", "and", "for", "to", "with", "of", "in",
          "my", "on", "hours", "under", "below", "above", "between", "suggest", "find", "show",
          "give", "want", "need", "looking", "please", "some", "good", "best", "top", "can", "you");

  String activeProvider() {
    if (Updates.set("GEMINI_API_KEY")) return "gemini";
    if (Updates.set("OPENAI_API_KEY")) return "openai-compatible";
    if (Updates.set("OLLAMA_URL")) return "ollama";
    return "local-hybrid";
  }

  @GetMapping("/api/advice/status")
  Map<String, Object> status() {
    String provider = activeProvider();
    return Map.of(
        "provider", provider,
        "externalLlmConfigured", !"local-hybrid".equals(provider),
        "embeddingsConfigured", Updates.set("OLLAMA_URL") && Updates.set("EMBED_MODEL"),
        "note",
            "local-hybrid".equals(provider)
                ? "Running deterministic hybrid search (TF-IDF + Naive Bayes + fuzzy matching). Set GEMINI_API_KEY, OPENAI_API_KEY, or OLLAMA_URL for generative AI replies."
                : "Connected to " + provider + " for catalog-grounded shopping responses.");
  }

  static Set<String> words(String s) {
    var set = new HashSet<>(Arrays.asList(s.toLowerCase(Locale.ROOT).split("[^a-z0-9]+")));
    set.removeAll(STOP);
    return set;
  }

  static boolean nearMatch(String a, String b) {
    if (a.equals(b)) return true;
    if (a.length() < 4 || b.length() < 4 || Math.abs(a.length() - b.length()) > 2) return false;
    int m = a.length(), n = b.length();
    int[][] dp = new int[m + 1][n + 1];
    for (int i = 0; i <= m; i++) dp[i][0] = i;
    for (int j = 0; j <= n; j++) dp[0][j] = j;
    for (int i = 1; i <= m; i++) {
      for (int j = 1; j <= n; j++) {
        int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
        dp[i][j] = Math.min(Math.min(dp[i - 1][j] + 1, dp[i][j - 1] + 1), dp[i - 1][j - 1] + cost);
        if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
          dp[i][j] = Math.min(dp[i][j], dp[i - 2][j - 2] + 1);
        }
      }
    }
    int allowed = Math.max(m, n) >= 7 ? 2 : 1;
    return dp[m][n] <= allowed;
  }

  @PostMapping("/api/advice")
  Map<String, Object> recommend(@RequestBody Question question) {
    String raw = Objects.toString(question.query(), "").trim();
    String q = raw.toLowerCase(Locale.ROOT).replace(",", "");
    Store.check(!q.isBlank() && q.length() < 400, "Ask a shorter product question");

    double minCap = 0;
    double maxCap = Double.MAX_VALUE;
    var range = BUDGET_RANGE.matcher(q);
    if (range.find()) {
      minCap = Double.parseDouble(range.group(1)) * (range.group(2).isEmpty() ? 1 : 1000);
      maxCap = Double.parseDouble(range.group(4)) * (range.group(5).isEmpty() ? 1 : 1000);
      if (minCap > maxCap) {
        double tmp = minCap;
        minCap = maxCap;
        maxCap = tmp;
      }
    } else {
      var m = BUDGET_MAX.matcher(q);
      if (m.find()) maxCap = Double.parseDouble(m.group(2)) * (m.group(3).isEmpty() ? 1 : 1000);
      var mn = BUDGET_MIN.matcher(q);
      if (mn.find()) minCap = Double.parseDouble(mn.group(2)) * (mn.group(3).isEmpty() ? 1 : 1000);
    }

    String expanded =
        q.replace("earphones", "earbuds")
            .replace("headset", "headphones")
            .replace("headphone", "headphones")
            .replace("commute", "travel")
            .replace("school", "college")
            .replace("developer", "programming")
            .replace("coding", "programming")
            .replace("perfumes", "parfum fragrance perfume")
            .replace("perfume", "parfum fragrance perfume")
            .replace("shoes", "sneakers shoe footwear")
            .replace("shoe", "sneakers shoe footwear")
            .replace("mobile", "smartphone iphone")
            .replace("phone", "smartphone iphone")
            .replace("gift", "gift fragrance watch earbuds speaker headphones")
            .replace("bag ", "backpack ");

    boolean wantsBest = q.contains("best") || q.contains("top rated") || q.contains("highest rated");
    boolean wantsCompare = q.contains("compare") || q.contains(" vs ");
    var query = words(expanded);
    var products = catalog.list(false);
    var intent = model.predict(query);
    var docs =
        products.stream()
            .map(
                p ->
                    words(
                        p.get("brand")
                            + " "
                            + p.get("name")
                            + " "
                            + p.get("category")
                            + " "
                            + Objects.toString(p.get("subcategory"), "")
                            + " "
                            + p.get("details")))
            .toList();

    Map<String, Double> weights = new HashMap<>();
    for (var doc : docs) for (String word : doc) weights.merge(word, 1d, Double::sum);
    weights.replaceAll((k, v) -> Math.pow(1 + Math.log((docs.size() + 1) / (v + 1)), 2));
    Map<Integer, Double> scores = new HashMap<>();
    var similarities = semantic(q, products);

    String type =
        List.of(
                "laptop",
                "notebook",
                "headphones",
                "watch",
                "earbuds",
                "sneakers",
                "camera",
                "iphone",
                "smartphone",
                "speaker",
                "shirt",
                "keyboard",
                "mouse",
                "parfum")
            .stream()
            .filter(expanded::contains)
            .findFirst()
            .orElse("");

    for (int i = 0; i < docs.size(); i++) {
      var p = products.get(i);
      var doc = docs.get(i);
      double dot = 0;
      for (String w : doc) {
        if (query.contains(w)) dot += weights.get(w);
        else if (query.stream().anyMatch(qt -> nearMatch(qt, w))) dot += weights.get(w) * 0.65;
      }
      double norm = Math.sqrt(Math.max(1e-9, doc.stream().mapToDouble(weights::get).sum()));
      double ratingBonus =
          wantsBest ? ((Number) p.get("rating")).doubleValue() * 0.25 : ((Number) p.get("rating")).doubleValue() * 0.04;
      double typeBoost =
          !type.isEmpty() && doc.stream().anyMatch(w -> w.contains(type) || nearMatch(w, type)) ? 4.0 : 0.0;
      double intentBoost =
          dot == 0 && intent.filter(p.get("category")::equals).isPresent() ? 0.35 : 0.0;
      double semBoost = similarities.isEmpty() ? 0 : Math.max(0, similarities.get(i) - 0.35) * 3.0;
      scores.put(((Number) p.get("id")).intValue(), intentBoost + dot / norm + semBoost + typeBoost + ratingBonus);
    }

    boolean strictType =
        !type.isBlank()
            && products.stream().anyMatch(p -> scores.get(((Number) p.get("id")).intValue()) >= 4.0);
    final double lo = minCap;
    final double hi = maxCap;
    int limit = wantsCompare ? 4 : 4;
    var picks =
        products.stream()
            .filter(
                p ->
                    (!strictType || scores.get(((Number) p.get("id")).intValue()) >= 4.0)
                        && ((Number) p.get("stock")).intValue() > 0
                        && ((Number) p.get("price")).doubleValue() >= lo
                        && ((Number) p.get("price")).doubleValue() <= hi)
            .sorted(
                Comparator.comparingDouble(
                    p -> -scores.get(((Number) p.get("id")).intValue())))
            .limit(limit)
            .toList();

    boolean matched =
        picks.stream().anyMatch(p -> scores.get(((Number) p.get("id")).intValue()) > 0.3);
    if (matched)
      picks =
          picks.stream()
              .filter(p -> scores.get(((Number) p.get("id")).intValue()) > 0.3)
              .limit(wantsCompare ? 3 : 3)
              .toList();
    else picks = picks.stream().limit(3).toList();

    String answer = buildLocalAnswer(picks, matched, q, lo, hi, wantsCompare);
    String mode =
        !similarities.isEmpty()
            ? "Semantic embeddings + Local hybrid"
            : intent.isPresent()
                ? "Local hybrid · ML category (" + intent.get() + ")"
                : "Local hybrid search";

    if (!picks.isEmpty()) {
      String systemPrompt =
          "You are Kharido's expert shopping assistant. Recommend ONLY from the supplied catalog JSON. "
              + "Compare tradeoffs concisely in under 85 words. Quote exact INR prices. Never invent specs.";
      String userPrompt =
          "Catalog matches: "
              + safeCatalogContext(picks)
              + "\nShopper question: "
              + raw;
      String llmReply = callConfiguredLlm(systemPrompt, userPrompt);
      if (llmReply != null && !llmReply.isBlank()) {
        answer = llmReply.trim();
        mode = switch (activeProvider()) {
          case "gemini" -> "Google Gemini AI · Grounded in live catalog";
          case "openai-compatible" -> "OpenAI-Compatible AI · Grounded in live catalog";
          case "ollama" -> "Ollama Local AI · Grounded in live catalog";
          default -> mode;
        };
      } else if (!"local-hybrid".equals(activeProvider())) {
        mode = mode + " · External AI unreachable";
      }
    }

    return Map.of(
        "answer", answer,
        "mode", mode,
        "provider", activeProvider(),
        "externalLlmConfigured", !"local-hybrid".equals(activeProvider()),
        "picks", picks);
  }

  @PostMapping("/api/advice/compare")
  Map<String, Object> compare(@RequestBody CompareRequest req) {
    Store.check(req.ids() != null && req.ids().size() >= 2 && req.ids().size() <= 4, "Select 2 to 4 products to compare");
    var byId = new HashMap<Integer, Map<String, Object>>();
    for (var p : catalog.list(false)) byId.put(((Number) p.get("id")).intValue(), p);
    var items = req.ids().stream().map(byId::get).filter(Objects::nonNull).toList();
    Store.check(items.size() >= 2, "Selected products are unavailable");

    var lowestPrice =
        items.stream().min(Comparator.comparingInt(p -> ((Number) p.get("price")).intValue())).orElseThrow();
    var highestRated =
        items.stream().max(Comparator.comparingDouble(p -> ((Number) p.get("rating")).doubleValue())).orElseThrow();
    var bestValue =
        items.stream()
            .max(
                Comparator.comparingDouble(
                    p -> {
                      double price = ((Number) p.get("price")).doubleValue();
                      double mrp = ((Number) p.get("mrp")).doubleValue();
                      double rating = ((Number) p.get("rating")).doubleValue();
                      double discount = mrp > price ? (mrp - price) / mrp : 0;
                      return (rating > 0 ? rating : 3.5) * 0.65 + discount * 4.0;
                    }))
            .orElseThrow();

    String verdict =
        String.format(
            "Best overall value: %s (INR %s, %s★). Lowest price: %s (INR %s). Highest rated: %s (%s★).",
            bestValue.get("name"),
            bestValue.get("price"),
            bestValue.get("rating"),
            lowestPrice.get("name"),
            lowestPrice.get("price"),
            highestRated.get("name"),
            highestRated.get("rating"));
    String mode = "Deterministic value scoring";
    String llmVerdict =
        callConfiguredLlm(
            "Compare these Kharido products strictly using supplied JSON. Highlight the best pick for value, budget, and quality in under 90 words.",
            safeCatalogContext(items));
    if (llmVerdict != null && !llmVerdict.isBlank()) {
      verdict = llmVerdict.trim();
      mode = "AI comparison (" + activeProvider() + ")";
    }
    return Map.of(
        "verdict", verdict,
        "mode", mode,
        "winners",
            Map.of(
                "bestValue", bestValue.get("id"),
                "lowestPrice", lowestPrice.get("id"),
                "highestRated", highestRated.get("id")));
  }

  private String buildLocalAnswer(
      List<Map<String, Object>> picks, boolean matched, String q, double lo, double hi, boolean compare) {
    if (picks.isEmpty()) {
      return "No in-stock products matched that exact filter or budget. Try adjusting your price range or searching by category.";
    }
    if (compare && picks.size() >= 2) {
      var a = picks.get(0);
      var b = picks.get(1);
      return String.format(
          "Top comparison picks: %s (INR %s, %s★) vs %s (INR %s, %s★). Open Compare to inspect full specs side by side.",
          a.get("name"), a.get("price"), a.get("rating"), b.get("name"), b.get("price"), b.get("rating"));
    }
    if (matched) {
      var top = picks.getFirst();
      String budgetNote = hi < Double.MAX_VALUE ? " within your budget" : "";
      return String.format(
          "My top pick%s is %s (INR %s). %s",
          budgetNote, top.get("name"), top.get("price"), top.get("details"));
    }
    return "No exact keyword match found — here are the closest in-stock alternatives from Kharido.";
  }

  private String safeCatalogContext(List<Map<String, Object>> picks) {
    try {
      return json.writeValueAsString(
          picks.stream()
              .map(
                  p ->
                      Map.of(
                          "name", p.get("name"),
                          "brand", p.get("brand"),
                          "category", p.get("category"),
                          "price_inr", p.get("price"),
                          "mrp_inr", p.get("mrp"),
                          "rating", p.get("rating"),
                          "stock", p.get("stock"),
                          "details", p.get("details")))
              .toList());
    } catch (Exception e) {
      return "[]";
    }
  }

  private String callConfiguredLlm(String systemPrompt, String userPrompt) {
    try {
      if (Updates.set("GEMINI_API_KEY")) {
        String key = EnvLoader.get("GEMINI_API_KEY").trim();
        String modelName = EnvLoader.getOrDefault("GEMINI_MODEL", "gemini-3.5-flash-lite");
        var payload =
            Map.of(
                "system_instruction", Map.of("parts", List.of(Map.of("text", systemPrompt))),
                "contents", List.of(Map.of("parts", List.of(Map.of("text", userPrompt)))),
                "generationConfig", Map.of("maxOutputTokens", 800, "temperature", 0.3));
        var req =
            HttpRequest.newBuilder(
                    URI.create(
                        "https://generativelanguage.googleapis.com/v1beta/models/"
                            + modelName
                            + ":generateContent"))
                .timeout(Duration.ofSeconds(18))
                .header("Content-Type", "application/json")
                .header("x-goog-api-key", key)
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload)))
                .build();
        var body = json.readTree(http.send(req, HttpResponse.BodyHandlers.ofString()).body());
        return body.path("candidates").path(0).path("content").path("parts").path(0).path("text").asText("");
      }
      if (Updates.set("OPENAI_API_KEY")) {
        String key = EnvLoader.get("OPENAI_API_KEY").trim();
        String base = EnvLoader.getOrDefault("OPENAI_BASE_URL", "https://api.openai.com/v1").replaceAll("/+$", "");
        String modelName = EnvLoader.getOrDefault("OPENAI_MODEL", "gpt-4o-mini");
        var payload =
            Map.of(
                "model", modelName,
                "max_tokens", 180,
                "temperature", 0.3,
                "messages",
                    List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)));
        var req =
            HttpRequest.newBuilder(URI.create(base + "/chat/completions"))
                .timeout(Duration.ofSeconds(18))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + key)
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload)))
                .build();
        var body = json.readTree(http.send(req, HttpResponse.BodyHandlers.ofString()).body());
        return body.path("choices").path(0).path("message").path("content").asText("");
      }
      if (Updates.set("OLLAMA_URL")) {
        String url = EnvLoader.get("OLLAMA_URL").replaceAll("/+$", "");
        var payload =
            Map.of(
                "model", EnvLoader.getOrDefault("OLLAMA_MODEL", "llama3.2:3b"),
                "stream", false,
                "system", systemPrompt,
                "prompt", userPrompt);
        var req =
            HttpRequest.newBuilder(URI.create(url + "/api/generate"))
                .timeout(Duration.ofSeconds(25))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload)))
                .build();
        var body = json.readTree(http.send(req, HttpResponse.BodyHandlers.ofString()).body());
        return body.path("response").asText("");
      }
    } catch (Exception ignored) {
    }
    return null;
  }

  private static double cosine(double[] a, double[] b) {
    if (a == null || b == null || a.length == 0 || a.length != b.length) return 0;
    double dot = 0, na = 0, nb = 0;
    for (int i = 0; i < a.length; i++) {
      dot += a[i] * b[i];
      na += a[i] * a[i];
      nb += b[i] * b[i];
    }
    return (na == 0 || nb == 0) ? 0 : dot / (Math.sqrt(na) * Math.sqrt(nb));
  }

  private List<Double> semantic(String q, List<Map<String, Object>> products) {
    if (!Updates.set("OLLAMA_URL") || !Updates.set("EMBED_MODEL")) return List.of();
    var input = new ArrayList<String>();
    input.add(q);
    List<Integer> missingIndices = new ArrayList<>();
    for (int i = 0; i < products.size(); i++) {
      var p = products.get(i);
      String ck = p.get("id") + ":" + p.get("name") + ":" + p.get("details");
      if (!embeddingCache.containsKey(ck)) {
        input.add(p.get("name") + " " + p.get("category") + " " + p.get("details"));
        missingIndices.add(i);
      }
    }
    try {
      String url = EnvLoader.get("OLLAMA_URL").replaceAll("/+$", "");
      var req =
          HttpRequest.newBuilder(URI.create(url + "/api/embed"))
              .timeout(Duration.ofSeconds(10))
              .header("Content-Type", "application/json")
              .POST(
                  HttpRequest.BodyPublishers.ofString(
                      json.writeValueAsString(
                          Map.of("model", EnvLoader.get("EMBED_MODEL"), "input", input))))
              .build();
      JsonNode emb = json.readTree(http.send(req, HttpResponse.BodyHandlers.ofString()).body()).get("embeddings");
      double[][] vectors = json.treeToValue(emb, double[][].class);
      if (vectors == null || vectors.length != input.size()) return List.of();
      double[] qVec = vectors[0];
      for (int k = 0; k < missingIndices.size(); k++) {
        var p = products.get(missingIndices.get(k));
        String ck = p.get("id") + ":" + p.get("name") + ":" + p.get("details");
        embeddingCache.put(ck, vectors[k + 1]);
      }
      var sim = new ArrayList<Double>();
      for (var p : products) {
        String ck = p.get("id") + ":" + p.get("name") + ":" + p.get("details");
        sim.add(cosine(qVec, embeddingCache.get(ck)));
      }
      return sim;
    } catch (Exception e) {
      return List.of();
    }
  }
}
