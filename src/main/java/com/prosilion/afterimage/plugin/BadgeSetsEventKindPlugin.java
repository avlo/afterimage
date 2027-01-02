package com.prosilion.afterimage.plugin;

import com.prosilion.nostr.NostrException;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.BaseEvent;
import com.prosilion.nostr.event.EventIF;
import com.prosilion.nostr.event.GenericEventRecord;
import com.prosilion.nostr.event.curated.BadgeDefinitionReputationEvent;
import com.prosilion.nostr.event.curated.BadgeSetsEvent;
import com.prosilion.nostr.event.curated.CuratedBadgeAwardCanonicalEvent;
import com.prosilion.nostr.event.internal.Relay;
import com.prosilion.nostr.tag.AddressTag;
import com.prosilion.nostr.tag.EventTag;
import com.prosilion.nostr.tag.PubKeyTag;
import com.prosilion.nostr.tag.RelayTag;
import com.prosilion.nostr.user.Identity;
import com.prosilion.nostr.user.NostrCheckedException;
import com.prosilion.nostr.user.PublicKey;
import com.prosilion.afterimage.service.CacheBadgeSetsEventServiceIF;
import com.prosilion.superconductor.base.service.event.DeleteEventServiceIF;
import com.prosilion.superconductor.base.service.event.plugin.EventPlugin;
import com.prosilion.superconductor.base.service.event.plugin.kind.NonPublishingEventKindPlugin;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Slf4j
public class BadgeSetsEventKindPlugin extends NonPublishingEventKindPlugin {
  private final Identity superconductorInstanceIdentity;
  private final String superconductorRelayUrl;
  private final CacheBadgeSetsEventServiceIF cacheBadgeSetsEventServiceIF;
  private final DeleteEventServiceIF deleteEventServiceIF;

  public BadgeSetsEventKindPlugin(
     @NonNull Identity superconductorInstanceIdentity,
     @NonNull String superconductorRelayUrl,
     @NonNull CacheBadgeSetsEventServiceIF cacheBadgeSetsEventServiceIF,
     @NonNull DeleteEventServiceIF deleteEventServiceIF,
     @NonNull EventPlugin eventPlugin) {
    super(eventPlugin);
    this.superconductorInstanceIdentity = superconductorInstanceIdentity;
    this.superconductorRelayUrl = superconductorRelayUrl;
    this.cacheBadgeSetsEventServiceIF = cacheBadgeSetsEventServiceIF;
    this.deleteEventServiceIF = deleteEventServiceIF;
  }

  @Override
  public Optional<GenericEventRecord> processIncomingEvent(@NonNull EventIF incomingBadgeSetsEvent, @NonNull Relay fromRelay) throws NostrCheckedException {
    log.info("processing incoming badgeSetsEvent\n{}", incomingBadgeSetsEvent.createPrettyPrintJson());

    Optional<RelayTag> eventRelayTag = incomingBadgeSetsEvent.findFirstTag(RelayTag.class);
    log.debug("processing incoming BadgeDefinitionGenericEvent using event RelayTag url [{}]",
       eventRelayTag.map(RelayTag::getRelay).map(Relay::getUrl).orElse("NULL"));

    Relay guaranteedSourceRelay = eventRelayTag.map(RelayTag::getRelay).orElse(fromRelay);
    
    if (cacheBadgeSetsEventServiceIF.getEvent(incomingBadgeSetsEvent.getId(), guaranteedSourceRelay).isPresent()) {
      log.info("return already existing identical incomingBadgeSetsEvent");
      return Optional.of(incomingBadgeSetsEvent.asGenericEventRecord());
    }

    Optional<BadgeSetsEvent> current = 
       cacheBadgeSetsEventServiceIF.getBy(
          incomingBadgeSetsEvent.requireFirstTag(PubKeyTag.class),
          incomingBadgeSetsEvent.requireFirstTag(AddressTag.class));
    
    BadgeSetsEvent incoming = cacheBadgeSetsEventServiceIF.materialize(incomingBadgeSetsEvent)
       .orElseThrow(() -> new NostrException("Could not resolve BadgeSets " + incomingBadgeSetsEvent.getId()));
    
    BadgeMerge merge = merge(current, List.of(incoming));
    if (merge.addedVotes().isEmpty()) {
      return current.map(BaseEvent::asGenericEventRecord);
    }
    return Optional.of(persistMerged(merge.badgeSets(), fromRelay));
  }

