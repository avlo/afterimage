package com.prosilion.afterimage.controller;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.prosilion.nostr.enums.Kind;
import com.prosilion.nostr.message.BaseMessage;
import com.prosilion.nostr.util.Util;
import com.prosilion.superconductor.base.controller.NostrEventController;
import com.prosilion.superconductor.base.service.clientresponse.ClientResponse;
import com.prosilion.superconductor.base.service.request.pubsub.BroadcastMessageEvent;
import lombok.NonNull;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;

@Slf4j
@Controller
@EnableWebSocket
public class AfterimageNostrEventController<T extends BaseMessage> extends TextWebSocketHandler implements WebSocketConfigurer {
  private final AfterimageEventApiNoAuthUi afterimageEventApiNoAuthUi;
  private final NostrEventController<T> nostrEventController;

  public AfterimageNostrEventController(
     @NonNull AfterimageEventApiNoAuthUi afterimageEventApiNoAuthUi,
     @NonNull NostrEventController<T> nostrEventController) {
    this.afterimageEventApiNoAuthUi = afterimageEventApiNoAuthUi;
    this.nostrEventController = nostrEventController;
  }

  @GetMapping("/create-badge-definition-reputation-event.html")
  public String createBadgeDefinitionReputationEvent(Model model) {
//    model.addAttribute("authActive", authEventActive);
    model.addAttribute("kinds", Kind.values());
    return afterimageEventApiNoAuthUi.getEventNoAuthHtmlFile();
  }

//  @GetMapping("/api-tests.html")
//  public String apiTests(Model model) {
//    return nostrEventController.apiTests(model);
//  }

//  @GetMapping("/request-test.html")
//  public String requestTest(Model model) {
//    return nostrEventController.requestTest(model);
//  }

  @Override
  public void registerWebSocketHandlers(@NonNull WebSocketHandlerRegistry registry) {
    nostrEventController.registerWebSocketHandlers(registry);
  }

  @Override
  public void afterConnectionEstablished(@NonNull WebSocketSession session) throws IOException {
    nostrEventController.afterConnectionEstablished(session);
  }

  /**
   * WebSocket-Termination handler.  Differentiated from Nostr-Close if/when encountered in method
   * {@link #handleTextMessage(WebSocketSession, TextMessage) }
   */
  @Override
  public void afterConnectionClosed(@NonNull WebSocketSession session, @NonNull CloseStatus status) {
    nostrEventController.afterConnectionClosed(session, status);
  }

  /**
   * Nostr-Event/Req/Close Handler.
   * note: Nostr-Close is differentiated from WebSocket-Close if/when encountered in method
   * {@link #afterConnectionClosed(WebSocketSession, CloseStatus) }
   */
  @Override
  public void handleTextMessage(@NonNull WebSocketSession session, @NonNull TextMessage baseMessage) throws JsonProcessingException {
    log.debug("handleTextMessage(WebSocketSession, TextMessage) called with session:\n  [{}]\nTextMessage payload:\n{}",
       session.getId(),
       Util.prettyFormatJson(baseMessage.getPayload(), 2));
//    T message = (T) BaseMessageDecoder.decode(baseMessage.getPayload());
//    MessageServiceIF<T> tMessageServiceIF = messageServiceMap.get(message.getCommand());
//    Relay relay = new Relay(Objects.requireNonNull(session.getUri()).toString());
//    tMessageServiceIF.processIncoming(message, session.getId(), relay);
    nostrEventController.handleTextMessage(session, baseMessage);
  }

  /**
   * Event-Response to client
   */
  @EventListener
  public void broadcastMessageEvent(@NonNull BroadcastMessageEvent<BaseMessage> message) {
    nostrEventController.broadcastMessageEvent(message);
  }

  /**
   * Ok/Close/Notice-Response to client
   */
  @EventListener
  public void broadcastClientResponse(@NonNull ClientResponse message) {
    nostrEventController.broadcastClientResponse(message);
  }
}
