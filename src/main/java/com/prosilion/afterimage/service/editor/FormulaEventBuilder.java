package com.prosilion.afterimage.service.editor;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.prosilion.afterimage.service.editor.EditorEvents.Selection;
import com.prosilion.nostr.NostrException;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.BadgeDefinitionGenericEvent;
import com.prosilion.nostr.event.FormulaEvent;
import com.prosilion.nostr.event.GenericEventRecord;
import com.prosilion.nostr.event.curated.CuratedFormulaEvent;
import com.prosilion.nostr.event.internal.Relay;
import com.prosilion.nostr.tag.AddressTag;
import com.prosilion.nostr.tag.BaseTag;
import com.prosilion.nostr.tag.ExternalIdentityTag;
import com.prosilion.nostr.tag.IdentifierTag;
import com.prosilion.nostr.tag.ReferenceTag;
import com.prosilion.nostr.user.Identity;
import com.prosilion.nostr.user.NostrCheckedException;
import com.prosilion.superconductor.base.service.event.plugin.EventPlugin;
import com.prosilion.superconductor.base.service.event.plugin.EventPluginIF;
import lombok.NonNull;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.util.ArrayList;
import java.util.List;
import static com.prosilion.afterimage.enums.AfterimageKindType.BADGE_DEFINITION_REPUTATION_EXTERNAL_IDENTITY_TAG;
import static com.prosilion.afterimage.service.editor.EventWire.invalid;

@Service
public class FormulaEventBuilder {
  private final Identity afterimageInstanceIdentity;
  private final EditorEvents editorEvents;
  private final EventPluginIF eventPluginIF;
  private final Relay afterimageRelay;

  public FormulaEventBuilder(
     @Qualifier("afterimageInstanceIdentity") Identity afterimageInstanceIdentity,
     @Qualifier("afterimageRelayUrl") String afterimageRelayUrl,
     EditorEvents editorEvents,
     EventPlugin eventPluginIF) {
    this.afterimageInstanceIdentity = afterimageInstanceIdentity;
    this.afterimageRelay = new Relay(afterimageRelayUrl);
    this.editorEvents = editorEvents;
    this.eventPluginIF = eventPluginIF;
  }

  public record Draft(String pubkey, String identifier, String formula, EditorEvents.Selection badge) {
  }

  public record Submission(Draft draft, JsonNode event) {
  }

  public List<EditorEvents.Candidate> list() {
    return editorEvents.local(Kind.ARBITRARY_CUSTOM_APP_DATA, FormulaEventBuilder::isFormula, event -> false);
  }

  public List<EditorEvents.Candidate> candidateBadgeDefinitionEvents() {
    return editorEvents.local(Kind.BADGE_DEFINITION_EVENT, FormulaEventBuilder::isGenericBadge, event -> false);
  }

  public EditorEvents.SearchResults searchResultsBadgeDefinitionEvents(List<String> relays) {
    return editorEvents.search(relays, Kind.BADGE_DEFINITION_EVENT, FormulaEventBuilder::isGenericBadge);
  }

  public EditorEvents.SearchResults searchFormulas(List<String> relays) {
    return editorEvents.search(relays, Kind.ARBITRARY_CUSTOM_APP_DATA, FormulaEventBuilder::isFormula);
  }

  public ObjectNode prepare(Draft draft) {
    long now = EventWire.now();
    BadgeDefinitionGenericEvent badge = resolveBadge(draft);
    ObjectNode prepare = prepare(draft, now, badge);
    return prepare;
  }

