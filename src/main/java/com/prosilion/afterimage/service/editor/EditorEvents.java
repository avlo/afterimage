package com.prosilion.afterimage.service.editor;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.prosilion.afterimage.service.MutedRelaysService;
import com.prosilion.nostr.NostrException;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.AddressableEvent;
import com.prosilion.nostr.event.EventIF;
import com.prosilion.nostr.event.GenericEventId;
import com.prosilion.nostr.event.GenericEventRecord;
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
import com.prosilion.superconductor.autoconfigure.base.service.event.tag.RemoteAbstractTagService;
import com.prosilion.superconductor.base.cache.CacheServiceIF;
import com.prosilion.superconductor.base.service.request.pubsub.AddNostrEvent;
import com.prosilion.superconductor.base.util.RemoteEventQueryException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import static com.prosilion.afterimage.service.editor.EventWire.invalid;

@Service
public class EditorEvents {
  private static final int SEARCH_LIMIT = 50;
  private final CacheServiceIF cache;
  private final ApplicationEventPublisher publisher;
  private final MutedRelaysService relays;
  private final String localUrl;
  private final Set<String> permittedRelays;
  private final RemoteAbstractTagService remote = new RemoteAbstractTagService(Duration.ofSeconds(4));

  public EditorEvents(CacheServiceIF cache, ApplicationEventPublisher publisher, MutedRelaysService relays,
      @Qualifier("afterimageRelayUrl") String localUrl,
      @Value("${afterimage.editor.search-relays:}") String permittedRelays) {
    this.cache = cache;
    this.publisher = publisher;
    this.relays = relays;
    this.localUrl = localUrl;
    this.permittedRelays = Arrays.stream(permittedRelays.split(",")).map(String::strip)
       .filter(url -> !url.isEmpty()).map(EditorEvents::requireRelayUrl).collect(Collectors.toUnmodifiableSet());
  }

  public record Selection(String id, String relayUrl) {}
  public record Candidate(ObjectNode event, String relayUrl, boolean local, boolean locallyCurated) {}
  public record SearchResults(List<Candidate> events, Map<String, String> errors) {}

  public List<String> searchRelays() {
    Set<String> muted = relays.getLocalMutedSearchRelaysEvent().stream()
       .flatMap(event -> event.getRelaysTag().getRelays().stream()).map(Relay::getUrl).collect(Collectors.toSet());
    return relays.getLocalSearchRelaysList().stream()
       .flatMap(event -> event.getRelaysTag().getRelays().stream()).map(Relay::getUrl)
       .filter(permittedRelays::contains).filter(url -> !muted.contains(url)).distinct().sorted().toList();
  }

  List<Candidate> local(Kind kind, Predicate<GenericEventRecord> matches, Predicate<GenericEventRecord> localCuration) {
    return cache.getByKind(kind).stream().filter(matches)
       .map(event -> new Candidate(EventWire.wire(event), localUrl, true, localCuration.test(event))).toList();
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
    Optional<GenericEventRecord> match = cache.getEventByEventId(id).filter(event -> event.getKind() == kind);
    if (match.isEmpty() && source != null && !source.equals(localUrl)) {
      match = query(source, new Filters(new KindFilter(kind), new EventFilter(new GenericEventId(id)))).stream()
         .filter(event -> id.equals(event.getId()) && event.getKind() == kind).findFirst();
    }
    return match.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Selected event was not found"));
  }

  GenericEventRecord resolve(AddressTag address) {
    Optional<GenericEventRecord> found = byAddress(address);
    if (found.isEmpty() && address.findRelay().isPresent()) {
      String url = address.findRelay().orElseThrow().getUrl();
      if (!url.equals(localUrl)) {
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
    return cache.getEventByKindAndAuthorPublicKeyAndIdentifierTag(address.getKind(),
       address.getPublicKey(), address.requireIdentifierTag());
  }

  AddressTag reference(AddressableEvent event, String source) {
    return new AddressTag(event.getKind(), event.getPublicKey(), event.getIdentifierTag(),
       new Relay(source == null ? localRelay().getUrl() : requireRelayUrl(source)));
  }

  String source(Selection selection) {
    if (selection == null) {
      throw invalid("Select an event");
    }
    String url = selection.relayUrl();
    if (url == null || url.equals(localUrl)) {
      return localRelay().getUrl();
    }
    if (!searchRelays().contains(url)) {
      throw invalid("Source relay is not a permitted search relay");
    }
    return url;
  }

  List<BaseTag> baseTags(String identifier) {
    return List.of(new IdentifierTag(EventWire.identifier(identifier)), new RelayTag(localRelay()));
  }

  Relay localRelay() {
    try {
      return new Relay(requireRelayUrl(localUrl));
    } catch (IllegalArgumentException e) {
      throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Configure afterimage.relay.url", e);
    }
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
    GenericEventRecord saved = cache.save(event);
    publisher.publishEvent(new AddNostrEvent(saved));
    return saved;
  }

  private List<GenericEventRecord> query(String url, Filters filters) {
    if (!searchRelays().contains(url)) {
      throw invalid("Relay is not a permitted search relay");
    }
    try {
      return remote.sendRemoteReq(url, filters).stream().filter(EditorEvents::hasValidSignature).toList();
    } catch (RemoteEventQueryException | NostrException e) {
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

  static String requireRelayUrl(String url) {
    URI uri = URI.create(url);
    if (!("ws".equals(uri.getScheme()) || "wss".equals(uri.getScheme())) || uri.getHost() == null
       || uri.getUserInfo() != null || uri.getFragment() != null || uri.getQuery() != null) {
      throw new IllegalArgumentException("Expected a ws or wss relay URL");
    }
    return url;
  }
}
