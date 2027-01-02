package com.prosilion.afterimage.service.event;

import com.prosilion.afterimage.service.CacheBadgeDefinitionReputationEventServiceIF;
import com.prosilion.nostr.NostrException;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.GenericEventRecord;
import com.prosilion.nostr.event.curated.BadgeDefinitionReputationEvent;
import com.prosilion.nostr.event.curated.CuratedBadgeAwardCanonicalEvent;
import com.prosilion.nostr.event.curated.CuratedFormulaEvent;
import com.prosilion.nostr.tag.AddressTag;
import com.prosilion.nostr.tag.ExternalIdentityTag;
import com.prosilion.nostr.tag.IdentifierTag;
import com.prosilion.nostr.tag.PubKeyTag;
import com.prosilion.nostr.tag.RelayTag;
import com.prosilion.nostr.user.NostrCheckedException;
import com.prosilion.superconductor.autoconfigure.base.service.event.definition.CacheBadgeDefinitionAbstractEventService;
import com.prosilion.superconductor.autoconfigure.curation.service.CacheCuratedBadgeDefinitionGenericEventServiceIF;
import com.prosilion.superconductor.autoconfigure.curation.service.CacheCuratedFormulaEventServiceIF;
import com.prosilion.superconductor.base.cache.CacheServiceIF;
import com.prosilion.superconductor.base.cache.tag.CacheKindAddressTagServiceIF;
import com.prosilion.superconductor.base.cache.tag.CacheReferenceAddressTagServiceIF;
import com.prosilion.superconductor.base.cache.tag.CacheReferenceEventTagServiceIF;
import com.prosilion.superconductor.base.service.event.CacheFormulaEventServiceIF;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
public class CacheBadgeDefinitionReputationEventService extends CacheBadgeDefinitionAbstractEventService<BadgeDefinitionReputationEvent> implements CacheBadgeDefinitionReputationEventServiceIF {
  public static final String NON_EXISTENT_ADDRESS_TAG = "cacheBadgeDefinitionReputationEventGER:%n  %s%nis missing required AddressTag: %s";

  private final CacheKindAddressTagServiceIF cacheKindAddressTagServiceIF;
  private final CacheFormulaEventServiceIF cacheFormulaEventServiceIF;
  private final CacheCuratedFormulaEventServiceIF cacheCuratedFormulaEventServiceIF;
  private final CacheCuratedBadgeDefinitionGenericEventServiceIF cacheCuratedBadgeDefinitionGenericEventServiceIF;

  public CacheBadgeDefinitionReputationEventService(
     @NonNull CacheServiceIF cacheServiceIF,
     @NonNull CacheReferenceEventTagServiceIF cacheReferenceEventTagServiceIF,
     @NonNull CacheReferenceAddressTagServiceIF cacheReferenceAddressTagServiceIF,
     @NonNull CacheFormulaEventServiceIF cacheFormulaEventServiceIF,
     @NonNull CacheCuratedFormulaEventServiceIF cacheCuratedFormulaEventServiceIF,
     @NonNull CacheCuratedBadgeDefinitionGenericEventServiceIF cacheCuratedBadgeDefinitionGenericEventServiceIF,
     @NonNull CacheKindAddressTagServiceIF cacheKindAddressTagServiceIF) {
    super(cacheServiceIF, cacheReferenceEventTagServiceIF, cacheReferenceAddressTagServiceIF);
    this.cacheFormulaEventServiceIF = cacheFormulaEventServiceIF;
    this.cacheCuratedFormulaEventServiceIF = cacheCuratedFormulaEventServiceIF;
    this.cacheKindAddressTagServiceIF = cacheKindAddressTagServiceIF;
    this.cacheCuratedBadgeDefinitionGenericEventServiceIF = cacheCuratedBadgeDefinitionGenericEventServiceIF;
  }

  private boolean supports(@NonNull GenericEventRecord eventRecord) {
    return eventRecord.findFirstTag(ExternalIdentityTag.class).isPresent();
  }

  @Override
  public List<BadgeDefinitionReputationEvent> findByMatching(
     CuratedBadgeAwardCanonicalEvent vote) throws NostrCheckedException {
    var definition = cacheCuratedBadgeDefinitionGenericEventServiceIF.getEvent(
       vote.getIdentifierTag().getUuid(),
       vote.requireFirstTag(RelayTag.class).getRelay());
    if (definition.isEmpty())
      return List.of();

    AddressTag badgeAddress = definition.get().getBadgeDefinitionGenericEvent()
       .asAddressableEventAddressTag();
    var formulaRecords = cacheKindAddressTagServiceIF.getByDirect(
       Kind.ARBITRARY_CUSTOM_APP_DATA, badgeAddress);

    Map<AddressTag, BadgeDefinitionReputationEvent> matches = new LinkedHashMap<>();
    for (var formula : cacheFormulaEventServiceIF.materializeList(formulaRecords).toList()) {
      var curatedFormula = cacheCuratedFormulaEventServiceIF
         .getByDirect(formula.asAddressableEventAddressTag())
         .filter(curated -> curated.getIdentifierTag().equals(
            CuratedFormulaEvent.hashedAddressTagIdentifierTag(
               formula.getAddressTag(), formula.getIdentifierTag())));
      if (curatedFormula.isEmpty())
        continue;

      AddressTag formulaAddress = curatedFormula.get().asAddressableEventAddressTag();
      for (GenericEventRecord record : cacheKindAddressTagServiceIF.getByDirect(getKind(), formulaAddress)) {
        if (supports(record))
          materialize(record).ifPresent(match ->
             matches.putIfAbsent(match.asAddressableEventAddressTag(), match));
      }
    }

    return List.copyOf(matches.values());
  }

