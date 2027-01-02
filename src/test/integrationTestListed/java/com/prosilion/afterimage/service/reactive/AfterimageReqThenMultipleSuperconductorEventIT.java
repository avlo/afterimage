package com.prosilion.afterimage.service.reactive;

import com.prosilion.afterimage.config.ScOneAimgSameRelayTestConfig;
import com.prosilion.afterimage.service.reactive.abstracts.AbstractWithRelaysTagIT;
import com.prosilion.nostr.NostrException;
import com.prosilion.nostr.event.EventIF;
import com.prosilion.nostr.message.BaseMessage;
import com.prosilion.nostr.tag.PubKeyTag;
import com.prosilion.nostr.user.Identity;
import com.prosilion.nostr.user.NostrCheckedException;
import com.prosilion.subdivisions.client.RequestSubscriber;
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

import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
@TestMethodOrder(MethodOrderer.MethodName.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@ActiveProfiles("test")
@Import(ScOneAimgSameRelayTestConfig.class)
@TestPropertySource(properties = {
   "superconductor.event.curation.active=true"
})
public class AfterimageReqThenMultipleSuperconductorEventIT extends AbstractWithRelaysTagIT {
  @Autowired
  public AfterimageReqThenMultipleSuperconductorEventIT(
     @NonNull Identity afterimageInstanceIdentity,
     @NonNull @Value("${superconductor.relay.url}") String superconductorRelayUrl,
     @NonNull @Value("${afterimage.relay.url}") String afterimageRelayUrl,
     CacheServiceIF cacheServiceIF) throws NostrCheckedException {
    super(afterimageInstanceIdentity, superconductorRelayUrl, afterimageRelayUrl, cacheServiceIF);
  }

  @Test
  void afterimageReqThenMultipleSuperconductorEvents() throws NostrException, InterruptedException, NostrCheckedException {
    RequestSubscriber<BaseMessage> reputationRequestSubscriber = new RequestSubscriber<>();
    submitAfterImageReqWithSubscriber(new PubKeyTag(recipient.getPublicKey()), afterimageRelayUrl, reputationRequestSubscriber);

// # --------------------- SC EVENT 1 of 2-------------------
//    begin event creation for submission to SC
    submitRelayEvent(
       submitSCEvent(
          createUpvoteEventForCanonicalRecipient(superconductorRelay),
          superconductorRelayUrl),
       afterimageRelayUrl);

// # --------------------- SC EVENT 2 of 2-------------------
//    begin event creation for submission to SC
    submitRelayEvent(
       submitSCEvent(
          createUpvoteEventForCanonicalRecipient(superconductorRelay),
          superconductorRelayUrl), 
       afterimageRelayUrl);

// # --------------------- Aimg EVENTS returned -------------------
    TimeUnit.MILLISECONDS.sleep(1000);

// subscriber gets both events, starting with the first...    
    List<EventIF> eventIFS = validateSpecificAfterimageRequestResults(reputationRequestSubscriber, 2, 1);

// now validate the second    
    assertEquals("2", eventIFS.getLast().getContent());
  }
}
