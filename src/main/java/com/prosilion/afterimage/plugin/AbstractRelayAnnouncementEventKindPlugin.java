package com.prosilion.afterimage.plugin;

import com.prosilion.afterimage.InvalidKindException;
import com.prosilion.afterimage.service.MutedRelaysService;
import com.prosilion.afterimage.service.proxy.RelayMeshProxy;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.BaseEvent;
import com.prosilion.nostr.event.EventIF;
import com.prosilion.nostr.event.GenericEventRecord;
import com.prosilion.nostr.event.internal.Relay;
import com.prosilion.nostr.filter.Filters;
import com.prosilion.nostr.tag.RelayTag;
import com.prosilion.nostr.tag.RelaysTag;
import com.prosilion.nostr.user.Identity;
import com.prosilion.nostr.user.NostrCheckedException;
import com.prosilion.superconductor.base.cache.CacheServiceIF;
import com.prosilion.superconductor.base.service.event.plugin.EventPlugin;
import com.prosilion.superconductor.base.service.event.plugin.kind.EventKindPluginIF;
import com.prosilion.superconductor.base.service.event.plugin.kind.NonPublishingEventKindPlugin;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.SmartLifecycle;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
public abstract class AbstractRelayAnnouncementEventKindPlugin extends NonPublishingEventKindPlugin implements SmartLifecycle {
  protected final Identity aImgIdentity;
  protected final CacheServiceIF cacheServiceIF;
  protected final MutedRelaysService mutedRelaysService;
  private final EventKindPluginIF eventKindPluginIF;
  private volatile RelayMeshProxy relayMeshProxy;

  public AbstractRelayAnnouncementEventKindPlugin(
     @NonNull Identity aImgIdentity,
     @NonNull CacheServiceIF cacheServiceIF,
     @NonNull EventPlugin eventPlugin,
     @NonNull EventKindPluginIF eventKindPluginIF,
     @NonNull MutedRelaysService mutedRelaysService) {
    super(eventPlugin);
    this.aImgIdentity = aImgIdentity;
    this.cacheServiceIF = cacheServiceIF;
    this.eventKindPluginIF = eventKindPluginIF;
    this.mutedRelaysService = mutedRelaysService;
  }

  public Optional<GenericEventRecord> processIncomingEvent(@NonNull EventIF event, @NonNull Relay relay)
     throws NostrCheckedException {
    Optional<GenericEventRecord> eventByEventId = cacheServiceIF.getEventByEventId(event.getId());
    if (eventByEventId.isPresent())
      return eventByEventId;

    log.debug("processing incoming Kind[{}]:{}\n{}",
       event.getKind().getValue(),
       event.getKind().getName().toUpperCase(),
       event.createPrettyPrintJson());

    InvalidKindException.testBoolean(
       event.getKind().equals(getKind()),
       event.getKind().getName(), List.of(getKind().getName()));

    Set<Relay> relaysTagRelays = event.requireFirstTag(RelaysTag.class).getRelays();

    Set<Relay> existingKnownRelays = cacheServiceIF.getByKind(getKind()).stream()
       .map(EventIF::getRelayTag)
       .flatMap(Optional::stream)
       .map(RelayTag::getRelay)
       .collect(Collectors.toSet());

    Set<Relay> uniqueNewRelays = relaysTagRelays.stream().filter(incomingEventRelayTagRelay ->
       !existingKnownRelays.contains(incomingEventRelayTagRelay)).collect(Collectors.toSet());

    if (uniqueNewRelays.isEmpty()) {
      log.debug("did not discover any new unique relays, not saving incoming SearchRelaysList/RelaySets event, just return");
      return Optional.empty();
    }

//  saves new unique relays 
    Optional<GenericEventRecord> genericEventRecord = super.processIncomingEvent(
       createEvent(aImgIdentity, uniqueNewRelays),
       relay);

    log.debug("RelayMeshProxy will send request filters:\n  [{}]\nto new relay(s):\n{}",
       getFilters().toString(2),
       uniqueNewRelays.stream()
          .map(s ->
             String.format("  [%s]", s))
          .collect(Collectors.joining(",\n")));

    RelayMeshProxy proxy = relayMeshProxy;
    if (proxy != null) {
      proxy.activateRequestFlux(getFilters(), uniqueNewRelays);
    }

    return genericEventRecord;
  }

  abstract protected Filters getFilters();
  abstract public Kind getKind();
  abstract protected BaseEvent createEvent(@NonNull Identity identity, @NonNull Set<Relay> uniqueNewRelays);

  @Override
  public void start() {
    relayMeshProxy = new RelayMeshProxy(eventKindPluginIF);
  }

  @Override
  public void stop() {
    RelayMeshProxy proxy = relayMeshProxy;
    if (proxy == null) return;

    proxy.dispose();
    relayMeshProxy = null;
  }

  @Override
  public boolean isRunning() {
    return relayMeshProxy != null;
  }

  @Override
  public int getPhase() {
    // Stop before Lettuce, which defaults to phase 0.
    return 1;
  }
}