  BadgeMerge merge(Optional<BadgeSetsEvent> current, List<BadgeSetsEvent> incoming) {
    BadgeDefinitionReputationEvent definition = incoming.getFirst().getBadgeDefinitionReputationEvent();
    Map<String, CuratedBadgeAwardCanonicalEvent> byVoteId = new LinkedHashMap<>();
    Set<String> wrapperIds = new HashSet<>();
    List<CuratedBadgeAwardCanonicalEvent> added = new ArrayList<>();

    current.ifPresent((BadgeSetsEvent stored) -> {
      for (CuratedBadgeAwardCanonicalEvent award : resolvedAwards(stored)) {
        wrapperIds.add(award.getId());
        byVoteId.putIfAbsent(award.getEventTag().eventId(), award);
      }
    });
    for (BadgeSetsEvent badgeSets : incoming) {
      for (CuratedBadgeAwardCanonicalEvent award : resolvedAwards(badgeSets)) {
        if (wrapperIds.add(award.getId()) && byVoteId.putIfAbsent(award.getEventTag().eventId(), award) == null) {
          added.add(award);
        }
      }
    }
    if (added.isEmpty() && current.isPresent()) {
      return new BadgeMerge(current.orElseThrow(), List.of());
    }
    BadgeSetsEvent merged = new BadgeSetsEvent(
       superconductorInstanceIdentity, definition, List.copyOf(byVoteId.values()), new Relay(superconductorRelayUrl));
    return new BadgeMerge(merged, List.copyOf(added));
  }

  private List<CuratedBadgeAwardCanonicalEvent> resolvedAwards(BadgeSetsEvent badgeSets) {
    List<CuratedBadgeAwardCanonicalEvent> awards = badgeSets.getCuratedBadgeAwardCanonicalEventList();
    Set<String> wrapperIds = new HashSet<>(awards.stream().map(EventIF::getId).toList());
    Set<String> references = new HashSet<>(badgeSets.getTypeSpecificTags(EventTag.class).stream().map(EventTag::eventId).toList());
    if (references.isEmpty() || !references.equals(wrapperIds)) {
      throw new NostrException("Could not resolve all curated awards for BadgeSets " + badgeSets.getId());
    }
    PublicKey recipient = badgeSets.requireFirstTag(PubKeyTag.class).getPublicKey();
    if (awards.stream().anyMatch((CuratedBadgeAwardCanonicalEvent award) -> !recipient.equals(award.getAwardRecipientPublicKey()))) {
      throw new NostrException("BadgeSets " + badgeSets.getId() + " references an award for another recipient");
    }
    return awards;
  }

  GenericEventRecord persistMerged(BadgeSetsEvent badgeSets, Relay fromRelay) throws NostrCheckedException {
    return super.processIncomingEvent(badgeSets, fromRelay)
       .orElseThrow(() -> new NostrException("Could not save merged BadgeSets " + badgeSets.getId()));
  }

  public void checkDelete(BadgeSetsEvent previousBadgeSetsEvent) {
    deleteEventServiceIF.processIncomingEvent(previousBadgeSetsEvent, new Relay(superconductorRelayUrl));
  }

  @Override
  public Kind getKind() {
    return Kind.BADGE_SETS_EVENT;
  }

  record BadgeMerge(BadgeSetsEvent badgeSets, List<CuratedBadgeAwardCanonicalEvent> addedVotes) {}
}
