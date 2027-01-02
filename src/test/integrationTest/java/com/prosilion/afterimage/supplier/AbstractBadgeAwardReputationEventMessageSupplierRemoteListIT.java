package com.prosilion.afterimage.supplier;

import com.prosilion.afterimage.util.EventAttributesMap;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.BadgeAwardCanonicalEvent;
import com.prosilion.nostr.event.BaseEvent;
import com.prosilion.nostr.event.EventIF;
import com.prosilion.nostr.event.GenericEventRecord;
import com.prosilion.nostr.event.internal.Relay;
import com.prosilion.nostr.filter.Filters;
import com.prosilion.nostr.filter.event.KindFilter;
import com.prosilion.nostr.filter.event.SinceFilter;
import com.prosilion.nostr.filter.tag.ReferencedPublicKeyFilter;
import com.prosilion.nostr.message.BaseMessage;
import com.prosilion.nostr.message.ReqMessage;
import com.prosilion.nostr.tag.EventTag;
import com.prosilion.nostr.tag.PubKeyTag;
import com.prosilion.nostr.user.Identity;
import com.prosilion.nostr.user.NostrCheckedException;
import com.prosilion.nostr.util.Util;
import com.prosilion.subdivisions.client.reactive.NostrSingleRequestService;
import com.prosilion.superconductor.base.cache.CacheServiceIF;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Slf4j
public abstract class AbstractBadgeAwardReputationEventMessageSupplierRemoteListIT extends AbstractBaseBadgeAwardReputationEventMessageListIT {
  private static final Relay badgeAwardEventRelay = new Relay("ws://172.19.0.4:5555");
  private static final Relay badgeDefinitionEventRelay = new Relay("ws://172.19.0.4:5555");

  protected AbstractBadgeAwardReputationEventMessageSupplierRemoteListIT(
     @NonNull Identity superconductorInstanceIdentity,
     @NonNull String definitionEventRelayUrl,
     @NonNull String awardEventRelayUrl,
     @NonNull CacheServiceIF cacheServiceIF) throws NostrCheckedException {
    super(superconductorInstanceIdentity, definitionEventRelayUrl, awardEventRelayUrl, cacheServiceIF);
  }

  protected void validateSetupCorrectlyCreatedAndPersistedCurationSetsBadgeDefinitionEvents() throws NostrCheckedException {
    List<EventIF> sanityCheckReturnedBadgeDefinitionEvents = getEventIFs(
       new NostrSingleRequestService().send(
          new ReqMessage(
             Util.generateRandomHex64String(),
             new Filters(new KindFilter(Kind.BADGE_DEFINITION_EVENT))),
          definitionEventRelayUrl));

    log.debug("returned BadgeDefinitionEvents:");
    log.debug("  {}", sanityCheckReturnedBadgeDefinitionEvents);

    Set<String> sanityCheckCurationSetsBadgeDefinitionEventIds =
       sanityCheckReturnedBadgeDefinitionEvents.stream()
          .map(EventIF::getId)
          .collect(Collectors.toSet());

    Predicate<String> contains = EventAttributesMap.asEventList(this.badgeDefinitionGenericEventList).stream().map(EventIF::getId).toList()::contains;
    assertTrue(sanityCheckCurationSetsBadgeDefinitionEventIds.stream().anyMatch(contains));
  }

