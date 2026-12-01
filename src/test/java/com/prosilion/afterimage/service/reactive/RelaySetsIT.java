package com.prosilion.afterimage.service.reactive;

import com.prosilion.afterimage.config.ScOneAimgOneTestConfig;
import com.prosilion.afterimage.service.reactive.abstracts.AbstractDockerRelayIT;
import com.prosilion.nostr.event.BaseEvent;
import com.prosilion.nostr.event.RelaySetsEvent;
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

import java.time.Duration;
import java.util.concurrent.TimeUnit;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles("test")
@Import(ScOneAimgOneTestConfig.class)
@TestPropertySource(properties = {
   "superconductor.event.curation.active=true",
   "superconductor.relay.url=ws://172.17.0.1:5555",
   "afterimage.relay.url.two=ws://172.19.0.5:5556",
   "afterimage.relay.url.three=ws://172.17.0.1:5556"
})
public class RelaySetsIT extends AbstractDockerRelayIT {
  public static final String AFTERIMAGE_APP_TWO = "172.19.0.5";
  public static final String SUPERCONDUCTOR_AFTERIMAGE = "172.17.0.1";

  public static final Relay SUPERCONDUCTOR_DOCKER_RELAY = new Relay("ws://" + SUPERCONDUCTOR_AFTERIMAGE + ":5555");
  public static final Relay AFTERIMAGE_TWO_RELAY = new Relay("ws://" + AFTERIMAGE_APP_TWO + ":5556");

  private final String afterimageRelayUrlThree;

  @Autowired
  public RelaySetsIT(
     @NonNull Identity afterimageInstanceIdentity,
     @NonNull @Value("${superconductor.relay.url}") String superconductorRelayUrl,
     @NonNull @Value("${afterimage.relay.url.two}") String afterimageRelayUrlTwo,
     @NonNull @Value("${afterimage.relay.url.three}") String afterimageRelayUrlThree,
     CacheServiceIF cacheServiceIF) throws InterruptedException {
    super(afterimageInstanceIdentity, superconductorRelayUrl, afterimageRelayUrlTwo, cacheServiceIF);
    this.afterimageRelayUrlThree = afterimageRelayUrlThree;
  }

  @Test
  void testFollowSetsEvent() throws InterruptedException {
// aImg_2 sanity check  
    RequestSubscriber<BaseMessage> aImg_2_EventSubscriber_A = new RequestSubscriber<>(Duration.ofSeconds(30));
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrlTwo, aImg_2_EventSubscriber_A);

    validateSpecificAfterimageRequestResults(aImg_2_EventSubscriber_A, 1, "1");

//  now notify 5557 (via RELAY SETS EVENT) of 5556's existence
    submitRelayEvent_WithDuration(createRelaysSetsEventMessage(), afterimageRelayUrlThree);
    TimeUnit.MILLISECONDS.sleep(5000);  // longer delay

    waitPause();
    RequestSubscriber<BaseMessage> aImg_3_EventSubscriber_A = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrlThree, aImg_3_EventSubscriber_A);

    validateSpecificAfterimageRequestResults(aImg_3_EventSubscriber_A, 1, "1");

    waitPause();
    submitSCEvent(createUpvoteEventForCanonicalRecipient(SUPERCONDUCTOR_DOCKER_RELAY), superconductorRelayUrl, scUpvoteAndOrDownvoteEventFilter);
    TimeUnit.MILLISECONDS.sleep(5000);  // longer delay

    RequestSubscriber<BaseMessage> aImg_2_EventSubscriber_B = new RequestSubscriber<>(Duration.ofSeconds(20));
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrlTwo, aImg_2_EventSubscriber_B);

    RequestSubscriber<BaseMessage> aImg_3_EventSubscriber_B = new RequestSubscriber<>(Duration.ofSeconds(20));
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrlThree, aImg_3_EventSubscriber_B);

    validateSpecificAfterimageRequestResults(aImg_2_EventSubscriber_B, 1, "2");
    validateSpecificAfterimageRequestResults(aImg_3_EventSubscriber_B, 1, "2");

    validateSpecificAfterimageRequestResults(aImg_2_EventSubscriber_A, 1, "2");
    validateSpecificAfterimageRequestResults(aImg_3_EventSubscriber_A, 1, "2");

    submitSCEvent(createUpvoteEventForCanonicalRecipient(SUPERCONDUCTOR_DOCKER_RELAY), superconductorRelayUrl, scUpvoteAndOrDownvoteEventFilter);
    TimeUnit.MILLISECONDS.sleep(5000);  // longer delay

    waitPause();
    validateSpecificAfterimageRequestResults(aImg_2_EventSubscriber_B, 1, "3");
    validateSpecificAfterimageRequestResults(aImg_3_EventSubscriber_B, 1, "3");

    submitSCEvent(createUpvoteEventForCanonicalRecipient(SUPERCONDUCTOR_DOCKER_RELAY), superconductorRelayUrl, scUpvoteAndOrDownvoteEventFilter);
    TimeUnit.MILLISECONDS.sleep(5000); // longer delay

    waitPause();
    RequestSubscriber<BaseMessage> aImg_2_EventSubscriber_C = new RequestSubscriber<>();
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrlTwo, aImg_2_EventSubscriber_C);
    validateSpecificAfterimageRequestResults(aImg_2_EventSubscriber_C, 1, "4");
  }

  private BaseEvent createRelaysSetsEventMessage() {
    return new RelaySetsEvent(afterimageInstanceIdentity, new RelaysTag(AFTERIMAGE_TWO_RELAY), "RELAY_SETS_EVENT -> notify 5557 of 5556's existence");
  }
}
