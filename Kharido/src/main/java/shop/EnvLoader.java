package shop;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

final class EnvLoader {
  private static final Map<String, String> VALUES = new LinkedHashMap<>();
  private static volatile Path loadedPath;

  private EnvLoader() {}

  static void load() {
    List<Path> candidates =
        List.of(
            Path.of(".env"),
            Path.of("Kharido", ".env"));
    for (Path p : candidates) {
      if (Files.isRegularFile(p)) {
        parseFile(p);
        loadedPath = p.toAbsolutePath().normalize();
        break;
      }
    }
    // Bridge standard Spring Boot env keys into System properties if not already provided
    bridge("ADMIN_PASSWORD");
    bridge("DB_URL");
    bridge("DB_USER");
    bridge("DB_PASSWORD");
    bridge("REDIS_URL");
    bridge("SECURE_COOKIES");
    bridge("LOG_FORMAT");
    bridge("SERVER_PORT");
    bridge("SMTP_HOST");
    bridge("SMTP_PORT");
    bridge("SMTP_USER");
    bridge("SMTP_PASSWORD");
    bridge("SMTP_FROM");
  }

  private static void bridge(String key) {
    String env = System.getenv(key);
    if (env != null && !env.isBlank()) return;
    if (System.getProperty(key) != null && !System.getProperty(key).isBlank()) return;
    String val = VALUES.get(key);
    if (val != null && !val.isBlank()) System.setProperty(key, val);
  }

  static void parseFile(Path file) {
    try (BufferedReader br = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
      String line;
      while ((line = br.readLine()) != null) {
        String trimmed = line.trim();
        if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
        if (trimmed.startsWith("export ")) trimmed = trimmed.substring(7).trim();
        int eq = trimmed.indexOf('=');
        if (eq <= 0) continue;
        String key = trimmed.substring(0, eq).trim();
        if (!key.matches("[A-Z0-9_]+")) continue;
        String val = trimmed.substring(eq + 1).trim();
        if (val.length() >= 2
            && ((val.startsWith("\"") && val.endsWith("\""))
                || (val.startsWith("'") && val.endsWith("'")))) {
          val = val.substring(1, val.length() - 1);
        }
        VALUES.putIfAbsent(key, val);
      }
    } catch (IOException ignored) {
    }
  }

  static String get(String key) {
    String env = System.getenv(key);
    if (env != null && !env.isBlank()) return env;
    String prop = System.getProperty(key);
    if (prop != null && !prop.isBlank()) return prop;
    String fileVal = VALUES.get(key);
    return (fileVal != null && !fileVal.isBlank()) ? fileVal : null;
  }

  static String getOrDefault(String key, String fallback) {
    String v = get(key);
    return v != null ? v : fallback;
  }

  static boolean isSet(String key) {
    return get(key) != null;
  }

  static boolean fileLoaded() {
    return loadedPath != null;
  }

  static String loadedFileName() {
    return loadedPath == null ? "" : loadedPath.getFileName().toString();
  }

  static void clearCacheForTest() {
    VALUES.clear();
    loadedPath = null;
  }
}
