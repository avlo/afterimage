package com.prosilion.afterimage.service;

import com.prosilion.nostr.event.curated.BadgeDefinitionReputationEvent;
import com.prosilion.nostr.event.curated.CuratedBadgeAwardCanonicalEvent;
import com.prosilion.nostr.tag.AddressTag;
import com.prosilion.nostr.tag.IdentifierTag;
import com.prosilion.nostr.tag.PubKeyTag;
import com.prosilion.nostr.user.NostrCheckedException;
import com.prosilion.superconductor.base.service.event.CacheBadgeDefinitionAbstractEventServiceIF;
import java.util.List;
import java.util.Optional;
import lombok.NonNull;

/**
 * This interface exists as shorthand convenience for developers via short/easily understandable:
 * CacheBadgeDefinitionReputationEventServiceIF
 * <p>
 * rather than longer & more complex/error-prone variant:
 * CacheBadgeDefinitionAbstractEventServiceIF<BadgeDefinitionReputationEvent>
 */
public interface CacheBadgeDefinitionReputationEventServiceIF extends CacheBadgeDefinitionAbstractEventServiceIF<BadgeDefinitionReputationEvent> {
  Optional<BadgeDefinitionReputationEvent> getByDirect(@NonNull AddressTag addressTag) throws NostrCheckedException;
  Optional<BadgeDefinitionReputationEvent> getBy(
     @NonNull PubKeyTag pubKeyTag, @NonNull IdentifierTag identifierTag) throws NostrCheckedException;
  List<BadgeDefinitionReputationEvent> findByMatching(
     CuratedBadgeAwardCanonicalEvent curatedBadgeAwardCanonicalEvent) throws NostrCheckedException;
}
