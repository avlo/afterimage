package com.prosilion.afterimage.service.event.plugin;

import com.prosilion.afterimage.event.MutedRelaySetsEvent;
import com.prosilion.afterimage.service.MutedRelaysService;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.BaseEvent;
import com.prosilion.nostr.event.EventIF;
import com.prosilion.nostr.event.GenericEventRecord;
import com.prosilion.nostr.event.RelaySetsEvent;
import com.prosilion.nostr.event.SearchRelaysListEvent;
import com.prosilion.nostr.event.internal.Relay;
import com.prosilion.nostr.filter.Filters;
import com.prosilion.nostr.filter.event.KindFilter;
import com.prosilion.nostr.tag.RelaysTag;
import com.prosilion.nostr.user.Identity;
import com.prosilion.superconductor.base.cache.CacheServiceIF;
import com.prosilion.superconductor.base.service.event.plugin.EventPlugin;
import com.prosilion.superconductor.base.service.event.plugin.kind.EventKindPluginIF;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;

import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

@Slf4j
public class AfterimageRelaySetsEventKindPlugin extends AbstractRelayAnnouncementEventKindPlugin {
  public AfterimageRelaySetsEventKindPlugin(
     @NonNull Identity aImgIdentity,
     @NonNull CacheServiceIF cacheServiceIF,
     @NonNull EventPlugin eventPlugin,
     @NonNull EventKindPluginIF eventKindPluginIF,
     @NonNull MutedRelaysService mutedRelaysService) {
    super(aImgIdentity, cacheServiceIF, eventPlugin, eventKindPluginIF, mutedRelaysService);
  }

  @Override
  public Optional<GenericEventRecord> processIncomingEvent(@NonNull EventIF event, @NonNull Relay relay) {
    log.debug("inside processIncomingEvent(EventIF):\n  {}", event.createPrettyPrintJson());
    Optional<GenericEventRecord> genericEventRecord = super.processIncomingEvent(event, relay);
    log.debug("call to super.processIncomingEvent(...) returned genericEventRecord:\n  {}", genericEventRecord.map(GenericEventRecord::createPrettyPrintJson).orElse("EMPTY OPTIONAL"));
    return genericEventRecord;
  }

  public Optional<RelaysTag> filterUpstreamRelayListEvents(@NonNull RelaysTag remoteRelaysTag) {
    Optional<SearchRelaysListEvent> localSearchRelaysList =
       mutedRelaysService.getLocalSearchRelaysList();
    Optional<RelaysTag> localBlockRelaysList = getRelaysTagByKind();

    Set<Relay> localBlockedRelayListRelays = localBlockRelaysList
       .map(RelaysTag::getRelays).orElseThrow();

    Set<Relay> localSearchRelaysListRelays = localSearchRelaysList
       .map(SearchRelaysListEvent::getRelaysTag)
       .map(RelaysTag::getRelays).orElseThrow();

    Set<Relay> relaysToReferenceCheck = remoteRelaysTag.getRelays().stream()
       .filter(Predicate.not(localBlockedRelayListRelays::contains))
       .filter(Predicate.not(localSearchRelaysListRelays::contains))
       .collect(Collectors.toSet());

    Set<Relay> remoteRelaysToLocallyBlock =
       mutedRelaysService.filterLocalAndUpstreamSearchRelays(relaysToReferenceCheck);

    if (!remoteRelaysToLocallyBlock.isEmpty()) {
      RelaysTag relaysTag = new RelaysTag(relaysToReferenceCheck);
//      TODO: consider whether/not to re-add delete
//      localBlockRelaysList.ifPresent(blockedRelaysListEvent ->
//         delete(blockedRelaysListEvent, "AfterimageRelaySetsEventKindPlugin update BlockedRelaysListEvent"));
      cacheServiceIF.save(new MutedRelaySetsEvent(aImgIdentity, relaysTag));
      return Optional.of(relaysTag);
    }
    return localBlockRelaysList;
  }

  @Override
  public Optional<RelaysTag> getRelaysTagByKind() {
    return mutedRelaysService.getMutedRelayEvent(getKind());
  }

  @Override
  protected Filters getFilters() {
    log.debug("getFilters() of kind [{}]: {}",
       Kind.FOLLOW_SETS.getValue(),
       Kind.FOLLOW_SETS.getName().toUpperCase());
    return new Filters(new KindFilter(Kind.FOLLOW_SETS));
  }

  @Override
  public Kind getKind() {
    return mutedRelaysService.getBlockedRelaysListEventKind();
  }

  @Override
  protected BaseEvent createEvent(@NonNull Identity identity, @NonNull Set<Relay> uniqueNewRelays) {
    RelaySetsEvent event = new RelaySetsEvent(
       identity,
       new RelaysTag(uniqueNewRelays),
       "AfterimageRelaySetsEventPlugin created RelaySetsEvent");
    log.debug("createEvent(..., @NonNull Set<String> uniqueNewRelays):\n {}", event.createPrettyPrintJson());
    return event;
  }
}
