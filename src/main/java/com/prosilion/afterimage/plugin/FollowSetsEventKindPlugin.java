package com.prosilion.afterimage.plugin;

import com.prosilion.afterimage.service.CacheFollowSetsEventServiceIF;
import com.prosilion.afterimage.service.RecipientUpdateLock;
import com.prosilion.nostr.NostrException;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.BaseEvent;
import com.prosilion.nostr.event.DeletionEvent;
import com.prosilion.nostr.event.EventIF;
import com.prosilion.nostr.event.FollowSetsEvent;
import com.prosilion.nostr.event.GenericEventRecord;
import com.prosilion.nostr.event.curated.BadgeDefinitionReputationEvent;
import com.prosilion.nostr.event.curated.BadgeSetsEvent;
import com.prosilion.nostr.event.curated.CuratedBadgeAwardCanonicalEvent;
import com.prosilion.nostr.event.internal.Relay;
import com.prosilion.nostr.tag.AddressTag;
import com.prosilion.nostr.tag.EventTag;
import com.prosilion.nostr.tag.PubKeyTag;
import com.prosilion.nostr.user.Identity;
import com.prosilion.nostr.user.NostrCheckedException;
import com.prosilion.nostr.user.PublicKey;
import com.prosilion.afterimage.service.CacheBadgeDefinitionReputationEventServiceIF;
import com.prosilion.afterimage.service.CacheBadgeSetsEventServiceIF;
import com.prosilion.superconductor.base.cache.CacheServiceIF;
import com.prosilion.superconductor.base.service.event.plugin.EventPlugin;
import com.prosilion.superconductor.base.service.event.plugin.kind.PublishingEventKindPlugin;
import com.prosilion.superconductor.base.service.request.subscriber.NotifierService;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
public class FollowSetsEventKindPlugin extends PublishingEventKindPlugin {
  private final Identity superconductorInstanceIdentity;
  private final Relay localRelay;
  private final CacheFollowSetsEventServiceIF cacheFollowSetsEventServiceIF;
  private final CacheBadgeSetsEventServiceIF cacheBadgeSetsEventServiceIF;
  private final CacheBadgeDefinitionReputationEventServiceIF cacheBadgeDefinitionReputationEventServiceIF;
  private final BadgeSetsEventKindPlugin badgeSetsEventKindPlugin;
  private final BadgeAwardReputationEventKindTypePlugin badgeAwardReputationEventKindTypePlugin;
  private final CacheServiceIF cacheServiceIF;
  private final RecipientUpdateLock recipientUpdateLock;

  public FollowSetsEventKindPlugin(
     @NonNull Identity superconductorInstanceIdentity,
     @NonNull String superconductorRelayUrl,
     @NonNull NotifierService notifierService,
     @NonNull EventPlugin eventPlugin,
     @NonNull CacheFollowSetsEventServiceIF cacheFollowSetsEventServiceIF,
     @NonNull CacheBadgeSetsEventServiceIF cacheBadgeSetsEventServiceIF,
     @NonNull CacheBadgeDefinitionReputationEventServiceIF cacheBadgeDefinitionReputationEventServiceIF,
     @NonNull BadgeSetsEventKindPlugin badgeSetsEventKindPlugin,
     @NonNull BadgeAwardReputationEventKindTypePlugin badgeAwardReputationEventKindTypePlugin,
     @NonNull CacheServiceIF cacheServiceIF,
     @NonNull RecipientUpdateLock recipientUpdateLock) {
    super(notifierService, eventPlugin);
    this.superconductorInstanceIdentity = superconductorInstanceIdentity;
    this.localRelay = new Relay(superconductorRelayUrl);
    this.cacheFollowSetsEventServiceIF = cacheFollowSetsEventServiceIF;
    this.cacheBadgeSetsEventServiceIF = cacheBadgeSetsEventServiceIF;
    this.cacheBadgeDefinitionReputationEventServiceIF = cacheBadgeDefinitionReputationEventServiceIF;
    this.badgeSetsEventKindPlugin = badgeSetsEventKindPlugin;
    this.badgeAwardReputationEventKindTypePlugin = badgeAwardReputationEventKindTypePlugin;
    this.cacheServiceIF = cacheServiceIF;
    this.recipientUpdateLock = recipientUpdateLock;
  }

  public Optional<GenericEventRecord> processIncomingCuratedBadgeAwardCanonicalEvent(
     @NonNull CuratedBadgeAwardCanonicalEvent curatedBadgeAwardCanonicalEvent, @NonNull Relay fromRelay)
     throws NostrCheckedException {

    List<BadgeSetsEvent> badgeSetsEventListByMatchingCuratedBadgeAwardCanonicalEvent =
       cacheBadgeDefinitionReputationEventServiceIF.findByMatching(curatedBadgeAwardCanonicalEvent).stream()
          .map((BadgeDefinitionReputationEvent definition) ->
             new BadgeSetsEvent(superconductorInstanceIdentity, definition, curatedBadgeAwardCanonicalEvent, localRelay)).toList();

    if (badgeSetsEventListByMatchingCuratedBadgeAwardCanonicalEvent.isEmpty()) {
      throw new NostrException("No reputation badge definition matches vote " + curatedBadgeAwardCanonicalEvent.getEventTag().eventId());
    }
    // UniversalVoteEventKindPlugin holds the recipient lock across curation and commit.
    return mergeAndCommit(
       new PubKeyTag(curatedBadgeAwardCanonicalEvent.getAwardRecipientPublicKey()),
       badgeSetsEventListByMatchingCuratedBadgeAwardCanonicalEvent,
       fromRelay);
  }

