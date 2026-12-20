package com.prosilion.afterimage.service.editor;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.prosilion.nostr.NostrException;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.AbstractSetsEvent;
import com.prosilion.nostr.event.FormulaEvent;
import com.prosilion.nostr.event.GenericEventRecord;
import com.prosilion.nostr.event.curated.CuratedFormulaEvent;
import com.prosilion.nostr.event.internal.Relay;
import com.prosilion.nostr.tag.AddressTag;
import com.prosilion.nostr.tag.EventTag;
import com.prosilion.nostr.tag.IdentifierTag;
import com.prosilion.nostr.tag.ReferenceTag;
import com.prosilion.nostr.tag.RelayTag;
import com.prosilion.nostr.user.Identity;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static com.prosilion.afterimage.service.editor.EventWire.invalid;

@Service
public class CuratedFormulaEventBuilder {
  static final Kind KIND = Kind.CURATION_SETS_FORMULA_EVENT;
  private final EditorEvents events;
  private final FormulaEventBuilder formulas;
  private final Identity identity;

  public CuratedFormulaEventBuilder(EditorEvents events, FormulaEventBuilder formulas,
      @Qualifier("afterimageInstanceIdentity") Identity identity) {
    this.events = events;
    this.formulas = formulas;
    this.identity = identity;
  }

  public record Request(EditorEvents.Selection formula, EditorEvents.Selection curatedFormula) {}

  public List<EditorEvents.Candidate> list() {
    return events.local(KIND, event -> curated(event).isPresent(), this::isLocal);
  }

  public EditorEvents.SearchResults search(List<String> relays) {
    return events.search(relays, KIND, event -> curated(event).isPresent());
  }

  synchronized ObjectNode create(Request request) {
    if (request == null || (request.formula() == null) == (request.curatedFormula() == null)) {
      throw invalid("Select one formula or one existing curation");
    }
    CuratedFormulaEvent origin = request.curatedFormula() == null ? null : required(
       events.resolve(request.curatedFormula(), KIND));
    EditorEvents.Selection selection = origin == null ? request.formula()
       : new EditorEvents.Selection(origin.getFormulaEventId(), origin.getEventTag().getRecommendedRelayUrl());
    GenericEventRecord record = events.resolve(selection, FormulaEventBuilder.KIND);
    FormulaEvent formula = formulas.resolve(record);
    if (origin != null && (!origin.getFormulaEventCreatorPublicKey().equals(formula.getPublicKey())
       || !origin.getAddressTag().equals(formula.asAddressableEventAddressTag())
       || !origin.getFormula().equals(formula.getFormula()))) {
      throw invalid("Remote curation does not match the referenced formula");
    }
    Relay local = events.localRelay();
    AddressTag address = new AddressTag(KIND, identity.getPublicKey(),
       AbstractSetsEvent.hashedAddressTag(record.requireFirstTag(AddressTag.class)), local);
    Optional<GenericEventRecord> previous = events.byAddress(address);
    if (previous.isPresent()) {
      CuratedFormulaEvent existing = required(previous.get());
      if (!existing.getFormulaEventId().equals(formula.getId()) || !isLocal(previous.get())) {
        throw new ResponseStatusException(HttpStatus.CONFLICT, "This badge already has a different local curation");
      }
      return EventWire.wire(existing);
    }
    String source = events.source(selection);
    // The constructor uses any embedded relay before its fallback. Use the relay that actually served the original.
    GenericEventRecord reference = new GenericEventRecord(record.getId(), record.getPublicKey(), record.getCreatedAt(),
       record.getKind(), record.getTags().stream().filter(tag -> !(tag instanceof RelayTag)).toList(),
       record.getContent(), record.getSignature());
    CuratedFormulaEvent wrapper = new CuratedFormulaEvent(identity, reference, new ReferenceTag(source), local);
    return EventWire.wire(events.publish(wrapper));
  }

  CuratedFormulaEvent requireLocal(String id) {
    GenericEventRecord record = events.resolve(new EditorEvents.Selection(id, null), KIND);
    if (!isLocal(record)) {
      throw invalid("Create or reuse a local curation before selecting this formula");
    }
    return required(record);
  }

  private boolean isLocal(GenericEventRecord event) {
    return identity.getPublicKey().equals(event.getPublicKey()) && event.getRelayTag()
       .map(RelayTag::getRelay).filter(events.localRelay()::equals).isPresent();
  }

  private static CuratedFormulaEvent required(GenericEventRecord event) {
    EventWire.verify(EventWire.wire(event));
    return curated(event).orElseThrow(() -> invalid("Selected event is not a curated formula"));
  }

  private static Optional<CuratedFormulaEvent> curated(GenericEventRecord event) {
    if (event.getKind() != KIND || event.getTypeSpecificTags(AddressTag.class).size() != 1
       || event.getTypeSpecificTags(EventTag.class).size() != 1 || event.getTypeSpecificTags(IdentifierTag.class).size() != 1) {
      return Optional.empty();
    }
    try {
      return Optional.of(new CuratedFormulaEvent(event));
    } catch (NostrException | IllegalArgumentException e) {
      return Optional.empty();
    }
  }
}
