package com.prosilion.afterimage.config;

import com.prosilion.afterimage.plugin.AfterimageRelaySetsEventKindPlugin;
import com.prosilion.afterimage.plugin.SuperconductorSearchRelaysListEventKindPlugin;
import com.prosilion.afterimage.plugin.kind.type.BadgeAwardReputationEventKindTypePlugin;
import com.prosilion.afterimage.plugin.kind.type.BadgeDefinitionReputationEventKindTypePlugin;
import com.prosilion.afterimage.plugin.sc.BadgeSetsEventKindPlugin;
import com.prosilion.afterimage.plugin.sc.FollowSetsEventKindPlugin;
import com.prosilion.afterimage.plugin.sc.UniversalVoteEventKindPlugin;
import com.prosilion.afterimage.service.CacheBadgeDefinitionReputationEventServiceIF;
import com.prosilion.afterimage.service.CacheBadgeSetsEventServiceIF;
import com.prosilion.afterimage.service.MutedRelaysService;
import com.prosilion.afterimage.service.RecipientUpdateLock;
import com.prosilion.afterimage.service.ReputationCalculationServiceIF;
import com.prosilion.afterimage.service.event.CacheBadgeSetsEventService;
import com.prosilion.afterimage.service.event.CacheFollowSetsEventService;
import com.prosilion.nostr.user.Identity;
import com.prosilion.superconductor.autoconfigure.base.service.event.CacheFormulaEventService;
import com.prosilion.superconductor.autoconfigure.base.service.event.definition.CacheBadgeDefinitionGenericEventService;
import com.prosilion.superconductor.autoconfigure.curation.plugin.kind.CuratedBadgeAwardCanonicalEventKindPlugin;
import com.prosilion.superconductor.autoconfigure.curation.plugin.kind.CuratedBadgeDefinitionGenericEventKindPlugin;
import com.prosilion.superconductor.autoconfigure.curation.plugin.kind.CuratedFormulaEventKindPlugin;
import com.prosilion.superconductor.autoconfigure.curation.plugin.kind.CurationBadgeDefinitionGenericEventKindPlugin;
import com.prosilion.superconductor.autoconfigure.curation.plugin.kind.CurationFormulaEventKindPlugin;
import com.prosilion.superconductor.autoconfigure.curation.service.CacheCuratedFormulaEventServiceIF;
import com.prosilion.superconductor.autoconfigure.curation.service.event.definition.CacheCuratedBadgeDefinitionGenericEventService;
import com.prosilion.superconductor.autoconfigure.curation.service.event.formula.CacheCuratedFormulaEventService;
import com.prosilion.superconductor.base.cache.CacheServiceIF;
import com.prosilion.superconductor.base.service.event.DeleteEventServiceIF;
import com.prosilion.superconductor.base.service.event.plugin.EventPlugin;
import com.prosilion.superconductor.base.service.event.plugin.kind.BadgeDefinitionGenericEventKindPlugin;
import com.prosilion.superconductor.base.service.event.plugin.kind.FormulaEventKindPlugin;
import com.prosilion.superconductor.base.service.event.plugin.kind.type.EventKindTypePlugin;
import com.prosilion.superconductor.base.service.request.subscriber.NotifierService;
import com.prosilion.superconductor.lib.redis.service.RedisCacheService;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import static com.prosilion.afterimage.enums.AfterimageKindType.BADGE_AWARD_REPUTATION_KIND_TYPE;
import static com.prosilion.afterimage.enums.AfterimageKindType.BADGE_DEFINITION_REPUTATION_KIND_TYPE;

@Slf4j
public class AfterimagePluginConfig extends AfterimageBaseConfig {

  @Bean("curatedBadgeDefinitionGenericEventKindPlugin")
  CuratedBadgeDefinitionGenericEventKindPlugin curatedBadgeDefinitionGenericEventKindPlugin(
     @NonNull CacheCuratedBadgeDefinitionGenericEventService cacheCuratedBadgeDefinitionGenericEventService,
     @NonNull EventPlugin eventPlugin) {
    CuratedBadgeDefinitionGenericEventKindPlugin curatedBadgeDefinitionGenericEventKindPlugin = new CuratedBadgeDefinitionGenericEventKindPlugin(
       cacheCuratedBadgeDefinitionGenericEventService,
       eventPlugin);
    return curatedBadgeDefinitionGenericEventKindPlugin;
  }

