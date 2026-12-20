package com.prosilion.afterimage.service.editor;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.prosilion.nostr.NostrException;
import com.prosilion.nostr.crypto.schnorr.Schnorr;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.EventIF;
import com.prosilion.nostr.event.GenericEventRecord;
import com.prosilion.nostr.message.EventMessage;
import com.prosilion.nostr.tag.BaseTag;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;

import static com.prosilion.nostr.codec.Encoder.ENCODER_MAPPED_AFTERBURNER;

final class EventWire {
  private static final HexFormat HEX = HexFormat.of();

  private EventWire() {}

  static ObjectNode unsigned(String author, long createdAt, Kind kind, List<BaseTag> tags, String content) {
    ObjectNode event = ENCODER_MAPPED_AFTERBURNER.createObjectNode()
       .put("pubkey", hex(author, 64, "public key"))
       .put("created_at", createdAt)
       .put("kind", kind.getValue())
       .put("content", content);
    JsonNode value = ENCODER_MAPPED_AFTERBURNER.valueToTree(tags);
    event.set("tags", value);
    return event;
  }

  static ObjectNode wire(EventIF event) {
    ObjectNode unsigned = unsigned(event.getPublicKey().toHexString(), event.getCreatedAt(), event.getKind(),
       event.getTags(), event.getContent());
    ObjectNode signed = unsigned.put("id", event.getId()).put("sig", event.getSignature().toString());
    return signed;
  }

  static GenericEventRecord signed(JsonNode event, ObjectNode expected) {
    verify(event);
    ObjectNode unsigned = ((ObjectNode) event).deepCopy();
    unsigned.remove(List.of("id", "sig"));
    // JSON distinguishes Integer and Long nodes, even when their wire representation is identical.
    unsigned.put("created_at", event.get("created_at").longValue());
    long now = now();
    if (!unsigned.equals(expected) || event.get("created_at").longValue() < now - 600
       || event.get("created_at").longValue() > now + 60) {
      throw invalid("Signed event does not match the prepared event or has expired");
    }
    try {
      var message = EventMessage.decode(ENCODER_MAPPED_AFTERBURNER.createArrayNode().add("EVENT").add(event).toString());
      if (message instanceof EventMessage decoded && wire(decoded.getEvent()).equals(expected.deepCopy()
         .put("id", event.get("id").textValue()).put("sig", event.get("sig").textValue()))) {
        return decoded.getEvent().asGenericEventRecord();
      }
    } catch (JsonProcessingException | NostrException e) {
      throw invalid("Cannot decode the signed Nostr event");
    }
    throw invalid("Signed event did not round-trip through the Nostr codec");
  }

  static void verify(JsonNode event) {
    if (event == null || !event.isObject() || !event.path("pubkey").isTextual()
       || !event.path("created_at").isIntegralNumber() || !event.path("created_at").canConvertToLong()
       || !event.path("kind").isIntegralNumber() || !event.path("kind").canConvertToInt()
       || !event.path("content").isTextual() || !(event.path("tags") instanceof ArrayNode tags)
       || tags.size() > 64 || event.toString().length() > 32_768) {
      throw invalid("Malformed Nostr event");
    }
    for (JsonNode tag : tags) {
      if (!tag.isArray() || tag.isEmpty()) {
        throw invalid("Malformed Nostr tag");
      }
      for (JsonNode field : tag) {
        if (!field.isTextual()) {
          throw invalid("Malformed Nostr tag value");
        }
      }
    }
    String id = hex(event.path("id").textValue(), 64, "event ID");
    String author = hex(event.get("pubkey").textValue(), 64, "public key");
    String signature = hex(event.path("sig").textValue(), 128, "signature");
    ArrayNode canonical = ENCODER_MAPPED_AFTERBURNER.createArrayNode().add(0).add(author)
       .add(event.get("created_at")).add(event.get("kind")).add(tags).add(event.get("content"));
    byte[] digest = digest(canonical.toString().getBytes(StandardCharsets.UTF_8));
    if (!id.equals(HEX.formatHex(digest)) || !validSignature(digest, author, signature)) {
      throw invalid("Invalid Nostr event ID or signature");
    }
  }

  private static boolean validSignature(byte[] digest, String author, String signature) {
    try {
      return Schnorr.verify(digest, HEX.parseHex(author), HEX.parseHex(signature));
    } catch (Exception e) {
      throw new IllegalStateException("Could not verify an event with the Schnorr provider", e);
    }
  }

  static String sha256(byte[] input) {
    return HEX.formatHex(digest(input));
  }

  private static byte[] digest(byte[] input) {
    try {
      return MessageDigest.getInstance("SHA-256").digest(input);
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException("SHA-256 unavailable", e);
    }
  }

  static String hex(String value, int length, String field) {
    if (value == null || value.length() != length || !value.matches("[0-9a-f]+")) {
      throw invalid("Invalid " + field);
    }
    return value;
  }

  static String identifier(String value) {
    if (value == null || value.isBlank() || value.length() > 160 || value.chars().anyMatch(Character::isISOControl)) {
      throw invalid("Enter an identifier of 1 to 160 characters");
    }
    return value;
  }

  static long now() {
    return Instant.now().getEpochSecond();
  }

  static ResponseStatusException invalid(String reason) {
    return new ResponseStatusException(HttpStatus.BAD_REQUEST, reason);
  }
}
