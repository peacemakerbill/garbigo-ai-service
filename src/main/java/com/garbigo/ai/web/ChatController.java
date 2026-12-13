package com.garbigo.ai.web;

import com.garbigo.ai.agent.AgentService;
import com.garbigo.ai.agent.ApiException;
import com.garbigo.ai.agent.ChatResult;
import com.garbigo.ai.agent.ConversationService;
import com.garbigo.ai.agent.PendingActionService;
import com.garbigo.ai.config.AiProperties;
import com.garbigo.ai.llm.LlmClient;
import com.garbigo.ai.model.Conversation;
import com.garbigo.ai.model.PendingAction;
import com.garbigo.ai.security.AuthenticatedUser;
import com.garbigo.ai.tools.ToolRegistry;
import com.garbigo.ai.tools.ToolSpec;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/ai")
@Validated
public class ChatController {

    public record ChatRequest(String conversationId, @NotBlank @Size(max = 8000) String message) {
    }

    public record DecisionRequest(Boolean acknowledged) {
    }

    private final AgentService agent;
    private final ConversationService conversations;
    private final PendingActionService pendingActions;
    private final ToolRegistry registry;
    private final LlmClient llm;
    private final AiProperties props;

    public ChatController(AgentService agent, ConversationService conversations, PendingActionService pendingActions,
                          ToolRegistry registry, LlmClient llm, AiProperties props) {
        this.agent = agent;
        this.conversations = conversations;
        this.pendingActions = pendingActions;
        this.registry = registry;
        this.llm = llm;
        this.props = props;
    }

    /** Whether the assistant is ready for this person, and what to offer first. */
    @GetMapping("/status")
    public ResponseEntity<Map<String, Object>> status(@AuthenticationPrincipal AuthenticatedUser user) {
        boolean roleOn = registry.roleEnabled(user.role());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("enabled", props.enabled());
        out.put("ready", props.enabled() && roleOn && llm.configured());
        out.put("role", user.role());
        out.put("name", user.name());
        out.put("toolCount", registry.forRole(user.role()).size());
        out.put("moneyTools", props.security().moneyToolsEnabled());
        out.put("suggestions", Suggestions.forRole(user.role()));
        if (!props.enabled()) {
            out.put("notice", "Garbigo AI is switched off right now.");
        } else if (!roleOn) {
            out.put("notice", "Garbigo AI is not available for your role.");
        } else if (!llm.configured()) {
            out.put("notice", "Garbigo AI is not set up yet. Ask an administrator to add the AI key.");
        }
        return noStore(out);
    }

    /** What the assistant is allowed to do for this person, so nothing it does is a surprise. */
    @GetMapping("/tools")
    public ResponseEntity<List<Map<String, Object>>> tools(@AuthenticationPrincipal AuthenticatedUser user) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (ToolSpec spec : registry.forRole(user.role())) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("name", spec.name());
            row.put("description", spec.description());
            row.put("risk", spec.risk().name());
            row.put("needsConfirmation", spec.risk().needsConfirmation());
            out.add(row);
        }
        return noStore(out);
    }

    @PostMapping("/chat")
    public ResponseEntity<ChatResult> chat(@AuthenticationPrincipal AuthenticatedUser user,
                                           @RequestHeader(value = "X-Client-Timezone", required = false) String timezone,
                                           @RequestBody @Validated ChatRequest request) {
        return noStore(agent.chat(user, request.conversationId(), request.message(), timezone));
    }

    @PostMapping("/actions/{id}/confirm")
    public ResponseEntity<ChatResult> confirm(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id,
                                              @RequestHeader(value = "X-Client-Timezone", required = false) String timezone,
                                              @RequestBody(required = false) DecisionRequest body) {
        boolean acknowledged = body != null && Boolean.TRUE.equals(body.acknowledged());
        return noStore(agent.decide(user, id, true, acknowledged, timezone));
    }

    @PostMapping("/actions/{id}/cancel")
    public ResponseEntity<ChatResult> cancel(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id,
                                             @RequestHeader(value = "X-Client-Timezone", required = false) String timezone) {
        return noStore(agent.decide(user, id, false, false, timezone));
    }

    @GetMapping("/conversations")
    public ResponseEntity<List<Map<String, Object>>> list(@AuthenticationPrincipal AuthenticatedUser user,
                                                          @RequestParam(defaultValue = "30") int limit) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Conversation c : conversations.recent(user.id(), limit)) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", c.id());
            row.put("title", c.title());
            row.put("updatedAt", c.updatedAt().toString());
            out.add(row);
        }
        return noStore(out);
    }

    /** A whole chat to show again, with any change that still waits for a yes. */
    @GetMapping("/conversations/{id}")
    public ResponseEntity<Map<String, Object>> get(@AuthenticationPrincipal AuthenticatedUser user, @PathVariable String id) {
        Conversation c = conversations.find(id, user.id())
                .orElseThrow(() -> ApiException.notFound("That chat was not found."));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", c.id());
        out.put("title", c.title());
        out.put("messages", conversations.transcript(c));
        List<PendingAction> open = pendingActions.open(c.id(), user.id());
        out.put("pending", open.isEmpty() ? null : pendingActions.view(open.get(open.size() - 1)));
        return noStore(out);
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

    private static <T> ResponseEntity<T> noStore(T body) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
    }
}
