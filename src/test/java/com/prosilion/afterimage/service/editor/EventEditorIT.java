package com.prosilion.afterimage.service.editor;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.prosilion.nostr.crypto.schnorr.Schnorr;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.BadgeAwardCanonicalEvent;
import com.prosilion.nostr.event.BadgeDefinitionGenericEvent;
import com.prosilion.nostr.event.internal.Relay;
import com.prosilion.nostr.filter.Filters;
import com.prosilion.nostr.filter.event.AuthorFilter;
import com.prosilion.nostr.filter.event.KindFilter;
import com.prosilion.nostr.filter.tag.ExternalIdentityTagFilter;
import com.prosilion.nostr.filter.tag.IdentifierTagFilter;
import com.prosilion.nostr.filter.tag.ReferencedPublicKeyFilter;
import com.prosilion.nostr.message.EventMessage;
import com.prosilion.nostr.tag.IdentifierTag;
import com.prosilion.nostr.tag.PubKeyTag;
import com.prosilion.nostr.user.Identity;
import com.prosilion.subdivisions.client.reactive.NostrEventPublisher;
import com.prosilion.superconductor.autoconfigure.base.service.event.tag.RemoteAbstractTagService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.prosilion.afterimage.enums.AfterimageKindType.BADGE_AWARD_REPUTATION_EXTERNAL_IDENTITY_TAG;
import static com.prosilion.afterimage.enums.AfterimageKindType.BADGE_DEFINITION_REPUTATION_EXTERNAL_IDENTITY_TAG;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("local_ws")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT, properties = {
   "spring.docker.compose.enabled=false", "server.address=127.0.0.1"
})
class EventEditorIT {
  @Container
  private static final GenericContainer<?> REDIS = new GenericContainer<>("redis:8.0.0").withExposedPorts(6379);
  private static final int PORT = freePort();
  private static final String HTTP = "http://127.0.0.1:" + PORT;
  private static final String WS = "ws://127.0.0.1:" + PORT;
  private static final String API = "/api/editor/";
  private static final Identity AFTERIMAGE = Identity.generateRandomIdentity();
  private static final Identity USER = Identity.generateRandomIdentity();
  private static final Identity OTHER = Identity.generateRandomIdentity();
  private final ObjectMapper json = new ObjectMapper();
  private final HttpClient http = HttpClient.newHttpClient();
  private final RemoteAbstractTagService relay = new RemoteAbstractTagService(Duration.ofSeconds(5));

  @DynamicPropertySource
  static void properties(DynamicPropertyRegistry registry) {
    registry.add("server.port", () -> PORT);
    registry.add("spring.data.redis.host", REDIS::getHost);
    registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
    registry.add("afterimage.key.private", () -> HexFormat.of().formatHex(AFTERIMAGE.getPrivateKey().getRawData()));
    registry.add("afterimage.key.public", () -> AFTERIMAGE.getPublicKey().toHexString());
    registry.add("afterimage.relay.url", () -> WS);
    registry.add("afterimage.editor.http-origin", () -> HTTP);
    registry.add("afterimage.editor.curator-public-keys", () -> USER.getPublicKey().toHexString());
  }