  public ObjectNode create(Submission submission) throws NostrCheckedException {
    if (submission == null || submission.event() == null) {
      throw invalid("Submit a signed formula");
    }
    Draft draft = submission.draft();
    BadgeDefinitionGenericEvent badgeDefinitionGenericEvent = resolveBadge(draft);
    GenericEventRecord badgeDefinitionGenericEventGER = EventWire.signed(submission.event(),
       prepare(draft, submission.event().path("created_at").asLong(), badgeDefinitionGenericEvent));

    FormulaEvent formulaEvent = new FormulaEvent(badgeDefinitionGenericEventGER, address -> badgeDefinitionGenericEvent);
    GenericEventRecord publishedFormulaEventGER = editorEvents.publish(formulaEvent);
    ObjectNode formulaEventObjectNode = EventWire.wire(publishedFormulaEventGER);

    CuratedFormulaEvent curatedFormulaEvent = new CuratedFormulaEvent(
       afterimageInstanceIdentity,
       formulaEvent,
       new ReferenceTag(formulaEvent.getRelay().orElseThrow().getUrl()),
       afterimageRelay);
    
    eventPluginIF.processIncomingEvent(curatedFormulaEvent.asGenericEventRecord(), afterimageRelay);
    return formulaEventObjectNode;
  }

  private ObjectNode prepare(Draft draft, long time, BadgeDefinitionGenericEvent badgeDefinitionGenericEvent) {
    List<BaseTag> baseTags = editorEvents.baseTags(draft.identifier());
    List<BaseTag> tags = new ArrayList<>(baseTags);

    String draftedBadge = editorEvents.source(draft.badge());
    tags.add(editorEvents.reference(badgeDefinitionGenericEvent, draftedBadge));

    String submitterPublicKey = draft.pubkey();
    String formula = checkedFormula(draft.formula());
    ObjectNode unsignedFormulaEvent = EventWire.unsigned(submitterPublicKey, time, Kind.ARBITRARY_CUSTOM_APP_DATA, tags, formula);
    return unsignedFormulaEvent;
  }

  private BadgeDefinitionGenericEvent resolveBadge(@NonNull Draft draft) {
    Selection selection = draft.badge();
    editorEvents.source(selection);
    GenericEventRecord resolvedGER = editorEvents.resolve(selection, Kind.BADGE_DEFINITION_EVENT);
    BadgeDefinitionGenericEvent badgeDefinitionGenericEvent = genericBadge(resolvedGER);
    return badgeDefinitionGenericEvent;
  }

  static BadgeDefinitionGenericEvent genericBadge(GenericEventRecord record) {
    if (!isGenericBadge(record)) {
      throw invalid("Select a generic badge definition, not a reputation definition");
    }
    ObjectNode wire = EventWire.wire(record);
    EventWire.verify(wire);
    BadgeDefinitionGenericEvent badgeDefinitionGenericEvent = new BadgeDefinitionGenericEvent(record);
    return badgeDefinitionGenericEvent;
  }

  static boolean isGenericBadge(GenericEventRecord event) {
    return event.getKind() == Kind.BADGE_DEFINITION_EVENT
       && event.getTypeSpecificTags(IdentifierTag.class).size() == 1
       && !event.getTypeSpecificTags(ExternalIdentityTag.class).contains(BADGE_DEFINITION_REPUTATION_EXTERNAL_IDENTITY_TAG);
  }

  static boolean isFormula(GenericEventRecord event) {
    if (event.getKind() != Kind.ARBITRARY_CUSTOM_APP_DATA || event.getTypeSpecificTags(IdentifierTag.class).size() != 1) {
      return false;
    }
    List<AddressTag> addresses = event.getTypeSpecificTags(AddressTag.class);
    if (addresses.size() != 1 || addresses.getFirst().getKind() != Kind.BADGE_DEFINITION_EVENT
       || addresses.getFirst().findIdentifierTag().isEmpty()) {
      return false;
    }
    try {
      checkedFormula(event.getContent());
      return true;
    } catch (ResponseStatusException e) {
      return false;
    }
  }

  private static String checkedFormula(String formula) {
    if (formula == null || formula.isBlank() || formula.length() > 512) {
      throw invalid("Enter a formula of 1 to 512 characters");
    }
    try {
      return FormulaEvent.validate(formula, Kind.ARBITRARY_CUSTOM_APP_DATA, Kind.ARBITRARY_CUSTOM_APP_DATA);
    } catch (NostrException e) {
      throw invalid("Invalid formula expression");
    }
  }
}
