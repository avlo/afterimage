package com.prosilion.afterimage.service.reactive;

import com.prosilion.afterimage.config.ScOneAimgSameRelayTestConfig;
import com.prosilion.afterimage.service.reactive.abstracts.AbstractWithRelaysTagIT;
import com.prosilion.nostr.NostrException;
import com.prosilion.nostr.event.BadgeAwardCanonicalEvent;
import com.prosilion.nostr.event.EventIF;
import com.prosilion.nostr.event.internal.Relay;
import com.prosilion.nostr.tag.PubKeyTag;
import com.prosilion.nostr.user.Identity;
import com.prosilion.superconductor.base.cache.CacheServiceIF;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

@Slf4j
@TestMethodOrder(MethodOrderer.MethodName.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles("test")
@Import(ScOneAimgSameRelayTestConfig.class)
@TestPropertySource(properties = {
   "superconductor.event.curation.active=true"
})
public class SuperconductorSingleEventFollowedByDuplicateSearchRelayEventIT extends AbstractWithRelaysTagIT {
  private final Relay superconductorRelay = new Relay("ws://localhost:5555");
  private final Relay afterimageRelay = new Relay("ws://localhost:5556");

  @Autowired
  public SuperconductorSingleEventFollowedByDuplicateSearchRelayEventIT(
     @NonNull Identity afterimageInstanceIdentity,
     @NonNull @Value("${superconductor.relay.url}") String superconductorRelayUrl,
     @NonNull @Value("${afterimage.relay.url}") String afterimageRelayUrl,
     @NonNull CacheServiceIF cacheServiceIF) {
    super(afterimageInstanceIdentity, superconductorRelayUrl, afterimageRelayUrl, cacheServiceIF);
  }

  @Test
  void superconductorSingleEventThenAfterimageReq() throws NostrException {
    BadgeAwardCanonicalEvent upvoteEvent = createUpvoteEventForCanonicalRecipient(superconductorRelay);

    EventIF simulateIncomingUpvoteEvent = submitSCEvent(
       upvoteEvent,
       superconductorRelayUrl,
       scUpvoteAndOrDownvoteEventFilter);

    submitRelayEvent_WithDuration(simulateIncomingUpvoteEvent, afterimageRelayUrl);

    assertEquals(
       "1",
       submitAfterImageReq(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrl).getFirst().getContent());
  }
}
