package shop;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.*;
import javax.imageio.ImageIO;
import java.io.ByteArrayOutputStream;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;

import static shop.Store.check;

@Component
class MediaStorage {
  final JdbcTemplate db;

  MediaStorage(JdbcTemplate db) {
    this.db = db;
  }

  String activeProvider() {
    return cloudinaryEnabled() ? "cloudinary" : "database";
  }

  boolean cloudinaryEnabled() {
    return Updates.set("CLOUDINARY_CLOUD_NAME")
        && Updates.set("CLOUDINARY_API_KEY")
        && Updates.set("CLOUDINARY_API_SECRET");
  }

  String upload(MultipartFile file) throws Exception {
    check(!file.isEmpty() && file.getSize() <= 3_145_728, "Upload a PNG or JPEG under 3 MB");
    byte[] pngBytes;
    try (var in = ImageIO.createImageInputStream(file.getInputStream())) {
      var readers = ImageIO.getImageReaders(in);
      check(readers.hasNext(), "Invalid image");
      var reader = readers.next();
      try {
        reader.setInput(in);
        check(
            Set.of("png", "jpeg").contains(reader.getFormatName().toLowerCase(Locale.ROOT))
                && (long) reader.getWidth(0) * reader.getHeight(0) <= 8_000_000,
            "Use a JPEG or PNG up to 8 megapixels");
        var out = new ByteArrayOutputStream();
        ImageIO.write(reader.read(0), "png", out);
        pngBytes = out.toByteArray();
      } finally {
        reader.dispose();
      }
    }
    if (cloudinaryEnabled()) {
      return uploadCloudinary(pngBytes);
    }
    String key = UUID.randomUUID().toString();
    db.update("insert into media values(?,?)", key, pngBytes);
    return "/api/images/" + key;
  }

  private String uploadCloudinary(byte[] bytes) throws Exception {
    String cloud = EnvLoader.get("CLOUDINARY_CLOUD_NAME").trim();
    String apiKey = EnvLoader.get("CLOUDINARY_API_KEY").trim();
    String apiSecret = EnvLoader.get("CLOUDINARY_API_SECRET").trim();
    String timestamp = String.valueOf(Instant.now().getEpochSecond());
    String folder = "kharido/products";
    String toSign = "folder=" + folder + "&timestamp=" + timestamp + apiSecret;
    String signature =
        HexFormat.of()
            .formatHex(
                MessageDigest.getInstance("SHA-1").digest(toSign.getBytes(StandardCharsets.UTF_8)));
    String dataUri = "data:image/png;base64," + Base64.getEncoder().encodeToString(bytes);
    var form = new LinkedMultiValueMap<String, String>();
    form.add("file", dataUri);
    form.add("api_key", apiKey);
    form.add("timestamp", timestamp);
    form.add("folder", folder);
    form.add("signature", signature);
    var res =
        RestClient.create()
            .post()
            .uri("https://api.cloudinary.com/v1_1/" + cloud + "/image/upload")
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(form)
            .retrieve()
            .body(com.fasterxml.jackson.databind.JsonNode.class);
    String url = res == null ? "" : res.path("secure_url").asText("");
    check(url.startsWith("https://res.cloudinary.com/" + cloud + "/"), "Cloud upload failed");
    return url;
  }

  boolean validUrl(String url) {
    if (url == null) return false;
    if (url.matches("/(catalog/\\d+-\\d+\\.webp|\\d+\\.jpg|api/images/[a-f0-9-]{36})")) {
      return url.startsWith("/api/")
          ? !db.queryForList("select id from media where id=?", url.substring(12)).isEmpty()
          : getClass().getResource("/static" + url) != null;
    }
    if (cloudinaryEnabled()) {
      String cloud = EnvLoader.get("CLOUDINARY_CLOUD_NAME").trim();
      return url.startsWith("https://res.cloudinary.com/" + cloud + "/");
    }
    return false;
  }
}
