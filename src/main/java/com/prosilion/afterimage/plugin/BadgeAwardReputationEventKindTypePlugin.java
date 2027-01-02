package com.prosilion.afterimage.plugin;

import com.prosilion.afterimage.service.CacheFollowSetsEventServiceIF;
import com.prosilion.afterimage.service.ReputationCalculationServiceIF;
import com.prosilion.nostr.NostrException;
import com.prosilion.nostr.event.FollowSetsEvent;
import com.prosilion.nostr.event.GenericEventRecord;
import com.prosilion.nostr.event.curated.BadgeAwardReputationEvent;
import com.prosilion.nostr.event.curated.BadgeDefinitionReputationEvent;
import com.prosilion.nostr.event.curated.BadgeSetsEvent;
import com.prosilion.nostr.event.curated.CuratedBadgeAwardCanonicalEvent;
import com.prosilion.nostr.event.internal.Relay;
import com.prosilion.nostr.tag.AddressTag;
import com.prosilion.nostr.user.Identity;
import com.prosilion.nostr.user.NostrCheckedException;
import com.prosilion.superconductor.base.service.event.DeleteEventServiceIF;
import com.prosilion.superconductor.base.service.event.plugin.kind.type.EventKindTypePluginIF;
import com.prosilion.superconductor.base.service.event.plugin.kind.type.PublishingEventKindTypePlugin;
import com.prosilion.superconductor.base.service.request.subscriber.NotifierService;
import lombok.NonNull;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import static com.prosilion.afterimage.enums.AfterimageKindType.BADGE_AWARD_REPUTATION_EXTERNAL_IDENTITY_TAG;

public class BadgeAwardReputationEventKindTypePlugin extends PublishingEventKindTypePlugin {
  private final Relay localRelay;
  private final Identity afterimageInstanceIdentity;
  private final CacheFollowSetsEventServiceIF cacheFollowSetsEventServiceIF;
  private final ReputationCalculationServiceIF reputationCalculationServiceIF;
  private final DeleteEventServiceIF deleteEventServiceIF;

  public BadgeAwardReputationEventKindTypePlugin(
     @NonNull String afterimageRelayUrl,
     @NonNull Identity afterimageInstanceIdentity,
     @NonNull NotifierService notifierService,
     @NonNull EventKindTypePluginIF eventKindTypePlugin,
     @NonNull ReputationCalculationServiceIF reputationCalculationServiceIF,
     @NonNull CacheFollowSetsEventServiceIF cacheFollowSetsEventServiceIF,
     @NonNull DeleteEventServiceIF deleteEventServiceIF) {
    super(notifierService, eventKindTypePlugin);
    this.localRelay = new Relay(afterimageRelayUrl);
    this.afterimageInstanceIdentity = afterimageInstanceIdentity;
    this.reputationCalculationServiceIF = reputationCalculationServiceIF;
    this.cacheFollowSetsEventServiceIF = cacheFollowSetsEventServiceIF;
    this.deleteEventServiceIF = deleteEventServiceIF;
  }

  public void scoreAddedVotes(
     FollowSetsEvent followSets,
     Map<AddressTag, List<CuratedBadgeAwardCanonicalEvent>> addedVotesByBadge,
     Relay fromRelay) throws NostrCheckedException {

    List<BadgeAwardReputationEvent> existing = cacheFollowSetsEventServiceIF.getBadgeAwardReputationEvents(followSets);
    for (BadgeSetsEvent badgeSets : followSets.getBadgeSetsEventList()) {
      BadgeDefinitionReputationEvent definition = badgeSets.getBadgeDefinitionReputationEvent();
      AddressTag address = definition.asAddressableEventAddressTag();
      List<CuratedBadgeAwardCanonicalEvent> addedVotes = addedVotesByBadge.getOrDefault(address, List.of());
      if (addedVotes.isEmpty()) {
        continue;
      }
      List<BadgeAwardReputationEvent> previousScores = existing.stream()
         .filter((BadgeAwardReputationEvent score) -> address.equals(score.getAddressTag())).distinct().toList();
      BadgeAwardReputationEvent replacement = previousScores.stream()
         .max(Comparator.comparing(BadgeAwardReputationEvent::getCreatedAt))
         .orElseGet(() -> new BadgeAwardReputationEvent(
            afterimageInstanceIdentity, followSets.getAwardRecipientPublicKey(),
            BADGE_AWARD_REPUTATION_EXTERNAL_IDENTITY_TAG, definition, BigDecimal.ZERO, localRelay));

      // The calculator applies each matching formula only once per call.
      for (CuratedBadgeAwardCanonicalEvent vote : addedVotes) {
        replacement = reputationCalculationServiceIF.calculateReputationEventRxR(
           followSets.getAwardRecipientPublicKey(), replacement, definition.getCuratedFormulaEvents(), List.of(vote));
      }
      BadgeAwardReputationEvent finalScore = replacement;
      GenericEventRecord saved = super.processIncomingEvent(finalScore, fromRelay)
         .orElseThrow(() -> new NostrException("Could not save reputation replacement " + finalScore.getId()));
      for (BadgeAwardReputationEvent previous : previousScores) {
        if (!previous.getId().equals(saved.getId())) {
          deleteEventServiceIF.processIncomingEvent(previous, previous.getRelayTag().orElseThrow().getRelay());
        }
      }
    }
  }
}
