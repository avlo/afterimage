package com.prosilion.afterimage.service.editor;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.prosilion.afterimage.service.editor.EditorEvents.Selection;
import com.prosilion.nostr.NostrException;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.event.AbstractSetsEvent;
import com.prosilion.nostr.event.BadgeDefinitionGenericEvent;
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
import java.util.Objects;
import java.util.Optional;
import static com.prosilion.afterimage.service.editor.EventWire.invalid;
import static com.prosilion.afterimage.service.editor.FormulaEventBuilder.genericBadge;
import static com.prosilion.afterimage.service.editor.FormulaEventBuilder.isFormula;

@Service
public class CuratedFormulaEventBuilder {
  private final EditorEvents editorEvents;
  private final Identity afterimageInstanceIdentity;
  private final Relay afterimageRelay;

  public CuratedFormulaEventBuilder(
     EditorEvents editorEvents,
     @Qualifier("afterimageInstanceIdentity") Identity afterimageInstanceIdentity,
     @Qualifier("afterimageRelayUrl") String afterimageRelayUrl) {
    this.editorEvents = editorEvents;
    this.afterimageInstanceIdentity = afterimageInstanceIdentity;
    this.afterimageRelay = new Relay(afterimageRelayUrl);
  }

  public List<EditorEvents.Candidate> list() {
    return editorEvents.local(Kind.CURATION_SETS_FORMULA_EVENT, event -> curated(event).isPresent(), this::isLocal);
  }

  public EditorEvents.SearchResults search(List<String> relays) {
    return editorEvents.search(relays, Kind.CURATION_SETS_FORMULA_EVENT, event -> curated(event).isPresent());
  }

  synchronized ObjectNode create(Request request) {
    if (request == null || (request.formula() == null) == (request.curatedFormula() == null)) {
      throw invalid("Select one formula or one existing curation");
    }
    CuratedFormulaEvent curatedFormulaEvent = request.curatedFormula() == null ? null : required(
       editorEvents.resolve(request.curatedFormula(), Kind.CURATION_SETS_FORMULA_EVENT));

    Selection formula = request.formula();
    return create(curatedFormulaEvent, formula);
  }

  synchronized ObjectNode create(CuratedFormulaEvent curatedFormulaEvent, Selection formula) {
    EditorEvents.Selection selection = curatedFormulaEvent == null ? formula
       : new EditorEvents.Selection(curatedFormulaEvent.getFormulaEventId(), curatedFormulaEvent.getEventTag().getRecommendedRelayUrl());

    GenericEventRecord formulaEventGER = editorEvents.resolve(selection, Kind.ARBITRARY_CUSTOM_APP_DATA);
    FormulaEvent resolvedFormulaEvent = resolveFormulaEvent(formulaEventGER);
    if (curatedFormulaEvent != null && (!curatedFormulaEvent.getFormulaEventCreatorPublicKey().equals(resolvedFormulaEvent.getPublicKey())
       || !curatedFormulaEvent.getAddressTag().equals(resolvedFormulaEvent.asAddressableEventAddressTag())
       || !curatedFormulaEvent.getFormula().equals(resolvedFormulaEvent.getFormula()))) {
      throw invalid("Remote curation does not match the referenced formula");
    }

    AddressTag address = new AddressTag(Kind.CURATION_SETS_FORMULA_EVENT, afterimageInstanceIdentity.getPublicKey(),
       AbstractSetsEvent.hashedAddressTag(formulaEventGER.requireFirstTag(AddressTag.class)), afterimageRelay);
    Optional<GenericEventRecord> previous = editorEvents.byAddress(address);
    if (previous.isPresent()) {
      CuratedFormulaEvent existing = required(previous.get());
      if (!existing.getFormulaEventId().equals(resolvedFormulaEvent.getId()) || !isLocal(previous.get())) {
        throw new ResponseStatusException(HttpStatus.CONFLICT, "This badge already has a different local curation");
      }
      return EventWire.wire(existing);
    }
    String source = editorEvents.source(selection);
    // The constructor uses any embedded relay before its fallback. Use the relay that actually served the original.
    GenericEventRecord reference = new GenericEventRecord(formulaEventGER.getId(), formulaEventGER.getPublicKey(), formulaEventGER.getCreatedAt(),
       formulaEventGER.getKind(), formulaEventGER.getTags().stream().filter(tag -> !(tag instanceof RelayTag)).toList(),
       formulaEventGER.getContent(), formulaEventGER.getSignature());
    CuratedFormulaEvent wrapper = new CuratedFormulaEvent(afterimageInstanceIdentity, reference, new ReferenceTag(source), afterimageRelay);
    return EventWire.wire(editorEvents.publish(wrapper));
  }

  private FormulaEvent resolveFormulaEvent(GenericEventRecord record) {
    if (!isFormula(record)) {
      throw invalid("Selected event is not a formula");
    }
    EventWire.verify(EventWire.wire(record));
    BadgeDefinitionGenericEvent badge = genericBadge(editorEvents.resolve(record.requireFirstTag(AddressTag.class)));
    return new FormulaEvent(record, address -> badge);
  }

  CuratedFormulaEvent requireLocal(String id) {
    Selection selection = new Selection(id, null);
    GenericEventRecord record = editorEvents.resolve(selection, Kind.CURATION_SETS_FORMULA_EVENT);
    if (Objects.nonNull(record.getSignature())) {
      return curated(record).orElseThrow();
    }
    
    boolean isLocal = isLocal(record);
    if (!isLocal) {
      throw invalid("Create or reuse a local curation before selecting this formula");
    }
    CuratedFormulaEvent curatedFormulaEvent = required(record);
    return curatedFormulaEvent;
  }

  private boolean isLocal(GenericEventRecord event) {
    if (!afterimageInstanceIdentity.getPublicKey().equals(event.getPublicKey())) return false;
    return event.getRelayTag().map(RelayTag::getRelay).filter(afterimageRelay::equals).isPresent();
  }

  public record Request(EditorEvents.Selection formula, EditorEvents.Selection curatedFormula) {
  }

  private static CuratedFormulaEvent required(GenericEventRecord event) {
    ObjectNode wire = EventWire.wire(event);
    EventWire.verify(wire);
    Optional<CuratedFormulaEvent> curated = curated(event);
    return curated.orElseThrow(() -> invalid("Selected event is not a curated formula"));
  }

  private static Optional<CuratedFormulaEvent> curated(GenericEventRecord event) {
    if (event.getKind() != Kind.CURATION_SETS_FORMULA_EVENT || event.getTypeSpecificTags(AddressTag.class).size() != 1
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















