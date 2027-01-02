package com.prosilion.afterimage.service.reactive;

import com.prosilion.afterimage.config.ScTwoAimgTwoTestConfig;
import com.prosilion.afterimage.service.reactive.abstracts.AbstractDockerRelayIT;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.BadgeAwardCanonicalEvent;
import com.prosilion.nostr.event.BaseEvent;
import com.prosilion.nostr.event.EventIF;
import com.prosilion.nostr.event.RelaySetsEvent;
import com.prosilion.nostr.event.SearchRelaysListEvent;
import com.prosilion.nostr.event.curated.BadgeDefinitionReputationEvent;
import com.prosilion.nostr.event.internal.Relay;
import com.prosilion.nostr.filter.Filters;
import com.prosilion.nostr.filter.event.KindFilter;
import com.prosilion.nostr.message.BaseMessage;
import com.prosilion.nostr.message.OkMessage;
import com.prosilion.nostr.message.ReqMessage;
import com.prosilion.nostr.tag.PubKeyTag;
import com.prosilion.nostr.tag.RelaysTag;
import com.prosilion.nostr.user.Identity;
import com.prosilion.nostr.user.NostrCheckedException;
import com.prosilion.nostr.util.Util;
import com.prosilion.subdivisions.client.RequestSubscriber;
import com.prosilion.subdivisions.client.reactive.NostrSingleRequestService;
import com.prosilion.superconductor.base.cache.CacheServiceIF;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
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

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles("test")
@Import(ScTwoAimgTwoTestConfig.class)
@TestPropertySource(properties = {
   "superconductor.event.curation.active=true"
})
@Slf4j
// 12 / 12 6:52pm
public class RelaySetsTwoScOneThenRelaySetsThreeIT extends AbstractDockerRelayIT {
  public static final Duration DURATION_SECONDS_EXTENDED = DURATION_SECONDS_5;

  public static final String SUPERCONDUCTOR_AFTERIMAGE_TWO = "172.19.0.3";
  public static final Relay SUPERCONDUCTOR_DOCKER_RELAY_TWO = new Relay("ws://" + SUPERCONDUCTOR_AFTERIMAGE_TWO + ":5555");

  private final String afterimageRelayUrlThree;
  private final String afterimageRelayUrlLocal;
  private final String superconductorRelayUrlTwo;

  private static final int BASE_AIMG = 5;
  private static final int BASE_LOCAL = 4;
  private static final int count_local = 14;
  private static final int count_aimg = count_local;// / 2;
  private static final int EXPECTED_SCORE_AIMG_1_2 = BASE_AIMG + BASE_LOCAL + count_aimg;
  private static final int EXPECTED_SCORE_AIMG_LOCAL = EXPECTED_SCORE_AIMG_1_2;// BASE_AIMG + BASE_LOCAL + count_local;
  private static final int ERROR_MARGIN = 0;

  private final ExecutorService executorService = Executors.newVirtualThreadPerTaskExecutor();

  @Autowired
  public RelaySetsTwoScOneThenRelaySetsThreeIT(
     @NonNull Identity afterimageInstanceIdentity,
     @NonNull @Value("${superconductor.relay.url}") String superconductorRelayUrl,
     @NonNull @Value("${superconductor.relay.url.two}") String superconductorRelayUrlTwo,
     @NonNull @Value("${afterimage.relay.url}") String afterimageRelayUrl,
     @NonNull @Value("${afterimage.relay.url.two}") String afterimageRelayUrlTwo,
     @NonNull @Value("${afterimage.relay.url.three}") String afterimageRelayUrlThree,
     CacheServiceIF cacheServiceIF) throws InterruptedException, NostrCheckedException {
    super(afterimageInstanceIdentity, superconductorRelayUrl, afterimageRelayUrlTwo, cacheServiceIF);
    this.afterimageRelayUrlLocal = afterimageRelayUrl;
    this.afterimageRelayUrlThree = afterimageRelayUrlThree;
    this.superconductorRelayUrlTwo = superconductorRelayUrlTwo;

    setupBadgeDefinitionEvents(badgeDefinitionGenericEventList, superconductorRelayUrlTwo);
    setupFormulaEvents(formulaEventList, afterimageRelayUrlLocal);

    for (BadgeDefinitionReputationEvent event : createBadgeDefinitionReputationEvents(afterimageRelayUrlTwo)) {
      submitRelayEvent_WithDuration(event, afterimageRelayUrlLocal);
    }
    waitPause();

//  at this point, aImg2 is aware of sc1
//  now notify aImg3 (via RELAY SETS EVENT) of aImg2's existence
    submitRelayEvent_WithDuration(
       createRelaysSetsEventMessage(afterimageRelayUrlTwo, afterimageRelayUrlThree), afterimageRelayUrlThree);
    waitPause();

    for (int i = 0; i < BASE_LOCAL; i++) {
      submitSCEvent(
          createUpvoteEventForCanonicalRecipient(SUPERCONDUCTOR_DOCKER_RELAY_TWO),
          superconductorRelayUrlTwo);
    }
    waitPause();

    submitRelayEvent_WithDuration(
       createSearchRelaysListEventMessageAbstractDockerRelay(SUPERCONDUCTOR_DOCKER_RELAY_TWO),
       afterimageRelayUrlLocal);
  }

