package com.prosilion.afterimage.service;

import com.prosilion.nostr.event.curated.BadgeAwardReputationEvent;
import com.prosilion.nostr.event.curated.BadgeDefinitionReputationEvent;
import com.prosilion.superconductor.base.service.event.CacheBadgeAwardAbstractEventServiceIF;

public interface CacheBadgeAwardReputationEventServiceIF extends CacheBadgeAwardAbstractEventServiceIF<BadgeDefinitionReputationEvent, BadgeAwardReputationEvent> {
}
