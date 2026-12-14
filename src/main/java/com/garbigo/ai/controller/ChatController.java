package com.garbigo.ai.controller;

import com.garbigo.ai.config.AiProperties;
import com.garbigo.ai.dto.ChatRequest;
import com.garbigo.ai.dto.ChatResult;
import com.garbigo.ai.dto.ConversationDetail;
import com.garbigo.ai.dto.ConversationSummary;
import com.garbigo.ai.dto.DecisionRequest;
import com.garbigo.ai.dto.StatusResponse;
import com.garbigo.ai.dto.ToolInfo;
import com.garbigo.ai.exception.ApiException;
import com.garbigo.ai.llm.LlmClient;
import com.garbigo.ai.model.Conversation;
import com.garbigo.ai.model.PendingAction;
import com.garbigo.ai.security.AuthenticatedUser;
import com.garbigo.ai.service.AgentService;
import com.garbigo.ai.service.ChatEvents;
import com.garbigo.ai.service.ConversationService;
import com.garbigo.ai.document.DocumentService;
import com.garbigo.ai.settings.SettingsService;
import com.garbigo.ai.tools.AssistantTools;
import com.garbigo.ai.service.PendingActionService;
import com.garbigo.ai.tools.ToolRegistry;
import com.garbigo.ai.tools.ToolSpec;
import com.garbigo.ai.util.Suggestions;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;
import java.util.function.Function;

/** The assistant's API for the app: status, chat, confirmations and saved chats. Every route needs a signed in person. */
@RestController
@RequestMapping("/ai")
@Validated
public class ChatController {

    private final AgentService agent;
    private final ConversationService conversations;
    private final PendingActionService pendingActions;
    private final ToolRegistry registry;
    private final LlmClient llm;
    private final AiProperties props;
    private final SettingsService settings;
    private final DocumentService documents;

    public ChatController(AgentService agent, ConversationService conversations, PendingActionService pendingActions,
                          ToolRegistry registry, LlmClient llm, AiProperties props, SettingsService settings,
                          DocumentService documents) {
        this.agent = agent;
        this.conversations = conversations;
        this.pendingActions = pendingActions;
        this.registry = registry;
        this.llm = llm;
        this.props = props;
        this.settings = settings;
        this.documents = documents;
    }

    /** Whether the assistant is ready for this person, and what to offer first. */
    @GetMapping("/status")
    public ResponseEntity<StatusResponse> status(@AuthenticationPrincipal AuthenticatedUser user) {
        boolean roleOn = registry.roleEnabled(user.role());
        String notice = null;
        boolean switchedOn = props.enabled() && settings.bool("general.enabled");
        if (!props.enabled()) {
            notice = "Garbigo AI is switched off right now.";
        } else if (!settings.bool("general.enabled")) {
            String note = settings.text("general.maintenanceMessage");
            notice = note.isBlank() ? "Garbigo AI is switched off right now." : note;
        } else if (!roleOn) {
            notice = "Garbigo AI is not available for your role.";
        } else if (!llm.configured()) {
            notice = "Garbigo AI is not set up yet. Ask an administrator to add the AI key.";
        }
        List<ToolSpec> mine = registry.forRole(user.role());
        return noStore(new StatusResponse(
                switchedOn,
                switchedOn && roleOn && llm.configured(),
                user.role(),
                user.name(),
                mine.size(),
                settings.bool("access.moneyTools") && props.security().moneyToolsEnabled(),
                Suggestions.forRole(user.role()),
                notice,
                settings.text("general.assistantName"),
                settings.text("general.greeting"),
                mine.stream().anyMatch(t -> t.name().equals(AssistantTools.CREATE_DOCUMENT)),
                mine.stream().anyMatch(t -> t.name().equals(AssistantTools.SEND_EMAIL))));
    }

    /** What the assistant is allowed to do for this person, so nothing it does is a surprise. */
    @GetMapping("/tools")
    public ResponseEntity<List<ToolInfo>> tools(@AuthenticationPrincipal AuthenticatedUser user) {
        List<ToolInfo> out = registry.forRole(user.role()).stream()
                .map(ChatController::describe)
                .toList();
        return noStore(out);
    }

