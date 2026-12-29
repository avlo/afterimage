package com.prosilion.afterimage.service.reactive;

import com.prosilion.afterimage.config.ScTwoAimgTwoTestConfig;
import com.prosilion.afterimage.enums.AfterimageKindType;
import com.prosilion.afterimage.service.reactive.abstracts.AbstractDockerRelayIT;
import com.prosilion.afterimage.util.EventAttributesMap;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.BadgeAwardCanonicalEvent;
import com.prosilion.nostr.event.BaseEvent;
import com.prosilion.nostr.event.EventIF;
import com.prosilion.nostr.event.FormulaEvent;
import com.prosilion.nostr.event.RelaySetsEvent;
import com.prosilion.nostr.event.SearchRelaysListEvent;
import com.prosilion.nostr.event.curated.BadgeDefinitionReputationEvent;
import com.prosilion.nostr.event.curated.CuratedFormulaEvent;
import com.prosilion.nostr.event.internal.Relay;
import com.prosilion.nostr.filter.Filters;
import com.prosilion.nostr.filter.event.KindFilter;
import com.prosilion.nostr.filter.tag.AddressTagFilter;
import com.prosilion.nostr.filter.tag.ExternalIdentityTagFilter;
import com.prosilion.nostr.filter.tag.ReferencedPublicKeyFilter;
import com.prosilion.nostr.message.BaseMessage;
import com.prosilion.nostr.message.EventMessage;
import com.prosilion.nostr.message.OkMessage;
import com.prosilion.nostr.message.ReqMessage;
import com.prosilion.nostr.tag.AddressTag;
import com.prosilion.nostr.tag.IdentifierTag;
import com.prosilion.nostr.tag.PubKeyTag;
import com.prosilion.nostr.tag.RelaysTag;
import com.prosilion.nostr.user.Identity;
import com.prosilion.nostr.user.NostrCheckedException;
import com.prosilion.nostr.user.PublicKey;
import com.prosilion.nostr.util.Util;
import com.prosilion.subdivisions.client.RequestSubscriber;
import com.prosilion.subdivisions.client.reactive.NostrEventPublisher;
import com.prosilion.subdivisions.client.reactive.NostrSingleRequestService;
import com.prosilion.superconductor.base.cache.CacheServiceIF;
import lombok.NonNull;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import static com.prosilion.afterimage.enums.AfterimageKindType.BADGE_AWARD_REPUTATION_EXTERNAL_IDENTITY_TAG;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles("test")
@Import(ScTwoAimgTwoTestConfig.class)
@TestPropertySource(properties = {
   "superconductor.event.curation.active=true"
})
@Slf4j
// 12 / 12 6:52pm
public class PlusTenIT extends AbstractDockerRelayIT {
  public static final Duration DURATION_SECONDS_EXTENDED = DURATION_SECONDS_5;

  public static final String SUPERCONDUCTOR_AFTERIMAGE_TWO = "172.19.0.3";
  public static final Relay SUPERCONDUCTOR_DOCKER_RELAY_TWO = new Relay("ws://" + SUPERCONDUCTOR_AFTERIMAGE_TWO + ":5555");

  private final String afterimageRelayUrlThree;
  private final String afterimageRelayUrlLocal;
  private final String superconductorRelayUrlTwo;

  private static final int BASE_AIMG = 1;
  private static final int BASE_AIMG_TEN = 10;
  private static final int BASE_LOCAL = 1;
  private static final int count_local = 1;
  private static final int count_aimg = count_local;// / 2;
  private static final int EXPECTED_SCORE_AIMG_1_2 = BASE_AIMG + BASE_LOCAL + count_aimg;
  private static final int EXPECTED_SCORE_AIMG_LOCAL = EXPECTED_SCORE_AIMG_1_2;// BASE_AIMG + BASE_LOCAL + count_local;
  private static final int ERROR_MARGIN = 0;

  private final ExecutorService executorService = Executors.newVirtualThreadPerTaskExecutor();

