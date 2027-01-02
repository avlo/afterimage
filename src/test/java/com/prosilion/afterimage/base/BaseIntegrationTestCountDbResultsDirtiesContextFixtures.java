package com.prosilion.afterimage.base;

import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.GenericEventRecord;
import com.prosilion.nostr.tag.ExternalIdentityTag;
import com.prosilion.nostr.user.Identity;
import com.prosilion.nostr.user.NostrCheckedException;
import com.prosilion.superconductor.base.service.event.plugin.kind.type.KindTypeIF;
import com.prosilion.superconductor.base.service.event.plugin.kind.type.SuperconductorKindType;
import lombok.NonNull;
import org.junit.jupiter.api.AfterEach;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.annotation.DirtiesContext.ClassMode;
import java.time.Instant;
import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Function;
import static org.junit.jupiter.api.Assertions.assertEquals;

@DirtiesContext(classMode = ClassMode.AFTER_EACH_TEST_METHOD)
public abstract class BaseIntegrationTestCountDbResultsDirtiesContextFixtures extends BaseIntegrationTestDirtiesContextFixtures implements ExpectedZeroCountDefaultsIF {
  protected final Long since;
  abstract protected List<GenericEventRecord> getAllFxn() throws NostrCheckedException;
  
  protected BiFunction<List<GenericEventRecord>, Kind, Integer> kindCountFxn = (genericEventRecords, kind) ->
     genericEventRecords.stream().map(GenericEventRecord::getKind).filter(kind::equals).toList().size();

  protected BiFunction<List<GenericEventRecord>, Kind, List<GenericEventRecord>> kindListBiFunction = (genericEventRecords, kind) ->
     genericEventRecords.stream().filter(genericEventRecord -> genericEventRecord.getKind().equals(kind)).toList();

  protected BiFunction<List<GenericEventRecord>, KindTypeIF, Integer> kindTypeCountFxn = (genericEventRecords, kindTypeIF) ->
     kindListBiFunction.apply(genericEventRecords, kindTypeIF.getKind())
        .stream()
        .map(GenericEventRecord::getTags)
        .flatMap(Collection::stream)
        .filter(ExternalIdentityTag.class::isInstance)
        .toList().size();

  public List<GenericEventRecord> apply;

  Function<Kind, Integer> kindCountFxnLocal = kind -> kindCountFxn.apply(apply, kind);

  public BaseIntegrationTestCountDbResultsDirtiesContextFixtures(@NonNull Identity superconductorInstanceIdentity) {
    super(superconductorInstanceIdentity);
    since = Date.from(Instant.now().minusSeconds(10)).getTime();
  }

  @AfterEach
  public void validateDbEventCounts() {
    assertEquals(getExpectedBadgeDefinitionEventCount(), kindCountFxnLocal.apply(Kind.BADGE_DEFINITION_EVENT));
    assertEquals(getExpectedCurationBadgeDefinitionEventCount(), kindCountFxnLocal.apply(Kind.CURATION_SETS_BADGE_DEFINITION_EVENT)); // was 0

    assertEquals(getExpectedBadgeAwardEventCount(), kindCountFxnLocal.apply(Kind.BADGE_AWARD_EVENT));
    assertEquals(getExpectedCurationBadgeAwardEventCount(), kindTypeCountFxn.apply(apply, SuperconductorKindType.BADGE_AWARD_REPUTATION_KIND_TYPE));
    
    assertEquals(getExpectedCurationFormulaEventCount(), kindCountFxnLocal.apply(Kind.CURATION_SETS_FORMULA_EVENT)); // was 0
    assertEquals(getExpectedFormulaEventCount(), kindCountFxnLocal.apply(Kind.ARBITRARY_CUSTOM_APP_DATA)); // was 0
    
    assertEquals(getExpectedFollowSetsEventCount(), kindCountFxnLocal.apply(Kind.FOLLOW_SETS));
    assertEquals(getExpectedBadgeSetsCount(), kindCountFxnLocal.apply(Kind.BADGE_SETS_EVENT)); // TODO: currently not deleting BADGE_SETS_EVENTs, otherwise should be "2"

    assertEquals(getExpectedBadgeDefinitionReputationEventCount(), kindTypeCountFxn.apply(apply, SuperconductorKindType.BADGE_DEFINITION_REPUTATION_KIND_TYPE));
    assertEquals(getExpectedBadgeAwardReputationEventCount(), kindCountFxnLocal.apply(Kind.CURATION_SETS_BADGE_AWARD_EVENT));
  }
}
