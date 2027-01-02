package com.prosilion.afterimage.service.reactive;

import com.prosilion.afterimage.config.ScOneAimgOneTestConfig;
import static com.prosilion.afterimage.service.reactive.abstracts.AbstractDockerRelayIT.SUPERCONDUCTOR_DOCKER_RELAY;
import com.prosilion.afterimage.service.reactive.abstracts.AbstractWithRelaysTagIT;
import com.prosilion.nostr.NostrException;
import com.prosilion.nostr.event.BadgeAwardCanonicalEvent;
import com.prosilion.nostr.event.BaseEvent;
import com.prosilion.nostr.event.RelaySetsEvent;
import com.prosilion.nostr.event.SearchRelaysListEvent;
import com.prosilion.nostr.event.internal.Relay;
import com.prosilion.nostr.message.BaseMessage;
import com.prosilion.nostr.tag.PubKeyTag;
import com.prosilion.nostr.tag.RelaysTag;
import com.prosilion.nostr.user.Identity;
import com.prosilion.nostr.user.NostrCheckedException;
import com.prosilion.nostr.util.Util;
import com.prosilion.subdivisions.client.RequestSubscriber;
import com.prosilion.superconductor.base.cache.CacheServiceIF;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

/**
 * test name "SearchRelaysListRelaySetsSameRelay" means:
 * BadgeDefinitionReputationEvent and SearchRelaysListEvent for same (5556) aImg
 * note: varies from {@link SearchRelaysListDockerRelayIT}, which is docker 5557
 */
@Slf4j
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles("test")
@Import(ScOneAimgOneTestConfig.class)
@TestPropertySource(properties = {
   "superconductor.event.curation.active=true"
})
public class RelaySetsTwoScOneRelaysIT extends AbstractWithRelaysTagIT {
  private final String afterimageRelayUrlLocal;
  private final CacheServiceIF cacheServiceIF;

  @Autowired
  public RelaySetsTwoScOneRelaysIT(
     @NonNull Identity afterimageInstanceIdentity,
     @NonNull @Value("${superconductor.relay.url}") String superconductorRelayUrl,
     @NonNull @Value("${afterimage.relay.url}") String afterimageRelayUrl,
     @NonNull @Value("${afterimage.relay.url.two}") String afterimageRelayUrlTwo,
     CacheServiceIF cacheServiceIF) throws InterruptedException, NostrCheckedException {
    super(afterimageInstanceIdentity, superconductorRelayUrl, afterimageRelayUrlTwo, cacheServiceIF);
    this.afterimageRelayUrlLocal = afterimageRelayUrl;
    this.cacheServiceIF = cacheServiceIF;

    BadgeAwardCanonicalEvent badgeAwardUpvoteEvent = createUpvoteEventForCanonicalRecipient(SUPERCONDUCTOR_DOCKER_RELAY);

    submitRelayEvent_WithDuration(badgeAwardUpvoteEvent, superconductorRelayUrl);
    waitPause();

    BaseEvent searchRelaysListEventMessageSameRelay = createSearchRelaysListEventMessageSameRelay();
    submitRelayEvent_WithDuration(
       searchRelaysListEventMessageSameRelay,
       afterimageRelayUrlTwo);
//    WAIT_PAUSE_DEBUG_MODE = true;
    waitPause();
  }

  @Test
  void searchRelaysListRelaySetsSameRelay() throws NostrException, InterruptedException, NostrCheckedException {
    // aImg_2 sanity check
    RequestSubscriber<BaseMessage> aImg_2_EventSubscriber_A = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrl, aImg_2_EventSubscriber_A);

    waitPause();
    validateSpecificAfterimageRequestResults(aImg_2_EventSubscriber_A, 1, 1);

    submitRelayEvent_WithDuration(
       createRelaysSetsEventMessage(afterimageRelayUrl, afterimageRelayUrlLocal), afterimageRelayUrlLocal);
//    WAIT_PAUSE_DEBUG_MODE = true;
    waitPause();

    RequestSubscriber<BaseMessage> aImg_local_EventSubscriber_A = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrlLocal, aImg_local_EventSubscriber_A);

    waitPause();
    validateSpecificAfterimageRequestResults(aImg_local_EventSubscriber_A, 1, 1);

