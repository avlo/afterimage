package com.prosilion.afterimage.config;

import com.prosilion.afterimage.config.web.ReqApiAuthUi;
import com.prosilion.afterimage.config.web.ReqApiNoAuthUi;
import com.prosilion.afterimage.controller.AfterimageEventApiNoAuthUi;
import com.prosilion.afterimage.enums.AfterimageKindType;
import com.prosilion.afterimage.service.MutedRelaysService;
import com.prosilion.afterimage.service.RecipientUpdateLock;
import com.prosilion.afterimage.service.event.plugin.AfterimageRelaySetsEventKindPlugin;
import com.prosilion.afterimage.service.event.plugin.SuperconductorSearchRelaysListEventKindPlugin;
import com.prosilion.afterimage.service.event.plugin.sc.BadgeAwardReputationEventKindTypePlugin;
import com.prosilion.afterimage.service.event.plugin.sc.BadgeSetsEventKindPlugin;
import com.prosilion.afterimage.service.event.plugin.sc.FollowSetsEventKindPlugin;
import com.prosilion.afterimage.service.event.plugin.sc.UniversalVoteEventKindPlugin;
import com.prosilion.afterimage.service.request.AfterimageReqService;
import com.prosilion.afterimage.service.request.ReqKindServiceIF;
import com.prosilion.afterimage.service.request.ReqKindTypeServiceIF;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.user.Identity;
import com.prosilion.superconductor.autoconfigure.base.EventKindsAuth;
import com.prosilion.superconductor.autoconfigure.base.EventKindsAuthCondition;
import com.prosilion.superconductor.autoconfigure.base.EventKindsNoAuthCondition;
import com.prosilion.superconductor.autoconfigure.base.service.event.CacheFormulaEventService;
import com.prosilion.superconductor.autoconfigure.base.service.event.award.CacheBadgeAwardCanonicalEventService;
import com.prosilion.superconductor.autoconfigure.base.service.event.definition.CacheBadgeDefinitionGenericEventService;
import com.prosilion.superconductor.autoconfigure.base.service.event.tag.CacheReferenceAddressTagService;
import com.prosilion.superconductor.autoconfigure.base.service.event.tag.CacheReferenceEventTagService;
import com.prosilion.superconductor.autoconfigure.curation.calculator.ReputationCalculator;
import com.prosilion.superconductor.autoconfigure.curation.plugin.kind.CuratedBadgeAwardCanonicalEventKindPlugin;
import com.prosilion.superconductor.autoconfigure.curation.plugin.kind.CuratedBadgeDefinitionGenericEventKindPlugin;
import com.prosilion.superconductor.autoconfigure.curation.plugin.kind.CuratedFormulaEventKindPlugin;
import com.prosilion.superconductor.autoconfigure.curation.plugin.kind.CurationBadgeDefinitionGenericEventKindPlugin;
import com.prosilion.superconductor.autoconfigure.curation.plugin.kind.CurationFormulaEventKindPlugin;
import com.prosilion.superconductor.autoconfigure.curation.plugin.kind.type.BadgeDefinitionReputationEventKindTypePlugin;
import com.prosilion.superconductor.autoconfigure.curation.service.CacheBadgeDefinitionReputationEventServiceIF;
import com.prosilion.superconductor.autoconfigure.curation.service.CacheBadgeSetsEventServiceIF;
import com.prosilion.superconductor.autoconfigure.curation.service.CacheCuratedBadgeDefinitionGenericEventServiceIF;
import com.prosilion.superconductor.autoconfigure.curation.service.CacheCuratedFormulaEventServiceIF;
import com.prosilion.superconductor.autoconfigure.curation.service.ReputationCalculationServiceIF;
import com.prosilion.superconductor.autoconfigure.curation.service.event.award.CacheCuratedBadgeAwardCanonicalEventService;
import com.prosilion.superconductor.autoconfigure.curation.service.event.definition.CacheCuratedBadgeDefinitionGenericEventService;
import com.prosilion.superconductor.autoconfigure.curation.service.event.formula.CacheCuratedFormulaEventService;
import com.prosilion.superconductor.autoconfigure.curation.service.event.sets.CacheBadgeSetsEventService;
import com.prosilion.superconductor.autoconfigure.curation.service.event.sets.CacheFollowSetsEventService;
import com.prosilion.superconductor.base.cache.CacheServiceIF;
import com.prosilion.superconductor.base.controller.ReqApiUiIF;
import com.prosilion.superconductor.base.service.event.CacheBadgeDefinitionGenericEventServiceIF;
import com.prosilion.superconductor.base.service.event.CacheFormulaEventServiceIF;
import com.prosilion.superconductor.base.service.event.DeleteEventServiceIF;
import com.prosilion.superconductor.base.service.event.auth.EventKindsAuthIF;
import com.prosilion.superconductor.base.service.event.auth.ReqAuthCondition;
import com.prosilion.superconductor.base.service.event.auth.ReqNoAuthCondition;
import com.prosilion.superconductor.base.service.event.plugin.EventPlugin;
import com.prosilion.superconductor.base.service.event.plugin.kind.BadgeDefinitionGenericEventKindPlugin;
import com.prosilion.superconductor.base.service.event.plugin.kind.FormulaEventKindPlugin;
import com.prosilion.superconductor.base.service.event.plugin.kind.type.EventKindTypePlugin;
import com.prosilion.superconductor.base.service.event.plugin.kind.type.KindTypeIF;
import com.prosilion.superconductor.base.service.request.ReqServiceIF;
import com.prosilion.superconductor.base.service.request.subscriber.NotifierService;
import com.prosilion.superconductor.lib.redis.service.RedisCacheService;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Primary;
import java.util.List;
import static com.prosilion.afterimage.enums.AfterimageKindType.BADGE_AWARD_REPUTATION_KIND_TYPE;
import static com.prosilion.afterimage.enums.AfterimageKindType.BADGE_DEFINITION_REPUTATION_KIND_TYPE;

