package com.prosilion.afterimage.service.editor;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.prosilion.nostr.NostrException;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.BadgeDefinitionGenericEvent;
import com.prosilion.nostr.event.FormulaEvent;
import com.prosilion.nostr.event.GenericEventRecord;
import com.prosilion.nostr.tag.AddressTag;
import com.prosilion.nostr.tag.BaseTag;
import com.prosilion.nostr.tag.ExternalIdentityTag;
import com.prosilion.nostr.tag.IdentifierTag;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;

import static com.prosilion.afterimage.enums.AfterimageKindType.BADGE_DEFINITION_REPUTATION_EXTERNAL_IDENTITY_TAG;
import static com.prosilion.afterimage.service.editor.EventWire.invalid;

@Service
public class FormulaEventBuilder {
  static final Kind KIND = Kind.ARBITRARY_CUSTOM_APP_DATA;
  private final EditorEvents events;

  public FormulaEventBuilder(EditorEvents events) {
    this.events = events;
  }

  public record Draft(String pubkey, String identifier, String formula, EditorEvents.Selection badge) {}
  public record Submission(Draft draft, JsonNode event) {}

  public List<EditorEvents.Candidate> list() {
    return events.local(KIND, FormulaEventBuilder::isFormula, event -> false);
  }

  public List<EditorEvents.Candidate> badges() {
    return events.local(Kind.BADGE_DEFINITION_EVENT, FormulaEventBuilder::isGenericBadge, event -> false);
  }

  public EditorEvents.SearchResults searchBadges(List<String> relays) {
    return events.search(relays, Kind.BADGE_DEFINITION_EVENT, FormulaEventBuilder::isGenericBadge);
  }

  public EditorEvents.SearchResults searchFormulas(List<String> relays) {
    return events.search(relays, KIND, FormulaEventBuilder::isFormula);
  }

  public ObjectNode prepare(Draft draft) {
    return prepare(draft, EventWire.now(), resolveBadge(draft));
  }

  public ObjectNode create(Submission submission) {
    if (submission == null || submission.event() == null) {
      throw invalid("Submit a signed formula");
    }
    Draft draft = submission.draft();
    BadgeDefinitionGenericEvent badge = resolveBadge(draft);
    GenericEventRecord record = EventWire.signed(submission.event(),
       prepare(draft, submission.event().path("created_at").asLong(), badge));
    return EventWire.wire(events.publish(new FormulaEvent(record, address -> badge)));
  }

  FormulaEvent resolve(GenericEventRecord record) {
    if (!isFormula(record)) {
      throw invalid("Selected event is not a formula");
    }
    EventWire.verify(EventWire.wire(record));
    BadgeDefinitionGenericEvent badge = genericBadge(events.resolve(record.requireFirstTag(AddressTag.class)));
    return new FormulaEvent(record, address -> badge);
  }

  private ObjectNode prepare(Draft draft, long time, BadgeDefinitionGenericEvent badge) {
    List<BaseTag> tags = new ArrayList<>(events.baseTags(draft.identifier()));
    tags.add(events.reference(badge, events.source(draft.badge())));
    return EventWire.unsigned(draft.pubkey(), time, KIND, tags, checkedFormula(draft.formula()));
  }

  private BadgeDefinitionGenericEvent resolveBadge(Draft draft) {
    if (draft == null) {
      throw invalid("Provide formula details");
    }
    events.source(draft.badge());
    return genericBadge(events.resolve(draft.badge(), Kind.BADGE_DEFINITION_EVENT));
  }

  private static BadgeDefinitionGenericEvent genericBadge(GenericEventRecord record) {
    if (!isGenericBadge(record)) {
      throw invalid("Select a generic badge definition, not a reputation definition");
    }
    EventWire.verify(EventWire.wire(record));
    return new BadgeDefinitionGenericEvent(record);
  }

  static boolean isGenericBadge(GenericEventRecord event) {
    return event.getKind() == Kind.BADGE_DEFINITION_EVENT
       && event.getTypeSpecificTags(IdentifierTag.class).size() == 1
       && !event.getTypeSpecificTags(ExternalIdentityTag.class).contains(BADGE_DEFINITION_REPUTATION_EXTERNAL_IDENTITY_TAG);
  }

  static boolean isFormula(GenericEventRecord event) {
    if (event.getKind() != KIND || event.getTypeSpecificTags(IdentifierTag.class).size() != 1) {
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
      return FormulaEvent.validate(formula, KIND, KIND);
    } catch (NostrException e) {
      throw invalid("Invalid formula expression");
    }
  }
}
