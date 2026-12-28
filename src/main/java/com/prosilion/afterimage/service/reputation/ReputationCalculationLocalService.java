package com.prosilion.afterimage.service.reputation;

import com.prosilion.afterimage.calculator.ReputationCalculatorIF;
import com.prosilion.afterimage.service.ReputationCalculationServiceIF;
import com.prosilion.nostr.event.curated.BadgeAwardReputationEvent;
import com.prosilion.nostr.event.curated.CuratedBadgeAwardCanonicalEvent;
import com.prosilion.nostr.event.curated.CuratedFormulaEvent;
import com.prosilion.nostr.user.PublicKey;
import lombok.NonNull;
import java.util.List;

public class ReputationCalculationLocalService implements ReputationCalculationServiceIF {
  ReputationCalculatorIF reputationCalculator;

  public ReputationCalculationLocalService(@NonNull ReputationCalculatorIF reputationCalculator) {
    this.reputationCalculator = reputationCalculator;
  }

  @Override
  public BadgeAwardReputationEvent calculateReputationEventRxR(
     @NonNull PublicKey voteReceiverPubkey,
     @NonNull BadgeAwardReputationEvent previousReputationEvent,
     @NonNull List<CuratedFormulaEvent> curatedFormulaEventList,
     @NonNull List<CuratedBadgeAwardCanonicalEvent> curatedBadgeAwardCanonicalEventList) {
    return reputationCalculator.calculateUpdatedReputationEvent(
       voteReceiverPubkey, previousReputationEvent, curatedFormulaEventList, curatedBadgeAwardCanonicalEventList);
  }
}
