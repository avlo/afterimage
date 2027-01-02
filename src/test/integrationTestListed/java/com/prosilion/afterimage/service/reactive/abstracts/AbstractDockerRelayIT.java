package com.prosilion.afterimage.service.reactive.abstracts;

import com.prosilion.afterimage.enums.AfterimageKindType;
import com.prosilion.afterimage.util.EventAttributesMap;
import com.prosilion.nostr.event.BadgeAwardCanonicalEvent;
import com.prosilion.nostr.event.BadgeDefinitionGenericEvent;
import com.prosilion.nostr.event.BaseEvent;
import com.prosilion.nostr.event.FormulaEvent;
import com.prosilion.nostr.event.SearchRelaysListEvent;
import com.prosilion.nostr.event.curated.BadgeDefinitionReputationEvent;
import com.prosilion.nostr.event.internal.Relay;
import com.prosilion.nostr.tag.RelaysTag;
import com.prosilion.nostr.user.Identity;
import com.prosilion.nostr.user.NostrCheckedException;
import com.prosilion.nostr.util.Util;
import com.prosilion.superconductor.base.cache.CacheServiceIF;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.concurrent.TimeUnit;

@Slf4j
public class AbstractDockerRelayIT extends AbstractWithRelaysTagIT {
  public static final String AFTERIMAGE_APP_TWO = "172.19.0.5";
  public static final String SUPERCONDUCTOR_AFTERIMAGE = "172.19.0.4";

  public static final Relay SUPERCONDUCTOR_DOCKER_RELAY = new Relay("ws://" + SUPERCONDUCTOR_AFTERIMAGE + ":5555");
  public static final Relay AFTERIMAGE_TWO_RELAY = new Relay("ws://" + AFTERIMAGE_APP_TWO + ":5556");
  
  protected final String superconductorRelayUrl;
  protected final String afterimageRelayUrlTwo;

  public AbstractDockerRelayIT(
     Identity afterimageInstanceIdentity,
     String superconductorRelayUrl,
     String afterimageRelayUrlTwo,
     CacheServiceIF cacheServiceIF) throws InterruptedException, NostrCheckedException {
    super(afterimageInstanceIdentity, superconductorRelayUrl, afterimageRelayUrlTwo, cacheServiceIF);
    this.superconductorRelayUrl = superconductorRelayUrl;
    this.afterimageRelayUrlTwo = afterimageRelayUrlTwo;

    BadgeAwardCanonicalEvent badgeAwardUpvoteEvent = createUpvoteEventForCanonicalRecipient(SUPERCONDUCTOR_DOCKER_RELAY);

    submitSCEvent(
       badgeAwardUpvoteEvent,
       superconductorRelayUrl
    );
    TimeUnit.MILLISECONDS.sleep(1000);

//  AIMG section
    Util.debug(log, "AbstractDockerRelayITs - watch SC for incoming request search relays within next", "5 seconds", true, 'A');
    TimeUnit.MILLISECONDS.sleep(1000);
    submitRelayEvent(
       createSearchRelaysListEventMessageAbstractDockerRelay(),
       afterimageRelayUrlTwo);
    TimeUnit.MILLISECONDS.sleep(1000);
  }

  protected BaseEvent createSearchRelaysListEventMessageAbstractDockerRelay() {
    return new SearchRelaysListEvent(
       Identity.generateRandomIdentity(),
       new RelaysTag(SUPERCONDUCTOR_DOCKER_RELAY),
       "Search Relays List sent from aImg IT 5556");
  }

  @Override
  protected List<BadgeDefinitionReputationEvent> createBadgeDefinitionReputationEvents(String afterimageRelayUrl) {
    return List.of(new BadgeDefinitionReputationEvent(
       repDefnCreator,
       afterimageInstanceIdentity.getPublicKey(),
       reputationIdentifierTag,
       AfterimageKindType.BADGE_DEFINITION_REPUTATION_EXTERNAL_IDENTITY_TAG,
       new Relay(afterimageRelayUrl),
       EventAttributesMap.asEventList(this.dbCuratedFormulaEventList)));
  }

  protected List<EventAttributesMap<BadgeDefinitionGenericEvent>> createBadgeDefinitionGenericEventList() {
    return
       EventAttributesMap.asEventAttributesMap(List.of(
          createBadgeAwardUpvoteDefinitionEvent(SUPERCONDUCTOR_DOCKER_RELAY)
          ,
          createBadgeAwardDownvoteDefinitionEvent(SUPERCONDUCTOR_DOCKER_RELAY)
       ));
  }

  @Override
  protected FormulaEvent createPlusOneFormulaEvent(Relay superconductorRelay) {
    return new FormulaEvent(
       formulaCreator,
       formulaPlusOneIdentifierTag,
       EventAttributesMap.getFirstByIdentifierTag(
          this.badgeDefinitionGenericEventList, upvoteIdentifierTag),
       PLUS_ONE_FORMULA,
       superconductorRelay);
  }

  protected FormulaEvent createMinusOneFormulaEvent(Relay superconductorRelay) {
    return new FormulaEvent(
       formulaCreator,
       formulaMinusOneIdentifierTag,
       EventAttributesMap.getFirstByIdentifierTag(
          this.badgeDefinitionGenericEventList, downvoteIdentifierTag),
       MINUS_ONE_FORMULA,
       superconductorRelay);
  }
}
