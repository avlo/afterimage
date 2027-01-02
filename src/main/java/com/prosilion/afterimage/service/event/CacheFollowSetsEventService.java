package com.prosilion.afterimage.service.event;

import com.prosilion.afterimage.service.CacheBadgeAwardReputationEventServiceIF;
import com.prosilion.afterimage.service.CacheBadgeSetsEventServiceIF;
import com.prosilion.afterimage.service.CacheFollowSetsEventServiceIF;
import com.prosilion.nostr.NostrException;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.EventIF;
import com.prosilion.nostr.event.FollowSetsEvent;
import com.prosilion.nostr.event.GenericEventRecord;
import com.prosilion.nostr.event.curated.BadgeAwardReputationEvent;
import com.prosilion.nostr.event.curated.BadgeSetsEvent;
import com.prosilion.nostr.event.internal.Relay;
import com.prosilion.nostr.tag.AddressTag;
import com.prosilion.nostr.tag.IdentifierTag;
import com.prosilion.nostr.tag.PubKeyTag;
import com.prosilion.nostr.tag.RelayTag;
import com.prosilion.nostr.user.NostrCheckedException;
import com.prosilion.superconductor.base.cache.CacheServiceIF;
import com.prosilion.superconductor.base.cache.tag.CacheKindAddressTagServiceIF;
import com.prosilion.superconductor.base.cache.tag.CacheReferenceEventTagServiceIF;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
public class CacheFollowSetsEventService implements CacheFollowSetsEventServiceIF {
  private final CacheServiceIF cacheServiceIF;
  private final CacheReferenceEventTagServiceIF cacheReferenceEventTagServiceIF;
  private final CacheBadgeAwardReputationEventServiceIF cacheBadgeAwardReputationEventServiceIF;
  private final CacheKindAddressTagServiceIF cacheKindAddressTagServiceIF;
  private final CacheBadgeSetsEventServiceIF cacheBadgeSetsEventServiceIF;

  public CacheFollowSetsEventService(
     @NonNull CacheServiceIF cacheServiceIF,
     @NonNull CacheReferenceEventTagServiceIF cacheReferenceEventTagServiceIF,
     @NonNull CacheBadgeAwardReputationEventServiceIF cacheBadgeAwardReputationEventServiceIF,
     @NonNull CacheKindAddressTagServiceIF cacheKindAddressTagServiceIF,
     @NonNull CacheBadgeSetsEventServiceIF cacheBadgeSetsEventServiceIF) {
    this.cacheServiceIF = cacheServiceIF;
    this.cacheReferenceEventTagServiceIF = cacheReferenceEventTagServiceIF;
    this.cacheBadgeAwardReputationEventServiceIF = cacheBadgeAwardReputationEventServiceIF;
    this.cacheKindAddressTagServiceIF = cacheKindAddressTagServiceIF;
    this.cacheBadgeSetsEventServiceIF = cacheBadgeSetsEventServiceIF;
  }

  //  TODO: duplicate in @CacheFormulaEventService, consolidate
  @Override
  public Optional<FollowSetsEvent> materialize(@NonNull EventIF incomingFollowSetsEvent) throws NostrCheckedException {
    log.debug("materialize incomingFollowSetsEvent:\n  {}", incomingFollowSetsEvent.createPrettyPrintJson());
    GenericEventRecord genericEventRecord = incomingFollowSetsEvent.asGenericEventRecord();

    List<BadgeSetsEvent> badgeSetsEvents = getBadgeSetsEvents(genericEventRecord);

    FollowSetsEvent value = new FollowSetsEvent(
       genericEventRecord,
       badgeSetsEvents);

    return Optional.of(value);
  }