  protected void createAndSubmitSuppliedParameterVoteEvent(String expectedScore, BadgeAwardCanonicalEvent voteEvent) throws NostrCheckedException {
    submitRelayEventWithDuration_backup(
       voteEvent,
       definitionEventRelayUrl);

    List<BaseMessage> badgeAwardEventBaseMessages = new NostrSingleRequestService().send(
       createSuperconductorReqMessageEvent(Util.generateRandomHex64String(),
          new Filters(
             new ReferencedPublicKeyFilter(
                new PubKeyTag(voteEvent.getAwardRecipientPublicKey())),
             new KindFilter(Kind.BADGE_AWARD_EVENT))), definitionEventRelayUrl);

    List<EventIF> receivedEventIFs = getGenericEvents(badgeAwardEventBaseMessages);
    assertTrue(receivedEventIFs.stream().map(EventIF::getId).anyMatch(voteEvent.getId()::contains));

    submitRelayEventWithDuration_backup(
       voteEvent,
       awardEventRelayUrl);

    List<EventIF> sanityCheckReturnedBadgeDefinitionEvents = getEventIFs(
       new NostrSingleRequestService().send(
          new ReqMessage(
             Util.generateRandomHex64String(),
             new Filters(
                new KindFilter(Kind.CURATION_SETS_BADGE_DEFINITION_EVENT))),
          awardEventRelayUrl));

    log.debug("returned sanityCheckCurationSetsBadgeDefinitionEvents:");
    log.debug("  {}", sanityCheckReturnedBadgeDefinitionEvents);

    Set<String> sanityCheckCurationSetsBadgeDefinitionEventIds =
       sanityCheckReturnedBadgeDefinitionEvents.stream()
          .map(event -> event.requireFirstTag(EventTag.class))
          .map(EventTag::getEventId)
          .collect(Collectors.toSet());

    Predicate<String> contains = EventAttributesMap.asEventList(this.badgeDefinitionGenericEventList).stream().map(EventIF::getId).toList()::contains;

    assertTrue(sanityCheckCurationSetsBadgeDefinitionEventIds.stream().anyMatch(contains));

//    ReqMessage reqMessage = new ReqMessage(
//       Util.generateRandomHex64String(),
//       new Filters(
//          new ReferencedPublicKeyFilter(
//             new PubKeyTag(voteEvent.getAwardRecipientPublicKey())),
//          new KindFilter(Kind.CURATION_SETS_BADGE_AWARD_EVENT)));

//    List<BaseMessage> sanityCheckCurationSetsBadgeAwardEventBaseMessages = new NostrSingleRequestService().send(reqMessage, awardEventRelayUrl);
//    List<EventIF> sanityCheckGenericEvents = getGenericEvents(sanityCheckCurationSetsBadgeAwardEventBaseMessages);
//    assertFalse(sanityCheckGenericEvents.isEmpty());

    List<EventIF> reputationEventIFs = submitAfterImageReq(new PubKeyTag(voteEvent.getAwardRecipientPublicKey()), awardEventRelayUrl);
    EventIF reputationEventIF = reputationEventIFs.getFirst();

    assertEquals(
       expectedScore,
       reputationEventIF.getContent());
  }

  protected List<EventIF> getReceivedUpvoteCuratedEventIF(BaseEvent event, List<BaseMessage> baseMessages) {
    log.debug("retrieved superconductor events:");
    List<EventIF> receivedEventIFs = getGenericEvents(baseMessages);
    receivedEventIFs.stream().map(EventIF::createPrettyPrintJson).forEach(log::debug);

//    assertTrue(receivedEventIFs.stream().map(EventIF::getId).anyMatch(event.getId()::contains));

    assertEquals(receivedEventIFs.stream().map(eventIF ->
       eventIF.requireFirstTag(PubKeyTag.class).getPublicKey()).findFirst().orElseThrow(), event.requireFirstTag(PubKeyTag.class).getPublicKey());
    return receivedEventIFs;
  }

  @Override
  protected List<GenericEventRecord> getAllFxn() throws NostrCheckedException {
    ReqMessage reqMessage = new ReqMessage(
       Util.generateRandomHex64String(),
       new Filters(new SinceFilter(since)));

    List<BaseMessage> baseMessages = new NostrSingleRequestService().send(reqMessage, awardEventRelayUrl);
    List<GenericEventRecord> genericEvents = getGenericEvents(baseMessages).stream().map(EventIF::asGenericEventRecord).toList();
    return genericEvents;
  }

  @Override
  protected Supplier<List<GenericEventRecord>> getAllDeletedFxn() throws NostrCheckedException {
    ReqMessage reqMessage = new ReqMessage(
       Util.generateRandomHex64String(),
       new Filters(
          new KindFilter(Kind.DELETION)));

    List<BaseMessage> baseMessages = new NostrSingleRequestService().send(reqMessage, awardEventRelayUrl);
    List<GenericEventRecord> genericEvents = getGenericEvents(baseMessages).stream().map(EventIF::asGenericEventRecord).toList();
    return () -> genericEvents;
  }

  @Override
  protected String getDefinitionEventRelayUrl() {
    return badgeDefinitionEventRelay.getUrl();
  }

  @Override
  protected Relay getAwardEventRelay() {
    return badgeAwardEventRelay;
  }

  @Override
  protected void validateResidualDbEventCounts() {
  }
}
