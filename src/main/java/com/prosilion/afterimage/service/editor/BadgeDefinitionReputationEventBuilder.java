package com.prosilion.afterimage.service.editor;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.GenericEventRecord;
import com.prosilion.nostr.event.curated.BadgeDefinitionReputationEvent;
import com.prosilion.nostr.event.curated.CuratedFormulaEvent;
import com.prosilion.nostr.tag.AddressTag;
import com.prosilion.nostr.tag.BaseTag;
import com.prosilion.nostr.tag.ExternalIdentityTag;
import com.prosilion.nostr.tag.PubKeyTag;
import com.prosilion.nostr.user.Identity;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static com.prosilion.afterimage.enums.AfterimageKindType.BADGE_DEFINITION_REPUTATION_EXTERNAL_IDENTITY_TAG;
import static com.prosilion.afterimage.service.editor.EventWire.invalid;

@Service
public class BadgeDefinitionReputationEventBuilder {
  private static final Kind KIND = Kind.BADGE_DEFINITION_EVENT;
  private final EditorEvents editorEvents;
  private final CuratedFormulaEventBuilder curatedFormulaEventBuilder;
  private final Identity afterimageInstanceIdentity;

  public BadgeDefinitionReputationEventBuilder(
     EditorEvents editorEvents,
     CuratedFormulaEventBuilder curatedFormulaEventBuilder,
     @Qualifier("afterimageInstanceIdentity") Identity afterimageInstanceIdentity) {
    this.editorEvents = editorEvents;
    this.curatedFormulaEventBuilder = curatedFormulaEventBuilder;
    this.afterimageInstanceIdentity = afterimageInstanceIdentity;
  }

  public record Draft(String pubkey, String identifier, List<String> curatedFormulaIds) {}
  public record Submission(Draft draft, JsonNode event) {}

  public List<EditorEvents.Candidate> list() {
    return editorEvents.local(KIND, event -> event.getTypeSpecificTags(ExternalIdentityTag.class)
       .contains(BADGE_DEFINITION_REPUTATION_EXTERNAL_IDENTITY_TAG), event -> false);
  }

  public ObjectNode prepare(Draft draft) {
    Map<AddressTag, CuratedFormulaEvent> resolved = resolve(draft);
    ObjectNode prepared = prepare(draft, EventWire.now(), resolved);
    return prepared;
  }

  public ObjectNode create(Submission submission) {
    if (submission == null || submission.event() == null) {
      throw invalid("Submit a signed reputation definition");
    }
    Draft draft = submission.draft();
    Map<AddressTag, CuratedFormulaEvent> selected = resolve(draft);
    GenericEventRecord record = EventWire.signed(submission.event(),
       prepare(draft, submission.event().path("created_at").asLong(), selected));
    return EventWire.wire(editorEvents.publish(new BadgeDefinitionReputationEvent(record, selected::get)));
  }

  private ObjectNode prepare(Draft draft, long time, Map<AddressTag, CuratedFormulaEvent> selected) {
    List<BaseTag> tags = new ArrayList<>(editorEvents.baseTags(draft.identifier()));
    tags.addAll(selected.keySet());
    tags.add(new PubKeyTag(afterimageInstanceIdentity.getPublicKey()));
    tags.add(BADGE_DEFINITION_REPUTATION_EXTERNAL_IDENTITY_TAG);
    String content = selected.values().stream().map(formula -> " " + formula.getFormula() + " ("
       + formula.getSetsPairedEvent().getDefinitionEventIdentifierTag().getUuid() + ")")
       .collect(Collectors.joining("", "BadgeDefinitionReputationEvent CuratedFormulaEvent(s) operator(s) default content: "
          + draft.identifier() + " == (previous)" + draft.identifier(), ""));
    return EventWire.unsigned(draft.pubkey(), time, KIND, tags, content);
  }

  private Map<AddressTag, CuratedFormulaEvent> resolve(Draft draft) {
    if (draft == null || draft.curatedFormulaIds() == null || draft.curatedFormulaIds().isEmpty()
       || draft.curatedFormulaIds().size() > 20) {
      throw invalid("Select one to twenty local curated formulas");
    }
    Map<AddressTag, CuratedFormulaEvent> selected = new LinkedHashMap<>();
    for (String id : draft.curatedFormulaIds()) {
      CuratedFormulaEvent formula = curatedFormulaEventBuilder.requireLocal(id);
      if (selected.putIfAbsent(editorEvents.reference(formula, null), formula) != null) {
        throw invalid("Select distinct curated formulas");
      }
    }
    long distinct = selected.values().stream().map(event -> event.getSetsPairedEvent()
       .getDefinitionEventIdentifierTag()).distinct().count();
    if (distinct != selected.size()) {
      throw invalid("Select formulas with distinct identifiers");
    }
    return selected;
  }
}
