package com.prosilion.afterimage.service.event.plugin.sc;

import com.prosilion.afterimage.service.RecipientUpdateLock;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.EventIF;
import com.prosilion.nostr.event.FollowSetsEvent;
import com.prosilion.nostr.event.GenericEventRecord;
import com.prosilion.nostr.event.curated.BadgeDefinitionReputationEvent;
import com.prosilion.nostr.event.curated.BadgeSetsEvent;
import com.prosilion.nostr.event.curated.CuratedBadgeAwardCanonicalEvent;
import com.prosilion.nostr.event.internal.Relay;
import com.prosilion.nostr.tag.AddressTag;
import com.prosilion.nostr.tag.IdentifierTag;
import com.prosilion.nostr.tag.PubKeyTag;
import com.prosilion.nostr.user.Identity;
import com.prosilion.nostr.user.PublicKey;
import com.prosilion.superconductor.autoconfigure.curation.service.CacheBadgeDefinitionReputationEventServiceIF;
import com.prosilion.superconductor.autoconfigure.curation.service.CacheBadgeSetsEventServiceIF;
import com.prosilion.superconductor.autoconfigure.curation.service.event.award.CacheCuratedBadgeAwardCanonicalEventService;
import com.prosilion.superconductor.autoconfigure.curation.service.event.definition.CacheCuratedBadgeDefinitionGenericEventService;
import com.prosilion.superconductor.autoconfigure.curation.service.event.sets.CacheFollowSetsEventService;
import com.prosilion.superconductor.base.cache.CacheServiceIF;
import com.prosilion.superconductor.base.service.event.plugin.EventPlugin;
import com.prosilion.superconductor.base.service.request.subscriber.NotifierService;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class RecipientIngestionTest {
  private final RecipientUpdateLock lock = new RecipientUpdateLock();
  private final Identity identity = Identity.generateRandomIdentity();
  private final Relay relay = new Relay("ws://localhost:5556");
  private final CacheServiceIF cache = mock(CacheServiceIF.class);
  private final CacheFollowSetsEventService followSetsCache = mock(CacheFollowSetsEventService.class);
  private final CacheBadgeSetsEventServiceIF badgeSetsCache = mock(CacheBadgeSetsEventServiceIF.class);
  private final EventPlugin eventPlugin = mock(EventPlugin.class);
  private final BadgeAwardReputationEventKindTypePlugin reputation = mock(BadgeAwardReputationEventKindTypePlugin.class);
  private final FollowSetsEventKindPlugin followSets = new FollowSetsEventKindPlugin(
     identity, relay.getUrl(), mock(NotifierService.class), eventPlugin, followSetsCache,
     badgeSetsCache, mock(CacheBadgeDefinitionReputationEventServiceIF.class),
     mock(BadgeSetsEventKindPlugin.class), reputation, cache, lock);

  @Test
  void bothIngestionPathsSerializeReadsForTheSameRecipientOnly() throws Exception {
    UniversalVoteEventKindPlugin votes = new UniversalVoteEventKindPlugin(
       relay.getUrl(), mock(CacheCuratedBadgeDefinitionGenericEventService.class), followSets,
       eventPlugin, identity, mock(CacheCuratedBadgeAwardCanonicalEventService.class), followSetsCache,
       cache, lock);

    EventIF vote = incomingEvent("vote", identity.getPublicKey());
    EventIF sameRecipient = incomingEvent("same", new PublicKey(identity.getPublicKey().toHexString()));
    EventIF otherRecipient = incomingEvent("other", Identity.generateRandomIdentity().getPublicKey());
    Optional<GenericEventRecord> existing = Optional.of(mock(GenericEventRecord.class));
    CountDownLatch voteReading = new CountDownLatch(1);
    CountDownLatch finishVote = new CountDownLatch(1);
    when(vote.asGenericEventRecord()).thenReturn(existing.orElseThrow());
    when(cache.getEventByEventId("vote")).thenAnswer(invocation -> {
      voteReading.countDown();
      assertTrue(finishVote.await(5, TimeUnit.SECONDS));
      return existing;
    });
    when(cache.getEventByEventId("same")).thenReturn(existing);
    when(cache.getEventByEventId("other")).thenReturn(existing);

    var sameUpdate = new FutureTask<>(() -> followSets.processIncomingEvent(sameRecipient, relay));
    Thread sameThread = Thread.ofVirtual().unstarted(sameUpdate);
    try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
      var firstUpdate = executor.submit(() -> votes.processIncomingEvent(vote, relay));
      try {
        assertTrue(voteReading.await(5, TimeUnit.SECONDS));
        sameThread.start();
        await().atMost(Duration.ofSeconds(2)).until(
           () -> sameThread.getState() == Thread.State.WAITING || sameUpdate.isDone());
        assertEquals(existing, executor.submit(() -> followSets.processIncomingEvent(otherRecipient, relay))
           .get(2, TimeUnit.SECONDS));
        verify(cache, never()).getEventByEventId("same");
      } finally {
        finishVote.countDown();
      }
      assertEquals(existing, firstUpdate.get(2, TimeUnit.SECONDS));
      assertEquals(existing, sameUpdate.get(2, TimeUnit.SECONDS));
      verify(cache).getEventByEventId("same");
    }
  }

  @Test
  void delayedFollowSetsWithAnEarlierSubsetOfAwardsDoesNotReplaceCurrentState() {
    BadgeDefinitionReputationEvent definition = mock(BadgeDefinitionReputationEvent.class);
    AddressTag definitionAddress = new AddressTag(Kind.BADGE_DEFINITION_EVENT,
       identity.getPublicKey(), new IdentifierTag("definition"), relay);
    when(definition.asAddressableEventAddressTag()).thenReturn(definitionAddress);

    CuratedBadgeAwardCanonicalEvent first = award("first");
    CuratedBadgeAwardCanonicalEvent second = award("second");
    BadgeSetsEvent earlierBadges = badgeSets("earlier", definition, List.of(first));
    BadgeSetsEvent currentBadges = badgeSets("current", definition, List.of(first, second));
    FollowSetsEvent earlier = new FollowSetsEvent(identity, earlierBadges, relay);
    FollowSetsEvent current = new FollowSetsEvent(identity, currentBadges, relay);

    when(badgeSetsCache.getByExpanded(earlierBadges.asAddressableEventAddressTag()))
       .thenReturn(Optional.of(earlierBadges));
    when(followSetsCache.getBy(new PubKeyTag(identity.getPublicKey()))).thenReturn(List.of(current));

    assertEquals(Optional.of(current.asGenericEventRecord()), followSets.processIncomingEvent(earlier, relay));
    verifyNoInteractions(eventPlugin, reputation);
  }

  private CuratedBadgeAwardCanonicalEvent award(String id) {
    CuratedBadgeAwardCanonicalEvent award = mock(CuratedBadgeAwardCanonicalEvent.class);
    when(award.getId()).thenReturn(id);
    when(award.getAwardRecipientPublicKey()).thenReturn(identity.getPublicKey());
    return award;
  }

  private BadgeSetsEvent badgeSets(String name, BadgeDefinitionReputationEvent definition,
                                  List<CuratedBadgeAwardCanonicalEvent> awards) {
    BadgeSetsEvent badgeSets = mock(BadgeSetsEvent.class);
    when(badgeSets.asAddressableEventAddressTag()).thenReturn(new AddressTag(Kind.BADGE_SETS_EVENT,
       identity.getPublicKey(), new IdentifierTag(name), relay));
    when(badgeSets.getBadgeDefinitionReputationEvent()).thenReturn(definition);
    when(badgeSets.getCuratedBadgeAwardCanonicalEventList()).thenReturn(awards);
    return badgeSets;
  }

  private EventIF incomingEvent(String id, PublicKey recipient) {
    EventIF event = mock(EventIF.class);
    when(event.getId()).thenReturn(id);
    when(event.requireFirstTag(PubKeyTag.class)).thenReturn(new PubKeyTag(recipient));
    return event;
  }
}