  @Autowired
  public PlusTenIT(
     @NonNull Identity afterimageInstanceIdentity,
     @NonNull @Value("${superconductor.relay.url}") String superconductorRelayUrl,
     @NonNull @Value("${superconductor.relay.url.two}") String superconductorRelayUrlTwo,
     @NonNull @Value("${afterimage.relay.url}") String afterimageRelayUrl,
     @NonNull @Value("${afterimage.relay.url.two}") String afterimageRelayUrlTwo,
     @NonNull @Value("${afterimage.relay.url.three}") String afterimageRelayUrlThree,
     CacheServiceIF cacheServiceIF) throws InterruptedException {
    super(afterimageInstanceIdentity, superconductorRelayUrl, afterimageRelayUrlTwo, cacheServiceIF);
    this.afterimageRelayUrlLocal = afterimageRelayUrl;
    this.afterimageRelayUrlThree = afterimageRelayUrlThree;
    this.superconductorRelayUrlTwo = superconductorRelayUrlTwo;

    setupBadgeDefinitionEvents(badgeDefinitionGenericEventList, superconductorRelayUrlTwo);
    setupFormulaEvents(formulaEventList, afterimageRelayUrlLocal);

    createBadgeDefinitionReputationEvents(afterimageRelayUrlTwo).forEach(event ->
       submitRelayEvent_WithDuration(event, afterimageRelayUrlLocal));
    waitPause();

//  at this point, aImg2 is aware of sc1
//  now notify aImg3 (via RELAY SETS EVENT) of aImg2's existence
    submitRelayEvent_WithDuration(
       createRelaysSetsEventMessage(afterimageRelayUrlTwo, afterimageRelayUrlThree), afterimageRelayUrlThree);
    waitPause();

    IntStream.range(0, BASE_LOCAL).forEach(i ->
       submitSCEvent(
          createUpvoteEventForCanonicalRecipient(SUPERCONDUCTOR_DOCKER_RELAY_TWO),
          superconductorRelayUrlTwo));
    waitPause();

    submitRelayEvent_WithDuration(
       createSearchRelaysListEventMessageAbstractDockerRelay(SUPERCONDUCTOR_DOCKER_RELAY_TWO),
       afterimageRelayUrlLocal);
  }

  @Test
  void testFollowSetsEventScoresBothReputationDefinitions() throws InterruptedException {
    waitPause(true);
    assertAll(
       () -> assertReputationAward(
          repDefnCreator.getPublicKey(), reputationIdentifierTag, BASE_AIMG),
       () -> assertReputationAward(
          whichRepDefnCreatorPublicKey().getPublicKey(), reputationTenIdentifierTag, BASE_AIMG_TEN));

//    submitRelayEvent(
//       createSearchRelaysListEventMessageAbstractDockerRelay(SUPERCONDUCTOR_DOCKER_RELAY_TWO),
//       afterimageRelayUrlTwo);
//    waitPause();
//
//    RequestSubscriber<BaseMessage> aImg_2_EventSubscriber_B = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
//    submitAfterImageReqWithSubscriber(
//       new PubKeyTag(recipient.getPublicKey()),
//       repDefnCreator.getPublicKey(),
//       reputationIdentifierTag,
//       afterimageRelayUrlTwo,
//       aImg_2_EventSubscriber_B);
//
//    validateSpecificAfterimageRequestResults(aImg_2_EventSubscriber_B, 1, BASE_AIMG + BASE_LOCAL);
//
//    RequestSubscriber<BaseMessage> aImg_3_EventSubscriber_A = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
//    submitAfterImageReqWithSubscriber(
//       new PubKeyTag(recipient.getPublicKey()),
//       repDefnCreator.getPublicKey(),
//       reputationIdentifierTag,
//       afterimageRelayUrlThree,
//       aImg_3_EventSubscriber_A);
//
//    validateSpecificAfterimageRequestResults(aImg_3_EventSubscriber_A, 1, BASE_AIMG + BASE_LOCAL);
//
////  notify local aImgLocal (via RELAY SETS EVENT) of aImg3's existence
//    submitRelayEvent_WithDuration(
//       createRelaysSetsEventMessage(afterimageRelayUrlTwo, afterimageRelayUrlLocal), afterimageRelayUrlLocal);
//    waitPause(true);
//
//    soutX();
////    waitPause();
//    createEvent(count_local);
////    waitPause();
//    soutY();
//    waitPauseExtended();
//
////    waitPause(true);
//    expectedResult();
  }

