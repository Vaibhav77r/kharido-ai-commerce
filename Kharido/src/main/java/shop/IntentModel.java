package shop;

import java.util.*;

// Multinomial naive Bayes with uniform priors and Laplace smoothing.
// Each line is a tiny labeled training set of example shopper vocabulary.
final class IntentModel {
  private static final Map<String, String> examples =
      Map.of(
          "Audio",
              "music songs listen listening sound music bass podcast headphones earbuds earphones"
                  + " noise headphones commute speaker wireless listening concerts",
          "Wearables",
              "steps heartbeat heart pulse sleep running fitness watch time workout tracking"
                  + " tracker exercise health watch calories",
          "Workspace",
              "coding software programming laptop mouse keyboard typing computer work desk office"
                  + " work developer productivity laptop studying",
          "Lifestyle",
              "water drinking backpack bag hiking flask hydration bottle thirsty backpack carry"
                  + " campus school college bag books",
          "Cameras",
              "photos photograph picture shoot videos camera lens photography photographer pictures"
                  + " images capture footage filming filming camera");
  private final Map<String, List<String>> samples = new HashMap<>();
  private final Set<String> vocabulary = new HashSet<>();

  IntentModel() {
    examples.forEach(
        (label, text) -> {
          var tokens = List.of(text.split(" "));
          samples.put(label, tokens);
          vocabulary.addAll(tokens);
        });
  }

  Optional<String> predict(Set<String> query) {
    var known = query.stream().filter(vocabulary::contains).toList();
    if (known.isEmpty()) return Optional.empty();
    Map<String, Double> likelihood = new HashMap<>();
    samples.forEach(
        (label, terms) ->
            likelihood.put(
                label,
                known.stream()
                    .mapToDouble(
                        t ->
                            Math.log(
                                (1.0 + Collections.frequency(terms, t))
                                    / (terms.size() + vocabulary.size())))
                    .sum()));
    return likelihood.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey);
  }
}
