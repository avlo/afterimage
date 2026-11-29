package com.prosilion.afterimage.service.event.plugin;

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
import com.prosilion.superconductor.base.cache.CacheServiceIF;
import com.prosilion.superconductor.base.service.event.plugin.EventPlugin;
import com.prosilion.superconductor.base.service.event.plugin.kind.EventKindPluginIF;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;

import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
public class SuperconductorSearchRelaysListEventKindPlugin extends AbstractRelayAnnouncementEventKindPlugin {
  public SuperconductorSearchRelaysListEventKindPlugin(
     @NonNull Identity aImgIdentity,
     @NonNull CacheServiceIF cacheServiceIF,
     @NonNull EventPlugin eventPlugin,
     @NonNull EventKindPluginIF eventKindPluginIF,
     @NonNull MutedRelaysService mutedRelaysService) {
    super(aImgIdentity, cacheServiceIF, eventPlugin, eventKindPluginIF, mutedRelaysService);
  }

  @Override
  public Optional<GenericEventRecord> processIncomingEvent(@NonNull EventIF event, @NonNull Relay relay) {
    return super.processIncomingEvent(event, relay);
  }

  public Optional<RelaysTag> filterUpstreamRelayListEvents(@NonNull RelaysTag remoteRelaysTag) {
    Optional<SearchRelaysListEvent> localSearchRelaysList =
       mutedRelaysService.getLocalSearchRelaysList();

    Set<Relay> relaysToAllow = remoteRelaysTag.getRelays().stream()
       .filter(remoteRelay -> localSearchRelaysList
          .map(SearchRelaysListEvent::getRelaysTag)
          .map(RelaysTag::getRelays)
          .map(existingSearchRelays -> !existingSearchRelays.contains(remoteRelay))
          .orElse(true))
       .filter(remoteRelay -> mutedRelaysService.getMutedRelayEvent(getKind())
          .map(RelaysTag::getRelays)
          .map(existingBlockedRelays
             -> !existingBlockedRelays.contains(remoteRelay))
          .orElse(true))
       .collect(Collectors.toSet());

    if (!relaysToAllow.isEmpty()) {
      RelaysTag relaysTag = new RelaysTag(relaysToAllow);
      SearchRelaysListEvent searchRelaysListEvent = new SearchRelaysListEvent(aImgIdentity, relaysTag);
//      TODO: consider whether/not to re-add delete
//      localSearchRelaysList.ifPresent(localRelaysListEvent ->
//         delete(localRelaysListEvent, "SuperconductorSearchRelaysListEventKindPlugin update SearchRelaysListEvent"));
      return Optional.of(relaysTag);
    }

    return Optional.empty();
  }

  @Override
  public Optional<RelaysTag> getRelaysTagByKind() {
    return mutedRelaysService.getLocalSearchRelaysList()
       .map(AbstractRelaysListEvent::getRelaysTag);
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
    return mutedRelaysService.getSearchRelaysListEventKind();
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
