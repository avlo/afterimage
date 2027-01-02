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
// 12 / 12 2:27 pm
public class RelaySetsTwoScTwoThenRelaySetsThreeIT extends AbstractDockerRelayIT {
  public static final Duration DURATION_SECONDS_EXTENDED = DURATION_SECONDS_5;

  public static final String SUPERCONDUCTOR_AFTERIMAGE_TWO = "172.19.0.3";
  public static final Relay SUPERCONDUCTOR_DOCKER_RELAY_TWO = new Relay("ws://" + SUPERCONDUCTOR_AFTERIMAGE_TWO + ":5555");

  private final String afterimageRelayUrlThree;
  private final String afterimageRelayUrlLocal;
  private final String superconductorRelayUrlTwo;

  private static final int BASE = 3;
  private static final int countUpVote = 4;
  private static final int countDownVote = 2;
  private static final int EXPECTED_SCORE = BASE + countUpVote - countDownVote;

  private final ExecutorService executorService = Executors.newVirtualThreadPerTaskExecutor();

  @Autowired
  public RelaySetsTwoScTwoThenRelaySetsThreeIT(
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

    submitSCEvent(
       createUpvoteEventForCanonicalRecipient(SUPERCONDUCTOR_DOCKER_RELAY_TWO),
       superconductorRelayUrlTwo);
    waitPause();

    submitRelayEvent_WithDuration(
       createSearchRelaysListEventMessageAbstractDockerRelay(SUPERCONDUCTOR_DOCKER_RELAY_TWO),
       afterimageRelayUrlLocal);
  }

  @Test
  void testFollowSetsEvent() throws InterruptedException, NostrCheckedException {
    waitPause();
    submitSCEvent(
       createUpvoteEventForCanonicalRecipient(SUPERCONDUCTOR_DOCKER_RELAY),
       superconductorRelayUrl);
    waitPause();

    RequestSubscriber<BaseMessage> aImg_2_EventSubscriber_A = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()),
       afterimageRelayUrlTwo,
       aImg_2_EventSubscriber_A);

    validateSpecificAfterimageRequestResults(aImg_2_EventSubscriber_A, 1, 2);

    RequestSubscriber<BaseMessage> aImg_local_EventSubscriber_A = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()),
       afterimageRelayUrlLocal,
       aImg_local_EventSubscriber_A);

//    waitPause();
    validateSpecificAfterimageRequestResults(aImg_local_EventSubscriber_A, 1, 1);

    submitRelayEvent(
       createSearchRelaysListEventMessageAbstractDockerRelay(SUPERCONDUCTOR_DOCKER_RELAY_TWO),
       afterimageRelayUrlTwo);
    waitPause();

    RequestSubscriber<BaseMessage> aImg_2_EventSubscriber_B = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()),
       afterimageRelayUrlTwo,
       aImg_2_EventSubscriber_B);

    validateSpecificAfterimageRequestResults(aImg_2_EventSubscriber_B, 1, BASE);

    RequestSubscriber<BaseMessage> aImg_3_EventSubscriber_A = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()),
       afterimageRelayUrlThree,
       aImg_3_EventSubscriber_A);

    validateSpecificAfterimageRequestResults(aImg_3_EventSubscriber_A, 1, BASE);

//  notify local aImgLocal (via RELAY SETS EVENT) of aImg3's existence
    submitRelayEvent_WithDuration(
       createRelaysSetsEventMessage(afterimageRelayUrlTwo, afterimageRelayUrlLocal), afterimageRelayUrlLocal);
    System.out.println("createRelaysSetsEventMessage...");
    waitPause();

    soutX();
    waitPause();
    createEventUpvote();
    createEventDownvote();
    waitPause();
    soutY();
    waitPauseExtended();

    expectedResult(EXPECTED_SCORE);

