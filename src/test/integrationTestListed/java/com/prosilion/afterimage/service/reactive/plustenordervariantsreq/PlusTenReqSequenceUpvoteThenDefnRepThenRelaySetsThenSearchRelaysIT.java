package com.prosilion.afterimage.service.reactive.plustenordervariantsreq;

import com.prosilion.afterimage.config.ScTwoAimgTwoTestConfig;
import com.prosilion.afterimage.service.reactive.plustenordervariants.PlusTenSequenceAbstractIT;
import com.prosilion.nostr.user.Identity;
import com.prosilion.superconductor.base.cache.CacheServiceIF;
import lombok.NonNull;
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
public class PlusTenReqSequenceUpvoteThenDefnRepThenRelaySetsThenSearchRelaysIT extends PlusTenSequenceAbstractIT {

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
    createRequestSubscribers();
  }
}
