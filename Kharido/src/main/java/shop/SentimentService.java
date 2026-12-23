package shop;

import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
class SentimentService {
  private static final Set<String> POSITIVE_WORDS =
      Set.of(
          "great", "excellent", "amazing", "awesome", "love", "loved", "good", "best", "fast",
          "smooth", "premium", "comfortable", "stylish", "quality", "perfect", "worth", "happy",
          "satisfied", "durable", "crisp", "reliable", "battery", "solid", "recommend", "super");
  private static final Set<String> NEGATIVE_WORDS =
      Set.of(
          "bad", "poor", "worst", "terrible", "broken", "damaged", "slow", "cheap", "disappointed",
          "return", "refund", "defective", "heating", "heavy", "small", "tight", "late", "fake",
          "issue", "problem", "noisy", "fragile", "weak", "uncomfortable", "avoid");
  private static final Set<String> STOP =
      Set.of(
          "very", "with", "this", "they", "have", "that", "again", "would", "from", "product",
          "purchase", "will", "really", "much", "just", "been", "were", "also", "about", "there",
          "their", "which", "more", "some", "into", "when", "what", "your", "good", "like", "nice");

  final JdbcTemplate db;

  SentimentService(JdbcTemplate db) {
    this.db = db;
  }

  static String classify(int stars, String body) {
    int score = stars >= 4 ? 2 : stars <= 2 ? -2 : 0;
    String[] tokens = Objects.toString(body, "").toLowerCase(Locale.ROOT).split("[^a-z]+");
    for (String t : tokens) {
      if (POSITIVE_WORDS.contains(t)) score++;
      else if (NEGATIVE_WORDS.contains(t)) score--;
    }
    if (score >= 1) return "positive";
    if (score <= -1) return "negative";
    return "neutral";
  }

  static List<String> topKeywords(List<Map<String, Object>> rows, String sentiment) {
    Map<String, Integer> freq = new HashMap<>();
    for (var r : rows) {
      if (!sentiment.equals(r.get("sentiment"))) continue;
      Set<String> seen = new HashSet<>();
      String body = Objects.toString(r.get("body"), "").toLowerCase(Locale.ROOT);
      for (String w : body.split("[^a-z]+")) {
        if (w.length() >= 4 && !STOP.contains(w) && seen.add(w)) freq.merge(w, 1, Integer::sum);
      }
    }
    return freq.entrySet().stream()
        .sorted(
            Comparator.<Map.Entry<String, Integer>>comparingInt(Map.Entry::getValue)
                .reversed()
                .thenComparing(Map.Entry::getKey))
        .limit(5)
        .map(Map.Entry::getKey)
        .toList();
  }

  static String representative(List<Map<String, Object>> rows, String sentiment) {
    var subset = rows.stream().filter(r -> sentiment.equals(r.get("sentiment"))).toList();
    if (subset.isEmpty()) return "";
    Map<String, Integer> freq = new HashMap<>();
    for (var r : subset) {
      for (String w : Objects.toString(r.get("body"), "").toLowerCase(Locale.ROOT).split("[^a-z]+")) {
        if (w.length() >= 4 && !STOP.contains(w)) freq.merge(w, 1, Integer::sum);
      }
    }
    return subset.stream()
        .map(r -> Objects.toString(r.get("body"), "").split("[.!?]")[0].trim())
        .filter(s -> !s.isBlank())
        .max(
            Comparator.comparingDouble(
                s -> {
                  String[] ws = s.toLowerCase(Locale.ROOT).split("[^a-z]+");
                  double total = 0;
                  for (String w : ws) total += freq.getOrDefault(w, 0);
                  return total / Math.sqrt(1 + ws.length);
                }))
        .map(s -> s.length() > 140 ? s.substring(0, 140) + "…" : s)
        .orElse("");
  }

  @GetMapping("/products/{id}/summary")
  Map<String, Object> summary(@PathVariable int id) {
    var rows =
        db.queryForList(
            "select stars, body, sentiment, case when email is null then false else true end as"
                + " verified from reviews where product=? and hidden=false order by id desc",
            id);
    int total = rows.size();
    int[] buckets = new int[6];
    int pos = 0, neu = 0, neg = 0, verified = 0;
    double sumStars = 0;
    for (var r : rows) {
      int st = ((Number) r.get("stars")).intValue();
      if (st >= 1 && st <= 5) buckets[st]++;
      sumStars += st;
      if (Boolean.TRUE.equals(r.get("verified"))) verified++;
      String sent = Objects.toString(r.get("sentiment"), classify(st, (String) r.get("body")));
      if ("positive".equals(sent)) pos++;
      else if ("negative".equals(sent)) neg++;
      else neu++;
    }
    List<Map<String, Object>> breakdown = new ArrayList<>();
    for (int st = 5; st >= 1; st--) {
      int count = buckets[st];
      breakdown.add(
          Map.of(
              "stars",
              st,
              "count",
              count,
              "percent",
              total == 0 ? 0 : Math.round(count * 100.0 / total)));
    }
    String overall =
        total == 0
            ? "No reviews yet"
            : pos >= total * 0.7
                ? "Overwhelmingly positive"
                : pos > neg ? "Mostly positive" : neg > pos ? "Mixed / Needs attention" : "Mixed";
    String proQuote = representative(rows, "positive");
    String conQuote = representative(rows, "negative");
    String summaryText =
        total == 0
            ? "Be the first verified buyer to review this product."
            : String.format(
                "%d of %d reviewers (%d%%) report positive sentiment with an average rating of %.1f/5.%s%s",
                pos,
                total,
                Math.round(pos * 100.0 / total),
                sumStars / total,
                proQuote.isEmpty() ? "" : " Buyers appreciate: \"" + proQuote + "\".",
                conQuote.isEmpty() ? "" : " Noted concerns: \"" + conQuote + "\".");
    Map<String, Object> result = new LinkedHashMap<>();
    result.put("total", total);
    result.put("average", total == 0 ? 0.0 : Math.round((sumStars / total) * 10.0) / 10.0);
    result.put("verifiedCount", verified);
    result.put("overallSentiment", overall);
    result.put(
        "sentiment",
        Map.of(
            "positive", pos,
            "neutral", neu,
            "negative", neg,
            "positivePercent", total == 0 ? 0 : Math.round(pos * 100.0 / total)));
    result.put("breakdown", breakdown);
    result.put("pros", topKeywords(rows, "positive"));
    result.put("cons", topKeywords(rows, "negative"));
    result.put("proQuote", proQuote);
    result.put("conQuote", conQuote);
    result.put("summary", summaryText);
    result.put("mode", "Lexicon + Star Sentiment Engine");
    return result;
  }
}