//    submitSCEvent(
//       createDownvoteEventForCanonicalRecipient(SUPERCONDUCTOR_DOCKER_RELAY_TWO),
//       superconductorRelayUrlTwo);
//
//    expectedResult(EXPECTED_SCORE-1);
//
//    submitSCEvent(
//       createDownvoteEventForCanonicalRecipient(SUPERCONDUCTOR_DOCKER_RELAY_TWO),
//       superconductorRelayUrlTwo);
//
//    expectedResult(EXPECTED_SCORE-2);
    
    waitPause();
  }

  private void expectedResult(int expectedScore) throws InterruptedException {
    RequestSubscriber<BaseMessage> aImg_2_EventSubscriber = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()),
       afterimageRelayUrlTwo,
       aImg_2_EventSubscriber);
    waitPause();
    
    List<NostrCheckedException> nostrCheckedExceptions = new ArrayList<>();
    try {
      validateSpecificAfterimageRequestResultsWithErrorMargin("aImg_2_EventSubscriber", aImg_2_EventSubscriber, 1, expectedScore);
    } catch (NostrCheckedException e) {
      nostrCheckedExceptions.add(e);
    }

    RequestSubscriber<BaseMessage> aImg_3_EventSubscriber = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()),
       afterimageRelayUrlThree,
       aImg_3_EventSubscriber);
    waitPause();
    try {
      validateSpecificAfterimageRequestResultsWithErrorMargin("aImg_3_EventSubscriber", aImg_3_EventSubscriber, 1, expectedScore);
    } catch (NostrCheckedException e) {
      nostrCheckedExceptions.add(e);
    }

    RequestSubscriber<BaseMessage> aImg_local_EventSubscriber = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrlLocal, aImg_local_EventSubscriber);
    waitPause();
    try {
      validateSpecificAfterimageRequestResultsWithErrorMargin("aImg_local_EventSubscriber", aImg_local_EventSubscriber, 1, expectedScore);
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
    List<EventIF> events = getEventIFs(subscriber.getItems());
    validateCount(events, expectedCount);

    List<Integer> scores = events.stream().map(EventIF::getContent).map(Integer::parseInt).toList();

    if (scores.contains(expectedScore)) {
      String startExactMatch = String.format("EXACT MATCH +++++++++++++++++++++++++++++++++++++++++++++ %s - SCORE +++++++++++++++++++++++++++++++++++++++++++++ EXACT MATCH ", subscriberName);
      log.debug(startExactMatch);
      log.debug(startExactMatch);
      log.debug(startExactMatch);
      log.debug("{} expected score [{}] matches actual", subscriberName, expectedScore);
      String endExactMatch = "EXACT MATCH +-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+ SCORE +-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+-+ EXACT MATCH ";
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
    builder.append(String.format("%s    lower bound: [%s]%n", subscriberName, expectedScore));
    builder.append("--------\n");
    builder.append(String.format("score events content: [%s]%n", events.stream().map(EventIF::getContent).collect(Collectors.joining(", \n"))));
    builder.append(String.format("score events:%n%s", events.stream().map(EventIF::createPrettyPrintJson).collect(Collectors.joining(",\n"))));
    String endWarning = "END WARNING ()()()()()()()()()()()()()()()()()()()()() SCORES differ ()()()()()()()()()()()()()()()()()()()()() END WARNING\n";
    builder.append("\n");
    builder.append(endWarning);
    builder.append(endWarning);
    builder.append(endWarning);
    if (actualScore != expectedScore) {
      throw new NostrCheckedException(builder.toString());
    }
    return events;
  }

  private synchronized void createEventUpvote() throws InterruptedException, NostrCheckedException {
    List<BadgeAwardCanonicalEvent> badgeAwardUpvoteEvents = IntStream.range(0, countUpVote).mapToObj(index ->
          createUpvoteEventForCanonicalRecipient(index % 2 == 0 ? SUPERCONDUCTOR_DOCKER_RELAY : SUPERCONDUCTOR_DOCKER_RELAY_TWO))
       .toList();
    int scRelayExpectedCount = countUpVote/2+2;
    int scRelayTwoExpectedCount = countUpVote/2+1;
    log.debug("inside createEventUpvote using scRelayExpectedCount [ {} ], scRelayTwoExpectedCount: [ {} ]",
       scRelayExpectedCount, scRelayTwoExpectedCount);
    createEvent(badgeAwardUpvoteEvents, scRelayExpectedCount, scRelayTwoExpectedCount, "createEventUpvote");
    log.debug("passed createEventUpvote");
  }

  private synchronized void createEventDownvote() throws InterruptedException, NostrCheckedException {
    List<BadgeAwardCanonicalEvent> badgeAwardDownvoteEvents = IntStream.range(0, countDownVote).mapToObj(index ->
          createDownvoteEventForCanonicalRecipient(index % 2 == 0 ? SUPERCONDUCTOR_DOCKER_RELAY : SUPERCONDUCTOR_DOCKER_RELAY_TWO))
       .toList();
    int scRelayExpectedCount = countUpVote/2 + countDownVote/2 + 2;
    int scRelayTwoExpectedCount = countUpVote/2 + countDownVote/2 + 1;
    log.debug("inside createEventDownvote using scRelayExpectedCount [ {} ], scRelayTwoExpectedCount: [ {} ]",
       scRelayExpectedCount, scRelayTwoExpectedCount);
    createEvent(badgeAwardDownvoteEvents, scRelayExpectedCount, scRelayTwoExpectedCount, "createEventDownvote");
    log.debug("passed createEventDownvote");
  }
  
  private synchronized void createEvent(
     List<BadgeAwardCanonicalEvent> badgeAwardCanonicalEvents,
     int scRelayExpectedCount,
     int scRelayTwoExpectedCount,
     String name) throws InterruptedException, NostrCheckedException {
    long distinctCount = badgeAwardCanonicalEvents.stream().map(BaseEvent::getCreatedAt).distinct().count();

    if (badgeAwardCanonicalEvents.size() != distinctCount)
      throw new RuntimeException("badgeAwardCanonicalEvents getCreatedAt distinct shat the bed");

    int index = 0;
    for (BadgeAwardCanonicalEvent badgeAwardCanonicalEvent : badgeAwardCanonicalEvents) {
      awaitBoolean(
         submitRelayEventAwait_WithDuration(
            badgeAwardCanonicalEvent, index % 2 == 0 ? superconductorRelayUrl : superconductorRelayUrlTwo));
      final String repeat = StringUtils.repeat(String.valueOf(index), 200).concat("\n");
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
    if (sanityCheckSuperconductorRelayUrlEvents.size() != scRelayExpectedCount) {
      System.out.printf("sanityCheckSuperconductorRelayUrlEvents expected count [%s] but was [%s]\n", scRelayExpectedCount, sanityCheckSuperconductorRelayUrlEvents.size());
      throw new RuntimeException("sanityCheckSuperconductorRelayUrlEvents shat the bed");
    }
    log.debug("{} correct scRelayExpectedCount: [{}], ", name, scRelayExpectedCount);

    waitPause();
    List<EventIF> sanityCheckSuperconductorRelayUrlTwoEvents = getEventIFs(
       new NostrSingleRequestService().send(
          new ReqMessage(
             Util.generateRandomHex64String(),
             new Filters(new KindFilter(Kind.BADGE_AWARD_EVENT))),
          superconductorRelayUrlTwo,
          DURATION_MINUTES_DEBUG));
    if (sanityCheckSuperconductorRelayUrlTwoEvents.size() != scRelayTwoExpectedCount) {
      System.out.printf("sanityCheckSuperconductorRelayUrlTwoEvents expected count [%s] but was [%s]\n", scRelayTwoExpectedCount, sanityCheckSuperconductorRelayUrlTwoEvents.size());
      throw new RuntimeException("sanityCheckSuperconductorRelayUrlTwoEvents shat the bed");
    }
    log.debug("{} correct scRelayTwoExpectedCount: [{}], ", name, scRelayTwoExpectedCount);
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
