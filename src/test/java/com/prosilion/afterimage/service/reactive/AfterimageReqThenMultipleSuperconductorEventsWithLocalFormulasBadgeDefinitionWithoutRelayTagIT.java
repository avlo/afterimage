//package com.prosilion.afterimage.service.reactive;
//
//import com.prosilion.afterimage.config.ScOneAimgSameRelayTestConfig;
//import com.prosilion.afterimage.service.reactive.abstracts.AbstractWithoutRelayTagIT;
//import com.prosilion.nostr.NostrException;
//import com.prosilion.nostr.event.EventIF;
//import com.prosilion.nostr.event.internal.Relay;
//import com.prosilion.nostr.message.BaseMessage;
//import com.prosilion.nostr.tag.PubKeyTag;
//import com.prosilion.nostr.user.Identity;
//import com.prosilion.subdivisions.client.RequestSubscriber;
//import com.prosilion.superconductor.base.cache.CacheServiceIF;
//import lombok.NonNull;
//import lombok.extern.slf4j.Slf4j;
//import org.junit.jupiter.api.MethodOrderer;
//import org.junit.jupiter.api.Test;
//import org.junit.jupiter.api.TestMethodOrder;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.beans.factory.annotation.Value;
//import org.springframework.boot.test.context.SpringBootTest;
//import org.springframework.context.annotation.Import;
//import org.springframework.test.context.ActiveProfiles;
//import org.springframework.test.context.TestPropertySource;
//
//import java.util.List;
//import java.util.concurrent.TimeUnit;
//
//@Slf4j
//@TestMethodOrder(MethodOrderer.MethodName.class)
//@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
//@ActiveProfiles("test")
//@Import(ScOneAimgSameRelayTestConfig.class)
//@TestPropertySource(properties = {
//   "superconductor.event.curation.active=true"
//})
//public class AfterimageReqThenMultipleSuperconductorEventsWithLocalFormulasBadgeDefinitionWithoutRelayTagIT extends AbstractWithoutRelayTagIT {
//  private final Relay superconductorRelay = new Relay("ws://localhost:5555");
//  private final Relay afterimageRelay = new Relay("ws://localhost:5556");
//
//  @Autowired
//  public AfterimageReqThenMultipleSuperconductorEventsWithLocalFormulasBadgeDefinitionWithoutRelayTagIT(
//     @NonNull Identity afterimageInstanceIdentity,
//     @NonNull @Value("${superconductor.relay.url}") String superconductorRelayUrl,
//     @NonNull @Value("${afterimage.relay.url}") String afterimageRelayUrl,
//     @NonNull CacheServiceIF cacheServiceIF) {
//    super(afterimageInstanceIdentity, superconductorRelayUrl, afterimageRelayUrl, cacheServiceIF);
//  }
//
//  @Test
//  void superconductorEventAddressTagWithoutRelayTriesSourceRelayThenAfterimageReq() throws NostrException, InterruptedException {
//    TimeUnit.MILLISECONDS.sleep(DURATION_SECONDS_NORMAL.toMillis());
//    RequestSubscriber<BaseMessage> reputationRequestSubscriber = new RequestSubscriber<>(DURATION_SECONDS_NORMAL);
//    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrl, reputationRequestSubscriber);
//
//    // # --------------------- SC EVENT 1 of 2-------------------
////    begin event creation for submission to SC
//    EventIF upvoteEvent_1 = submitSCEvent(
//       createUpvoteEventForCanonicalRecipient(superconductorRelay),
//       superconductorRelayUrl, upvoteAndOrDownvoteEventFilter);
//    TimeUnit.MILLISECONDS.sleep(DURATION_SECONDS_NORMAL.toMillis());
//    submitAimgEvent(upvoteEvent_1);
//    TimeUnit.MILLISECONDS.sleep(DURATION_SECONDS_NORMAL.toMillis());
//
//// # --------------------- SC EVENT 2 of 2-------------------
////    begin event creation for submission to SC
//    EventIF upvoteEvent_2 = submitSCEvent(
//       createUpvoteEventForCanonicalRecipient(superconductorRelay),
//       superconductorRelayUrl, upvoteAndOrDownvoteEventFilter);
//    TimeUnit.MILLISECONDS.sleep(DURATION_SECONDS_NORMAL.toMillis());
//    submitAimgEvent(upvoteEvent_2);
//    TimeUnit.MILLISECONDS.sleep(DURATION_SECONDS_NORMAL.toMillis());
//
//// subscriber gets both events, starting with the first...    
//    List<EventIF> eventIFS = validateSpecificAfterimageRequestResults(reputationRequestSubscriber, 1, "2");
//
//// now validate the second    
////    assertEquals("2", eventIFS.getLast().getContent());
//  }
//}
