package com.prosilion.afterimage.service.editor;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.prosilion.afterimage.service.MutedRelaysService;
import com.prosilion.nostr.NostrException;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.AddressableEvent;
import com.prosilion.nostr.event.EventIF;
import com.prosilion.nostr.event.GenericEventId;
import com.prosilion.nostr.event.GenericEventRecord;
import com.prosilion.nostr.event.SearchRelaysListEvent;
import com.prosilion.nostr.event.internal.Relay;
import com.prosilion.nostr.filter.Filters;
import com.prosilion.nostr.filter.event.AuthorFilter;
import com.prosilion.nostr.filter.event.EventFilter;
import com.prosilion.nostr.filter.event.KindFilter;
import com.prosilion.nostr.filter.tag.IdentifierTagFilter;
import com.prosilion.nostr.tag.AddressTag;
import com.prosilion.nostr.tag.BaseTag;
import com.prosilion.nostr.tag.IdentifierTag;
import com.prosilion.nostr.tag.RelayTag;
import com.prosilion.nostr.tag.RelaysTag;
import com.prosilion.nostr.user.NostrCheckedException;
import com.prosilion.superconductor.autoconfigure.base.service.event.tag.RemoteAbstractTagService;
import com.prosilion.superconductor.base.cache.CacheServiceIF;
import com.prosilion.superconductor.base.service.request.pubsub.AddNostrEvent;
import com.prosilion.superconductor.base.util.RemoteEventQueryException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.stream.Stream;
import static com.prosilion.afterimage.service.editor.EventWire.invalid;

@Service
public class EditorEvents {
  private static final int SEARCH_LIMIT = 50;
  private final CacheServiceIF cacheServiceIF;
  private final ApplicationEventPublisher applicationEventPublisher;
  private final MutedRelaysService mutedRelaysService;
  //  private final Set<String> permittedRelays;
  private final RemoteAbstractTagService remote = new RemoteAbstractTagService(Duration.ofSeconds(4));

  private final String afterimageRelayUrl;
  private final Relay afterimageRelay;

  public EditorEvents(
     CacheServiceIF cacheServiceIF,
     ApplicationEventPublisher applicationEventPublisher,
     MutedRelaysService mutedRelaysService,
     @Qualifier("afterimageRelayUrl") String afterimageRelayUrl) {
    this.cacheServiceIF = cacheServiceIF;
    this.applicationEventPublisher = applicationEventPublisher;
    this.mutedRelaysService = mutedRelaysService;
    this.afterimageRelayUrl = afterimageRelayUrl;
    this.afterimageRelay = new Relay(afterimageRelayUrl);
//    this.permittedRelays = Arrays.stream(permittedRelays.split(",")).map(String::strip)
//       .filter(url -> !url.isEmpty()).map(EditorEvents::requireRelayUrl).collect(Collectors.toUnmodifiableSet());
  }

  public List<String> searchRelays() {
    Optional<SearchRelaysListEvent> localSearchRelaysList = mutedRelaysService.getLocalSearchRelaysList();
    List<RelaysTag> relaysTagList = localSearchRelaysList.stream()
       .map(SearchRelaysListEvent::getRelaysTag).toList();
    List<String> relayUrls =
       relaysTagList.stream()
          .map(RelaysTag::getRelays)
          .flatMap(Collection::stream)
          .map(Relay::getUrl).toList();
    return relayUrls;
  }

  List<Candidate> local(Kind kind, Predicate<GenericEventRecord> matches, Predicate<GenericEventRecord> localCuration) {
    return cacheServiceIF.getByKind(kind).stream().filter(matches)
       .map(event -> new Candidate(EventWire.wire(event), afterimageRelayUrl, true, localCuration.test(event))).toList();
  }

  SearchResults search(List<String> urls, Kind kind, Predicate<GenericEventRecord> matches) {
    if (urls == null || urls.isEmpty() || urls.size() > 5 || !searchRelays().containsAll(urls)) {
      throw invalid("Select up to five permitted search relays");
    }
    List<Candidate> events = new ArrayList<>();
    Map<String, String> errors = new LinkedHashMap<>();
    for (String url : urls.stream().distinct().toList()) {
      try {
        query(url, new Filters(List.of(new KindFilter(kind)), SEARCH_LIMIT)).stream()
           .filter(event -> event.getKind() == kind && matches.test(event)).limit(SEARCH_LIMIT)
           .map(event -> new Candidate(EventWire.wire(event), url, false, false)).forEach(events::add);
      } catch (ResponseStatusException e) {
        errors.put(url, e.getReason());
        if (Thread.currentThread().isInterrupted()) {
          break;
        }
      }
    }
    return new SearchResults(events, errors);
  }

