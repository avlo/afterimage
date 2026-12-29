package com.prosilion.afterimage.service;

import com.prosilion.nostr.event.internal.Relay;
import com.prosilion.nostr.tag.IdentifierTag;
import com.prosilion.nostr.user.Identity;
import lombok.NonNull;
import java.time.Duration;
import java.util.concurrent.TimeUnit;

public abstract class BaseTestFixtures {
  public static boolean WAIT_PAUSE_DEBUG_MODE = false;

  private static final Duration DURATION_MINUTES_60 = Duration.ofMinutes(60);
  private static final Duration DURATION_MINUTES_30 = Duration.ofMinutes(30);
  public static final Duration DURATION_MINUTES_15 = Duration.ofMinutes(15);
  public static final Duration DURATION_SECONDS_10 = Duration.ofSeconds(10);
  public static final Duration DURATION_SECONDS_5 = Duration.ofSeconds(5);
  private static final Duration DURATION_SECONDS_3 = Duration.ofSeconds(3);
  private static final Duration DURATION_SECONDS_2 = Duration.ofSeconds(2);

  public static final Duration DURATION_MINUTES_DEBUG = DURATION_MINUTES_30;
  public static final Duration DURATION_SECONDS_NORMAL = DURATION_SECONDS_3;

  public static final Relay relay = new Relay("ws://localhost:5555");

  public static final String TEST_UNIT_REPUTATION_UUID = "BADGE_DEFN_UNIT_REP";
  public static final String AWARD_UNIT_UPVOTE_UUID = "BDG_DEF_UNIT_UP";
  public static final String AWARD_UNIT_DOWNVOTE_UUID = "BDG_DEF_UNIT_DOWN";
  public static final String FORMULA_PLUS_ONE_UUID = "FORMULA_PLUS_ONE";
  public static final String FORMULA_MINUS_ONE_UUID = "FORMULA_MINUS_ONE";
  public static final String FORMULA_PLUS_TEN_UUID = "FORMULA_PLUS_TEN";
  public static final String PLUS_ONE_FORMULA = "+1";
  public static final String MINUS_ONE_FORMULA = "-1";
  public static final String PLUS_TEN_FORMULA = "+10";
  public static final IdentifierTag reputationIdentifierTag = new IdentifierTag(TEST_UNIT_REPUTATION_UUID);
  public static final IdentifierTag upvoteIdentifierTag = new IdentifierTag(AWARD_UNIT_UPVOTE_UUID);
  public static final IdentifierTag downvoteIdentifierTag = new IdentifierTag(AWARD_UNIT_DOWNVOTE_UUID);
  public static final IdentifierTag formulaPlusOneIdentifierTag = new IdentifierTag(FORMULA_PLUS_ONE_UUID);
  public static final IdentifierTag formulaMinusOneIdentifierTag = new IdentifierTag(FORMULA_MINUS_ONE_UUID);
  public static final IdentifierTag formulaPlusTenIdentifierTag = new IdentifierTag(FORMULA_PLUS_TEN_UUID);
  public static final Identity submitter =
//     Identity.generateRandomIdentity();
     Identity.create("aaa4585483196998204846989544737603523651520600328805626488477202");
  public static final Identity upvoteAndOrDownvoteDefnCreator =
//     Identity.generateRandomIdentity();
     Identity.create("bbb4585483196998204846989544737603523651520600328805626488477202");
  public static final Identity recipient =
//     Identity.generateRandomIdentity();
     Identity.create("ccc4585483196998204846989544737603523651520600328805626488477202");
  public static final Identity formulaCreator =
//     Identity.generateRandomIdentity();
     Identity.create("ddd4585483196998204846989544737603523651520600328805626488477202");
  public static final Identity repDefnCreator =
//     Identity.generateRandomIdentity();
     Identity.create("eee4585483196998204846989544737603523651520600328805626488477202");
  public static final Identity aImgIdentity =
     Identity.create("2684585483196998204846989544737603523651520600328805626488477202");

// *********************
// variants of above


  public static final String TEST_UNIT_REPUTATION_TEN_UUID = "BADGE_DEFN_TEN_REP";
  public static final String AWARD_UNIT_UPVOTE_DIFFERENT = "BDG_DIFFERENT_DEF_UNIT_UP";
  public static final String BADGE_DEFN_TEN_REP = "BADGE_DEFN_TEN_REP";

  public static final IdentifierTag upvoteIdentifierTagDifferent = new IdentifierTag(AWARD_UNIT_UPVOTE_DIFFERENT);
  public static final IdentifierTag reputationTenIdentifierTag = new IdentifierTag(TEST_UNIT_REPUTATION_TEN_UUID);

  public static final Identity submitterDifferent =
//     Identity.generateRandomIdentity();
     Identity.create("aaa4585483196998204846989544737603523651520600328805626488477202");
  public static final Identity upvoteDefnCreatorDifferent =
//     Identity.generateRandomIdentity();
     Identity.create("bbb4585483196998204846989544737603523651520600328805626488477203");
  public static final Identity recipientDifferent =
//     Identity.generateRandomIdentity();
     Identity.create("ccc4585483196998204846989544737603523651520600328805626488477203");
  public static final Identity formulaCreatorDifferent =
//     Identity.generateRandomIdentity();
     Identity.create("ddd4585483196998204846989544737603523651520600328805626488477203");
  public static final Identity repDefnCreatorDifferent =
//     Identity.generateRandomIdentity();
     Identity.create("eee4585483196998204846989544737603523651520600328805626488477203");
  public static final Identity afterimageInstanceIdentity =
     Identity.create("2684585483196998204846989544737603523651520600328805626488477202");

  public BaseTestFixtures(@NonNull Identity superconductorInstanceIdentity) {
//    this.superconductorInstanceIdentity = Identity.create("fa11661b5f43c8f18f11861b4d553c47337dac9e351083b27320e311b7b324ac");
  }

  public void waitPause(boolean onOff) throws InterruptedException {
    WAIT_PAUSE_DEBUG_MODE = onOff;
    waitPause();
  }

  public void waitPause() throws InterruptedException {
    boolean manualVal = WAIT_PAUSE_DEBUG_MODE;
    while (manualVal) {
      TimeUnit.MILLISECONDS.sleep(2000);
    }

    if (!WAIT_PAUSE_DEBUG_MODE) {
      System.out.printf("waitPause() [%s]...\n", DURATION_SECONDS_NORMAL);
      TimeUnit.MILLISECONDS.sleep(DURATION_SECONDS_NORMAL.toMillis());
    }
  }
}
