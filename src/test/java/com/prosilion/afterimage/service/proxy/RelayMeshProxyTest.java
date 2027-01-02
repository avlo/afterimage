package com.prosilion.afterimage.service.proxy;

import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.EventIF;
import com.prosilion.nostr.event.internal.Relay;
import com.prosilion.nostr.filter.Filters;
import com.prosilion.nostr.filter.event.KindFilter;
import com.prosilion.nostr.message.BaseMessage;
import com.prosilion.nostr.message.EventMessage;
import com.prosilion.nostr.user.NostrCheckedException;
import com.prosilion.superconductor.base.service.event.plugin.kind.EventKindPluginIF;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.reactivestreams.Subscription;
import reactor.core.publisher.BaseSubscriber;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class RelayMeshProxyTest {
  @Test
  void checkedProcessingFailureCancelsTheSubscription() throws NostrCheckedException {
    var plugin = mock(EventKindPluginIF.class);
    var connection = mock(RelayMeshProxy.RelayConnection.class);
    var upstream = mock(Subscription.class);
    var relay = new Relay("ws://localhost:5555");
    var filters = new Filters(new KindFilter(Kind.BADGE_AWARD_EVENT));
    var event = mock(EventIF.class);
    var message = mock(EventMessage.class);
    var subscriber = new AtomicReference<BaseSubscriber<BaseMessage>>();

    when(event.getKind()).thenReturn(Kind.BADGE_AWARD_EVENT);
    when(message.getEvent()).thenReturn(event);
    when(plugin.processIncomingEvent(event, relay)).thenThrow(new NostrCheckedException("Processing failed"));
    doAnswer(invocation -> {
      subscriber.set(invocation.getArgument(1));
      subscriber.get().onSubscribe(upstream);
      return null;
    }).when(connection).send(any(), any());

    var proxy = new RelayMeshProxy(plugin, ignored -> connection);
    try {
      proxy.activateRequestFlux(filters, relay);
      subscriber.get().onNext(message);

      verify(upstream).cancel();
      assertTrue(subscriber.get().isDisposed());
    } finally {
      proxy.dispose();
    }
  }

  @Test
  void disposeCancelsTheStreamAndWaitsForAnInFlightCallback() throws Exception {
    var plugin = mock(EventKindPluginIF.class);
    var connection = mock(RelayMeshProxy.RelayConnection.class);
    var upstream = mock(Subscription.class);
    var relay = new Relay("ws://localhost:5555");
    var filters = new Filters(new KindFilter(Kind.BADGE_AWARD_EVENT));
    var event = mock(EventIF.class);
    var message = mock(EventMessage.class);
    var subscriber = new AtomicReference<BaseSubscriber<BaseMessage>>();
    var entered = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    var closed = new CountDownLatch(1);

    when(event.getKind()).thenReturn(Kind.BADGE_AWARD_EVENT);
    when(message.getEvent()).thenReturn(event);
    when(plugin.processIncomingEvent(event, relay)).thenAnswer(invocation -> {
      entered.countDown();
      assertTrue(release.await(10, TimeUnit.SECONDS));
      return Optional.empty();
    });
    doAnswer(invocation -> {
      subscriber.set(invocation.getArgument(1));
      subscriber.get().onSubscribe(upstream);
      return null;
    }).when(connection).send(any(), any());
    doAnswer(invocation -> {
      closed.countDown();
      return null;
    }).when(connection).close();

    var proxy = new RelayMeshProxy(plugin, ignored -> connection);
    proxy.activateRequestFlux(filters, relay);
    try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
      var callback = executor.submit(() -> subscriber.get().onNext(message));
      try {
        assertTrue(entered.await(5, TimeUnit.SECONDS));
        var shutdown = executor.submit(proxy::dispose);
        assertTrue(closed.await(5, TimeUnit.SECONDS));
        verify(upstream).cancel();
        proxy.activateRequestFlux(filters, relay);
        assertThrows(TimeoutException.class, () -> shutdown.get(100, TimeUnit.MILLISECONDS));

        release.countDown();
        callback.get(5, TimeUnit.SECONDS);
        shutdown.get(5, TimeUnit.SECONDS);
      } finally {
        release.countDown();
      }
    }

    proxy.dispose();
    verify(plugin).processIncomingEvent(event, relay);
    verify(connection).send(any(), any());
    verify(connection).close();
    verifyNoMoreInteractions(connection);
  }
}
