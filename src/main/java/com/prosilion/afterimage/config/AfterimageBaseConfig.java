package com.prosilion.afterimage.config;

import com.prosilion.afterimage.calculator.ReputationCalculator;
import com.prosilion.afterimage.calculator.ReputationCalculatorIF;
import com.prosilion.afterimage.config.web.ReqApiAuthUi;
import com.prosilion.afterimage.config.web.ReqApiNoAuthUi;
import com.prosilion.afterimage.controller.AfterimageEventApiNoAuthUi;
import com.prosilion.afterimage.enums.AfterimageKindType;
import com.prosilion.afterimage.service.CacheBadgeSetsEventServiceIF;
import com.prosilion.afterimage.service.MutedRelaysService;
import com.prosilion.afterimage.service.RecipientUpdateLock;
import com.prosilion.afterimage.service.ReputationCalculationServiceIF;
import com.prosilion.afterimage.service.event.CacheBadgeAwardReputationEventService;
import com.prosilion.afterimage.service.event.CacheBadgeDefinitionReputationEventService;
import com.prosilion.afterimage.service.event.CacheBadgeSetsEventService;
import com.prosilion.afterimage.service.event.CacheFollowSetsEventService;
import com.prosilion.afterimage.service.reputation.ReputationCalculationLocalService;
import com.prosilion.afterimage.service.request.AfterimageReqService;
import com.prosilion.afterimage.service.request.ReqKindServiceIF;
import com.prosilion.afterimage.service.request.ReqKindTypeServiceIF;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.BaseEvent;
import com.prosilion.nostr.event.EventIF;
import com.prosilion.nostr.user.Identity;
import com.prosilion.superconductor.autoconfigure.base.EventKindsAuth;
import com.prosilion.superconductor.autoconfigure.base.EventKindsAuthCondition;
import com.prosilion.superconductor.autoconfigure.base.EventKindsNoAuthCondition;
import com.prosilion.superconductor.autoconfigure.base.condition.EventCurationActiveCondition;
import com.prosilion.superconductor.autoconfigure.base.service.event.award.CacheBadgeAwardCanonicalEventService;
import com.prosilion.superconductor.autoconfigure.base.service.event.tag.CacheKindAddressTagService;
import com.prosilion.superconductor.autoconfigure.base.service.event.tag.CacheReferenceAddressTagService;
import com.prosilion.superconductor.autoconfigure.base.service.event.tag.CacheReferenceEventTagService;
import com.prosilion.superconductor.autoconfigure.curation.service.CacheCuratedBadgeDefinitionGenericEventServiceIF;
import com.prosilion.superconductor.autoconfigure.curation.service.event.award.CacheCuratedBadgeAwardCanonicalEventService;
import com.prosilion.superconductor.autoconfigure.curation.service.event.definition.CacheCuratedBadgeDefinitionGenericEventService;
import com.prosilion.superconductor.autoconfigure.curation.service.event.formula.CacheCuratedFormulaEventService;
import com.prosilion.superconductor.base.cache.CacheServiceIF;
import com.prosilion.superconductor.base.cache.tag.CacheKindAddressTagServiceIF;
import com.prosilion.superconductor.base.controller.ReqApiUiIF;
import com.prosilion.superconductor.base.service.event.CacheBadgeDefinitionGenericEventServiceIF;
import com.prosilion.superconductor.base.service.event.CacheFormulaEventServiceIF;
import com.prosilion.superconductor.base.service.event.DeleteEventServiceIF;
import com.prosilion.superconductor.base.service.event.auth.EventKindsAuthIF;
import com.prosilion.superconductor.base.service.event.auth.ReqAuthCondition;
import com.prosilion.superconductor.base.service.event.auth.ReqNoAuthCondition;
import com.prosilion.superconductor.base.service.event.plugin.kind.type.KindTypeIF;
import com.prosilion.superconductor.base.service.request.ReqServiceIF;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Conditional;
import org.springframework.context.annotation.Primary;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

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

  @Bean
  ReputationCalculationServiceIF reputationCalculationService(
     @NonNull ReputationCalculatorIF reputationCalculator) {
    return new ReputationCalculationLocalService(reputationCalculator);
  }

  @Bean
  RecipientUpdateLock recipientUpdateLock() {
    return new RecipientUpdateLock();
  }

  @Bean
  CacheCuratedBadgeDefinitionGenericEventService cacheCuratedBadgeDefinitionGenericEventService(
     @NonNull Identity afterimageInstanceIdentity,
     @NonNull String afterimageRelayUrl,
     @NonNull CacheServiceIF cacheServiceIF,
     @NonNull CacheBadgeDefinitionGenericEventServiceIF cacheBadgeDefinitionGenericEventServiceIF) {
    return new CacheCuratedBadgeDefinitionGenericEventService(
       afterimageInstanceIdentity,
       afterimageRelayUrl,
       cacheServiceIF,
       cacheBadgeDefinitionGenericEventServiceIF);
  }

  @Bean
  CacheBadgeDefinitionReputationEventService cacheBadgeDefinitionReputationEventService(
     @NonNull CacheServiceIF cacheServiceIF,
     @NonNull CacheReferenceEventTagService cacheDereferenceEventTagService,
     @NonNull CacheReferenceAddressTagService cacheDereferenceAddressTagService,
     @NonNull CacheFormulaEventServiceIF cacheFormulaEventServiceIF,
     @NonNull CacheCuratedFormulaEventService cacheCuratedFormulaEventService,
     @NonNull CacheCuratedBadgeDefinitionGenericEventServiceIF cacheCuratedBadgeDefinitionGenericEventServiceIF,
     @NonNull CacheKindAddressTagServiceIF cacheKindAddressTagServiceIF) {
    return new CacheBadgeDefinitionReputationEventService(
       cacheServiceIF,
       cacheDereferenceEventTagService,
       cacheDereferenceAddressTagService,
       cacheFormulaEventServiceIF,
       cacheCuratedFormulaEventService,
       cacheCuratedBadgeDefinitionGenericEventServiceIF,
       cacheKindAddressTagServiceIF);
  }

  @Bean
  CacheCuratedFormulaEventService cacheCuratedFormulaEventService(
     @NonNull Identity afterimageInstanceIdentity,
     @NonNull String afterimageRelayUrl,
     @NonNull CacheServiceIF cacheServiceIF,
     @NonNull CacheFormulaEventServiceIF cacheFormulaEventServiceIF,
     @NonNull CacheReferenceAddressTagService cacheReferenceAddressTagService) {
    return new CacheCuratedFormulaEventService(
       afterimageInstanceIdentity,
       afterimageRelayUrl,
       cacheServiceIF,
       cacheFormulaEventServiceIF,
       cacheReferenceAddressTagService);
  }

  @Bean
  CacheCuratedBadgeAwardCanonicalEventService cacheCuratedBadgeAwardCanonicalEventService(
     @NonNull Identity afterimageInstanceIdentity,
     @NonNull String afterimageRelayUrl,
     @NonNull CacheServiceIF cacheServiceIF,
     @NonNull CacheBadgeAwardCanonicalEventService cacheBadgeAwardCanonicalEventService,
     @NonNull CacheCuratedBadgeDefinitionGenericEventService cacheCuratedBadgeDefinitionGenericEventService,
     @NonNull CacheReferenceEventTagService cacheReferenceEventTagService) {
    return new CacheCuratedBadgeAwardCanonicalEventService(
       afterimageInstanceIdentity,
       afterimageRelayUrl,
       cacheServiceIF,
       cacheBadgeAwardCanonicalEventService,
       cacheCuratedBadgeDefinitionGenericEventService,
       cacheReferenceEventTagService);
  }

  @Bean
  CacheBadgeSetsEventService cacheBadgeSetsEventService(
     @NonNull Identity instanceIdentity,
     @NonNull String relayUrl,
     @NonNull CacheServiceIF cacheServiceIF,
     @NonNull CacheKindAddressTagServiceIF cacheKindAddressTagServiceIF,
     @NonNull CacheReferenceAddressTagService cacheReferenceAddressTagService,
     @NonNull CacheBadgeDefinitionReputationEventService cacheBadgeDefinitionReputationEventService,
     @NonNull CacheCuratedBadgeAwardCanonicalEventService cacheCuratedBadgeAwardCanonicalEventService) {
    return new CacheBadgeSetsEventService(
       instanceIdentity,
       relayUrl,
       cacheServiceIF,
       cacheKindAddressTagServiceIF,
       cacheReferenceAddressTagService,
       cacheBadgeDefinitionReputationEventService,
       cacheCuratedBadgeAwardCanonicalEventService);
  }

  @Bean
  @Conditional(EventCurationActiveCondition.class)
  CacheBadgeAwardReputationEventService cacheBadgeAwardReputationEventService(
     @NonNull CacheServiceIF cacheServiceIF,
     @NonNull CacheReferenceEventTagService cacheDereferenceEventTagService,
     @NonNull CacheKindAddressTagService cacheDereferenceKindAddressTagService,
     @NonNull CacheBadgeDefinitionReputationEventService cacheBadgeDefinitionReputationEventService) {
    return new CacheBadgeAwardReputationEventService(
       cacheServiceIF,
       cacheDereferenceEventTagService,
       cacheBadgeDefinitionReputationEventService,
       cacheDereferenceKindAddressTagService);
  }

  @Bean
  CacheFollowSetsEventService cacheFollowSetsEventService(
     @NonNull CacheServiceIF cacheServiceIF,
     @NonNull CacheReferenceEventTagService cacheReferenceEventTagService,
     @NonNull CacheBadgeAwardReputationEventService cacheBadgeAwardReputationEventService,
     @NonNull CacheKindAddressTagService cacheDereferenceKindAddressTagService,
     @NonNull CacheBadgeSetsEventServiceIF cacheBadgeSetsEventServiceIF) {
    return new CacheFollowSetsEventService(
       cacheServiceIF,
       cacheReferenceEventTagService,
       cacheBadgeAwardReputationEventService,
       cacheDereferenceKindAddressTagService,
       cacheBadgeSetsEventServiceIF);
  }

  @Bean("afterimageEventKindMaterializers")
  Map<Kind, Function<EventIF, Optional<? extends BaseEvent>>> afterimageEventKindMaterializers(
     @NonNull @Qualifier("eventKindMaterializers") Map<Kind, Function<EventIF, Optional<? extends BaseEvent>>> eventKindMaterializers,
     @NonNull CacheBadgeSetsEventService cacheBadgeSetsEventService,
     @NonNull CacheFollowSetsEventService cacheFollowSetsEventService) {
    Map<Kind, Function<EventIF, Optional<? extends BaseEvent>>> kindFxnMap = new HashMap<>(eventKindMaterializers);

    kindFxnMap.put(
       Kind.FOLLOW_SETS,
       cacheFollowSetsEventService::materialize);

    kindFxnMap.put(
       Kind.BADGE_SETS_EVENT,
       cacheBadgeSetsEventService::materialize);

    return kindFxnMap;
  }

  @Bean("eventKindTypeMaterializers")
  @ConditionalOnMissingBean(name = "eventKindTypeMaterializers")
  Map<Kind, Function<EventIF, Optional<? extends BaseEvent>>> eventKindTypeMaterializers(
     @NonNull CacheBadgeAwardReputationEventService cacheBadgeAwardReputationEventService,
     @NonNull CacheBadgeDefinitionReputationEventService cacheBadgeDefinitionReputationEventService) {
    Map<Kind, Function<EventIF, Optional<? extends BaseEvent>>> kindFxnMap = new HashMap<>();

    kindFxnMap.put(
       Kind.BADGE_AWARD_EVENT,
       cacheBadgeAwardReputationEventService::materialize);

    kindFxnMap.put(
       Kind.BADGE_DEFINITION_EVENT,
       cacheBadgeDefinitionReputationEventService::materialize);

    return kindFxnMap;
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
