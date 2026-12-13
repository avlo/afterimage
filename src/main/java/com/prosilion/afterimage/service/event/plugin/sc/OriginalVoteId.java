package com.prosilion.afterimage.service.event.plugin.sc;

import com.prosilion.nostr.event.EventIF;
import com.prosilion.nostr.event.curated.CuratedBadgeAwardCanonicalEvent;

final class OriginalVoteId {
  private OriginalVoteId() {
  }

  static String fromRaw(EventIF vote) {
    return vote.getId();
  }

  static String fromCurated(CuratedBadgeAwardCanonicalEvent award) {
    return award.getEventTag().eventId();
  }
}
