package com.prosilion.afterimage.plugin;

import com.prosilion.afterimage.event.MutedSearchRelaysListEvent;
import com.prosilion.afterimage.service.MutedRelaysService;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.AbstractRelaysListEvent;
import com.prosilion.nostr.event.BaseEvent;
import com.prosilion.nostr.event.EventIF;
import com.prosilion.nostr.event.GenericEventRecord;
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
public class SearchRelaysListEventKindPlugin extends AbstractRelayAnnouncementEventKindPlugin {

  public SearchRelaysListEventKindPlugin(
     @NonNull Identity aImgIdentity,
     @NonNull CacheServiceIF cacheServiceIF,
     @NonNull EventPlugin eventPlugin,
     @NonNull EventKindPluginIF eventKindPluginIF,
     @NonNull MutedRelaysService mutedRelaysService) {
    super(aImgIdentity, cacheServiceIF, eventPlugin, eventKindPluginIF, mutedRelaysService);
  }

  @Override
  public Optional<GenericEventRecord> processIncomingEvent(@NonNull EventIF incomingSearchRelaysListEvent, @NonNull Relay relay)
     throws NostrCheckedException {
    log.debug("inside processIncomingEvent(incomingSearchRelaysListEvent):\n  {}", incomingSearchRelaysListEvent.createPrettyPrintJson());

    RelaysTag incomingSearchRelaysEventRelaysTag = incomingSearchRelaysListEvent.requireFirstTag(RelaysTag.class);
    Optional<RelaysTag> filteredOutMatchingUpstreamSearchRelaysList =
       filterOutUpstreamSearchRelayListEvents(incomingSearchRelaysEventRelaysTag);

    if (filteredOutMatchingUpstreamSearchRelaysList.isEmpty())
      return Optional.empty();

    SearchRelaysListEvent searchRelaysListEvent;
    if (filteredOutMatchingUpstreamSearchRelaysList.get().equals(incomingSearchRelaysEventRelaysTag)) {
      searchRelaysListEvent = new SearchRelaysListEvent(incomingSearchRelaysListEvent.asGenericEventRecord());
    } else {
      searchRelaysListEvent = new SearchRelaysListEvent(aImgIdentity, filteredOutMatchingUpstreamSearchRelaysList.get());
    }

    return super.processIncomingEvent(searchRelaysListEvent, relay);
  }

  public Optional<RelaysTag> filterOutUpstreamSearchRelayListEvents(@NonNull RelaysTag remoteRelaysTag) {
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

    if (!relaysToSubmitRequest.isEmpty()) {
      RelaysTag relaysTag = new RelaysTag(relaysToSubmitRequest);
      return Optional.of(relaysTag);
    }
    return Optional.empty();
  }

  @Override
  protected Filters getFilters() {
    log.debug("getFilters() of kind [{}]: {}",
       Kind.BADGE_AWARD_EVENT.getValue(),
       Kind.BADGE_AWARD_EVENT.getName().toUpperCase());
    return new Filters(new KindFilter(Kind.BADGE_AWARD_EVENT));
  }

  @Override
  public Kind getKind() {
    log.debug("getKind Kind[{}]: {}",
       Kind.SEARCH_RELAYS_LIST.getValue(),
       Kind.SEARCH_RELAYS_LIST.getName().toUpperCase());
    return Kind.SEARCH_RELAYS_LIST;
  }

  @Override
  protected BaseEvent createEvent(@NonNull Identity identity, @NonNull Set<Relay> uniqueNewRelays) {
    SearchRelaysListEvent event = new SearchRelaysListEvent(
       identity,
       new RelaysTag(uniqueNewRelays),
       "SuperconductorSearchRelaysListEventPlugin created SearchRelaysListEvent");
    log.debug("createEvent(..., @NonNull Set<String> uniqueNewRelays):\n {}", event.createPrettyPrintJson());
    return event;
  }
}