  @Test
  void browserSignedWorkflowIsRetrievableAndScoresALocalVote() throws Exception {
    for (String page : List.of("formula-event", "curated-formula-event", "badge-definition-reputation-event")) {
      HttpResponse<String> rendered = get("/" + page + ".html");
      assertEquals(200, rendered.statusCode(), rendered.body());
      assertTrue(rendered.body().contains("event-editor.js"), rendered.body());
    }

    Relay destination = new Relay(WS);
    BadgeDefinitionGenericEvent badge = new BadgeDefinitionGenericEvent(USER, new IdentifierTag("editor-vote"), destination);
    var publisher = new NostrEventPublisher(WS);
    assertTrue(publisher.send(new EventMessage(badge), Duration.ofSeconds(5)).getFlag());
    assertTrue(getJson("reputation-definitions").isEmpty());
    assertEquals(badge.getId(), getJson("generic-badge-definitions").get(0).path("event").path("id").asText());

    Map<String, Object> draft = Map.of("pubkey", USER.getPublicKey().toHexString(), "identifier", "editor-formula",
       "formula", "+1", "badge", Map.of("id", badge.getId()));
    ObjectNode unsigned = (ObjectNode) postJson("formulas/prepare", draft);
    ObjectNode signed = sign(unsigned, USER);
    ObjectNode tampered = signed.deepCopy().put("content", "+2");
    assertEquals(400, post("formulas", json.writeValueAsString(Map.of("draft", draft, "event", tampered)), null).statusCode());
    JsonNode raw = postJson("formulas", Map.of("draft", draft, "event", signed));
    assertTrue(getJson("curated-formulas").isEmpty());
    assertEquals(raw.path("id").asText(), relay.sendRemoteReq(WS, new Filters(new KindFilter(Kind.ARBITRARY_CUSTOM_APP_DATA)))
       .getFirst().getId());

    String curation = json.writeValueAsString(Map.of("formula", Map.of("id", raw.path("id").asText())));
    assertEquals(401, post("curated-formulas", curation, null).statusCode());
    assertEquals(403, post("curated-formulas", curation, authorize(curation, OTHER)).statusCode());
    String authorization = authorize(curation, USER);
    assertEquals(401, post("curated-formulas", curation + " ", authorization).statusCode());
    assertTrue(getJson("curated-formulas").isEmpty());
    JsonNode curated = accepted(post("curated-formulas", curation, authorization));
    assertEquals(401, post("curated-formulas", curation, authorization).statusCode());
    assertEquals(curated, accepted(post("curated-formulas", curation, authorize(curation, USER))));
    assertEquals(AFTERIMAGE.getPublicKey().toHexString(), curated.path("pubkey").asText());
    assertEquals(curated.path("id").asText(), relay.sendRemoteReq(WS, new Filters(new KindFilter(Kind.CURATION_SETS_FORMULA_EVENT)))
       .getFirst().getId());

    IdentifierTag identifier = new IdentifierTag("editor-reputation");
    Map<String, Object> reputationDraft = Map.of("pubkey", USER.getPublicKey().toHexString(), "identifier", identifier.getUuid(),
       "curatedFormulaIds", List.of(curated.path("id").asText()));
    JsonNode definition = postJson("reputation-definitions", Map.of("draft", reputationDraft, "event",
       sign((ObjectNode) postJson("reputation-definitions/prepare", reputationDraft), USER)));
    assertEquals(definition.path("id").asText(), relay.sendRemoteReq(WS, new Filters(
       new KindFilter(Kind.BADGE_DEFINITION_EVENT), new AuthorFilter(USER.getPublicKey()), new IdentifierTagFilter(identifier),
       new ExternalIdentityTagFilter(BADGE_DEFINITION_REPUTATION_EXTERNAL_IDENTITY_TAG))).getFirst().getId());
    assertEquals(1, getJson("reputation-definitions").size());
    assertEquals(1, getJson("generic-badge-definitions").size());

    var vote = new BadgeAwardCanonicalEvent(USER, OTHER.getPublicKey(), badge, destination);
    assertTrue(publisher.send(new EventMessage(vote), Duration.ofSeconds(5)).getFlag());
    var awards = relay.sendRemoteReq(WS, new Filters(new KindFilter(Kind.BADGE_AWARD_EVENT),
       new ReferencedPublicKeyFilter(new PubKeyTag(OTHER.getPublicKey())),
       new ExternalIdentityTagFilter(BADGE_AWARD_REPUTATION_EXTERNAL_IDENTITY_TAG)));
    assertFalse(awards.isEmpty());
    assertEquals(1, awards.size());
    assertEquals(AFTERIMAGE.getPublicKey(), awards.getFirst().getPublicKey());
    assertTrue(awards.getFirst().getContent().contains("1"), awards.getFirst().getContent());
  }

  private String authorize(String body, Identity signer) throws Exception {
    ObjectNode unsigned = json.createObjectNode().put("pubkey", signer.getPublicKey().toHexString())
       .put("created_at", EventWire.now()).put("kind", 27235).put("content", "");
    unsigned.set("tags", json.valueToTree(List.of(List.of("u", HTTP + API + "curated-formulas"), List.of("method", "POST"),
       List.of("payload", EventWire.sha256(body.getBytes(StandardCharsets.UTF_8))), List.of("nonce", UUID.randomUUID().toString()))));
    return "Nostr " + Base64.getEncoder().encodeToString(json.writeValueAsBytes(sign(unsigned, signer)));
  }

  private ObjectNode sign(ObjectNode draft, Identity signer) throws Exception {
    var fields = json.createArrayNode().add(0).add(draft.get("pubkey")).add(draft.get("created_at"))
       .add(draft.get("kind")).add(draft.get("tags")).add(draft.get("content"));
    String id = EventWire.sha256(json.writeValueAsBytes(fields));
    byte[] sig = Schnorr.sign(HexFormat.of().parseHex(id), signer.getPrivateKey().getRawData(), new byte[32]);
    return draft.deepCopy().put("id", id).put("sig", HexFormat.of().formatHex(sig));
  }

  private JsonNode getJson(String path) throws Exception {
    return accepted(get(API + path));
  }

  private HttpResponse<String> get(String path) throws Exception {
    return http.send(HttpRequest.newBuilder(URI.create(HTTP + path)).GET().build(), HttpResponse.BodyHandlers.ofString());
  }

  private JsonNode postJson(String path, Object body) throws Exception {
    return accepted(post(path, json.writeValueAsString(body), null));
  }

  private HttpResponse<String> post(String path, String body, String authorization) throws Exception {
    var request = HttpRequest.newBuilder(URI.create(HTTP + API + path)).header("Content-Type", "application/json")
       .POST(HttpRequest.BodyPublishers.ofString(body));
    if (authorization != null) {
      request.header("Authorization", authorization);
    }
    return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
  }

  private JsonNode accepted(HttpResponse<String> response) throws IOException {
    assertEquals(200, response.statusCode(), response.body());
    return json.readTree(response.body());
  }

  private static int freePort() {
    try (ServerSocket socket = new ServerSocket(0)) {
      return socket.getLocalPort();
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }
}