@Slf4j
public abstract class AfterimageBaseConfig {
  @Bean
  Identity afterimageInstanceIdentity(@Value("${afterimage.key.private}") String privateKey) {
    return Identity.create(privateKey);
  }

  @Bean
  @Primary
  AfterimageReqService afterimageReqService(
     ReqServiceIF reqService,
     ReqKindServiceIF reqKindService,
     ReqKindTypeServiceIF reqKindTypeService) {
    return new AfterimageReqService(reqService, reqKindService, reqKindTypeService);
  }

  @Bean
  List<KindTypeIF> kindTypes() {
    List<KindTypeIF> values = List.of(AfterimageKindType.values());
    log.info("Loading custom AfterImage kind types\n{}", values);
    return values;
  }

  @Bean
  ReputationCalculator reputationCalculator(
     @NonNull String afterimageRelayUrl,
     @NonNull Identity afterimageInstanceIdentity) {
    ReputationCalculator reputationCalculator = new ReputationCalculator(
       afterimageInstanceIdentity,
       afterimageRelayUrl);
    return reputationCalculator;
  }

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

  @Bean("curatedBadgeAwardCanonicalEventKindPlugin")
  CuratedBadgeAwardCanonicalEventKindPlugin curatedBadgeAwardCanonicalEventKindPlugin(
     @NonNull CacheCuratedBadgeDefinitionGenericEventServiceIF cacheCuratedBadgeDefinitionGenericEventServiceIF,
     @NonNull NotifierService notifierService,
     @NonNull EventPlugin eventPlugin,
     CacheServiceIF cacheServiceIF) {
    CuratedBadgeAwardCanonicalEventKindPlugin curatedBadgeAwardCanonicalEventKindPlugin = new CuratedBadgeAwardCanonicalEventKindPlugin(
       cacheCuratedBadgeDefinitionGenericEventServiceIF,
       notifierService,
       eventPlugin,
       cacheServiceIF);
    return curatedBadgeAwardCanonicalEventKindPlugin;
  }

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
    BadgeAwardReputationEventKindTypePlugin badgeAwardReputationEventKindTypePlugin = new BadgeAwardReputationEventKindTypePlugin(
       afterimageRelayUrl,
       afterimageInstanceIdentity,
       notifierService,
       new EventKindTypePlugin(
          BADGE_AWARD_REPUTATION_KIND_TYPE,
          eventPlugin),
       reputationCalculationServiceIF,
       cacheFollowSetsEventService,
       deleteEventServiceIF);
    return badgeAwardReputationEventKindTypePlugin;
  }

  @Bean("badgeDefinitionReputationEventKindTypePlugin")
  BadgeDefinitionReputationEventKindTypePlugin badgeDefinitionReputationEventKindTypePlugin(
     @NonNull String afterimageRelayUrl,
     @NonNull CacheCuratedFormulaEventServiceIF cacheCuratedFormulaEventServiceIF,
     @NonNull EventPlugin eventPlugin,
     CacheServiceIF cacheServiceIF) {
    BadgeDefinitionReputationEventKindTypePlugin badgeDefinitionReputationEventKindTypePlugin = new BadgeDefinitionReputationEventKindTypePlugin(
       afterimageRelayUrl,
       cacheCuratedFormulaEventServiceIF,
       new EventKindTypePlugin(
          BADGE_DEFINITION_REPUTATION_KIND_TYPE,
          eventPlugin),
       cacheServiceIF);
    return badgeDefinitionReputationEventKindTypePlugin;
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

  @Bean
  RecipientUpdateLock recipientUpdateLock() {
    return new RecipientUpdateLock();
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

  @Bean
  CacheCuratedBadgeDefinitionGenericEventService cacheCuratedBadgeDefinitionGenericEventService(
     @NonNull Identity afterimageInstanceIdentity,
     @NonNull String afterimageRelayUrl,
     @NonNull CacheServiceIF cacheServiceIF,
     @NonNull CacheBadgeDefinitionGenericEventServiceIF cacheBadgeDefinitionGenericEventServiceIF) {
    CacheCuratedBadgeDefinitionGenericEventService cacheCuratedBadgeDefinitionGenericEventService = new CacheCuratedBadgeDefinitionGenericEventService(
       afterimageInstanceIdentity,
       afterimageRelayUrl,
       cacheServiceIF,
       cacheBadgeDefinitionGenericEventServiceIF);
    return cacheCuratedBadgeDefinitionGenericEventService;
  }

  @Bean
  CacheCuratedFormulaEventService cacheCuratedFormulaEventService(
     @NonNull Identity afterimageInstanceIdentity,
     @NonNull String afterimageRelayUrl,
     @NonNull CacheServiceIF cacheServiceIF,
     @NonNull CacheFormulaEventServiceIF cacheFormulaEventServiceIF,
     @NonNull CacheReferenceAddressTagService cacheReferenceAddressTagService) {
    CacheCuratedFormulaEventService cacheCuratedFormulaEventService1 = new CacheCuratedFormulaEventService(
       afterimageInstanceIdentity,
       afterimageRelayUrl,
       cacheServiceIF,
       cacheFormulaEventServiceIF,
       cacheReferenceAddressTagService);
    CacheCuratedFormulaEventService cacheCuratedFormulaEventService = cacheCuratedFormulaEventService1;
    return cacheCuratedFormulaEventService;
  }

  @Bean
  CacheCuratedBadgeAwardCanonicalEventService cacheCuratedBadgeAwardCanonicalEventService(
     @NonNull Identity afterimageInstanceIdentity,
     @NonNull String afterimageRelayUrl,
     @NonNull CacheServiceIF cacheServiceIF,
     @NonNull CacheBadgeAwardCanonicalEventService cacheBadgeAwardCanonicalEventService,
     @NonNull CacheCuratedBadgeDefinitionGenericEventService cacheCuratedBadgeDefinitionGenericEventService,
     @NonNull CacheReferenceEventTagService cacheReferenceEventTagService) {
    CacheCuratedBadgeAwardCanonicalEventService cacheCuratedBadgeAwardCanonicalEventService = new CacheCuratedBadgeAwardCanonicalEventService(
       afterimageInstanceIdentity,
       afterimageRelayUrl,
       cacheServiceIF,
       cacheBadgeAwardCanonicalEventService,
       cacheCuratedBadgeDefinitionGenericEventService,
       cacheReferenceEventTagService);
    return cacheCuratedBadgeAwardCanonicalEventService;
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
  MutedRelaysService mutedRelaysService(
     @NonNull String afterimageRelayUrl,
     @NonNull Identity afterimageInstanceIdentity,
     @NonNull CacheServiceIF cacheServiceIF,
     @NonNull DeleteEventServiceIF deleteEventServiceIF) {
    return new MutedRelaysService(
       afterimageRelayUrl,
       afterimageInstanceIdentity,
       cacheServiceIF,
       deleteEventServiceIF);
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

  @Bean
  @Conditional(EventKindsAuthCondition.class)
  EventKindsAuthIF EventKindsAuth(@Value("#{'${superconductor.auth.event.kinds}'.split(',')}") List<String> authEventKinds) {
    return new EventKindsAuth(authEventKinds.stream().map(Kind::valueOf).toList());
  }

//  @Bean
//  @Conditional(EventKindsAuthCondition.class)
//  EventApiUiIF eventApiAuthUiIF() {
//    return new EventApiAuthUi();
//  }
//
//  @Bean
//  @Conditional(EventKindsNoAuthCondition.class)
//  EventApiUiIF eventApiNoAuthUiIF() {
//    return new EventApiNoAuthUi();
//  }

  @Bean
  @Conditional(EventKindsNoAuthCondition.class)
  AfterimageEventApiNoAuthUi afterimageEventApiNoAuthUiIF() {
    return new AfterimageEventApiNoAuthUi();
  }

  @Bean
  @Conditional(ReqAuthCondition.class)
  ReqApiUiIF reqApiAuthUiIF() {
    return new ReqApiAuthUi();
  }

  @Bean
  @Conditional(ReqNoAuthCondition.class)
  ReqApiNoAuthUi reqApiNoAuthUiIF() {
    return new ReqApiNoAuthUi();
  }
}
