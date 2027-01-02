package com.prosilion.afterimage.service.reactive;

import com.prosilion.afterimage.config.ScOneAimgOneTestConfig;
import static com.prosilion.afterimage.service.reactive.abstracts.AbstractDockerRelayIT.SUPERCONDUCTOR_DOCKER_RELAY;
import com.prosilion.afterimage.service.reactive.abstracts.AbstractWithRelaysTagIT;
import com.prosilion.nostr.NostrException;
import com.prosilion.nostr.event.BadgeAwardCanonicalEvent;
import com.prosilion.nostr.event.BaseEvent;
import com.prosilion.nostr.event.SearchRelaysListEvent;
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

import java.util.concurrent.TimeUnit;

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
public class SearchRelaysListThenSameSearchRelaysListLocalIT extends AbstractWithRelaysTagIT {
  private final CacheServiceIF cacheServiceIF;

  @Autowired
  public SearchRelaysListThenSameSearchRelaysListLocalIT(
     @NonNull Identity afterimageInstanceIdentity,
     @NonNull @Value("${superconductor.relay.url}") String superconductorRelayUrl,
     @NonNull @Value("${afterimage.relay.url}") String afterimageRelayUrl,
     CacheServiceIF cacheServiceIF) throws InterruptedException, NostrCheckedException {
    super(afterimageInstanceIdentity, superconductorRelayUrl, afterimageRelayUrl, cacheServiceIF);
    this.cacheServiceIF = cacheServiceIF;

    BadgeAwardCanonicalEvent badgeAwardUpvoteEvent = createUpvoteEventForCanonicalRecipient(SUPERCONDUCTOR_DOCKER_RELAY);

    submitRelayEvent(badgeAwardUpvoteEvent, superconductorRelayUrl);
    TimeUnit.MILLISECONDS.sleep(1000);

    Util.debug(log, "SearchRelaysListSameRelayIT - watch SC for incoming request search relays within next", "5 seconds", true, 'A');
//    TimeUnit.MILLISECONDS.sleep(5_000);
    BaseEvent searchRelaysListEventMessageSameRelay = createSearchRelaysListEventMessageSameRelay();
    submitRelayEvent_WithDuration(
       searchRelaysListEventMessageSameRelay,
       afterimageRelayUrl);
    waitPause();
  }

  @Test
  void searchRelaysListRelaySetsSameRelay() throws NostrException, InterruptedException, NostrCheckedException {
    RequestSubscriber<BaseMessage> subscriber_1 = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrl, subscriber_1);

    waitPause();
    validateSpecificAfterimageRequestResults(subscriber_1, 1, 1);

//    submit 2nd SC event- an upvote
    BadgeAwardCanonicalEvent badgeAwardUpvoteEvent_2 = createUpvoteEventForCanonicalRecipient(SUPERCONDUCTOR_DOCKER_RELAY);

    submitRelayEvent_WithDuration(badgeAwardUpvoteEvent_2, superconductorRelayUrl);
    waitPause();

    //  check subscriber_1 has received updated score        
    validateSpecificAfterimageRequestResults(subscriber_1, 1, 2);

//    submit same SC relay again
    BaseEvent searchRelaysListEventMessageSameRelay_2 = createSearchRelaysListEventMessageSameRelay();
    submitRelayEvent_WithDuration(
       searchRelaysListEventMessageSameRelay_2,
       afterimageRelayUrl);

//    WAIT_PAUSE_DEBUG_MODE = true;
    waitPause();
//  intro 2nd subscriber    
    RequestSubscriber<BaseMessage> subscriber_2 = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrl, subscriber_2);

    waitPause();
    validateSpecificAfterimageRequestResults(subscriber_2, 1, 2);

//    submit 3rd SC event- a downvote
    BadgeAwardCanonicalEvent badgeAwardDownvoteEvent_3 = createDownvoteEventForCanonicalRecipient(SUPERCONDUCTOR_DOCKER_RELAY);

    submitRelayEvent_WithDuration(badgeAwardDownvoteEvent_3, superconductorRelayUrl);
    waitPause();

//  check subscriber_1 has received updated score    
    validateSpecificAfterimageRequestResults(subscriber_1, 1, 1);
//  check subscriber_2 has received updated score    
    validateSpecificAfterimageRequestResults(subscriber_2, 1, 1);

    RequestSubscriber<BaseMessage> subscriber_3 = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrl, subscriber_3);

    waitPause();
    validateSpecificAfterimageRequestResults(subscriber_3, 1, 1);

//    submit 4th SC event- an upvote
    BadgeAwardCanonicalEvent badgeAwardUpvoteEvent_4 = createUpvoteEventForCanonicalRecipient(SUPERCONDUCTOR_DOCKER_RELAY);

    submitRelayEvent_WithDuration(badgeAwardUpvoteEvent_4, superconductorRelayUrl);
    waitPause();

    validateSpecificAfterimageRequestResults(subscriber_1, 1, 2);
    validateSpecificAfterimageRequestResults(subscriber_2, 1, 2);
    validateSpecificAfterimageRequestResults(subscriber_3, 1, 2);

    //    submit same SC relay again
    BaseEvent searchRelaysListEventMessageSameRelay_3 = createSearchRelaysListEventMessageSameRelay();
    submitRelayEvent_WithDuration(
       searchRelaysListEventMessageSameRelay_3,
       afterimageRelayUrl);

//    WAIT_PAUSE_DEBUG_MODE = true;
    waitPause();

    RequestSubscriber<BaseMessage> subscriber_4 = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrl, subscriber_4);
    validateSpecificAfterimageRequestResults(subscriber_4, 1, 2);
  }

  protected BaseEvent createSearchRelaysListEventMessageSameRelay() {
    Util.debug(log, "createSearchRelaysListEventMessage to url:  {}", SUPERCONDUCTOR_DOCKER_RELAY.getUrl(), true, '1');
    return new SearchRelaysListEvent(
       Identity.generateRandomIdentity(),
       new RelaysTag(SUPERCONDUCTOR_DOCKER_RELAY),
       "Search Relays List sent from aImg IT 5556");
  }
}
