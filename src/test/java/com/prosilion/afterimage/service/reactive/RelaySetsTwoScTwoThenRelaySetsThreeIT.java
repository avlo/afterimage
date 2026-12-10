package com.prosilion.afterimage.service.reactive;

import com.prosilion.afterimage.config.ScTwoAimgTwoTestConfig;
import com.prosilion.afterimage.service.reactive.abstracts.AbstractDockerRelayIT;
import com.prosilion.nostr.event.BaseEvent;
import com.prosilion.nostr.event.EventIF;
import com.prosilion.nostr.event.RelaySetsEvent;
import com.prosilion.nostr.event.SearchRelaysListEvent;
import com.prosilion.nostr.event.internal.Relay;
import com.prosilion.nostr.message.BaseMessage;
import com.prosilion.nostr.tag.PubKeyTag;
import com.prosilion.nostr.tag.RelaysTag;
import com.prosilion.nostr.user.Identity;
import com.prosilion.subdivisions.client.RequestSubscriber;
import com.prosilion.superconductor.base.cache.CacheServiceIF;
import lombok.NonNull;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles("test")
@Import(ScTwoAimgTwoTestConfig.class)
@TestPropertySource(properties = {
   "superconductor.event.curation.active=true"
})
public class RelaySetsTwoScTwoThenRelaySetsThreeIT extends AbstractDockerRelayIT {
  public static final String SUPERCONDUCTOR_AFTERIMAGE_TWO = "172.19.0.3";

  public static final Relay SUPERCONDUCTOR_DOCKER_RELAY_TWO = new Relay("ws://" + SUPERCONDUCTOR_AFTERIMAGE_TWO + ":5555");

  private final String afterimageRelayUrlThree;
  private final String afterimageRelayUrlLocal;
  private final String superconductorRelayUrlTwo;

  @Autowired
  public RelaySetsTwoScTwoThenRelaySetsThreeIT(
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

    submitRelayEvent_WithDuration(
       createBadgeDefinitionReputationEvent(), 
       afterimageRelayUrlLocal);
    waitPause();

//  at this point, aImg2 is aware of sc1
//  now notify aImg3 (via RELAY SETS EVENT) of aImg2's existence
    submitRelayEvent_WithDuration(
       createRelaysSetsEventMessage(afterimageRelayUrlTwo, afterimageRelayUrlThree), afterimageRelayUrlThree);
    waitPause();

    submitSCEvent(
       createUpvoteEventForCanonicalRecipient(SUPERCONDUCTOR_DOCKER_RELAY_TWO),
       superconductorRelayUrlTwo,
       scUpvoteAndOrDownvoteEventFilter);
    waitPause();

    submitRelayEvent_WithDuration(
       createSearchRelaysListEventMessageAbstractDockerRelay(SUPERCONDUCTOR_DOCKER_RELAY_TWO),
       afterimageRelayUrlLocal);
  }

  @Test
  void testFollowSetsEvent() throws InterruptedException {
    waitPause();
    submitSCEvent(
       createUpvoteEventForCanonicalRecipient(SUPERCONDUCTOR_DOCKER_RELAY),
       superconductorRelayUrl,
       scUpvoteAndOrDownvoteEventFilter);
    waitPause();

    RequestSubscriber<BaseMessage> aImg_2_EventSubscriber_A = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()),
       afterimageRelayUrlTwo,
       aImg_2_EventSubscriber_A);

    validateSpecificAfterimageRequestResults(aImg_2_EventSubscriber_A, 1, "2");

    RequestSubscriber<BaseMessage> aImg_local_EventSubscriber_A = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrlLocal, aImg_local_EventSubscriber_A);

//    waitPause();
    validateSpecificAfterimageRequestResults(aImg_local_EventSubscriber_A, 1, "1");

    submitRelayEvent(
       createSearchRelaysListEventMessageAbstractDockerRelay(SUPERCONDUCTOR_DOCKER_RELAY_TWO),
       afterimageRelayUrlTwo);
    waitPause();

    RequestSubscriber<BaseMessage> aImg_2_EventSubscriber_B = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()),
       afterimageRelayUrlTwo,
       aImg_2_EventSubscriber_B);

    validateSpecificAfterimageRequestResults(aImg_2_EventSubscriber_B, 1, "3");

    RequestSubscriber<BaseMessage> aImg_3_EventSubscriber_A = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()),
       afterimageRelayUrlThree,
       aImg_3_EventSubscriber_A);

    validateSpecificAfterimageRequestResults(aImg_3_EventSubscriber_A, 1, "3");

//  notify local aImgLocal (via RELAY SETS EVENT) of aImg3's existence
    submitRelayEvent_WithDuration(
       createRelaysSetsEventMessage(afterimageRelayUrlTwo, afterimageRelayUrlLocal), afterimageRelayUrlLocal);
    System.out.println("createRelaysSetsEventMessage...");
    waitPause();

    submitSCEvent(
       createUpvoteEventForCanonicalRecipient(SUPERCONDUCTOR_DOCKER_RELAY),
       superconductorRelayUrl,
       scUpvoteAndOrDownvoteEventFilter);
    System.out.println("createUpvoteEventForCanonicalRecipient(SUPERCONDUCTOR_DOCKER_RELAY)...");
    waitPause();
    
    submitSCEvent(
       createUpvoteEventForCanonicalRecipient(SUPERCONDUCTOR_DOCKER_RELAY),
       superconductorRelayUrl,
       scUpvoteAndOrDownvoteEventFilter);
    waitPause();

    submitSCEvent(
       createUpvoteEventForCanonicalRecipient(SUPERCONDUCTOR_DOCKER_RELAY_TWO),
       superconductorRelayUrlTwo,
       scUpvoteAndOrDownvoteEventFilter);
    waitPause();

    submitSCEvent(
       createUpvoteEventForCanonicalRecipient(SUPERCONDUCTOR_DOCKER_RELAY),
       superconductorRelayUrl,
       scUpvoteAndOrDownvoteEventFilter);
    waitPause();

    pairedActual("7");
  }

  private void pairedActual(String expectedScore) throws InterruptedException {
    RequestSubscriber<BaseMessage> aImg_3_EventSubscriber_B = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()),
       afterimageRelayUrlThree,
       aImg_3_EventSubscriber_B);

    validateSpecificAfterimageRequestResults(aImg_3_EventSubscriber_B, 1, expectedScore);

    RequestSubscriber<BaseMessage> aImg_local_EventSubscriber_B = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrlLocal, aImg_local_EventSubscriber_B);

    waitPause();
    validateSpecificAfterimageRequestResults(aImg_local_EventSubscriber_B, 1, expectedScore);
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
}
