package com.prosilion.afterimage.service.reactive;

import com.prosilion.afterimage.config.ScOneAimgSameRelayTestConfig;
import com.prosilion.afterimage.service.reactive.abstracts.AbstractWithoutRelayTagIT;
import com.prosilion.nostr.NostrException;
import com.prosilion.nostr.event.BadgeAwardCanonicalEvent;
import com.prosilion.nostr.event.EventIF;
import com.prosilion.nostr.event.internal.Relay;
import com.prosilion.nostr.tag.PubKeyTag;
import com.prosilion.nostr.user.Identity;
import com.prosilion.nostr.user.NostrCheckedException;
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
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

@Slf4j
@TestMethodOrder(MethodOrderer.MethodName.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles("test")
@Import(ScOneAimgSameRelayTestConfig.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@TestPropertySource(properties = {
   "superconductor.event.curation.active=true"
})
public class SuperconductorMultipleEventsWithLocalFormulasBadgeDefinitionWithoutRelayTagThenAfterimageReqIT extends AbstractWithoutRelayTagIT {
  private final Relay superconductorRelay;

  @Autowired
  public SuperconductorMultipleEventsWithLocalFormulasBadgeDefinitionWithoutRelayTagThenAfterimageReqIT(
     @NonNull Identity afterimageInstanceIdentity,
     @NonNull @Value("${superconductor.relay.url}") String superconductorRelayUrl,
     @NonNull @Value("${afterimage.relay.url}") String afterimageRelayUrl,
     @NonNull CacheServiceIF cacheServiceIF) throws NostrCheckedException {
    super(afterimageInstanceIdentity, superconductorRelayUrl, afterimageRelayUrl, cacheServiceIF);
    this.superconductorRelay = new Relay(superconductorRelayUrl);
  }

  @Test
  void superconductorEventAddressTagWithoutRelayTriesSourceRelayThenAfterimageReq() throws NostrException, NostrCheckedException {
    BadgeAwardCanonicalEvent upvoteEvent_1 = createUpvoteEventForCanonicalRecipient(superconductorRelay);

    EventIF simulateIncomingUpvoteEvent_1 = submitSCEvent(
       upvoteEvent_1,
       superconductorRelayUrl);

    submitRelayEvent_WithDuration(simulateIncomingUpvoteEvent_1, afterimageRelayUrl);

    assertEquals(
       "1",
       submitAfterImageReq(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrl).getFirst().getContent());

    BadgeAwardCanonicalEvent upvoteEvent_2 = createUpvoteEventForCanonicalRecipient(superconductorRelay);

    EventIF simulateIncomingUpvoteEvent_2 = submitSCEvent(
       upvoteEvent_2,
       superconductorRelayUrl);

    submitRelayEvent_WithDuration(simulateIncomingUpvoteEvent_2, afterimageRelayUrl);

    assertEquals(
       "2",
       submitAfterImageReq(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrl).getFirst().getContent());
  }
}
