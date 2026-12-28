package com.prosilion.afterimage.base;

public interface ExpectedZeroCountDefaultsIF {
  default Integer getExpectedBadgeAwardEventCount() { return 0; };
  default Integer getExpectedCurationBadgeAwardEventCount() { return 0; };
  
  default Integer getExpectedBadgeDefinitionEventCount() { return 0; };
  default Integer getExpectedCurationBadgeDefinitionEventCount() { return 0; };

  default Integer getExpectedFormulaEventCount() { return 0; };
  default Integer getExpectedCurationFormulaEventCount() { return 0; };
  
  default Integer getExpectedBadgeSetsCount() { return 0; };
  default Integer getExpectedFollowSetsEventCount() { return 0; };

  default Integer getExpectedBadgeDefinitionReputationEventCount() { return 0; };
  default Integer getExpectedBadgeAwardReputationEventCount() { return 0; };
}