  @Bean("badgeDefinitionGenericEventKindPlugin")
  CurationBadgeDefinitionGenericEventKindPlugin curationBadgeDefinitionGenericEventKindPlugin(
     @NonNull Identity afterimageInstanceIdentity,
     @NonNull String afterimageRelayUrl,
     @NonNull @Qualifier("curatedBadgeDefinitionGenericEventKindPlugin") CuratedBadgeDefinitionGenericEventKindPlugin curatedBadgeDefinitionGenericEventKindPlugin,
     @NonNull CacheBadgeDefinitionGenericEventService cacheBadgeDefinitionGenericEventService,
     @NonNull CacheCuratedBadgeDefinitionGenericEventService cacheCuratedBadgeDefinitionGenericEventService,
     @NonNull EventPlugin eventPlugin) {
    CurationBadgeDefinitionGenericEventKindPlugin curationBadgeDefinitionGenericEventKindPlugin = new CurationBadgeDefinitionGenericEventKindPlugin(
       afterimageInstanceIdentity,
       afterimageRelayUrl,
       new BadgeDefinitionGenericEventKindPlugin(cacheBadgeDefinitionGenericEventService, eventPlugin),
       cacheCuratedBadgeDefinitionGenericEventService,
       curatedBadgeDefinitionGenericEventKindPlugin,
       true);
    return curationBadgeDefinitionGenericEventKindPlugin;
  }

  @Bean("curatedFormulaEventKindPlugin")
  CuratedFormulaEventKindPlugin curatedFormulaEventKindPlugin(
     @NonNull EventPlugin eventPlugin,
     @NonNull CacheCuratedFormulaEventService cacheCuratedFormulaEventService) {
    log.debug("EventCurationActiveConfig loading CuratedFormulaEventKindPlugin");
    CuratedFormulaEventKindPlugin curatedFormulaEventKindPlugin = new CuratedFormulaEventKindPlugin(
       eventPlugin,
       cacheCuratedFormulaEventService);
    return curatedFormulaEventKindPlugin;
  }

//  @Bean("curatedBadgeAwardCanonicalEventKindPlugin")
//  CuratedBadgeAwardCanonicalEventKindPlugin curatedBadgeAwardCanonicalEventKindPlugin(
//     @NonNull CacheCuratedBadgeDefinitionGenericEventServiceIF cacheCuratedBadgeDefinitionGenericEventServiceIF,
//     @NonNull NotifierService notifierService,
//     @NonNull EventPlugin eventPlugin,
//     CacheServiceIF cacheServiceIF) {
//    CuratedBadgeAwardCanonicalEventKindPlugin curatedBadgeAwardCanonicalEventKindPlugin = new CuratedBadgeAwardCanonicalEventKindPlugin(
//       cacheCuratedBadgeDefinitionGenericEventServiceIF,
//       notifierService,
//       eventPlugin,
//       cacheServiceIF);
//    return curatedBadgeAwardCanonicalEventKindPlugin;
//  }

  @Bean("formulaEventKindPlugin")
  CurationFormulaEventKindPlugin curationFormulaEventKindPlugin(
     @NonNull Identity afterimageInstanceIdentity,
     @NonNull String afterimageRelayUrl,
     @NonNull CacheFormulaEventService cacheFormulaEventService,
     @NonNull @Qualifier("curatedFormulaEventKindPlugin") CuratedFormulaEventKindPlugin curatedFormulaEventKindPlugin,
     @NonNull EventPlugin eventPlugin) {
    log.debug("EventCurationActiveConfig loading FormulaEventKindPlugin");
    CurationFormulaEventKindPlugin curationFormulaEventKindPlugin = new CurationFormulaEventKindPlugin(
       afterimageInstanceIdentity,
       afterimageRelayUrl,
       new FormulaEventKindPlugin(
          cacheFormulaEventService,
          eventPlugin),
       curatedFormulaEventKindPlugin,
       true);
    return curationFormulaEventKindPlugin;
  }

  @Bean("badgeAwardReputationEventKindTypePlugin")
  BadgeAwardReputationEventKindTypePlugin badgeAwardReputationEventKindTypePlugin(
     @NonNull Identity afterimageInstanceIdentity,
     @NonNull String afterimageRelayUrl,
     @NonNull EventPlugin eventPlugin,
     @NonNull NotifierService notifierService,
     @NonNull ReputationCalculationServiceIF reputationCalculationServiceIF,
     @NonNull CacheFollowSetsEventService cacheFollowSetsEventService,
     @NonNull DeleteEventServiceIF deleteEventServiceIF) {
    return new BadgeAwardReputationEventKindTypePlugin(
       afterimageRelayUrl,
       afterimageInstanceIdentity,
       notifierService,
       new EventKindTypePlugin(
          BADGE_AWARD_REPUTATION_KIND_TYPE,
          eventPlugin),
       reputationCalculationServiceIF,
       cacheFollowSetsEventService,
       deleteEventServiceIF);
  }

  @Bean("badgeDefinitionReputationEventKindTypePlugin")
  BadgeDefinitionReputationEventKindTypePlugin badgeDefinitionReputationEventKindTypePlugin(
     @NonNull String afterimageRelayUrl,
     @NonNull CacheCuratedFormulaEventServiceIF cacheCuratedFormulaEventServiceIF,
     @NonNull EventPlugin eventPlugin,
     CacheServiceIF cacheServiceIF) {
    return new BadgeDefinitionReputationEventKindTypePlugin(
       afterimageRelayUrl,
       cacheCuratedFormulaEventServiceIF,
       new EventKindTypePlugin(
          BADGE_DEFINITION_REPUTATION_KIND_TYPE,
          eventPlugin),
       cacheServiceIF);
  }