  GenericEventRecord resolve(Selection selection, Kind kind) {
    if (selection == null) {
      throw invalid("Select an event");
    }
    String id = EventWire.hex(selection.id(), 64, "event ID");
    String source = selection.relayUrl();
    Optional<GenericEventRecord> match = cacheServiceIF.getEventByEventId(id).filter(event -> event.getKind() == kind);
    if (match.isEmpty() && source != null && !source.equals(afterimageRelayUrl)) {
      Optional<GenericEventRecord> first = query(
         source,
         new Filters(new KindFilter(kind),
            new EventFilter(new GenericEventId(id)))).stream()
         .filter(event ->
            id.equals(event.getId()) && event.getKind() == kind).findFirst();
      match = first;
    }
    return match.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Selected event was not found"));
  }

  GenericEventRecord resolve(AddressTag address) {
    Optional<GenericEventRecord> found = byAddress(address);
    if (found.isEmpty() && address.findRelay().isPresent()) {
      String url = address.findRelay().orElseThrow().getUrl();
      if (!url.equals(afterimageRelayUrl)) {
        found = query(url, new Filters(new KindFilter(address.getKind()), new AuthorFilter(address.getPublicKey()),
           new IdentifierTagFilter(address.requireIdentifierTag()))).stream()
           .filter(event -> event.getKind() == address.getKind() && event.getPublicKey().equals(address.getPublicKey())
              && event.getTypeSpecificTags(IdentifierTag.class).contains(address.requireIdentifierTag()))
           .max(java.util.Comparator.comparing(GenericEventRecord::getCreatedAt));
      }
    }
    return found.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Referenced event was not found"));
  }

  Optional<GenericEventRecord> byAddress(AddressTag address) {
    return cacheServiceIF.getEventByKindAndAuthorPublicKeyAndIdentifierTag(address.getKind(),
       address.getPublicKey(), address.requireIdentifierTag());
  }

  AddressTag reference(AddressableEvent event, String source) {
    return new AddressTag(event.getKind(), event.getPublicKey(), event.getIdentifierTag(), afterimageRelay);
  }

  String source(Selection selection) {
    if (selection == null) {
      throw invalid("Select an event");
    }
    String url = selection.relayUrl();
    if (url == null || url.equals(afterimageRelayUrl)) {
      Relay result;
      try {
        result = afterimageRelay;
      } catch (IllegalArgumentException e) {
        throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Configure afterimage.relay.url", e);
      }
      return result.getUrl();
    }
    List<String> strings = searchRelays();
    boolean contains = strings.contains(url);
    if (!contains) {
      throw invalid("Source relay is not a permitted search relay");
    }
    return url;
  }

  List<BaseTag> baseTags(String identifier) {
    Relay result;
    try {
      result = afterimageRelay;
    } catch (IllegalArgumentException e) {
      throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Configure afterimage.relay.url", e);
    }
    return List.of(new IdentifierTag(EventWire.identifier(identifier)), new RelayTag(result));
  }

  synchronized GenericEventRecord publish(AddressableEvent event) {
    Optional<GenericEventRecord> existing = byAddress(event.asAddressableEventAddressTag());
    if (existing.isPresent()) {
      if (existing.get().getId().equals(event.getId())) {
        return existing.get();
      }
      throw new ResponseStatusException(HttpStatus.CONFLICT, "That event address already exists");
    }
    // The event is already validated and typed; dispatching to ingress here would trigger automatic curation.
    GenericEventRecord saved = cacheServiceIF.save(event);
    applicationEventPublisher.publishEvent(new AddNostrEvent(saved));
    return saved;
  }

  private List<GenericEventRecord> query(String url, Filters filters) {
    if (!searchRelays().contains(url)) {
      throw invalid("Relay is not a permitted search relay");
    }
    try {
      return remote.sendRemoteReq(url, filters).stream().filter(EditorEvents::hasValidSignature).toList();
    } catch (RemoteEventQueryException | NostrCheckedException e) {
      throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Relay search failed", e);
    }
  }

  private static boolean hasValidSignature(EventIF event) {
    try {
      EventWire.verify(EventWire.wire(event));
      return true;
    } catch (ResponseStatusException e) {
      return false;
    }
  }

  public record Selection(String id, String relayUrl) {
  }

  public record Candidate(ObjectNode event, String relayUrl, boolean local, boolean locallyCurated) {
  }

  public record SearchResults(List<Candidate> events, Map<String, String> errors) {
  }
}
