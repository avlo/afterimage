package com.prosilion.afterimage.service;

import com.prosilion.afterimage.event.MutedRelaySetsEvent;
import com.prosilion.afterimage.event.MutedSearchRelaysEvent;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.DeletionEvent;
import com.prosilion.nostr.event.EventIF;
import com.prosilion.nostr.event.SearchRelaysListEvent;
import com.prosilion.nostr.event.internal.Relay;
import com.prosilion.nostr.filter.Filters;
import com.prosilion.nostr.filter.GenericTagQuery;
import com.prosilion.nostr.filter.event.KindFilter;
import com.prosilion.nostr.filter.tag.GenericTagQueryFilter;
import com.prosilion.nostr.tag.EventTag;
import com.prosilion.nostr.tag.KindTag;
import com.prosilion.nostr.tag.RelaysTag;
import com.prosilion.nostr.user.Identity;
import com.prosilion.superconductor.autoconfigure.base.service.event.tag.RemoteAbstractTagService;
import com.prosilion.superconductor.base.cache.CacheServiceIF;
import com.prosilion.superconductor.base.service.event.DeleteEventServiceIF;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;

import java.util.Collection;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Slf4j
public class MutedRelaysService {
  private final String afterimageRelayUrl;
  private final Identity afterimageInstanceIdentity;
  private final CacheServiceIF cacheServiceIF;
  private final DeleteEventServiceIF deleteEventServiceIF;
  private final RemoteAbstractTagService remoteAbstractTagService;

  public MutedRelaysService(
     @NonNull String afterimageRelayUrl,
     @NonNull Identity afterimageInstanceIdentity,
     @NonNull CacheServiceIF cacheServiceIF,
     @NonNull DeleteEventServiceIF deleteEventServiceIF) {
    this.afterimageRelayUrl = afterimageRelayUrl;
    this.afterimageInstanceIdentity = afterimageInstanceIdentity;
    this.cacheServiceIF = cacheServiceIF;
    this.deleteEventServiceIF = deleteEventServiceIF;
    this.remoteAbstractTagService = new RemoteAbstractTagService();
  }

  public Set<Relay> filterLocalAndUpstreamSearchRelays(@NonNull Set<Relay> relaysToReferenceCheck) {
    return relaysToReferenceCheck.stream()
       .map(relay ->
          Stream.concat(
                remoteAbstractTagService.sendRemoteReq(
                   relay.getUrl(), getLocalFilters()).stream(),
                remoteAbstractTagService.sendRemoteReq(
                   relay.getUrl(), getUpstreamFilters()).stream())
             .map(SearchRelaysListEvent::new)
             .map(SearchRelaysListEvent::getRelaysTag)
             .map(RelaysTag::getRelays)
             .flatMap(Collection::stream).collect(Collectors.toSet()))
       .flatMap(Collection::stream).collect(Collectors.toSet());
  }

  public void delete(EventIF eventIF, String content) {
    log.debug("inside delete(eventIF, content) for event:\n {}", eventIF.createPrettyPrintJson());
    deleteEventServiceIF.processIncomingEvent(
       new DeletionEvent(
          afterimageInstanceIdentity,
          new EventTag(eventIF.getId(), eventIF.getRelayTag().orElseThrow().getRelay().getUrl()),
          content,
          new Relay(afterimageRelayUrl)),
       new Relay(afterimageRelayUrl));
    log.debug("done.");
  }

  protected Filters getLocalFilters() {
    return new Filters(
       new KindFilter(getSearchRelaysListEventKind()));
  }

  protected Filters getUpstreamFilters() {
    return new Filters(
       new KindFilter(getBlockedRelaysListEventKind()),
       new GenericTagQueryFilter(
          new GenericTagQuery("k", getBlockedRelaysListEventKind().getName())));
  }

  public Optional<RelaysTag> getMutedRelayEvent(Kind kind) {
    return cacheServiceIF.getByKind(getBlockedRelaysListEventKind()).stream()
       .filter(event ->
          event.requireFirstTag(KindTag.class).getKind().equals(kind))
       .map(event ->
          event.requireFirstTag(RelaysTag.class))
       .findFirst();
  }

  public Optional<SearchRelaysListEvent> getLocalSearchRelaysList() {
    return cacheServiceIF.getByKind(getSearchRelaysListEventKind()).stream()
       .map(SearchRelaysListEvent::new).findFirst();
  }

  public Optional<MutedSearchRelaysEvent> getLocalMutedSearchRelaysEvent() {
    return cacheServiceIF.getByKind(getBlockedRelaysListEventKind()).stream()
       .filter(event ->
          event.requireFirstTag(KindTag.class).getKind()
             .equals(getSearchRelaysListEventKind()))
       .map(MutedSearchRelaysEvent::new).findFirst();
  }

  public Optional<MutedRelaySetsEvent> getLocalMutedRelaySetsEvent() {
    return cacheServiceIF.getByKind(getBlockedRelaysListEventKind()).stream()
       .filter(event ->
          event.requireFirstTag(KindTag.class).getKind()
             .equals(getBlockedRelaysListEventKind()))
       .map(MutedRelaySetsEvent::new).findFirst();
  }

  public Kind getSearchRelaysListEventKind() {
    log.debug("getKind searchRelaysListEventKind[{}]: {}",
       Kind.SEARCH_RELAYS_LIST.getValue(),
       Kind.SEARCH_RELAYS_LIST.getName().toUpperCase());
    return Kind.SEARCH_RELAYS_LIST;
  }

  public Kind getBlockedRelaysListEventKind() {
    log.debug("getKind blockedRelaysListEventKind[{}]: {}",
       Kind.BLOCKED_RELAYS_LIST.getValue(),
       Kind.BLOCKED_RELAYS_LIST.getName().toUpperCase());
    return Kind.BLOCKED_RELAYS_LIST;
  }
}