  @Override
  public Optional<GenericEventRecord> processIncomingEvent(@NonNull EventIF incomingFollowSetsEvent, @NonNull Relay fromRelay)
     throws NostrCheckedException {
    log.info("processing incoming FollowSetsEvent\n{}", incomingFollowSetsEvent.createPrettyPrintJson());
    if (cacheServiceIF.getEventByEventId(incomingFollowSetsEvent.getId()).isPresent()) {
      log.info("FollowSetsEvent already exists, just return it");
      return Optional.of(incomingFollowSetsEvent.asGenericEventRecord());
    }

    PubKeyTag recipient = incomingFollowSetsEvent.requireFirstTag(PubKeyTag.class);
    return recipientUpdateLock.withRecipient(
       recipient.getPublicKey(),
       () -> {
         List<BadgeSetsEvent> matchedBadgeSetsEventList = new ArrayList<>();
         for (AddressTag address : incomingFollowSetsEvent.getTypeSpecificTags(AddressTag.class)) {
           matchedBadgeSetsEventList.add(cacheBadgeSetsEventServiceIF.getByExpanded(address)
              .orElseThrow(() -> new NostrException("Could not resolve BadgeSets " + address)));
         }
         if (matchedBadgeSetsEventList.isEmpty()) {
           throw new NostrException("FollowSets " + incomingFollowSetsEvent.getId() + " has no badge sets");
         }
         return mergeAndCommit(recipient, List.copyOf(matchedBadgeSetsEventList), fromRelay);
       });
  }

  private Optional<GenericEventRecord> mergeAndCommit(
     PubKeyTag recipient,
     List<BadgeSetsEvent> matchedBadgeSetsEventList,
     Relay fromRelay) throws NostrCheckedException {
    Optional<FollowSetsEvent> current = cacheFollowSetsEventServiceIF.getBy(recipient).stream()
       .max(Comparator.comparing(BaseEvent::getCreatedAt));
    FollowSetsMerge update = mergeByBadgeDefinition(current, matchedBadgeSetsEventList, recipient.getPublicKey());
    if (update.addedVotesByBadge().isEmpty()) {
      return current.map(FollowSetsEvent::asGenericEventRecord);
    }

    for (BadgeSetsEvent badgeSets : update.changedBadgeSets()) {
      badgeSetsEventKindPlugin.persistMerged(badgeSets, fromRelay);
    }
    FollowSetsEvent next = new FollowSetsEvent(superconductorInstanceIdentity, update.allBadgeSets(), localRelay);
    GenericEventRecord saved = super.processIncomingEvent(next, localRelay)
       .orElseThrow(() -> new NostrException("Could not save merged FollowSets " + next.getId()));
    badgeAwardReputationEventKindTypePlugin.scoreAddedVotes(next, update.addedVotesByBadge(), fromRelay);
    current.filter((FollowSetsEvent previous) -> !previous.getId().equals(saved.getId())).ifPresent(this::deletePrevious);
    return Optional.of(saved);
  }

  private FollowSetsMerge mergeByBadgeDefinition(
     Optional<FollowSetsEvent> followSetsEventOpt,
     List<BadgeSetsEvent> matchedBadgeSetsEventList,
     PublicKey recipient) {

    Map<AddressTag, BadgeSetsEvent> merged = new LinkedHashMap<>();
    followSetsEventOpt.ifPresent((FollowSetsEvent followSets) -> {
      for (BadgeSetsEvent badgeSets : followSets.getBadgeSetsEventList()) {
        merged.put(definitionAddress(badgeSets), badgeSets);
      }
    });

    Map<AddressTag, List<BadgeSetsEvent>> incomingByBadge = matchedBadgeSetsEventList.stream().collect(
       Collectors.groupingBy(this::definitionAddress, LinkedHashMap::new, Collectors.toList()));
    List<BadgeSetsEvent> changed = new ArrayList<>();
    Map<AddressTag, List<CuratedBadgeAwardCanonicalEvent>> added = new LinkedHashMap<>();

    for (Map.Entry<AddressTag, List<BadgeSetsEvent>> entry : incomingByBadge.entrySet()) {
      AddressTag address = entry.getKey();
      for (BadgeSetsEvent badgeSets : entry.getValue()) {
        if (!recipient.equals(badgeSets.requireFirstTag(PubKeyTag.class).getPublicKey())) {
          throw new NostrException("BadgeSets " + badgeSets.getId() + " does not match FollowSets recipient");
        }
      }
      BadgeSetsEventKindPlugin.BadgeMerge result =
         badgeSetsEventKindPlugin.merge(Optional.ofNullable(merged.get(address)), entry.getValue());
      if (!result.addedVotes().isEmpty()) {
        merged.put(address, result.badgeSets());
        changed.add(result.badgeSets());
        added.put(address, result.addedVotes());
      }
    }

    return new FollowSetsMerge(List.copyOf(merged.values()), List.copyOf(changed), added);
  }

  private AddressTag definitionAddress(BadgeSetsEvent badgeSets) {
    return badgeSets.getBadgeDefinitionReputationEvent().asAddressableEventAddressTag();
  }

  private void deletePrevious(FollowSetsEvent previous) {
    cacheServiceIF.deleteEvent(new DeletionEvent(
       superconductorInstanceIdentity,
       new EventTag(previous.getId(), previous.getRelayTag().orElseThrow().getRelay().getUrl()),
       "Delete from FollowSetsEventKindPlugin",
       localRelay));
  }

  @Override
  public Kind getKind() {
    return Kind.FOLLOW_SETS;
  }

  private record FollowSetsMerge(
     List<BadgeSetsEvent> allBadgeSets,
     List<BadgeSetsEvent> changedBadgeSets,
     Map<AddressTag, List<CuratedBadgeAwardCanonicalEvent>> addedVotesByBadge) {
  }

}
