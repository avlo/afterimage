package com.prosilion.afterimage.service.event.plugin.sc;

import com.prosilion.nostr.NostrException;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.FollowSetsEvent;
import com.prosilion.nostr.event.GenericEventRecord;
import com.prosilion.nostr.event.curated.BadgeAwardReputationEvent;
import com.prosilion.nostr.event.curated.BadgeDefinitionReputationEvent;
import com.prosilion.nostr.event.curated.BadgeSetsEvent;
import com.prosilion.nostr.event.internal.Relay;
import com.prosilion.nostr.tag.AddressTag;
import com.prosilion.nostr.tag.IdentifierTag;
import com.prosilion.nostr.tag.RelayTag;
import com.prosilion.nostr.user.Identity;
import com.prosilion.superconductor.autoconfigure.curation.service.CacheFollowSetsEventServiceIF;
import com.prosilion.superconductor.autoconfigure.curation.service.ReputationCalculationServiceIF;
import com.prosilion.superconductor.base.cache.CacheServiceIF;
import com.prosilion.superconductor.base.service.event.DeleteEventServiceIF;
import com.prosilion.superconductor.base.service.event.plugin.kind.type.EventKindTypePluginIF;
import com.prosilion.superconductor.base.service.request.subscriber.NotifierService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class BadgeAwardReputationEventKindTypePluginTest {
  private final Relay relay = new Relay("ws://localhost:5556");
  private final FollowSetsEvent followSets = mock(FollowSetsEvent.class);
  private final BadgeAwardReputationEvent previous = mock(BadgeAwardReputationEvent.class);
  private final BadgeAwardReputationEvent replacement = mock(BadgeAwardReputationEvent.class);
  private final EventKindTypePluginIF persistence = mock(EventKindTypePluginIF.class);
  private final DeleteEventServiceIF deletion = mock(DeleteEventServiceIF.class);
  private BadgeAwardReputationEventKindTypePlugin plugin;

  @BeforeEach
  void setUp() {
    Identity identity = Identity.generateRandomIdentity();
    CacheFollowSetsEventServiceIF cache = mock(CacheFollowSetsEventServiceIF.class);
    ReputationCalculationServiceIF calculator = mock(ReputationCalculationServiceIF.class);
    BadgeDefinitionReputationEvent definition = mock(BadgeDefinitionReputationEvent.class);
    BadgeSetsEvent badgeSets = mock(BadgeSetsEvent.class);
    AddressTag address = new AddressTag(Kind.BADGE_DEFINITION_EVENT, identity.getPublicKey(),
       new IdentifierTag("test-badge"), relay);

    when(cache.materialize(followSets)).thenReturn(Optional.of(followSets));
    when(cache.getBadgeAwardReputationEvents(followSets)).thenReturn(List.of(previous));
    when(followSets.getKind()).thenReturn(Kind.FOLLOW_SETS);
    when(followSets.getAwardRecipientPublicKey()).thenReturn(identity.getPublicKey());
    when(followSets.getBadgeSetsEventList()).thenReturn(List.of(badgeSets));
    when(badgeSets.getBadgeDefinitionReputationEvent()).thenReturn(definition);
    when(definition.asAddressableEventAddressTag()).thenReturn(address);
    when(previous.getAddressTag()).thenReturn(address);
    when(previous.createPrettyPrintJson()).thenReturn("{}");
    when(previous.getBadgeDefinitionEvent()).thenReturn(definition);
    when(previous.getAwardRecipientPublicKey()).thenReturn(identity.getPublicKey());
    when(replacement.getAddressTag()).thenReturn(address);
    when(calculator.calculateReputationEventRxR(identity.getPublicKey(), previous, List.of(), List.of()))
       .thenReturn(replacement);
    plugin = new BadgeAwardReputationEventKindTypePlugin(relay.getUrl(), identity,
       mock(NotifierService.class), persistence, calculator, cache, deletion, mock(CacheServiceIF.class));
  }

  @Test
  void retiresPreviousScoreOnlyAfterSavingReplacement() {
    GenericEventRecord saved = mock(GenericEventRecord.class);
    when(previous.getId()).thenReturn("previous");
    when(previous.getRelayTag()).thenReturn(Optional.of(new RelayTag(relay)));
    when(saved.getId()).thenReturn("replacement");
    when(persistence.processIncomingEvent(replacement, relay)).thenReturn(Optional.of(saved));

    assertEquals(Optional.of(saved), plugin.processIncomingEvent(followSets, relay));

    InOrder order = inOrder(persistence, deletion);
    order.verify(persistence).processIncomingEvent(replacement, relay);
    order.verify(deletion).processIncomingEvent(previous, relay);
  }

  @Test
  void leavesPreviousScoreInPlaceWhenReplacementIsNotSaved() {
    when(persistence.processIncomingEvent(replacement, relay)).thenReturn(Optional.empty());

    assertThrows(NostrException.class, () -> plugin.processIncomingEvent(followSets, relay));
    verifyNoInteractions(deletion);
  }

  @Test
  void doesNotDeleteAnIdenticalReplacement() {
    GenericEventRecord saved = mock(GenericEventRecord.class);
    when(previous.getId()).thenReturn("same");
    when(saved.getId()).thenReturn("same");
    when(persistence.processIncomingEvent(replacement, relay)).thenReturn(Optional.of(saved));

    assertEquals(Optional.of(saved), plugin.processIncomingEvent(followSets, relay));
    verifyNoInteractions(deletion);
  }
}
