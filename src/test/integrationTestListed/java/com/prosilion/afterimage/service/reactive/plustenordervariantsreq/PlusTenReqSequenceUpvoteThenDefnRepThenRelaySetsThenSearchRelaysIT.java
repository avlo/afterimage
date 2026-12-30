package com.prosilion.afterimage.service.reactive.plustenordervariantsreq;

import com.prosilion.afterimage.config.ScTwoAimgTwoTestConfig;
import com.prosilion.afterimage.service.reactive.plustenordervariants.PlusTenSequenceAbstractIT;
import com.prosilion.nostr.event.EventIF;
import com.prosilion.nostr.message.BaseMessage;
import com.prosilion.nostr.tag.IdentifierTag;
import com.prosilion.nostr.tag.PubKeyTag;
import com.prosilion.nostr.user.Identity;
import com.prosilion.nostr.user.PublicKey;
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
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles("test")
@Import(ScTwoAimgTwoTestConfig.class)
@TestPropertySource(properties = {
   "superconductor.event.curation.active=true"
})
public class PlusTenReqSequenceUpvoteThenDefnRepThenRelaySetsThenSearchRelaysIT extends PlusTenSequenceAbstractIT {
  public static final Duration DURATION_SECONDS_30 = Duration.ofSeconds(30);

  private final List<RequestSubscriber<BaseMessage>> subscriberRequests = new ArrayList<>();
  private final List<RequestSubscriber<BaseMessage>> subscriberTenRequests = new ArrayList<>();

  @Autowired
  public PlusTenReqSequenceUpvoteThenDefnRepThenRelaySetsThenSearchRelaysIT(
     @NonNull Identity afterimageInstanceIdentity,
     @NonNull @Value("${superconductor.relay.url}") String superconductorRelayUrl,
     @NonNull @Value("${superconductor.relay.url.two}") String superconductorRelayUrlTwo,
     @NonNull @Value("${afterimage.relay.url}") String afterimageRelayUrl,
     @NonNull @Value("${afterimage.relay.url.two}") String afterimageRelayUrlTwo,
     @NonNull @Value("${afterimage.relay.url.three}") String afterimageRelayUrlThree,
     CacheServiceIF cacheServiceIF) throws InterruptedException {
    super(afterimageInstanceIdentity, superconductorRelayUrl, superconductorRelayUrlTwo, afterimageRelayUrl, afterimageRelayUrlTwo, afterimageRelayUrlThree, cacheServiceIF);

    createRequestSubscribers();
    doUpvoteEvent(superconductorRelayUrlTwo);
    createRequestSubscribers();
    doDefnRepEvent(afterimageRelayUrlTwo);
    createRequestSubscribers();
    doRelaySetsEvent(createRelaysSetsEventMessage(afterimageRelayUrlTwo, afterimageRelayUrlThree), afterimageRelayUrlThree);
    createRequestSubscribers();
    doRelaySetsEvent(createSearchRelaysListEventMessageAbstractDockerRelay(SUPERCONDUCTOR_DOCKER_RELAY_TWO), afterimageRelayUrlLocal);
  }

  @Test
  @Override
  protected void testFollowSetsEventScoresBothReputationDefinitions() {
    assertAll(IntStream.range(0, subscriberRequests.size()).mapToObj(index -> () ->
       assertAll("Subscriber pair " + (index + 1),
          () -> assertOurReputationAward(reputationIdentifierTag, BASE_AIMG, subscriberRequests.get(index)),
          () -> assertOurReputationAward(reputationTenIdentifierTag, BASE_AIMG_TEN, subscriberTenRequests.get(index)))));
  }

  protected void assertOurReputationAward(IdentifierTag identifier, int expectedScore, RequestSubscriber<BaseMessage> subscriber) {
    List<String> scores = getEventIFs(subscriber.getItems()).stream().map(EventIF::getContent).toList();
    assertEquals(
       List.of(String.valueOf(expectedScore)),
       scores,
       identifier.getUuid());
  }

  public RequestSubscriber<BaseMessage> createSubscriberRequest(PublicKey creator, IdentifierTag identifier) {
    RequestSubscriber<BaseMessage> subscriber = new RequestSubscriber<>(DURATION_SECONDS_30);
    submitAfterImageReqWithSubscriber(
       new PubKeyTag(recipient.getPublicKey()), creator, identifier, afterimageRelayUrlTwo, subscriber);
    return subscriber;
  }

  private void createRequestSubscribers() {
    subscriberRequests.add(createSubscriberRequest(repDefnCreator.getPublicKey(), reputationIdentifierTag));
    subscriberTenRequests.add(createSubscriberRequest(whichRepDefnCreatorPublicKey().getPublicKey(), reputationTenIdentifierTag));
  }
}
