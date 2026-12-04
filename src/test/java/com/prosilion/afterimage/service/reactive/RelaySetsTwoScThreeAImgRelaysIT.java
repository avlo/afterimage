package com.prosilion.afterimage.service.reactive;

import com.prosilion.afterimage.config.ScTwoAimgTwoTestConfig;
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

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles("test")
@Import(ScTwoAimgTwoTestConfig.class)
@TestPropertySource(properties = {
   "superconductor.event.curation.active=true",
   "superconductor.relay.url=ws://172.19.0.4:5555",
   "superconductor.relay.url.two=ws://172.19.0.3:5555",
   "afterimage.relay.url=ws://172.17.0.1:5556",
   "afterimage.relay.url.two=ws://172.19.0.5:5556",
   "afterimage.relay.url.three=ws://172.19.0.6:5556"
})
public class RelaySetsTwoScThreeAImgRelaysIT extends AbstractDockerRelayIT {
  private final String afterimageRelayUrlThree;
  private final Relay superconductorRelayTwo;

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
    this.afterimageRelayUrlThree = afterimageRelayUrlThree;

    RequestSubscriber<BaseMessage> aImg_2_EventSubscriber_A = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()),
       afterimageRelayUrlTwo,
       aImg_2_EventSubscriber_A);

    validateSpecificAfterimageRequestResults(aImg_2_EventSubscriber_A, 1, "1");

//  now notify 5557 (via RELAY SETS EVENT) of 5556's existence
    submitRelayEvent_WithDuration(
       createRelaysSetsEventMessage(), afterimageRelayUrlThree);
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

//  now notify 5557 (via RELAY SETS EVENT) of 5556's existence
    submitRelayEvent_WithDuration(
       createRelaysSetsEventMessage(), afterimageRelayUrlThree);
    waitPause();

    RequestSubscriber<BaseMessage> aImg_3_EventSubscriber_A = new RequestSubscriber<>(DURATION_MINUTES_DEBUG);
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrlThree, aImg_3_EventSubscriber_A);

    validateSpecificAfterimageRequestResults(aImg_3_EventSubscriber_A, 1, "1");
  }

  private BaseEvent createRelaysSetsEventMessage() {
    return new RelaySetsEvent(afterimageInstanceIdentity,
       new RelaysTag(new Relay("ws://" + AFTERIMAGE_APP_TWO + ":5556")),
       "RELAY_SETS_EVENT -> notify 5557 of 5556's existence");
  }
}
