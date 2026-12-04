package com.prosilion.afterimage.service.reactive;

import com.prosilion.afterimage.config.ScTwoAimgTwoTestConfig;
import com.prosilion.afterimage.service.reactive.abstracts.AbstractDockerRelayIT;
import com.prosilion.nostr.event.BadgeAwardCanonicalEvent;
import com.prosilion.nostr.event.BaseEvent;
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

import java.util.concurrent.TimeUnit;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles("test")
@Import(ScTwoAimgTwoTestConfig.class)
@TestPropertySource(properties = {
   "superconductor.event.curation.active=true"
})
public class RelaySetsTwoScThreeAImgRelaysIT extends AbstractDockerRelayIT {
  private final String afterimageRelayUrlThree;
  private final Relay superconductorRelayTwo;
  private final Relay afterimageRelayTwo;
  private final Relay afterimageRelayThree;

  @Autowired
  public RelaySetsTwoScThreeAImgRelaysIT(
     @NonNull Identity afterimageInstanceIdentity,
     @NonNull @Value("${superconductor.relay.url}") String superconductorRelayUrl,
     @NonNull @Value("${superconductor.relay.url.two}") String superconductorRelayUrlTwo,
     @NonNull @Value("${afterimage.relay.url}") String afterimageRelayUrl,
     @NonNull @Value("${afterimage.relay.url.two}") String afterimageRelayUrlTwo,
     @NonNull @Value("${afterimage.relay.url.three}") String afterimageRelayUrlThree,
     CacheServiceIF cacheServiceIF) throws InterruptedException {
    super(afterimageInstanceIdentity, superconductorRelayUrl, afterimageRelayUrlTwo, cacheServiceIF);
    this.superconductorRelayTwo = new Relay(superconductorRelayUrlTwo);
    this.afterimageRelayTwo = new Relay(afterimageRelayUrlTwo);
    this.afterimageRelayThree = new Relay(afterimageRelayUrlThree);
    this.afterimageRelayUrlThree = afterimageRelayUrlThree;

    RequestSubscriber<BaseMessage> aImg_2_EventSubscriber_A = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()),
       afterimageRelayUrlTwo,
       aImg_2_EventSubscriber_A);

    validateSpecificAfterimageRequestResults(aImg_2_EventSubscriber_A, 1, "1");

//  at this point, aImg2 is aware of sc1
//  now notify aImg3 (via RELAY SETS EVENT) of aImg2's existence
    submitRelayEvent_WithDuration(
       createRelaysSetsEventMessage(afterimageRelayUrlTwo, afterimageRelayUrlThree), afterimageRelayUrlThree);
    waitPause();

    RequestSubscriber<BaseMessage> aImg_3_EventSubscriber_A = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrlThree, aImg_3_EventSubscriber_A);

    validateSpecificAfterimageRequestResults(aImg_3_EventSubscriber_A, 1, "1");
  }

  @Test
  void testFollowSetsEvent() throws InterruptedException {
// aImg_2 sanity check  
    RequestSubscriber<BaseMessage> aImg_2_EventSubscriber_A = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()),
       afterimageRelayUrlTwo,
       aImg_2_EventSubscriber_A);

    validateSpecificAfterimageRequestResults(aImg_2_EventSubscriber_A, 1, "1");

//  notify local aImg1 (via RELAY SETS EVENT) of aImg3's existence
    submitRelayEvent_WithDuration(
       createRelaysSetsEventMessage(afterimageRelayUrlThree, afterimageRelayUrl), afterimageRelayUrl);
    waitPause();

    RequestSubscriber<BaseMessage> aImg_3_EventSubscriber_A = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrl, aImg_3_EventSubscriber_A);
    validateSpecificAfterimageRequestResults(aImg_3_EventSubscriber_A, 1, "1");

    BadgeAwardCanonicalEvent badgeAwardUpvoteEvent = createUpvoteEventForCanonicalRecipient(SUPERCONDUCTOR_DOCKER_RELAY);
    submitSCEvent(
       badgeAwardUpvoteEvent,
       superconductorRelayUrl,
       scUpvoteAndOrDownvoteEventFilter);
    waitPause();

    RequestSubscriber<BaseMessage> aImg_2_EventSubscriber_B = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrlTwo, aImg_2_EventSubscriber_B);
    validateSpecificAfterimageRequestResults(aImg_2_EventSubscriber_B, 1, "2");

    RequestSubscriber<BaseMessage> aImg_3_EventSubscriber_B = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrlThree, aImg_3_EventSubscriber_B);
    validateSpecificAfterimageRequestResults(aImg_3_EventSubscriber_B, 1, "2");

    RequestSubscriber<BaseMessage> aImg_1_EventSubscriber_B = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrl, aImg_1_EventSubscriber_B);
    validateSpecificAfterimageRequestResults(aImg_1_EventSubscriber_B, 1, "2");

    //  notify local aImg1 (via RELAY SETS EVENT) of aImg2's existence
    submitRelayEvent_WithDuration(
       createRelaysSetsEventMessage(afterimageRelayUrlTwo, afterimageRelayUrl), afterimageRelayUrl);
    waitPause();

    RequestSubscriber<BaseMessage> aImg_1_EventSubscriber_C = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrl, aImg_1_EventSubscriber_C);
    validateSpecificAfterimageRequestResults(aImg_1_EventSubscriber_C, 1, "2");
  }

  private BaseEvent createRelaysSetsEventMessage(String aImgUrl, String notifyAimgUrl) {
    return new RelaySetsEvent(afterimageInstanceIdentity,
       new RelaysTag(new Relay(aImgUrl)),
       "RELAY_SETS_EVENT -> notify " + notifyAimgUrl + " of " + aImgUrl + "'s existence");
  }

  protected BaseEvent createSearchRelaysListEventMessageAbstractDockerRelay(Relay scRelay) {
    return new SearchRelaysListEvent(
       Identity.generateRandomIdentity(),
       new RelaysTag(scRelay),
       "Search Relays List sent from aImg IT 5556");
  }
}