  @Test
  void testFollowSetsEvent() throws InterruptedException, NostrCheckedException {
    waitPause();
    for (int i = 0; i < BASE_AIMG - 1; i++) {
      submitSCEvent(
         createUpvoteEventForCanonicalRecipient(SUPERCONDUCTOR_DOCKER_RELAY),
         superconductorRelayUrl);
    }
    waitPause();

    RequestSubscriber<BaseMessage> aImg_2_EventSubscriber_A = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()),
       afterimageRelayUrlTwo,
       aImg_2_EventSubscriber_A);

    validateSpecificAfterimageRequestResults(aImg_2_EventSubscriber_A, 1, BASE_AIMG);

    submitRelayEvent(
       createSearchRelaysListEventMessageAbstractDockerRelay(SUPERCONDUCTOR_DOCKER_RELAY_TWO),
       afterimageRelayUrlTwo);
    waitPause();

    RequestSubscriber<BaseMessage> aImg_2_EventSubscriber_B = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()),
       afterimageRelayUrlTwo,
       aImg_2_EventSubscriber_B);

    validateSpecificAfterimageRequestResults(aImg_2_EventSubscriber_B, 1, BASE_AIMG + BASE_LOCAL);

    RequestSubscriber<BaseMessage> aImg_3_EventSubscriber_A = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()),
       afterimageRelayUrlThree,
       aImg_3_EventSubscriber_A);

    validateSpecificAfterimageRequestResults(aImg_3_EventSubscriber_A, 1, BASE_AIMG + BASE_LOCAL);

//  notify local aImgLocal (via RELAY SETS EVENT) of aImg3's existence
    submitRelayEvent_WithDuration(
       createRelaysSetsEventMessage(afterimageRelayUrlTwo, afterimageRelayUrlLocal), afterimageRelayUrlLocal);
//    waitPause(true);

    soutX();
//    waitPause();
    createEvent(count_local);
//    waitPause();
    soutY();
    waitPauseExtended();

//    waitPause(true);
    expectedResult();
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

  private synchronized void createEvent(int count) throws InterruptedException, NostrCheckedException {
    List<BadgeAwardCanonicalEvent> badgeAwardCanonicalEvents = IntStream.range(0, count).mapToObj(index ->
          createUpvoteEventForCanonicalRecipient(index % 2 == 0 ? SUPERCONDUCTOR_DOCKER_RELAY : SUPERCONDUCTOR_DOCKER_RELAY_TWO))
       .toList();

    long distinctCount = badgeAwardCanonicalEvents.stream().map(BaseEvent::getCreatedAt).distinct().count();

    if (badgeAwardCanonicalEvents.size() != distinctCount)
      throw new RuntimeException("badgeAwardCanonicalEvents getCreatedAt distinct shat the bed");

    int index = 0;
    for (BadgeAwardCanonicalEvent badgeAwardCanonicalEvent : badgeAwardCanonicalEvents) {
      awaitBoolean(
         submitRelayEventAwait_WithDuration(
            badgeAwardCanonicalEvent, index % 2 == 0 ? superconductorRelayUrl : superconductorRelayUrlTwo));
      final String repeat1 = StringUtils.leftPad(String.valueOf(index), 2, ' ');
      final String repeat = StringUtils.repeat(repeat1, 100).concat("\n");
      index++;
      System.out.printf(repeat);
      System.out.printf(repeat);
      System.out.printf(repeat);
    }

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

  private void awaitBoolean(OkMessage okMessage) throws NostrCheckedException {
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

  private void await(int count, Consumer<Integer> consumer) throws NostrCheckedException {
    CompletableFuture<Void> voidCompletableFuture = CompletableFuture.runAsync(() ->
          IntStream.range(0, count).forEach(value ->
             assertAll(() -> consumer.accept(value)))
       , executorService);

    RequestSubscriber.await(
       DURATION_MINUTES_DEBUG,
       voidCompletableFuture::isDone);

    assertFalse(voidCompletableFuture.isCompletedExceptionally());
  }

  private void soutX() throws NostrCheckedException {
    await(1000, (integer) -> System.out.println("XXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXXX"));
  }

  private void soutY() throws NostrCheckedException {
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
