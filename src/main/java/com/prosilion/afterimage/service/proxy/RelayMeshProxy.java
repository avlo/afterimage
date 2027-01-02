package com.prosilion.afterimage.service.proxy;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.prosilion.nostr.NostrException;
import com.prosilion.nostr.event.EventIF;
import com.prosilion.nostr.event.internal.Relay;
import com.prosilion.nostr.filter.Filters;
import com.prosilion.nostr.message.BaseMessage;
import com.prosilion.nostr.message.EventMessage;
import com.prosilion.nostr.message.ReqMessage;
import com.prosilion.nostr.user.NostrCheckedException;
import com.prosilion.nostr.util.Util;
import com.prosilion.subdivisions.client.reactive.MultiRelaySubscriptionsManager;
import com.prosilion.superconductor.base.service.event.plugin.kind.EventKindPluginIF;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.BaseSubscriber;
import reactor.core.publisher.Operators;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock.WriteLock;
import java.util.function.Function;

@Slf4j
public class RelayMeshProxy implements RelayMeshProxyIF {
  private final EventKindPluginIF eventKindPluginIF;
  private final Function<Relay, RelayConnection> connectionFactory;
  private final List<RelaySubscription> subscriptions = new ArrayList<>();
  private final ReentrantReadWriteLock callbacks = new ReentrantReadWriteLock(true);
  private volatile boolean stopping;

  public RelayMeshProxy(@NonNull EventKindPluginIF eventKindPluginIF) {
    this(eventKindPluginIF, RelayConnection::new);
  }

  RelayMeshProxy(@NonNull EventKindPluginIF eventKindPluginIF, Function<Relay, RelayConnection> connectionFactory) {
    this.eventKindPluginIF = eventKindPluginIF;
    this.connectionFactory = connectionFactory;
  }

  @Override
  public void activateRequestFlux(@NonNull Filters filters, @NonNull Set<Relay> relays) {
    relays.forEach(relay -> activateRequestFlux(filters, relay));
  }

  @Override
  public void activateRequestFlux(@NonNull Filters filters, @NonNull Relay relay) {
    synchronized (subscriptions) {
      if (stopping) {
        return;
      }

      log.info("activateRequestFlux() called with filters:\n  [{}]\nrelay: [{}]", filters.toString(2), relay);
      ReqMessage request = new ReqMessage(Util.generateRandomHex64String(), filters);
      RelayConnection connection = connectionFactory.apply(relay);
      BaseMessageBaseSubscriber subscriber = new BaseMessageBaseSubscriber(relay);

      RelaySubscription subscription = new RelaySubscription(connection, subscriber);
      subscriptions.add(subscription);
      try {
        connection.send(request, subscriber);
      } catch (RuntimeException error) {
        subscriptions.remove(subscription);
        try {
          try {
            subscription.subscriber.cancel();
          } finally {
            subscription.connection.close();
          }
        } catch (RuntimeException closeError) {
          error.addSuppressed(closeError);
        }
        throw error;
      }
    }
  }

  @Override
  public synchronized void dispose() {
    List<RelaySubscription> toClose;
    synchronized (subscriptions) {
      if (stopping) {
        return;
      }
      stopping = true;
      toClose = List.copyOf(subscriptions);
      subscriptions.clear();
    }

    toClose.forEach(relaySubscription -> {
      relaySubscription.subscriber.cancel();
      relaySubscription.connection.close();
    });

    // Cancellation does not interrupt callbacks already inside processIncoming().
    WriteLock drain = callbacks.writeLock();
    drain.lock();
    drain.unlock();
  }

  private void processIncoming(@NonNull EventIF eventIF, @NonNull Relay relay) throws NostrCheckedException {
    log.info("**** RelayMeshProxy **** callback retrieved incoming...:\n  Kind[{}]: {}\ncontent:\n{}",
       eventIF.getKind().getValue(),
       eventIF.getKind().getName().toUpperCase(),
       eventIF.createPrettyPrintJson());
    log.debug("calling eventKindPluginIF.processIncomingEvent(eventIF) using eventKindPluginIF type: [{}] ", eventKindPluginIF.getClass().getSimpleName());
    eventKindPluginIF.processIncomingEvent(eventIF, relay);
  }

  private Optional<EventIF> filterEventMessageEvent(BaseMessage returnedBaseMessage) {
    return Optional.of(returnedBaseMessage)
       .filter(EventMessage.class::isInstance)
       .map(EventMessage.class::cast)
       .map(EventMessage::getEvent);
  }

  private record RelaySubscription(@NonNull RelayConnection connection,
                                   @NonNull BaseSubscriber<BaseMessage> subscriber) {
  }

  static class RelayConnection extends MultiRelaySubscriptionsManager {
    private final String url;

    RelayConnection(Relay relay) {
      this.url = relay.getUrl();
    }

    void send(ReqMessage request, BaseSubscriber<BaseMessage> subscriber) {
      try {
        super.send(request, url, subscriber);
      } catch (JsonProcessingException e) {
        throw new NostrException("Could not send relay subscription to " + url, e);
      }
    }

    void close() {
      if (!getRelayNames().contains(url)) return;
      removeRelay(url);
    }
  }

  private class BaseMessageBaseSubscriber extends BaseSubscriber<BaseMessage> {
    private final @NonNull Relay relay;

    public BaseMessageBaseSubscriber(@NonNull Relay relay) {
      this.relay = relay;
    }

    @Override
    protected void hookOnNext(@NonNull BaseMessage message) {
      var lock = callbacks.readLock();
      lock.lock();
      try {
        try {
          if (!stopping) {
            Optional<EventIF> event = filterEventMessageEvent(message);
            if (event.isPresent()) {
              processIncoming(event.get(), relay);
            }
          }
        } finally {
          lock.unlock();
        }
      } catch (NostrCheckedException error) {
        onError(Operators.onOperatorError(upstream(), error, message, currentContext()));
      }
    }

    @Override
    protected void hookOnError(@NonNull Throwable error) {
      log.error("Relay subscription failed for {}", relay, error);
    }
  }
}
