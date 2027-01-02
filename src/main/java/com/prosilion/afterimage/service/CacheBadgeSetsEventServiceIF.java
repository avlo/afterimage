package com.prosilion.afterimage.service;

import com.prosilion.nostr.event.curated.BadgeSetsEvent;
import com.prosilion.nostr.tag.AddressTag;
import com.prosilion.nostr.tag.EventTag;
import com.prosilion.nostr.tag.IdentifierTag;
import com.prosilion.nostr.tag.PubKeyTag;
import com.prosilion.nostr.user.NostrCheckedException;
import com.prosilion.superconductor.autoconfigure.curation.service.CacheCuratedAbstractEventServiceIF;
import lombok.NonNull;
import java.util.List;
import java.util.Optional;

public interface CacheBadgeSetsEventServiceIF extends
   CacheCuratedAbstractEventServiceIF<
      BadgeSetsEvent,
      BadgeSetsEvent,
      AddressTag> {
  List<BadgeSetsEvent> getBy(@NonNull PubKeyTag pubKeyTag) throws NostrCheckedException;
  Optional<BadgeSetsEvent> getBy(@NonNull PubKeyTag pubKeyTag, @NonNull EventTag eventTag) throws NostrCheckedException;
  Optional<BadgeSetsEvent> getBy(@NonNull PubKeyTag pubKeyTag, @NonNull AddressTag addressTag) throws NostrCheckedException;
  Optional<BadgeSetsEvent> getBy(@NonNull PubKeyTag pubKeyTag, @NonNull IdentifierTag identifierTag) throws NostrCheckedException;
}
