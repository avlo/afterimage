package com.prosilion.afterimage.service.event;

import com.prosilion.afterimage.service.CacheBadgeSetsEventServiceIF;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.GenericEventRecord;
import com.prosilion.nostr.event.curated.BadgeDefinitionReputationEvent;
import com.prosilion.nostr.event.curated.BadgeSetsEvent;
import com.prosilion.nostr.event.curated.CuratedBadgeAwardCanonicalEvent;
import com.prosilion.nostr.event.internal.Relay;
import com.prosilion.nostr.tag.AddressTag;
import com.prosilion.nostr.tag.EventTag;
import com.prosilion.nostr.tag.IdentifierTag;
import com.prosilion.nostr.tag.PubKeyTag;
import com.prosilion.nostr.user.Identity;
import com.prosilion.nostr.user.NostrCheckedException;
import com.prosilion.superconductor.autoconfigure.curation.service.AbstractCacheCuratedEventService;
import com.prosilion.afterimage.service.CacheBadgeDefinitionReputationEventServiceIF;
import com.prosilion.superconductor.autoconfigure.curation.service.CacheCuratedBadgeAwardCanonicalEventServiceIF;
import com.prosilion.superconductor.base.cache.CacheServiceIF;
import com.prosilion.superconductor.base.cache.tag.CacheKindAddressTagServiceIF;
import com.prosilion.superconductor.base.cache.tag.CacheReferenceAddressTagServiceIF;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class CacheBadgeSetsEventService extends
   AbstractCacheCuratedEventService<
      BadgeSetsEvent,
      BadgeSetsEvent,
      AddressTag> implements
   CacheBadgeSetsEventServiceIF {
  private final CacheServiceIF cacheServiceIF;
  private final CacheKindAddressTagServiceIF cacheKindAddressTagServiceIF;
  private final CacheReferenceAddressTagServiceIF cacheReferenceAddressTagServiceIF;
  private final CacheBadgeDefinitionReputationEventServiceIF cacheBadgeDefinitionReputationEventServiceIF;
  private final CacheCuratedBadgeAwardCanonicalEventServiceIF cacheCuratedBadgeAwardCanonicalEventServiceIF;

  public CacheBadgeSetsEventService(
     @NonNull Identity instanceIdentity,
     @NonNull String relayUrl,
     @NonNull CacheServiceIF cacheServiceIF,
     @NonNull CacheKindAddressTagServiceIF cacheKindAddressTagServiceIF,
     @NonNull CacheReferenceAddressTagServiceIF cacheReferenceAddressTagServiceIF,
     @NonNull CacheBadgeDefinitionReputationEventServiceIF cacheBadgeDefinitionReputationEventServiceIF,
     @NonNull CacheCuratedBadgeAwardCanonicalEventServiceIF cacheCuratedBadgeAwardCanonicalEventServiceIF) {
    super(instanceIdentity, relayUrl, cacheServiceIF);
    this.cacheServiceIF = cacheServiceIF;
    this.cacheKindAddressTagServiceIF = cacheKindAddressTagServiceIF;
    this.cacheReferenceAddressTagServiceIF = cacheReferenceAddressTagServiceIF;
    this.cacheBadgeDefinitionReputationEventServiceIF = cacheBadgeDefinitionReputationEventServiceIF;
    this.cacheCuratedBadgeAwardCanonicalEventServiceIF = cacheCuratedBadgeAwardCanonicalEventServiceIF;
  }

  @Override
  protected BadgeSetsEvent createFrom(@NonNull GenericEventRecord genericEventRecord) throws NostrCheckedException {
    log.debug("inside createFrom(genericEventRecord):\n  {}", genericEventRecord.createPrettyPrintJson());

    AddressTag referencedAbstractEventTag = genericEventRecord.requireFirstTag(AddressTag.class);
    log.debug("calling cacheBadgeDefinitionReputationEventServiceIF.getByExpanded(genericEventRecord.requireFirstTag(AddressTag):\n  {}", referencedAbstractEventTag);

    BadgeDefinitionReputationEvent badgeDefinitionReputationEvent =
       cacheBadgeDefinitionReputationEventServiceIF.getByExpanded(referencedAbstractEventTag)
          .orElseThrow();
    log.debug("returned BadgeDefinitionReputationEvent:\n  {}", badgeDefinitionReputationEvent.createPrettyPrintJson());

    Set<CuratedBadgeAwardCanonicalEvent> distinctAwards = new LinkedHashSet<>();
    for (EventTag eventTag : genericEventRecord.getTypeSpecificTags(EventTag.class)) {
      log.debug("calling cacheCuratedBadgeAwardCanonicalEventServiceIF.getByExpanded(eventTag): {}, url: {}",
         eventTag.getEventId(), eventTag.getRecommendedRelayUrl());
      Optional<CuratedBadgeAwardCanonicalEvent> event =
         cacheCuratedBadgeAwardCanonicalEventServiceIF.getByExpanded(eventTag);
      log.debug("returned Optional CuratedBadgeAwardCanonicalEvent:\n  {}",
         event.map(CuratedBadgeAwardCanonicalEvent::createPrettyPrintJson)
            .orElse("[ EMPTY OPTIONAL]"));
      event.ifPresent(distinctAwards::add);
    }
    List<CuratedBadgeAwardCanonicalEvent> curatedBadgeAwardCanonicalEvents =
       List.copyOf(distinctAwards);
    log.debug("returned List CuratedBadgeAwardCanonicalEvent:\n  {}",
       curatedBadgeAwardCanonicalEvents.stream().map(CuratedBadgeAwardCanonicalEvent::createPrettyPrintJson).collect(Collectors.joining(",\n")));

    BadgeSetsEvent badgeSetsEvent = new BadgeSetsEvent(
       genericEventRecord.asGenericEventRecord(),
       badgeDefinitionReputationEvent,
       curatedBadgeAwardCanonicalEvents);

    log.debug("return materialized BadgeSetsEvent:\n  {}", badgeSetsEvent.createPrettyPrintJson());
    return badgeSetsEvent;
  }

  @Override
  public Optional<BadgeSetsEvent> getByDirect(@NonNull AddressTag addressTag) throws NostrCheckedException {
    return findOrCurate(
       () -> findFirstByAddressTag(addressTag),
       () -> materializeFirst(cacheKindAddressTagServiceIF.getByDirect(getKind(), addressTag)),
       formulaEvent -> formulaEvent.getRelay().orElseThrow());
  }

  @Override
  public Optional<BadgeSetsEvent> getBy(@NonNull PubKeyTag pubKeyTag, @NonNull AddressTag addressTag) throws NostrCheckedException {
    return getByDirect(addressTag).stream().filter(badgeSetsEvent ->
          badgeSetsEvent.getAwardRecipientPublicKey().equals(pubKeyTag.getPublicKey()))
       .findFirst();
  }

  @Override
  public List<BadgeSetsEvent> getBy(@NonNull PubKeyTag pubKeyTag) throws NostrCheckedException {
    return materializeList(cacheServiceIF.getEventsByKindAndPubKeyTag(getKind(), pubKeyTag)).toList();
  }

  @Override
  public Optional<BadgeSetsEvent> getBy(@NonNull PubKeyTag pubKeyTag, @NonNull EventTag eventTag) throws NostrCheckedException {
    return materializeFirst(cacheServiceIF.getEventsByKindAndPubKeyTagAndEventTag(getKind(), pubKeyTag, eventTag));
  }

  @Override
  public Optional<BadgeSetsEvent> getBy(@NonNull PubKeyTag pubKeyTag, @NonNull IdentifierTag identifierTag) throws NostrCheckedException {
    log.debug("inside getBy(PubKeyTag, IdentifierTag):\n  [{}]\n  [{}]", pubKeyTag.getPublicKey().toHexString(), identifierTag.getUuid());
    return materializeFirst(cacheServiceIF.getEventsByKindAndPubKeyTagAndIdentifierTag(getKind(), pubKeyTag, identifierTag));
  }

  @Override
  public Optional<BadgeSetsEvent> getByExpanded(@NonNull AddressTag referencedAbstractEventTag) throws NostrCheckedException {
    log.debug("inside getByExpanded(AddressTag):\n  {}", referencedAbstractEventTag.toStringPrettyPrint());
    Optional<GenericEventRecord> byExpanded = cacheReferenceAddressTagServiceIF.getByExpanded(referencedAbstractEventTag);
    log.debug("returned getByExpanded(AddressTag):\n  {}", byExpanded.map(GenericEventRecord::createPrettyPrintJson).orElse(
       "[ EMPTY OPTIONAL ]"));
    Optional<BadgeSetsEvent> badgeSetsEvent = byExpanded.isPresent()
       ? materialize(byExpanded.get())
       : Optional.empty();
    log.debug("returning materialized Optional BadgeSetsEvent :\n  {}", badgeSetsEvent.map(BadgeSetsEvent::createPrettyPrintJson).orElse(
       "[ EMPTY OPTIONAL ]"));
    return badgeSetsEvent;
  }

  @Override
  protected BadgeSetsEvent createFromFetched(@NonNull BadgeSetsEvent baseEvent, @NonNull Relay relay) {
    return baseEvent;
  }

  @Override
  public Kind getKind() {
    return Kind.BADGE_SETS_EVENT;
  }
}