  @Bean("badgeSetsEventKindPlugin")
  BadgeSetsEventKindPlugin badgeSetsEventKindPlugin(
     @NonNull Identity afterimageInstanceIdentity,
     @NonNull String afterimageRelayUrl,
     @NonNull CacheBadgeSetsEventService cacheBadgeSetsEventService,
     @NonNull DeleteEventServiceIF deleteEventServiceIF,
     @NonNull EventPlugin eventPlugin) {
    return new BadgeSetsEventKindPlugin(
       afterimageInstanceIdentity,
       afterimageRelayUrl,
       cacheBadgeSetsEventService,
       deleteEventServiceIF,
       eventPlugin);
  }

  @Bean("followSetsEventKindPlugin")
  FollowSetsEventKindPlugin followSetsEventKindPlugin(
     @NonNull Identity afterimageInstanceIdentity,
     @NonNull String afterimageRelayUrl,
     @NonNull EventPlugin eventPlugin,
     @NonNull NotifierService notifierService,
     @NonNull CacheFollowSetsEventService cacheFollowSetsEventService,
     @NonNull CacheBadgeSetsEventServiceIF cacheBadgeSetsEventServiceIF,
     @NonNull CacheBadgeDefinitionReputationEventServiceIF cacheBadgeDefinitionReputationEventServiceIF,
     @NonNull BadgeSetsEventKindPlugin badgeSetsEventKindPlugin,
     @NonNull BadgeAwardReputationEventKindTypePlugin badgeAwardReputationEventKindTypePlugin,
     @NonNull CacheServiceIF cacheServiceIF,
     @NonNull RecipientUpdateLock recipientUpdateLock) {
    return new FollowSetsEventKindPlugin(
       afterimageInstanceIdentity,
       afterimageRelayUrl,
       notifierService,
       eventPlugin,
       cacheFollowSetsEventService,
       cacheBadgeSetsEventServiceIF,
       cacheBadgeDefinitionReputationEventServiceIF,
       badgeSetsEventKindPlugin,
       badgeAwardReputationEventKindTypePlugin,
       cacheServiceIF,
       recipientUpdateLock);
  }

  @Bean("badgeAwardCanonicalEventKindPlugin")
  UniversalVoteEventKindPlugin badgeAwardCanonicalEventKindPlugin(
     @NonNull String afterimageRelayUrl,
     @NonNull CacheCuratedBadgeDefinitionGenericEventService cacheCuratedBadgeDefinitionGenericEventService,
     @NonNull @Qualifier("followSetsEventKindPlugin") FollowSetsEventKindPlugin followSetsEventKindPlugin,
     @NonNull CuratedBadgeAwardCanonicalEventKindPlugin curatedBadgeAwardCanonicalEventKindPlugin,
     @NonNull Identity afterimageInstanceIdentity,
     @NonNull CacheServiceIF cacheServiceIF,
     @NonNull RecipientUpdateLock recipientUpdateLock) {
    return new UniversalVoteEventKindPlugin(
       afterimageRelayUrl,
       cacheCuratedBadgeDefinitionGenericEventService,
       followSetsEventKindPlugin,
       curatedBadgeAwardCanonicalEventKindPlugin,
       afterimageInstanceIdentity,
       cacheServiceIF,
       recipientUpdateLock);
  }

  @Bean
  SuperconductorSearchRelaysListEventKindPlugin superconductorSearchRelaysListEventKindPlugin(
     @NonNull Identity afterimageInstanceIdentity,
     @NonNull RedisCacheService redisCacheService,
     @NonNull EventPlugin eventPlugin,
     @NonNull UniversalVoteEventKindPlugin universalVoteEventKindPlugin,
     @NonNull MutedRelaysService mutedRelaysService) {
    return new SuperconductorSearchRelaysListEventKindPlugin(
       afterimageInstanceIdentity,
       redisCacheService,
       eventPlugin,
       universalVoteEventKindPlugin,
       mutedRelaysService);
  }

  @Bean
  AfterimageRelaySetsEventKindPlugin afterimageRelaySetsEventKindPlugin(
     @NonNull Identity afterimageInstanceIdentity,
     @NonNull RedisCacheService redisCacheService,
     @NonNull EventPlugin eventPlugin,
     @NonNull FollowSetsEventKindPlugin followSetsEventKindPlugin,
     @NonNull MutedRelaysService mutedRelaysService) {
    return new AfterimageRelaySetsEventKindPlugin(
       afterimageInstanceIdentity,
       redisCacheService,
       eventPlugin,
       followSetsEventKindPlugin,
       mutedRelaysService);
  }
}