    @PostMapping("/chat")
    public ResponseEntity<ChatResult> chat(@AuthenticationPrincipal AuthenticatedUser user,
                                           @RequestHeader(value = "X-Client-Timezone", required = false) String timezone,
                                           @RequestBody @Validated ChatRequest request) {
        return noStore(agent.chat(user, request.conversationId(), request.message(), timezone));
    }

    /**
     * The same as /chat, but the answer arrives as server sent events while the model writes it. See ChatStream for
     * the events. A problem found before anything was sent still comes back as an ordinary error.
     */
    @PostMapping("/chat/stream")
    public void chatStream(@AuthenticationPrincipal AuthenticatedUser user,
                           @RequestHeader(value = "X-Client-Timezone", required = false) String timezone,
                           @RequestBody @Validated ChatRequest request, HttpServletResponse response) throws IOException {
        stream(response, events -> agent.chat(user, request.conversationId(), request.message(), timezone, events));
    }

    @PostMapping("/actions/{id}/confirm/stream")
    public void confirmStream(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id,
                              @RequestHeader(value = "X-Client-Timezone", required = false) String timezone,
                              @RequestBody(required = false) DecisionRequest body, HttpServletResponse response) throws IOException {
        boolean acknowledged = body != null && body.isAcknowledged();
        stream(response, events -> agent.decide(user, id, true, acknowledged, timezone, events));
    }

    @PostMapping("/actions/{id}/cancel/stream")
    public void cancelStream(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id,
                             @RequestHeader(value = "X-Client-Timezone", required = false) String timezone,
                             HttpServletResponse response) throws IOException {
        stream(response, events -> agent.decide(user, id, false, false, timezone, events));
    }

    private static void stream(HttpServletResponse response, Function<ChatEvents, ChatResult> turn) throws IOException {
        ChatStream out = new ChatStream(response);
        try {
            out.done(turn.apply(out));
        } catch (RuntimeException e) {
            if (!out.started()) {
                throw e;
            }
            out.error(e);
        }
    }

    @PostMapping("/actions/{id}/confirm")
    public ResponseEntity<ChatResult> confirm(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id,
                                              @RequestHeader(value = "X-Client-Timezone", required = false) String timezone,
                                              @RequestBody(required = false) DecisionRequest body) {
        boolean acknowledged = body != null && body.isAcknowledged();
        return noStore(agent.decide(user, id, true, acknowledged, timezone));
    }

    @PostMapping("/actions/{id}/cancel")
    public ResponseEntity<ChatResult> cancel(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id,
                                             @RequestHeader(value = "X-Client-Timezone", required = false) String timezone) {
        return noStore(agent.decide(user, id, false, false, timezone));
    }

    @GetMapping("/conversations")
    public ResponseEntity<List<ConversationSummary>> list(@AuthenticationPrincipal AuthenticatedUser user,
                                                          @RequestParam(defaultValue = "30") int limit) {
        List<ConversationSummary> out = conversations.recent(user.id(), limit).stream()
                .map(c -> new ConversationSummary(c.id(), c.title(), c.updatedAt().toString()))
                .toList();
        return noStore(out);
    }

    /** A whole chat to show again, with any change that still waits for a yes. */
    @GetMapping("/conversations/{id}")
    public ResponseEntity<ConversationDetail> get(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id) {
        Conversation c = conversations.find(id, user.id())
                .orElseThrow(() -> ApiException.notFound("That chat was not found."));
        List<PendingAction> open = pendingActions.open(c.id(), user.id());
        return noStore(new ConversationDetail(
                c.id(),
                c.title(),
                conversations.transcript(c),
                open.isEmpty() ? null : pendingActions.view(open.get(open.size() - 1)),
                documents.list(user.id(), c.id(), 100)));
    }

    @DeleteMapping("/conversations/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id) {
        conversations.delete(id, user.id());
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/conversations")
    public ResponseEntity<Void> deleteAll(@AuthenticationPrincipal AuthenticatedUser user) {
        conversations.deleteAll(user.id());
        return ResponseEntity.noContent().build();
    }

    private static ToolInfo describe(ToolSpec spec) {
        return new ToolInfo(spec.name(), spec.description(), spec.risk().name(), spec.risk().needsConfirmation());
    }

    private static <T> ResponseEntity<T> noStore(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }
}