  @Override
  protected BadgeDefinitionReputationEvent createBadgeDefinitionEvent(
     @NonNull GenericEventRecord cacheBadgeDefinitionReputationEventGER) throws NostrCheckedException {
    log.debug("inside createBadgeDefinitionEvent(GenericEventRecord):\n  {}",
       cacheBadgeDefinitionReputationEventGER.createPrettyPrintJson());
    List<CuratedFormulaEvent> curatedFormulaEvents = getCuratedFormulaEvents(cacheBadgeDefinitionReputationEventGER);
    log.debug("received curatedFormulaEvents:\n  {}",
       curatedFormulaEvents.stream().map(CuratedFormulaEvent::createPrettyPrintJson).collect(Collectors.joining(",\n  ")));
    Map<AddressTag, CuratedFormulaEvent> addressTagCuratedFormulaEventMap = curatedFormulaEvents.stream()
       .collect(Collectors.toMap(
          CuratedFormulaEvent::asAddressableEventAddressTag,
          Function.identity()));

    BadgeDefinitionReputationEvent badgeDefinitionReputationEvent = new BadgeDefinitionReputationEvent(
       cacheBadgeDefinitionReputationEventGER, addressTag ->
       Optional.ofNullable(addressTagCuratedFormulaEventMap.get(addressTag))
          .orElseThrow(() ->
             new NostrException(
                String.format(
                   NON_EXISTENT_ADDRESS_TAG,
                   cacheBadgeDefinitionReputationEventGER.createPrettyPrintJson(),
                   addressTag))));
    log.debug("createBadgeDefinitionEvent successfully returning BadgeDefinitionReputationEvent:\n  {}",
       badgeDefinitionReputationEvent.createPrettyPrintJson());
    return badgeDefinitionReputationEvent;
  }

  private List<CuratedFormulaEvent> getCuratedFormulaEvents(@NonNull GenericEventRecord cacheBadgeDefinitionReputationEventGER) throws NostrCheckedException {
    log.debug("inside getCuratedFormulaEvents(GenericEventRecord):\n  {}",
       cacheBadgeDefinitionReputationEventGER.createPrettyPrintJson());

    List<AddressTag> addressTagsAreCuratedFormulaEvents = cacheBadgeDefinitionReputationEventGER.getTypeSpecificTags(AddressTag.class);

    if (addressTagsAreCuratedFormulaEvents.isEmpty())
//          TODO: revisit throw -vs- Optional.empty()      
      throw new NostrException(String.format(NON_EXISTENT_ADDRESS_TAG, cacheBadgeDefinitionReputationEventGER));

    List<CuratedFormulaEvent> curatedFormulaEvents = new ArrayList<>(addressTagsAreCuratedFormulaEvents.size());
    for (AddressTag addressTag : addressTagsAreCuratedFormulaEvents) {
      log.debug("calling cacheCuratedFormulaEventServiceIF.getByExpanded(addressTag): {}", addressTag);
      Optional<CuratedFormulaEvent> formula = cacheCuratedFormulaEventServiceIF.getByExpanded(addressTag);
      log.debug("returned CuratedFormulaEvent:\n  {}",
         formula.map(CuratedFormulaEvent::createPrettyPrintJson)
            .orElse("*** EMPTY OPTIONAL WILL YIELD EXCEPTION ***"));
      formula.ifPresent(curatedFormulaEvents::add);
    }

    if (!Objects.equals(addressTagsAreCuratedFormulaEvents.size(), curatedFormulaEvents.size()))
      throw new NostrException(
         String.format("Unequal count AddressTags: [%d] -vs- FormulaEvents: [%d]",
            addressTagsAreCuratedFormulaEvents.size(),
            curatedFormulaEvents.size()));

    log.debug("getCuratedFormulaEvents() successfully returning curatedFormulaEvents:\n  {}", curatedFormulaEvents.stream().map(CuratedFormulaEvent::createPrettyPrintJson).collect(Collectors.joining(",\n ")));
    return List.copyOf(curatedFormulaEvents);
  }

  @Override
  public Optional<BadgeDefinitionReputationEvent> getByDirect(@NonNull AddressTag addressTag) throws NostrCheckedException {
    Optional<GenericEventRecord> record = cacheKindAddressTagServiceIF
       .getByDirect(getKind(), addressTag).stream()
       .filter(this::supports)
       .findFirst();
    return record.isPresent() ? materialize(record.get()) : Optional.empty();
  }

  @Override
  public Optional<BadgeDefinitionReputationEvent> getBy(
     @NonNull PubKeyTag pubKeyTag,
     @NonNull IdentifierTag identifierTag) throws NostrCheckedException {
    Optional<GenericEventRecord> record =
       findFirstByPubkeyTagAndIdentifier(pubKeyTag, identifierTag, this::supports);
    return record.isPresent() ? materialize(record.get()) : Optional.empty();
  }
}