  private void assertReputationAward(PublicKey creator, IdentifierTag identifier, int expectedScore) {
    RequestSubscriber<BaseMessage> subscriber = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(
       new PubKeyTag(recipient.getPublicKey()), creator, identifier, afterimageRelayUrlTwo, subscriber);

    List<String> scores = getEventIFs(subscriber.getItems()).stream().map(EventIF::getContent).toList();
    assertEquals(
       List.of(String.valueOf(expectedScore)),
       scores,
       identifier.getUuid());
  }

  public Identity whichRepDefnCreatorPublicKey() {
//    return repDefnCreator;
    return repDefnCreatorDifferent;
  }

  protected void submitAfterImageReqWithSubscriber(
     PubKeyTag recipientPubKeyTag,
     PublicKey repDefnCreator,
     IdentifierTag reputationIdentifierTag,
     String url,
     RequestSubscriber<BaseMessage> subscriber) {
    new NostrSingleRequestService().send(
       createAfterImageReqMessage(
          Util.generateRandomHex64String(),
          recipientPubKeyTag, repDefnCreator, reputationIdentifierTag),
       url, subscriber);
  }

  @SneakyThrows
  protected ReqMessage createAfterImageReqMessage(String subscriberId, PubKeyTag recipientPubKeyTag, PublicKey repDefnCreator, IdentifierTag reputationIdentifierTag) {
    ReqMessage reqMessage = new ReqMessage(
       subscriberId,
       createBadgeAwardRecipientFilters(recipientPubKeyTag, repDefnCreator, reputationIdentifierTag));
    log.debug(Util.prettyFormatJson(reqMessage.encode(), 2));
    return reqMessage;
  }

  protected Filters createBadgeAwardRecipientFilters(PubKeyTag recipientPubKeyTag, PublicKey repDefnCreator, IdentifierTag reputationIdentifierTag) {
    return new Filters(
       new KindFilter(
          Kind.BADGE_AWARD_EVENT),
       new AddressTagFilter(
          new AddressTag(
             Kind.BADGE_DEFINITION_EVENT,
             repDefnCreator,
             reputationIdentifierTag)),
       new ReferencedPublicKeyFilter(recipientPubKeyTag),
       new ExternalIdentityTagFilter(BADGE_AWARD_REPUTATION_EXTERNAL_IDENTITY_TAG));
  }

  @Override
  protected List<EventAttributesMap<CuratedFormulaEvent>> setupFormulaEvents(
     List<EventAttributesMap<FormulaEvent>> formulaEvents,
     String aImgUrl) {
    formulaEvents.forEach(formulaEvent -> assertTrue(
       new NostrEventPublisher(aImgUrl)
          .send(
             new EventMessage(formulaEvent.getEvent())
             ,
             DURATION_MINUTES_DEBUG
          ).getFlag()));

    List<CuratedFormulaEvent> dbCuratedFormulaEventList1 = getDbCuratedFormulaEventList(aImgUrl);
    List<EventAttributesMap<CuratedFormulaEvent>> list = dbCuratedFormulaEventList1.stream()
       .map(curatedFormulaEvent ->
          new EventAttributesMap<>(
             curatedFormulaEvent,
             curatedFormulaEvent.getFormulaEventCreatorPublicKey(),
             curatedFormulaEvent.getIdentifierTag())).toList();

    return list;
  }

