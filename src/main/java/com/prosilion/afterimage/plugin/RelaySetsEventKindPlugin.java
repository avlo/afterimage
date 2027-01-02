package com.prosilion.afterimage.plugin;

import com.prosilion.afterimage.event.MutedSearchRelaysListEvent;
import com.prosilion.afterimage.service.MutedRelaysService;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.AbstractRelaysListEvent;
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
import com.prosilion.nostr.user.NostrCheckedException;
import com.prosilion.superconductor.base.cache.CacheServiceIF;
import com.prosilion.superconductor.base.service.event.plugin.EventPlugin;
import com.prosilion.superconductor.base.service.event.plugin.kind.EventKindPluginIF;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;

import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
public class RelaySetsEventKindPlugin extends AbstractRelayAnnouncementEventKindPlugin {
  public RelaySetsEventKindPlugin(
     @NonNull Identity aImgIdentity,
     @NonNull CacheServiceIF cacheServiceIF,
     @NonNull EventPlugin eventPlugin,
     @NonNull EventKindPluginIF eventKindPluginIF,
     @NonNull MutedRelaysService mutedRelaysService) {
    super(aImgIdentity, cacheServiceIF, eventPlugin, eventKindPluginIF, mutedRelaysService);
  }

  @Override
  public Optional<GenericEventRecord> processIncomingEvent(@NonNull EventIF incomingRelaySetsEvent, @NonNull Relay relay)
     throws NostrCheckedException {
    log.debug("inside processIncomingEvent(incomingRelaySetsEvent):\n  {}", incomingRelaySetsEvent.createPrettyPrintJson());

    filterOutUpstreamSearchRelayListEvents(incomingRelaySetsEvent.requireFirstTag(RelaysTag.class));

    Optional<GenericEventRecord> genericEventRecord = super.processIncomingEvent(incomingRelaySetsEvent, relay);
    log.debug("call to super.processIncomingEvent(incomingRelaySetsEvent) returned genericEventRecord:\n  {}", genericEventRecord.map(GenericEventRecord::createPrettyPrintJson).orElse("EMPTY OPTIONAL"));
    return genericEventRecord;
  }

  public Optional<RelaysTag> filterOutUpstreamSearchRelayListEvents(@NonNull RelaysTag remoteRelaysTag)
     throws NostrCheckedException {
    Optional<SearchRelaysListEvent> localSearchRelaysListOpt = mutedRelaysService.getLocalSearchRelaysList();
    Optional<MutedSearchRelaysListEvent> localMutedSearchRelaysListEventOpt = mutedRelaysService.getLocalMutedSearchRelaysEvent();
    Optional<RelaysTag> localMutedSearchRelaysListEventRelaysTagOpt = localMutedSearchRelaysListEventOpt.map(AbstractRelaysListEvent::getRelaysTag);

    Optional<Set<Relay>> localMutedSearchRelaysListEventRelaysOpt = localMutedSearchRelaysListEventRelaysTagOpt
       .map(RelaysTag::getRelays);

    Optional<Set<Relay>> localSearchRelaysListEventRelaysOpt = localSearchRelaysListOpt
       .map(SearchRelaysListEvent::getRelaysTag)
       .map(RelaysTag::getRelays);

    Set<Relay> relaysToSubmitRequest = remoteRelaysTag.getRelays().stream()
       .filter(relay ->
          localMutedSearchRelaysListEventRelaysOpt
             .map(setRelay ->
                !setRelay.contains(relay))
             .or(() ->
                localSearchRelaysListEventRelaysOpt
                   .map(setRelay ->
                      !setRelay.contains(relay)))
             .orElse(true))
       .collect(Collectors.toSet());

    Set<Relay> remoteRelaysToLocallyMute = mutedRelaysService.filterLocalAndUpstreamSearchRelays(relaysToSubmitRequest);

    if (!remoteRelaysToLocallyMute.isEmpty()) {
      RelaysTag relaysTag = new RelaysTag(remoteRelaysToLocallyMute);
//      TODO: consider whether/not to re-add delete
//      localMutedSearchRelaysListEventRelaysTagOpt.ifPresent(blockedRelaysListEvent ->
//         delete(blockedRelaysListEvent, "AfterimageRelaySetsEventKindPlugin update BlockedRelaysListEvent"));
      cacheServiceIF.save(new MutedSearchRelaysListEvent(aImgIdentity, relaysTag));
      return Optional.of(relaysTag);
    }
    return Optional.empty();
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
    log.debug("getKind Kind[{}]: {}",
       Kind.RELAY_SETS.getValue(),
       Kind.RELAY_SETS.getName().toUpperCase());
    return Kind.RELAY_SETS;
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
