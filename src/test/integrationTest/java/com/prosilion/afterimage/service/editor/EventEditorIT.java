//package com.prosilion.afterimage.service.editor;
//
//import com.fasterxml.jackson.databind.JsonNode;
//import com.fasterxml.jackson.databind.ObjectMapper;
//import com.fasterxml.jackson.databind.node.ObjectNode;
//import com.prosilion.afterimage.config.ScOneAimgOneTestConfig;
//import com.prosilion.afterimage.util.EventAttributesMap;
//import com.prosilion.nostr.crypto.schnorr.Schnorr;
//import com.prosilion.nostr.enums.Kind;
//import com.prosilion.nostr.event.BadgeDefinitionGenericEvent;
//import com.prosilion.nostr.event.GenericEventRecord;
//import com.prosilion.nostr.event.internal.Relay;
//import com.prosilion.nostr.filter.Filters;
//import com.prosilion.nostr.filter.event.KindFilter;
//import com.prosilion.nostr.message.BaseMessage;
//import com.prosilion.nostr.tag.EventTag;
//import com.prosilion.nostr.tag.PubKeyTag;
//import com.prosilion.nostr.user.Identity;
//import com.prosilion.subdivisions.client.RequestSubscriber;
//import com.prosilion.superconductor.autoconfigure.base.service.event.tag.RemoteAbstractTagService;
//import com.prosilion.superconductor.base.cache.CacheServiceIF;
//import lombok.NonNull;
//import org.apache.commons.lang3.StringUtils;
//import org.junit.jupiter.api.Test;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.beans.factory.annotation.Value;
//import org.springframework.boot.test.context.SpringBootTest;
//import org.springframework.context.annotation.Import;
//import org.springframework.test.annotation.DirtiesContext;
//import org.springframework.test.context.ActiveProfiles;
//import org.springframework.test.context.TestPropertySource;
//import java.io.IOException;
//import java.net.URI;
//import java.net.http.HttpClient;
//import java.net.http.HttpRequest;
//import java.net.http.HttpResponse;
//import java.nio.charset.StandardCharsets;
//import java.time.Duration;
//import java.util.Base64;
//import java.util.HexFormat;
//import java.util.List;
//import java.util.Map;
//import java.util.Optional;
//import java.util.UUID;
//import static org.junit.jupiter.api.Assertions.assertEquals;
//import static org.junit.jupiter.api.Assertions.assertFalse;
//import static org.junit.jupiter.api.Assertions.assertTrue;
//
////@Testcontainers(disabledWithoutDocker = true)
////@ActiveProfiles("local_ws")
////@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT, properties = {
////   "spring.docker.compose.enabled=false", "server.address=127.0.0.1"
////})
//@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
//@ActiveProfiles("test")
//@Import(ScOneAimgOneTestConfig.class)
//@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
//@TestPropertySource(properties = {
//   "superconductor.event.curation.active=true"
//})
//class EventEditorIT extends AbstractEventEditorIT {
//
//  //  @DynamicPropertySource
////  static void properties(DynamicPropertyRegistry registry) {
////    registry.add("server.port", () -> PORT);
////    registry.add("spring.data.redis.host", REDIS::getHost);
////    registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
////    registry.add("afterimage.key.private", () -> HexFormat.of().formatHex(AFTERIMAGE.getPrivateKey().getRawData()));
////    registry.add("afterimage.key.public", () -> AFTERIMAGE.getPublicKey().toHexString());
////    registry.add("afterimage.relay.url", () -> WS);
////    registry.add("afterimage.editor.http-origin", () -> HTTP);
////    registry.add("afterimage.editor.curator-public-keys", () -> USER.getPublicKey().toHexString());
////  }
//
//  private final HttpClient scHttpClient = HttpClient.newHttpClient();
//  private final HttpClient aimgHttpClient = HttpClient.newHttpClient();
//
//  private final String HTTP_SC;
//  private final String HTTP_AIMG;
//  private static final String API = "/api/editor/";
//  private final ObjectMapper json = new ObjectMapper();
//  private final RemoteAbstractTagService remoteAbstractTagService = new RemoteAbstractTagService(Duration.ofSeconds(5));
//
//  protected final Identity afterimageInstanceIdentity;
//  protected final String superconductorRelayUrl;
//  protected final String afterimageRelayUrl;
//  protected final Relay superconductorRelay;
//  protected final Relay afterimageRelay;
//
//  @Autowired
//  public EventEditorIT(
//     @NonNull Identity afterimageInstanceIdentity,
//     @NonNull @Value("${superconductor.relay.url}") String superconductorRelayUrl,
//     @NonNull @Value("${afterimage.relay.url}") String afterimageRelayUrl,
//     CacheServiceIF cacheServiceIF) {
//    super(afterimageInstanceIdentity, superconductorRelayUrl, afterimageRelayUrl, cacheServiceIF);
//
//    this.afterimageInstanceIdentity = afterimageInstanceIdentity;
//    this.superconductorRelayUrl = superconductorRelayUrl;
//    this.afterimageRelayUrl = afterimageRelayUrl;
//    this.superconductorRelay = new Relay(superconductorRelayUrl);
//    this.afterimageRelay = new Relay(afterimageRelayUrl);
//
//    this.HTTP_SC = "http".concat(StringUtils.substringAfter(superconductorRelayUrl, "ws"));
//    this.HTTP_AIMG = "http".concat(StringUtils.substringAfter(afterimageRelayUrl, "ws"));
//  }
//
//  @Test
//  void requestPageServesBundledSuperconductorFormAndScript() throws Exception {
//    HttpResponse<String> rendered = get(aimgHttpClient, HTTP_AIMG, "/request-test.html");
//    assertEquals(200, rendered.statusCode(), rendered.body());
//    assertTrue(rendered.body().contains("id=\"request-filter-form\""), rendered.body());
//    assertTrue(rendered.body().contains("src=\"/js/req.js\""), rendered.body());
//
//    HttpResponse<String> script = get(aimgHttpClient, HTTP_AIMG, "/js/req.js");
//    assertEquals(200, script.statusCode(), script.body());
//    assertTrue(script.body().contains("JSON.stringify([\"REQ\","), script.body());
//  }
//
//  @Test
//  void browserSignedWorkflowIsRetrievableAndScoresALocalVote() throws Exception {
//    setupBadgeDefinitionsAndSearchRelay();
//
//    for (String page : List.of("formula-event", "curated-formula-event", "badge-definition-reputation-event")) {
//      HttpResponse<String> rendered = get(aimgHttpClient, HTTP_AIMG, "/" + page + ".html");
//      assertEquals(200, rendered.statusCode(), rendered.body());
//      assertTrue(rendered.body().contains("event-editor.js"), rendered.body());
//    }
//
////    var publisher = new NostrEventPublisher(afterimageRelayUrl);
////    assertTrue(publisher.send(new EventMessage(badge), Duration.ofSeconds(5)).getFlag());
//    assertTrue(getJson(aimgHttpClient, HTTP_AIMG, "reputation-definitions").isEmpty());
//
//    BadgeDefinitionGenericEvent badgeDefinitionUpvoteEvent = badgeDefinitionGenericEventList.stream().findFirst().map(EventAttributesMap::getEvent).orElseThrow();
//
////    assertEquals(badgeDefinitionUpvoteEvent.getId(), getJson(aimgHttpClient, HTTP_AIMG, "generic-badge-definitions").get(0).path("event").path("id").asText());
//
//    Map<String, Object> draftFormulaEventUpvote = Map.of(
//       "pubkey", formulaCreator.getPublicKey().toHexString(),
//       "identifier", formulaPlusOneIdentifierTag.getUuid(),
//       "formula", PLUS_ONE_FORMULA,
//       "badge", Map.of(
//          "id", badgeDefinitionUpvoteEvent.getId(),
//          "relayUrl", superconductorRelayUrl));
//    ObjectNode unsignedFormulaEventUpvote = (ObjectNode) postJson(aimgHttpClient, HTTP_AIMG, "formulas/prepare", draftFormulaEventUpvote);
//    ObjectNode signedFormulaEventUpvote = sign(unsignedFormulaEventUpvote, formulaCreator);
//    ObjectNode tamperedFormulaEventUpvote = signedFormulaEventUpvote.deepCopy().put("content", "+2");
//    assertEquals(400, post(aimgHttpClient, HTTP_AIMG, "formulas", json.writeValueAsString(Map.of("draft", draftFormulaEventUpvote, "event", tamperedFormulaEventUpvote)), null).statusCode());
//    JsonNode rawFormulaEventUpvote = postJson(aimgHttpClient, HTTP_AIMG, "formulas", Map.of("draft", draftFormulaEventUpvote, "event", signedFormulaEventUpvote));
//    assertFalse(getJson(aimgHttpClient, HTTP_AIMG, "curated-formulas").isEmpty());
//
//    String eventId = rawFormulaEventUpvote.path("id").asText();
//    List<GenericEventRecord> genericEventRecords =
//       remoteAbstractTagService.sendRemoteReq(
//          afterimageRelayUrl,
//          new Filters(new KindFilter(Kind.CURATION_SETS_FORMULA_EVENT)));
//
//    GenericEventRecord first = genericEventRecords.getFirst();
//    String curatedFormulaEventTagEventId = first.requireFirstTag(EventTag.class).getEventId();
//    assertEquals(eventId, curatedFormulaEventTagEventId);
//
//    Map<String, Object> reputationDraft = Map.of(
//       "pubkey", repDefnCreator.getPublicKey().toHexString(),
//       "identifier", reputationIdentifierTag.getUuid(),
//       "curatedFormulaIds", List.of(first.getId()),
//       "relayUrl", afterimageRelayUrl);
//
//    JsonNode prepareReputationDefinition = postJson(aimgHttpClient, HTTP_AIMG, "reputation-definitions/prepare", reputationDraft);
//    ObjectNode signedReputationDefinition = sign((ObjectNode) prepareReputationDefinition, repDefnCreator);
//
//    JsonNode definition = postJson(aimgHttpClient, HTTP_AIMG, "reputation-definitions",
//       Map.of(
//          "draft", reputationDraft,
//          "event", signedReputationDefinition));
//
//    String reputationDefinitionEventId = definition.path("id").asText();
//    Optional<GenericEventRecord> eventByEventId = cacheServiceIF.getEventByEventId(reputationDefinitionEventId);
//    boolean present = eventByEventId.isPresent();
//    assertTrue(present);
//
//    assertEquals(1, getJson(aimgHttpClient, HTTP_AIMG, "reputation-definitions").size());
//
//    submitSCEvent(
//       createUpvoteEventForCanonicalRecipient(superconductorRelay),
//       superconductorRelayUrl);
//    waitPause();
//
//    RequestSubscriber<BaseMessage> aImg_local_EventSubscriber_A = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
//    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()),
//       afterimageRelayUrl,
//       aImg_local_EventSubscriber_A);
//
//    validateSpecificAfterimageRequestResults(aImg_local_EventSubscriber_A, 1, 1);
//  }
//
//  private String authorize(String http, String body, Identity signer) throws Exception {
//    ObjectNode unsigned = json.createObjectNode().put("pubkey", signer.getPublicKey().toHexString())
//       .put("created_at", EventWire.now()).put("kind", 27235).put("content", "");
//    unsigned.set("tags", json.valueToTree(List.of(List.of("u", http + API + "curated-formulas"), List.of("method", "POST"),
//       List.of("payload", EventWire.sha256(body.getBytes(StandardCharsets.UTF_8))), List.of("nonce", UUID.randomUUID().toString()))));
//    return "Nostr " + Base64.getEncoder().encodeToString(json.writeValueAsBytes(sign(unsigned, signer)));
//  }
//
//  private ObjectNode sign(ObjectNode draft, Identity signer) throws Exception {
//    var fields = json.createArrayNode().add(0).add(draft.get("pubkey")).add(draft.get("created_at"))
//       .add(draft.get("kind")).add(draft.get("tags")).add(draft.get("content"));
//    String id = EventWire.sha256(json.writeValueAsBytes(fields));
//    byte[] sig = Schnorr.sign(HexFormat.of().parseHex(id), signer.getPrivateKey().getRawData(), new byte[32]);
//    return draft.deepCopy().put("id", id).put("sig", HexFormat.of().formatHex(sig));
//  }
//
//  private JsonNode getJson(HttpClient httpClient, String http, String path) throws Exception {
//    return accepted(get(httpClient, http, API + path));
//  }
//
//  private HttpResponse<String> get(HttpClient httpClient, String http, String path) throws Exception {
//    return httpClient.send(HttpRequest.newBuilder(URI.create(http + path)).GET().build(), HttpResponse.BodyHandlers.ofString());
//  }
//
//  private JsonNode postJson(HttpClient httpClient, String relayUrl, String path, Object body) throws Exception {
//    return accepted(post(httpClient, relayUrl, path, json.writeValueAsString(body), null));
//  }
//
//  private HttpResponse<String> post(HttpClient httpClient, String http, String path, String body, String authorization) throws Exception {
//    var request = HttpRequest.newBuilder(URI.create(http + API + path)).header("Content-Type", "application/json")
//       .POST(HttpRequest.BodyPublishers.ofString(body));
//    if (authorization != null) {
//      request.header("Authorization", authorization);
//    }
//    return httpClient.send(request.build(), HttpResponse.BodyHandlers.ofString());
//  }
//
//  private JsonNode accepted(HttpResponse<String> response) throws IOException {
//    assertEquals(200, response.statusCode(), response.body());
//    return json.readTree(response.body());
//  }
//}
