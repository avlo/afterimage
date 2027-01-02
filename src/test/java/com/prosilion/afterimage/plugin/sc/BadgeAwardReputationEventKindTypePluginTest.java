package com.prosilion.afterimage.plugin.sc;

import com.prosilion.afterimage.plugin.BadgeAwardReputationEventKindTypePlugin;
import com.prosilion.afterimage.service.CacheFollowSetsEventServiceIF;
import com.prosilion.afterimage.service.ReputationCalculationServiceIF;
import com.prosilion.nostr.NostrException;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.FollowSetsEvent;
import com.prosilion.nostr.event.GenericEventRecord;
import com.prosilion.nostr.event.curated.BadgeAwardReputationEvent;
import com.prosilion.nostr.event.curated.BadgeDefinitionReputationEvent;
import com.prosilion.nostr.event.curated.BadgeSetsEvent;
import com.prosilion.nostr.event.curated.CuratedBadgeAwardCanonicalEvent;
import com.prosilion.nostr.event.internal.Relay;
import com.prosilion.nostr.tag.AddressTag;
import com.prosilion.nostr.tag.IdentifierTag;
import com.prosilion.nostr.tag.RelayTag;
import com.prosilion.nostr.user.Identity;
import com.prosilion.nostr.user.NostrCheckedException;
import com.prosilion.superconductor.base.service.event.DeleteEventServiceIF;
import com.prosilion.superconductor.base.service.event.plugin.kind.type.EventKindTypePluginIF;
import com.prosilion.superconductor.base.service.request.subscriber.NotifierService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class BadgeAwardReputationEventKindTypePluginTest {
  private final Identity identity = Identity.generateRandomIdentity();
  private final Relay relay = new Relay("ws://localhost:5556");
  private final AddressTag address = new AddressTag(Kind.BADGE_DEFINITION_EVENT, identity.getPublicKey(),
     new IdentifierTag("test-badge"), relay);
  private final FollowSetsEvent followSets = mock(FollowSetsEvent.class);
  private final CuratedBadgeAwardCanonicalEvent firstVote = mock(CuratedBadgeAwardCanonicalEvent.class);
  private final BadgeAwardReputationEvent previous = mock(BadgeAwardReputationEvent.class);
  private final BadgeAwardReputationEvent replacement = mock(BadgeAwardReputationEvent.class);
  private final ReputationCalculationServiceIF calculator = mock(ReputationCalculationServiceIF.class);
  private final EventKindTypePluginIF persistence = mock(EventKindTypePluginIF.class);
  private final DeleteEventServiceIF deletion = mock(DeleteEventServiceIF.class);
  private BadgeAwardReputationEventKindTypePlugin plugin;

  @BeforeEach
  void setUp() throws NostrCheckedException {
    CacheFollowSetsEventServiceIF cache = mock(CacheFollowSetsEventServiceIF.class);
    BadgeDefinitionReputationEvent definition = mock(BadgeDefinitionReputationEvent.class);
    BadgeSetsEvent badgeSets = mock(BadgeSetsEvent.class);

    when(cache.getBadgeAwardReputationEvents(followSets)).thenReturn(List.of(previous));
    when(followSets.getAwardRecipientPublicKey()).thenReturn(identity.getPublicKey());
    when(followSets.getBadgeSetsEventList()).thenReturn(List.of(badgeSets));
    when(badgeSets.getBadgeDefinitionReputationEvent()).thenReturn(definition);
    when(definition.asAddressableEventAddressTag()).thenReturn(address);
    when(previous.getAddressTag()).thenReturn(address);
    when(calculator.calculateReputationEventRxR(identity.getPublicKey(), previous, List.of(), List.of(firstVote)))
       .thenReturn(replacement);
    plugin = new BadgeAwardReputationEventKindTypePlugin(relay.getUrl(), identity,
       mock(NotifierService.class), persistence, calculator, cache, deletion);
  }

  @Test
  void retiresPreviousScoreOnlyAfterSavingReplacement() throws NostrCheckedException {
    GenericEventRecord saved = mock(GenericEventRecord.class);
    when(previous.getId()).thenReturn("previous");
    when(previous.getRelayTag()).thenReturn(Optional.of(new RelayTag(relay)));
    when(saved.getId()).thenReturn("replacement");
    when(persistence.processIncomingEvent(replacement, relay)).thenReturn(Optional.of(saved));

    plugin.scoreAddedVotes(followSets, Map.of(address, List.of(firstVote)), relay);

    InOrder order = inOrder(persistence, deletion);
    order.verify(persistence).processIncomingEvent(replacement, relay);
    order.verify(deletion).processIncomingEvent(previous, relay);
  }

  @Test
  void leavesPreviousScoreInPlaceWhenReplacementIsNotSaved() throws NostrCheckedException {
    when(persistence.processIncomingEvent(replacement, relay)).thenReturn(Optional.empty());

    assertThrows(NostrException.class, () -> plugin.scoreAddedVotes(followSets, Map.of(address, List.of(firstVote)), relay));
    verifyNoInteractions(deletion);
  }

  @Test
  void doesNotDeleteAnIdenticalReplacement() throws NostrCheckedException {
    GenericEventRecord saved = mock(GenericEventRecord.class);
    when(previous.getId()).thenReturn("same");
    when(saved.getId()).thenReturn("same");
    when(persistence.processIncomingEvent(replacement, relay)).thenReturn(Optional.of(saved));

    plugin.scoreAddedVotes(followSets, Map.of(address, List.of(firstVote)), relay);
    verifyNoInteractions(deletion);
  }

  @Test
  void appliesTwoNewVotesBeforePublishingOneReplacement() throws NostrCheckedException {
    CuratedBadgeAwardCanonicalEvent secondVote = mock(CuratedBadgeAwardCanonicalEvent.class);
    BadgeAwardReputationEvent finalScore = mock(BadgeAwardReputationEvent.class);
    GenericEventRecord saved = mock(GenericEventRecord.class);
    when(previous.getId()).thenReturn("previous");
    when(previous.getRelayTag()).thenReturn(Optional.of(new RelayTag(relay)));
    when(saved.getId()).thenReturn("final");
    when(calculator.calculateReputationEventRxR(identity.getPublicKey(), replacement, List.of(), List.of(secondVote)))
       .thenReturn(finalScore);
    when(persistence.processIncomingEvent(finalScore, relay)).thenReturn(Optional.of(saved));

    plugin.scoreAddedVotes(followSets, Map.of(address, List.of(firstVote, secondVote)), relay);

    InOrder order = inOrder(calculator, persistence, deletion);
    order.verify(calculator).calculateReputationEventRxR(identity.getPublicKey(), previous, List.of(), List.of(firstVote));
    order.verify(calculator).calculateReputationEventRxR(identity.getPublicKey(), replacement, List.of(), List.of(secondVote));
    order.verify(persistence).processIncomingEvent(finalScore, relay);
    order.verify(deletion).processIncomingEvent(previous, relay);
    order.verifyNoMoreInteractions();
  }
}