//    submit same SC relay again
    BaseEvent searchRelaysListEventMessageSameRelay_1 = createSearchRelaysListEventMessageSameRelay();
    submitRelayEvent_WithDuration(
       searchRelaysListEventMessageSameRelay_1,
       afterimageRelayUrlLocal);

//    WAIT_PAUSE_DEBUG_MODE = true;
    waitPause();
//  intro 2nd subscriber    
    RequestSubscriber<BaseMessage> aImg_local_EventSubscriber_B = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrlLocal, aImg_local_EventSubscriber_B);

    waitPause();
    validateSpecificAfterimageRequestResults(aImg_local_EventSubscriber_B, 1, 1);

//    submit 3rd SC event- a downvote
    BadgeAwardCanonicalEvent badgeAwardDownvoteEvent_1 = createDownvoteEventForCanonicalRecipient(SUPERCONDUCTOR_DOCKER_RELAY);
    submitRelayEvent_WithDuration(badgeAwardDownvoteEvent_1, superconductorRelayUrl);
    waitPause();

    validateSpecificAfterimageRequestResults(aImg_2_EventSubscriber_A, 1, 0);
    
    RequestSubscriber<BaseMessage> aImg_2_EventSubscriber_B = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrl, aImg_2_EventSubscriber_B);
    validateSpecificAfterimageRequestResults(aImg_2_EventSubscriber_B, 1, 0);
    validateSpecificAfterimageRequestResults(aImg_local_EventSubscriber_B, 1, 0);

    RequestSubscriber<BaseMessage> aImg_local_EventSubscriber_C = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrlLocal, aImg_local_EventSubscriber_C);

    waitPause();
    validateSpecificAfterimageRequestResults(aImg_local_EventSubscriber_C, 1, 0);

//    submit 4th SC event- an upvote
    BadgeAwardCanonicalEvent badgeAwardUpvoteEvent_4 = createUpvoteEventForCanonicalRecipient(SUPERCONDUCTOR_DOCKER_RELAY);

    submitRelayEvent_WithDuration(badgeAwardUpvoteEvent_4, superconductorRelayUrl);
    waitPause();

    RequestSubscriber<BaseMessage> aImg_local_EventSubscriber_D = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrlLocal, aImg_local_EventSubscriber_D);
    validateSpecificAfterimageRequestResults(aImg_local_EventSubscriber_D, 1, 1);
    
    validateSpecificAfterimageRequestResults(aImg_2_EventSubscriber_A, 1, 1);
    validateSpecificAfterimageRequestResults(aImg_local_EventSubscriber_B, 1, 1);
    validateSpecificAfterimageRequestResults(aImg_local_EventSubscriber_C, 1, 1);

    //    submit same SC relay again
    BaseEvent searchRelaysListEventMessageSameRelay_3 = createSearchRelaysListEventMessageSameRelay();
    submitRelayEvent_WithDuration(
       searchRelaysListEventMessageSameRelay_3,
       afterimageRelayUrlLocal);

//    WAIT_PAUSE_DEBUG_MODE = true;
    waitPause();

    RequestSubscriber<BaseMessage> aImg_local_EventSubscriber_E = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrlLocal, aImg_local_EventSubscriber_E);
    validateSpecificAfterimageRequestResults(aImg_local_EventSubscriber_E, 1, 1);
  }

  private BaseEvent createRelaysSetsEventMessage(String aImgUrl, String notifyAimgUrl) {
    return new RelaySetsEvent(afterimageInstanceIdentity,
       new RelaysTag(new Relay(aImgUrl)),
       "RELAY_SETS_EVENT -> notify " + notifyAimgUrl + " of " + aImgUrl + "'s existence");
  }
  
  protected BaseEvent createSearchRelaysListEventMessageSameRelay() {
    Util.debug(log, "createSearchRelaysListEventMessage to url:  {}", SUPERCONDUCTOR_DOCKER_RELAY.getUrl(), true, '1');
    return new SearchRelaysListEvent(
       Identity.generateRandomIdentity(),
       new RelaysTag(SUPERCONDUCTOR_DOCKER_RELAY),
       "Search Relays List sent from aImg IT 5556");
  }
}