  @Override
  protected List<BadgeDefinitionReputationEvent> createBadgeDefinitionReputationEvents(String afterimageRelayUrl) {
    List<FormulaEvent> plusOneAndMinusOneFormulaEvents = formulaEventList.stream().filter(map ->
          map.getIdentifierTag().getUuid().equals(formulaPlusOneIdentifierTag.getUuid()) ||
             map.getIdentifierTag().getUuid().equals(formulaMinusOneIdentifierTag.getUuid()))
       .map(EventAttributesMap::getEvent)
       .toList();

    List<IdentifierTag> plusOneMinusOneHashes = plusOneAndMinusOneFormulaEvents.stream().map(formulaEvent ->
       CuratedFormulaEvent.hashedAddressTagIdentifierTag(formulaEvent.getAddressTag(), formulaEvent.getIdentifierTag())
    ).toList();

    BadgeDefinitionReputationEvent badgeDefinitionReputationPlusMinusEvent = new BadgeDefinitionReputationEvent(
       repDefnCreator,
       afterimageInstanceIdentity.getPublicKey(),
       reputationIdentifierTag,
       AfterimageKindType.BADGE_DEFINITION_REPUTATION_EXTERNAL_IDENTITY_TAG,
       new Relay(afterimageRelayUrl),
       EventAttributesMap.asEventList(
          this.dbCuratedFormulaEventList.stream()
             .filter(map ->
                plusOneMinusOneHashes.contains(map.getIdentifierTag())).toList()));

    BadgeDefinitionReputationEvent badgeDefinitionReputationPlusTenEvent = new BadgeDefinitionReputationEvent(
       whichRepDefnCreatorPublicKey(),
       afterimageInstanceIdentity.getPublicKey(),
       reputationTenIdentifierTag,
       AfterimageKindType.BADGE_DEFINITION_REPUTATION_EXTERNAL_IDENTITY_TAG,
       new Relay(afterimageRelayUrl),
       EventAttributesMap.asEventList(
          this.dbCuratedFormulaEventList.stream()
             .filter(map ->
                !plusOneMinusOneHashes.contains(map.getIdentifierTag())).toList()));

    return List.of(badgeDefinitionReputationPlusMinusEvent, badgeDefinitionReputationPlusTenEvent);
  }

  protected List<EventAttributesMap<FormulaEvent>> createFormulaEventList(Relay superconductorRelay) {
    List<EventAttributesMap<FormulaEvent>> eventAttributesMap = EventAttributesMap.asEventAttributesMap(
       List.of(
          createPlusOneFormulaEvent(superconductorRelay)
          ,
          createMinusOneFormulaEvent(superconductorRelay)
          ,
          createPlusTenFormulaEvent(superconductorRelay)
       ));
    return eventAttributesMap;
  }

  protected FormulaEvent createPlusTenFormulaEvent(Relay superconductorRelay) {
    return new FormulaEvent(
       formulaCreator,
       formulaPlusTenIdentifierTag,
       EventAttributesMap.getFirstByIdentifierTag(
          this.badgeDefinitionGenericEventList, upvoteIdentifierTag),
       PLUS_TEN_FORMULA,
       superconductorRelay);
  }


