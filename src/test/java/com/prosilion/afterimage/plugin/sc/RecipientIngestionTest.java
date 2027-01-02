package com.prosilion.afterimage.plugin.sc;

import com.prosilion.afterimage.plugin.BadgeSetsEventKindPlugin;
import com.prosilion.afterimage.plugin.FollowSetsEventKindPlugin;
import com.prosilion.afterimage.plugin.UniversalVoteEventKindPlugin;
import com.prosilion.afterimage.plugin.BadgeAwardReputationEventKindTypePlugin;
import com.prosilion.afterimage.service.CacheBadgeDefinitionReputationEventServiceIF;
import com.prosilion.afterimage.service.CacheBadgeSetsEventServiceIF;
import com.prosilion.afterimage.service.CacheFollowSetsEventServiceIF;
import com.prosilion.afterimage.service.RecipientUpdateLock;
import com.prosilion.nostr.NostrException;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.EventIF;
import com.prosilion.nostr.event.FollowSetsEvent;
import com.prosilion.nostr.event.GenericEventRecord;
import com.prosilion.nostr.event.curated.BadgeDefinitionReputationEvent;
import com.prosilion.nostr.event.curated.BadgeSetsEvent;
import com.prosilion.nostr.event.curated.CuratedBadgeAwardCanonicalEvent;
import com.prosilion.nostr.event.internal.Relay;
import com.prosilion.nostr.tag.AddressTag;
import com.prosilion.nostr.tag.EventTag;
import com.prosilion.nostr.tag.IdentifierTag;
import com.prosilion.nostr.tag.PubKeyTag;
import com.prosilion.nostr.user.Identity;
import com.prosilion.nostr.user.NostrCheckedException;
import com.prosilion.nostr.user.PublicKey;
import com.prosilion.superconductor.autoconfigure.curation.service.event.definition.CacheCuratedBadgeDefinitionGenericEventService;
import com.prosilion.superconductor.base.cache.CacheServiceIF;
import com.prosilion.superconductor.base.service.event.DeleteEventServiceIF;
import com.prosilion.superconductor.base.service.event.plugin.EventPlugin;
import com.prosilion.superconductor.base.service.request.subscriber.NotifierService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class RecipientIngestionTest {
  private final RecipientUpdateLock lock = new RecipientUpdateLock();
  private final Identity identity = Identity.generateRandomIdentity();
  private final PubKeyTag recipient = new PubKeyTag(identity.getPublicKey());
  private final Relay relay = new Relay("ws://localhost:5556");
  private final Relay remote = new Relay("ws://localhost:5557");
  private final CacheServiceIF cache = mock(CacheServiceIF.class);
  private final CacheFollowSetsEventServiceIF followSetsCache = mock(CacheFollowSetsEventServiceIF.class);
  private final CacheBadgeSetsEventServiceIF badgeSetsCache = mock(CacheBadgeSetsEventServiceIF.class);
  private final CacheBadgeDefinitionReputationEventServiceIF definitions = mock(CacheBadgeDefinitionReputationEventServiceIF.class);
  private final EventPlugin eventPlugin = mock(EventPlugin.class);
  private final BadgeAwardReputationEventKindTypePlugin reputation = mock(BadgeAwardReputationEventKindTypePlugin.class);
  private final BadgeSetsEventKindPlugin badgeSets = new BadgeSetsEventKindPlugin(
     identity, relay.getUrl(), badgeSetsCache, mock(DeleteEventServiceIF.class), eventPlugin);
  private final FollowSetsEventKindPlugin followSetsEventKindPlugin = new FollowSetsEventKindPlugin(
     identity, relay.getUrl(), mock(NotifierService.class), eventPlugin, followSetsCache,
     badgeSetsCache, definitions, badgeSets, reputation, cache, lock);
  private final BadgeDefinitionReputationEvent definition = mock(BadgeDefinitionReputationEvent.class);
  private final AddressTag definitionAddress = new AddressTag(Kind.BADGE_DEFINITION_EVENT,
     identity.getPublicKey(), new IdentifierTag("definition"), relay);

  @BeforeEach
  void setUp() {
    when(definition.asAddressableEventAddressTag()).thenReturn(definitionAddress);
  }

  @Test
  void bothIngestionPathsSerializeReadsForTheSameRecipientOnly() throws Exception {
    UniversalVoteEventKindPlugin votes = new UniversalVoteEventKindPlugin(
       relay.getUrl(), mock(CacheCuratedBadgeDefinitionGenericEventService.class), followSetsEventKindPlugin,
       eventPlugin, identity, cache, lock);
    String rawId = "1".repeat(64);
    EventIF vote = mock(EventIF.class);
    when(vote.getId()).thenReturn(rawId);
    when(vote.requireFirstTag(PubKeyTag.class)).thenReturn(recipient);
    AddressTag sameAddress = badgeSetAddress("same");
    AddressTag otherAddress = badgeSetAddress("other");
    EventIF sameRecipient = incomingEvent(new PublicKey(identity.getPublicKey().toHexString()), sameAddress);
    EventIF otherRecipient = incomingEvent(Identity.generateRandomIdentity().getPublicKey(), otherAddress);
    CountDownLatch voteReading = new CountDownLatch(1);
    CountDownLatch finishVote = new CountDownLatch(1);
    when(cache.getEventsByKindAndPubKeyTagAndEventTag(
       Kind.CURATION_SETS_BADGE_AWARD_EVENT, recipient, new EventTag(rawId, relay.getUrl())))
       .thenAnswer(invocation -> {
         voteReading.countDown();
         assertTrue(finishVote.await(5, TimeUnit.SECONDS));
         throw new NostrException("stop after lookup");
       });

    FutureTask<NostrException> sameUpdate = new FutureTask<>(
       () -> assertThrows(NostrException.class, () -> followSetsEventKindPlugin.processIncomingEvent(sameRecipient, remote)));
    Thread sameThread = Thread.ofVirtual().unstarted(sameUpdate);
    try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
      Future<NostrException> firstUpdate = executor.submit(
         () -> assertThrows(NostrException.class, () -> votes.processIncomingEvent(vote, relay)));
      try {
        assertTrue(voteReading.await(5, TimeUnit.SECONDS));
        sameThread.start();
        await().atMost(Duration.ofSeconds(2)).until(
           () -> sameThread.getState() == Thread.State.WAITING || sameUpdate.isDone());
        executor.submit(() -> assertThrows(NostrException.class, () -> followSetsEventKindPlugin.processIncomingEvent(otherRecipient, remote)))
           .get(2, TimeUnit.SECONDS);
        verify(badgeSetsCache).getByExpanded(otherAddress);
        verify(badgeSetsCache, never()).getByExpanded(sameAddress);
      } finally {
        finishVote.countDown();
      }
      firstUpdate.get(2, TimeUnit.SECONDS);
      sameUpdate.get(2, TimeUnit.SECONDS);
      verify(badgeSetsCache).getByExpanded(sameAddress);
    }
  }

  @Test
  void overlappingRemoteSnapshotPreservesOmittedVotesAndScoresOnlyNewVotes() throws NostrCheckedException {
    CuratedBadgeAwardCanonicalEvent localA = award("1", "a", relay);
    CuratedBadgeAwardCanonicalEvent localB = award("2", "b", relay);
    CuratedBadgeAwardCanonicalEvent remoteA = award("3", "a", remote);
    CuratedBadgeAwardCanonicalEvent remoteC = award("4", "c", remote);
    CuratedBadgeAwardCanonicalEvent remoteDuplicateC = award("5", "c", remote);
    BadgeSetsEvent stored = new BadgeSetsEvent(identity, definition, List.of(localA, localB), relay);
    FollowSetsEvent current = new FollowSetsEvent(identity, stored, relay);
    FollowSetsEvent incoming = remoteFollowSets(List.of(remoteA, remoteC, remoteDuplicateC));
    when(followSetsCache.getBy(recipient)).thenReturn(List.of(current));
    when(eventPlugin.processIncomingEvent(any(EventIF.class), any(Relay.class)))
       .thenAnswer(invocation -> Optional.of(invocation.getArgument(0, EventIF.class).asGenericEventRecord()));

    Optional<GenericEventRecord> saved = followSetsEventKindPlugin.processIncomingEvent(incoming, remote);

    ArgumentCaptor<BadgeSetsEvent> merged = ArgumentCaptor.forClass(BadgeSetsEvent.class);
    ArgumentCaptor<FollowSetsEvent> next = ArgumentCaptor.forClass(FollowSetsEvent.class);
    verify(eventPlugin).processIncomingEvent(merged.capture(), eq(remote));
    verify(eventPlugin).processIncomingEvent(next.capture(), eq(relay));
    assertEquals(List.of(localA, localB, remoteC), merged.getValue().getCuratedBadgeAwardCanonicalEventList());
    assertEquals(List.of(merged.getValue()), next.getValue().getBadgeSetsEventList());
    verify(reputation).scoreAddedVotes(next.getValue(), Map.of(definitionAddress, List.of(remoteC)), remote);

    when(followSetsCache.getBy(recipient)).thenReturn(List.of(next.getValue()));
    assertEquals(saved, followSetsEventKindPlugin.processIncomingEvent(incoming, remote));
    verifyNoMoreInteractions(eventPlugin, reputation);
  }

  @Test
  void directVoteIsNotScoredAgainAfterItsRemoteWrapperWasCommitted() throws NostrCheckedException {
    CuratedBadgeAwardCanonicalEvent remoteA = award("1", "a", remote);
    CuratedBadgeAwardCanonicalEvent localA = award("2", "a", relay);
    FollowSetsEvent incoming = remoteFollowSets(List.of(remoteA));
    when(eventPlugin.processIncomingEvent(any(EventIF.class), any(Relay.class)))
       .thenAnswer(invocation -> Optional.of(invocation.getArgument(0, EventIF.class).asGenericEventRecord()));

    Optional<GenericEventRecord> saved = followSetsEventKindPlugin.processIncomingEvent(incoming, remote);
    ArgumentCaptor<FollowSetsEvent> next = ArgumentCaptor.forClass(FollowSetsEvent.class);
    verify(eventPlugin).processIncomingEvent(next.capture(), eq(relay));
    when(followSetsCache.getBy(recipient)).thenReturn(List.of(next.getValue()));
    when(definitions.findByMatching(localA)).thenReturn(List.of(definition));

    assertEquals(saved, followSetsEventKindPlugin.processIncomingCuratedBadgeAwardCanonicalEvent(localA, relay));
    verify(eventPlugin, times(1)).processIncomingEvent(any(BadgeSetsEvent.class), eq(remote));
    verify(reputation).scoreAddedVotes(next.getValue(), Map.of(definitionAddress, List.of(remoteA)), remote);
    verifyNoMoreInteractions(eventPlugin, reputation);
  }

  private FollowSetsEvent remoteFollowSets(List<CuratedBadgeAwardCanonicalEvent> awards) throws NostrCheckedException {
    Identity upstream = Identity.generateRandomIdentity();
    BadgeSetsEvent published = new BadgeSetsEvent(upstream, definition, awards, remote);
    when(badgeSetsCache.getByExpanded(published.asAddressableEventAddressTag())).thenReturn(Optional.of(published));
    return new FollowSetsEvent(upstream, published, remote);
  }

  private CuratedBadgeAwardCanonicalEvent award(String wrapper, String original, Relay source) {
    CuratedBadgeAwardCanonicalEvent award = mock(CuratedBadgeAwardCanonicalEvent.class);
    when(award.getId()).thenReturn(wrapper.repeat(64));
    when(award.getEventTag()).thenReturn(new EventTag(original.repeat(64), source.getUrl()));
    when(award.getRelay()).thenReturn(Optional.of(source));
    when(award.getAwardRecipientPublicKey()).thenReturn(identity.getPublicKey());
    return award;
  }

  private AddressTag badgeSetAddress(String name) {
    return new AddressTag(Kind.BADGE_SETS_EVENT, identity.getPublicKey(), new IdentifierTag(name), remote);
  }

  private EventIF incomingEvent(PublicKey recipientKey, AddressTag address) {
    EventIF event = mock(EventIF.class);
    when(event.requireFirstTag(PubKeyTag.class)).thenReturn(new PubKeyTag(recipientKey));
    when(event.getTypeSpecificTags(AddressTag.class)).thenReturn(List.of(address));
    return event;
  }
}
