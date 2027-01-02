package com.prosilion.afterimage.controller;

import com.fasterxml.jackson.databind.node.ObjectNode;
import com.prosilion.afterimage.service.editor.BadgeDefinitionReputationEventBuilder;
import com.prosilion.afterimage.service.editor.CuratedFormulaEventBuilder;
import com.prosilion.afterimage.service.editor.CuratorAuthorization;
import com.prosilion.afterimage.service.editor.EditorEvents;
import com.prosilion.afterimage.service.editor.FormulaEventBuilder;
import com.prosilion.nostr.user.NostrCheckedException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;

@Slf4j
@Controller
public class AfterimageNostrEventController {
  private final EditorEvents editorEvents;
  private final FormulaEventBuilder formulaEventBuilder;
  private final CuratedFormulaEventBuilder curatedFormulaEventBuilder;
  private final BadgeDefinitionReputationEventBuilder badgeDefinitionReputationEventBuilder;
  private final CuratorAuthorization curatorAuthorization;

  public AfterimageNostrEventController(
     @NonNull EditorEvents editorEvents,
     @NonNull FormulaEventBuilder formulaEventBuilder,
     @NonNull CuratedFormulaEventBuilder curatedFormulaEventBuilder,
     @NonNull BadgeDefinitionReputationEventBuilder badgeDefinitionReputationEventBuilder,
     @NonNull CuratorAuthorization curatorAuthorization) {
    this.editorEvents = editorEvents;
    this.formulaEventBuilder = formulaEventBuilder;
    this.curatedFormulaEventBuilder = curatedFormulaEventBuilder;
    this.badgeDefinitionReputationEventBuilder = badgeDefinitionReputationEventBuilder;
    this.curatorAuthorization = curatorAuthorization;
  }

  @GetMapping("/badge-definition-reputation-event.html")
  public String badgeDefinitionReputationEvent() {
    return "thymeleaf/badge-definition-reputation-event";
  }

  @GetMapping("/curated-formula-event.html")
  public String curatedFormulaEvent() {
    return "thymeleaf/curated-formula-event";
  }

  @GetMapping("/formula-event.html")
  public String formulaEvent() {
    return "thymeleaf/formula-event";
  }

  @GetMapping("/api/editor/reputation-definitions")
  @ResponseBody
  public List<EditorEvents.Candidate> reputationDefinitions() {
    return badgeDefinitionReputationEventBuilder.list();
  }

  @PostMapping("/api/editor/reputation-definitions")
  @ResponseBody
  public ObjectNode createReputationDefinition(@RequestBody BadgeDefinitionReputationEventBuilder.Submission submission) {
    return badgeDefinitionReputationEventBuilder.create(submission);
  }

  @PostMapping("/api/editor/reputation-definitions/prepare")
  @ResponseBody
  public ObjectNode prepareReputationDefinition(@RequestBody BadgeDefinitionReputationEventBuilder.Draft draft) {
    ObjectNode prepare = badgeDefinitionReputationEventBuilder.prepare(draft);
    return prepare;
  }

  @GetMapping("/api/editor/generic-badge-definitions")
  @ResponseBody
  public List<EditorEvents.Candidate> genericBadgeDefinitions() {
    return formulaEventBuilder.candidateBadgeDefinitionEvents();
  }

  @GetMapping("/api/editor/generic-badge-definitions/search")
  @ResponseBody
  public EditorEvents.SearchResults searchGenericBadgeDefinitions(@RequestParam("relay") List<String> relays) {
    return formulaEventBuilder.searchResultsBadgeDefinitionEvents(relays);
  }

  @GetMapping("/api/editor/formulas")
  @ResponseBody
  public List<EditorEvents.Candidate> formulas() {
    return formulaEventBuilder.list();
  }

  @PostMapping("/api/editor/formulas")
  @ResponseBody
  public ObjectNode createFormula(@RequestBody FormulaEventBuilder.Submission submission) throws NostrCheckedException {
    ObjectNode jsonNodes = formulaEventBuilder.create(submission);
    return jsonNodes;
  }

  @PostMapping("/api/editor/formulas/prepare")
  @ResponseBody
  public ObjectNode prepareFormula(@RequestBody FormulaEventBuilder.Draft draft) {
    ObjectNode prepare = formulaEventBuilder.prepare(draft);
    return prepare;
  }

  @GetMapping("/api/editor/formulas/search")
  @ResponseBody
  public EditorEvents.SearchResults searchFormulas(@RequestParam("relay") List<String> relays) {
    return formulaEventBuilder.searchFormulas(relays);
  }

  @GetMapping("/api/editor/curated-formulas")
  @ResponseBody
  public List<EditorEvents.Candidate> curatedFormulas() {
    return curatedFormulaEventBuilder.list();
  }

  @PostMapping(value = "/api/editor/curated-formulas", consumes = "application/json")
  @ResponseBody
  public ObjectNode createCuratedFormula(HttpServletRequest request, @RequestBody byte[] payload) {
    return curatorAuthorization.create(request, payload);
  }

  @GetMapping("/api/editor/curated-formulas/search")
  @ResponseBody
  public EditorEvents.SearchResults searchCuratedFormulas(@RequestParam("relay") List<String> relays) {
    return curatedFormulaEventBuilder.search(relays);
  }

  @GetMapping("/api/editor/search-relays")
  @ResponseBody
  public List<String> searchRelays() {
    return editorEvents.searchRelays();
  }

  @ExceptionHandler(ResponseStatusException.class)
  @ResponseBody
  public ProblemDetail editorError(ResponseStatusException exception) {
    if (exception.getStatusCode().is5xxServerError()) {
      log.warn("Editor request failed: {}", exception.getReason(), exception.getCause());
    }
    return exception.getBody();
  }
}