  private void expectedResult() throws InterruptedException {
    RequestSubscriber<BaseMessage> aImg_2_EventSubscriber = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()),
       afterimageRelayUrlTwo,
       aImg_2_EventSubscriber);
    waitPause();

    List<NostrCheckedException> nostrCheckedExceptions = new ArrayList<>();
    try {
      validateSpecificAfterimageRequestResultsWithErrorMargin("aImg_2_EventSubscriber", aImg_2_EventSubscriber, 1, EXPECTED_SCORE_AIMG_1_2);
    } catch (NostrCheckedException e) {
      nostrCheckedExceptions.add(e);
    }

    RequestSubscriber<BaseMessage> aImg_3_EventSubscriber = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()),
       afterimageRelayUrlThree,
       aImg_3_EventSubscriber);
    waitPause();
    try {
      validateSpecificAfterimageRequestResultsWithErrorMargin("aImg_3_EventSubscriber", aImg_3_EventSubscriber, 1, EXPECTED_SCORE_AIMG_1_2);
    } catch (NostrCheckedException e) {
      nostrCheckedExceptions.add(e);
    }

    RequestSubscriber<BaseMessage> aImg_local_EventSubscriber = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrlLocal, aImg_local_EventSubscriber);
    waitPause();
    try {
      validateSpecificAfterimageRequestResultsWithErrorMargin("aImg_local_EventSubscriber", aImg_local_EventSubscriber, 1, EXPECTED_SCORE_AIMG_LOCAL);
    } catch (NostrCheckedException e) {
      nostrCheckedExceptions.add(e);
    }

    if (!nostrCheckedExceptions.isEmpty()) {
      System.out.printf("[%s] nostrCheckedExceptions occurred:\n", nostrCheckedExceptions.size());
      System.out.println(nostrCheckedExceptions.stream()
         .map(Throwable::getMessage).collect(Collectors.joining(",\n")));
      fail();
    }
  }

  protected synchronized List<EventIF> validateSpecificAfterimageRequestResultsWithErrorMargin(String subscriberName, RequestSubscriber<BaseMessage> subscriber, int expectedCount, int expectedScore) throws NostrCheckedException {
    log.debug("called validateSpecificAfterimageRequestResultsWithErrorMargin on [{}]", subscriberName);
    List<EventIF> events = getEventIFs(subscriber.getItems());
    validateCount(events, expectedCount);

    int lowerBound = expectedScore - ERROR_MARGIN;

    List<Integer> scores = events.stream().map(EventIF::getContent).map(Integer::parseInt).toList();

    log.debug("checking subscriberName [{}] actual scores [{}] vs expected score [{}]", subscriberName, scores, expectedScore);

    if (scores.contains(expectedScore)) {
      String startExactMatch = String.format("EXACT MATCH +++++++++++++++++++++++++++++++ %s - SCORE ++++++++++++++++++++++++++++++ EXACT MATCH", subscriberName);
      log.debug(startExactMatch);
      log.debug(startExactMatch);
      log.debug(startExactMatch);
      log.info("{} expected score                 [ {} ]", subscriberName, expectedScore);
      String endExactMatch = "EXACT MATCH +-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+ SCORE +-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+ EXACT MATCH";
      log.debug(endExactMatch);
      log.debug(endExactMatch);
      log.debug(endExactMatch);
      assertTrue(true);
      return events;
    }

    int actualScore = scores.stream().max(Integer::compareTo).orElseThrow();
    StringBuilder builder = new StringBuilder();
    String startWarning = String.format("START WARNING <><><><><><><><><><><><><><><><><><><><><> %s - SCORES differ <><><><><><><><><><><><><><><><><><><><><> START WARNING\n", subscriberName);
    builder.append(startWarning);
    builder.append(startWarning);
    builder.append(startWarning);
    builder.append(String.format("%s expected score: [%s]%n", subscriberName, expectedScore));
    builder.append(String.format("%s   actual score: [%s]%n", subscriberName, actualScore));
    builder.append("--------\n");
    builder.append(String.format("%s    lower bound: [%s]%n", subscriberName, lowerBound));
    builder.append("--------\n");
    builder.append(String.format("score events content: [%s]%n", events.stream().map(EventIF::getContent).collect(Collectors.joining(", "))));
    builder.append(String.format("score events:%n%s", events.stream().map(EventIF::createPrettyPrintJson).collect(Collectors.joining(",\n"))));
    String endWarning = "END WARNING ()()()()()()()()()()()()()()()()()()()()() SCORES differ ()()()()()()()()()()()()()()()()()()()()() END WARNING\n";
    builder.append("\n");
    builder.append(endWarning);
    builder.append(endWarning);
    builder.append(endWarning);
    boolean condition = actualScore >= lowerBound && actualScore <= expectedScore;
    if (!condition) {
      throw new NostrCheckedException(builder.toString());
    }
    return events;
  }

  private synchronized void createEvent(int count) throws InterruptedException {
    List<BadgeAwardCanonicalEvent> badgeAwardCanonicalEvents = IntStream.range(0, count).mapToObj(index ->
          createUpvoteEventForCanonicalRecipient(index % 2 == 0 ? SUPERCONDUCTOR_DOCKER_RELAY : SUPERCONDUCTOR_DOCKER_RELAY_TWO))
       .toList();

    long distinctCount = badgeAwardCanonicalEvents.stream().map(BaseEvent::getCreatedAt).distinct().count();

    if (badgeAwardCanonicalEvents.size() != distinctCount)
      throw new RuntimeException("badgeAwardCanonicalEvents getCreatedAt distinct shat the bed");

    var ref = new Object() {
      int index = 0;
    };

    badgeAwardCanonicalEvents.forEach(badgeAwardCanonicalEvent -> {
      awaitBoolean(
         submitRelayEventAwait_WithDuration(
            badgeAwardCanonicalEvent, ref.index % 2 == 0 ? superconductorRelayUrl : superconductorRelayUrlTwo));
      final String repeat1 = StringUtils.leftPad(String.valueOf(ref.index), 2, ' ');
      final String repeat = StringUtils.repeat(repeat1, 100).concat("\n");
      ref.index++;
      System.out.printf(repeat);
      System.out.printf(repeat);
      System.out.printf(repeat);
    });

    waitPause();
    List<EventIF> sanityCheckSuperconductorRelayUrlEvents = getEventIFs(
       new NostrSingleRequestService().send(
          new ReqMessage(
             Util.generateRandomHex64String(),
             new Filters(new KindFilter(Kind.BADGE_AWARD_EVENT))),
          superconductorRelayUrl,
          DURATION_MINUTES_DEBUG));
    int scRelayExpectedCount = (count / 2) + BASE_AIMG;
    if (sanityCheckSuperconductorRelayUrlEvents.size() != scRelayExpectedCount) {
      System.out.printf("sanityCheckSuperconductorRelayUrlEvents expected count [%s] but was [%s]\n", scRelayExpectedCount, sanityCheckSuperconductorRelayUrlEvents.size());
      throw new RuntimeException("sanityCheckSuperconductorRelayUrlEvents shat the bed");
    }
    log.debug("correct scRelayExpectedCount: [{}], ", scRelayExpectedCount);

    waitPause();
    List<EventIF> sanityCheckSuperconductorRelayUrlTwoEvents = getEventIFs(
       new NostrSingleRequestService().send(
          new ReqMessage(
             Util.generateRandomHex64String(),
             new Filters(new KindFilter(Kind.BADGE_AWARD_EVENT))),
          superconductorRelayUrlTwo,
          DURATION_MINUTES_DEBUG));
    int scRelayTwoExpectedCount = (count / 2) + BASE_LOCAL;
    if (sanityCheckSuperconductorRelayUrlTwoEvents.size() != scRelayTwoExpectedCount) {
      System.out.printf("sanityCheckSuperconductorRelayUrlTwoEvents expected count [%s] but was [%s]\n", scRelayTwoExpectedCount, sanityCheckSuperconductorRelayUrlTwoEvents.size());
      throw new RuntimeException("sanityCheckSuperconductorRelayUrlTwoEvents shat the bed");
    }
    log.debug("correct scRelayTwoExpectedCount: [{}], ", scRelayTwoExpectedCount);
  }

  private void awaitBoolean(OkMessage okMessage) {
    CompletableFuture<Void> voidCompletableFuture = CompletableFuture.runAsync(() ->
          assertTrue(okMessage::getFlag)
       , executorService);

    RequestSubscriber.await(
       DURATION_MINUTES_DEBUG,
       voidCompletableFuture::isDone);

    assertFalse(voidCompletableFuture.isCompletedExceptionally());
  }

  protected BaseEvent createSearchRelaysListEventMessageAbstractDockerRelay(Relay scRelay) {
    return new SearchRelaysListEvent(
       Identity.generateRandomIdentity(),
       new RelaysTag(scRelay),
       String.format("Search Relays List [%s] sent from aImg IT 5556", scRelay.getUrl()));
  }

  private BaseEvent createRelaysSetsEventMessage(String aImgUrl, String notifyAimgUrl) {
    return new RelaySetsEvent(afterimageInstanceIdentity,
       new RelaysTag(new Relay(aImgUrl)),
       "RELAY_SETS_EVENT -> notify " + notifyAimgUrl + " of " + aImgUrl + "'s existence");
  }

  protected BaseEvent createSearchRelaysListEventMessage(Relay scRelay) {
    return new SearchRelaysListEvent(
       Identity.generateRandomIdentity(),
       new RelaysTag(scRelay),
       "Search Relays List sent from aImg IT 5556");
  }

  private void await(int count, Consumer<Integer> consumer) {
    CompletableFuture<Void> voidCompletableFuture = CompletableFuture.runAsync(() ->
          IntStream.range(0, count).forEach(value ->
             assertAll(() -> consumer.accept(value)))
       , executorService);

    RequestSubscriber.await(
       DURATION_MINUTES_DEBUG,
       voidCompletableFuture::isDone);

    assertFalse(voidCompletableFuture.isCompletedExceptionally());
  }

  private void soutX() {
    await(1000, (integer) -> System.out.println("XXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXX"));
  }

  private void soutY() {
    await(20, (integer) -> System.out.println("YYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYYY"));
  }

  public void waitPauseExtended() throws InterruptedException {
//    boolean manualVal = true;
//    while (manualVal) {
//      TimeUnit.MILLISECONDS.sleep(2000);
//    }

    if (!WAIT_PAUSE_DEBUG_MODE) {
      System.out.printf("waitPauseExtended() [%s]...\n", DURATION_SECONDS_EXTENDED);
      TimeUnit.MILLISECONDS.sleep(DURATION_SECONDS_EXTENDED.toMillis());
    }
  }
}