  private List<BadgeSetsEvent> getBadgeSetsEvents(GenericEventRecord genericEventRecord) throws NostrCheckedException {
    log.debug("... getBadgeSetsEvents for genericEventRecord ...");
    List<AddressTag> addressTagList = genericEventRecord.getTypeSpecificTags(AddressTag.class);
    PubKeyTag recipient = genericEventRecord.getTypeSpecificTags(PubKeyTag.class).getFirst();
    if (addressTagList.isEmpty())
      throw new NostrException(String.format("FollowSetsEvent requires at least one AddressTag:%n%s", genericEventRecord.createPrettyPrintJson()));

    List<BadgeSetsEvent> badgeSetsEvents = new ArrayList<>();
    for (AddressTag addressTag : addressTagList) {
      getBadgeSetsEvent(recipient, addressTag.getIdentifierTag())
         .ifPresent(badgeSetsEvents::add);
    }

    if (badgeSetsEvents.isEmpty() || addressTagList.size() != badgeSetsEvents.size()) {
      log.debug("addressTagList.size != badgeSetsEvent.size");
      log.debug("addressTagList:\n  [{}]", addressTagList.stream().map(Record::toString).collect(Collectors.joining("], [")));
      log.debug("badgeSetsEvents:\n  [{}]", badgeSetsEvents.stream().map(EventIF::createPrettyPrintJson).collect(Collectors.joining("], [")));
      throw new NostrException(
         String.format("addressTagList.size [%d] != badgeSetsEvent.size [%d]", addressTagList.size(), badgeSetsEvents.size()));
    }
    return List.copyOf(badgeSetsEvents);
  }

  private Optional<BadgeSetsEvent> getBadgeSetsEvent(PubKeyTag recipient, IdentifierTag identifierTag) throws NostrCheckedException {
    log.debug("calling cacheBadgeSetsEventServiceIF.getBy(recipient, identifierTag):  [{}], [{}] ...", recipient.getPublicKey().toHexString(), identifierTag);
    Optional<BadgeSetsEvent> event = cacheBadgeSetsEventServiceIF.getBy(recipient, identifierTag);
    log.debug("returning BadgeSetsEvent:\n{}",
       event.map(BadgeSetsEvent::createPrettyPrintJson).orElse("Optional.empty()"));
    return event;
  }

  @Override
  public Optional<FollowSetsEvent> getEvent(@NonNull String eventId, @NonNull Relay relay) throws NostrCheckedException {
    log.debug("inside getEvent(eventId, relay), calling cacheReferenceEventTagServiceIF.getEvent(eventId, relay): [{}], [{}]", eventId, relay.getUrl());
    var event = cacheReferenceEventTagServiceIF.getEvent(eventId, relay);
    Optional<FollowSetsEvent> followSetsEvent = event.isPresent() ? materialize(event.get()) : Optional.empty();
    log.debug("returning followSetsEvent:\n  {}", followSetsEvent.map(FollowSetsEvent::createPrettyPrintJson).orElse("EMPTY OPTIONAL"));
    return followSetsEvent;
  }

  @Override
  public List<BadgeAwardReputationEvent> getBadgeAwardReputationEvents(@NonNull FollowSetsEvent followSetsEvent) throws NostrCheckedException {
    PubKeyTag awardRecipient = new PubKeyTag(followSetsEvent.getAwardRecipientPublicKey());
    Set<BadgeAwardReputationEvent> distinctAwards = new LinkedHashSet<>();
    for (BadgeSetsEvent badgeSets : followSetsEvent.getBadgeSetsEventList()) {
      for (GenericEventRecord event : cacheKindAddressTagServiceIF.getByDirect(
         Kind.BADGE_AWARD_EVENT, awardRecipient,
         badgeSets.getBadgeDefinitionReputationEvent().asAddressableEventAddressTag())) {
        cacheBadgeAwardReputationEventServiceIF
           .getEvent(event.getId(), event.requireFirstTag(RelayTag.class).getRelay())
           .ifPresent(distinctAwards::add);
      }
    }
    return List.copyOf(distinctAwards);
  }

  @Override
  public List<FollowSetsEvent> getBy(@NonNull PubKeyTag pubKeyTag) throws NostrCheckedException {
    return materializeStream(cacheServiceIF.getEventsByKindAndPubKeyTag(getKind(), pubKeyTag).stream()).toList();
  }

  @Override
  public Optional<FollowSetsEvent> getByDirect(@NonNull AddressTag addressTag) throws NostrCheckedException {
    var event = cacheServiceIF.getFirstEventByKindAndAddressTag(getKind(), addressTag);
    return event.isPresent() ? materialize(event.get()) : Optional.empty();
  }

  @Override
  public Kind getKind() {
    return Kind.FOLLOW_SETS;
  }
}
