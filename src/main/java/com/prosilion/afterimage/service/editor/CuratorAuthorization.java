package com.prosilion.afterimage.service.editor;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.net.URI;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

@Service
public class CuratorAuthorization {
  private static final int HTTP_AUTH_KIND = 27235;
  private static final int AUTH_AGE_SECONDS = 60;
  private final ObjectMapper json;
  private final CuratedFormulaEventBuilder curatedFormulaEventBuilder;
  private final String origin;
  private final Set<String> allowed;
  private final Map<String, Long> consumed = new HashMap<>();

  public CuratorAuthorization(ObjectMapper json, CuratedFormulaEventBuilder curatedFormulaEventBuilder,
      @Value("${afterimage.editor.http-origin:}") String origin,
      @Value("${afterimage.editor.curator-public-keys:}") String keys) {
    this.json = json;
    this.curatedFormulaEventBuilder = curatedFormulaEventBuilder;
    this.origin = origin.isBlank() ? "" : requireOrigin(origin);
    this.allowed = Arrays.stream(keys.split(",")).map(String::strip).filter(key -> !key.isEmpty())
       .map(key -> EventWire.hex(key, 64, "curator public key")).collect(Collectors.toUnmodifiableSet());
  }

  public ObjectNode create(HttpServletRequest request, byte[] payload) {
    if (allowed.isEmpty() || origin.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "REST curation authorization is not configured");
    }
    String authorization = request.getHeader("Authorization");
    if (authorization == null || !authorization.startsWith("Nostr ") || authorization.length() > 8192
       || payload.length > 4096) {
      throw unauthorized();
    }
    JsonNode auth;
    try {
      auth = json.reader().with(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY,
         DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(Base64.getDecoder().decode(authorization.substring(6)));
      EventWire.verify(auth);
    } catch (IOException | IllegalArgumentException | ResponseStatusException e) {
      throw unauthorized();
    }
    long time = EventWire.now();
    long created = auth.path("created_at").asLong();
    if (auth.path("kind").asInt() != HTTP_AUTH_KIND || !auth.path("content").asText().isEmpty()
       || created < time - AUTH_AGE_SECONDS || created > time + 10 || request.getQueryString() != null
       || !hasTag(auth, "u", origin + request.getRequestURI()) || !hasTag(auth, "method", "POST")
       || !hasTag(auth, "payload", EventWire.sha256(payload))) {
      throw unauthorized();
    }
    if (!allowed.contains(auth.path("pubkey").asText())) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This public key is not authorized to curate");
    }
    consume(auth.path("id").asText(), created + AUTH_AGE_SECONDS, time);
    try {
      return curatedFormulaEventBuilder.create(json.readerFor(CuratedFormulaEventBuilder.Request.class)
         .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readValue(payload));
    } catch (IOException e) {
      throw EventWire.invalid("Invalid curation request");
    }
  }

  private synchronized void consume(String id, long expires, long now) {
    consumed.values().removeIf(expiry -> expiry < now);
    if (consumed.putIfAbsent(id, expires) != null) {
      throw unauthorized();
    }
  }

  private static boolean hasTag(JsonNode event, String key, String value) {
    var tags = StreamSupport.stream(event.path("tags").spliterator(), false)
       .filter(tag -> key.equals(tag.path(0).asText())).toList();
    return tags.size() == 1 && tags.getFirst().size() == 2 && value.equals(tags.getFirst().path(1).asText());
  }

  private static ResponseStatusException unauthorized() {
    return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "A fresh signed NIP-98 authorization is required");
  }

  private static String requireOrigin(String value) {
    URI uri = URI.create(value);
    if (!("http".equals(uri.getScheme()) || "https".equals(uri.getScheme())) || uri.getHost() == null
       || uri.getUserInfo() != null || uri.getQuery() != null || uri.getFragment() != null
       || !uri.getPath().isEmpty()) {
      throw new IllegalArgumentException("afterimage.editor.http-origin must be an HTTP(S) origin without a trailing slash");
    }
    return value;
  }
}
