package com.garbigo.ai.service;

import com.garbigo.ai.config.AiProperties;
import com.garbigo.ai.dto.ChatResult;
import com.garbigo.ai.enums.ActionStatus;
import com.garbigo.ai.enums.Risk;
import com.garbigo.ai.model.PendingAction;
import com.garbigo.ai.repository.PendingActionRepository;
import com.garbigo.ai.tools.ToolSpec;
import com.garbigo.ai.util.Json;
import com.garbigo.ai.util.Redactor;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Holds changes that wait for a person's yes. The arguments are saved on the server, shown to the person exactly as
 * saved, and run exactly as saved. Each action can be decided once, only by its owner, and only before it expires.
 */
@Service
public class PendingActionService {

    private final PendingActionRepository repository;
    private final MongoTemplate mongo;
    private final AiProperties props;

    public PendingActionService(PendingActionRepository repository, MongoTemplate mongo, AiProperties props) {
        this.repository = repository;
        this.mongo = mongo;
        this.props = props;
    }

    public PendingAction propose(String userId, String conversationId, String toolUseId, ToolSpec tool,
                                 Map<String, Object> args, List<Map<String, Object>> siblingResults) {
        Instant now = Instant.now();
        return repository.save(new PendingAction(null, userId, conversationId, toolUseId, tool.name(),
                tool.risk().name(), Json.write(args), tool.summarize(args), Json.write(siblingResults),
                ActionStatus.PENDING.name(), now, now.plusSeconds(props.limits().pendingTtlSeconds()), now));
    }

    public Optional<PendingAction> find(String id, String userId) {
        return repository.findByIdAndUserId(id, userId);
    }

    /** Moves PENDING to the new status in one atomic step. Empty when it was already decided or has expired. */
    public Optional<PendingAction> claim(String id, String userId, String newStatus) {
        Query query = Query.query(Criteria.where("_id").is(id).and("userId").is(userId)
                .and("status").is(ActionStatus.PENDING.name()).and("expiresAt").gt(Instant.now()));
        Update update = new Update().set("status", newStatus).set("touchedAt", Instant.now());
        PendingAction updated = mongo.findAndModify(query, update,
                FindAndModifyOptions.options().returnNew(true), PendingAction.class);
        return Optional.ofNullable(updated);
    }

    public void finish(String id, String status) {
        mongo.updateFirst(Query.query(Criteria.where("_id").is(id)),
                new Update().set("status", status).set("touchedAt", Instant.now()), PendingAction.class);
    }

    /** Open actions of one chat that are still alive. */
    public List<PendingAction> open(String conversationId, String userId) {
        List<PendingAction> live = new ArrayList<>();
        Instant now = Instant.now();
        for (PendingAction a : repository.findByConversationIdAndUserIdAndStatus(
                conversationId, userId, ActionStatus.PENDING.name())) {
            if (a.expiresAt().isAfter(now)) {
                live.add(a);
            } else {
                finish(a.id(), ActionStatus.EXPIRED.name());
            }
        }
        return live;
    }

    public ChatResult.PendingView view(PendingAction action) {
        Map<String, Object> args = Json.map(action.argsJson());
        List<ChatResult.Detail> details = new ArrayList<>();
        flatten("", Redactor.forDisplay(args), details);
        return new ChatResult.PendingView(action.id(), action.tool(), action.risk(), action.summary(), details,
                Risk.MONEY.name().equals(action.risk()), action.expiresAt().toString());
    }

    @SuppressWarnings("unchecked")
    private void flatten(String prefix, Map<String, Object> map, List<ChatResult.Detail> out) {
        for (Map.Entry<String, Object> e : map.entrySet()) {
            String label = prefix.isEmpty() ? humanise(e.getKey()) : prefix + " " + humanise(e.getKey()).toLowerCase();
            if (e.getValue() instanceof Map<?, ?> nested) {
                flatten(label, (Map<String, Object>) nested, out);
            } else if (e.getValue() instanceof java.util.Collection<?> items) {
                if (!items.isEmpty()) {
                    out.add(new ChatResult.Detail(label, items.stream().map(String::valueOf)
                            .collect(java.util.stream.Collectors.joining(", "))));
                }
            } else if (e.getValue() != null) {
                out.add(new ChatResult.Detail(label, String.valueOf(e.getValue())));
            }
        }
    }

    static String humanise(String key) {
        String spaced = key.replaceAll("([a-z])([A-Z])", "$1 $2").replace('_', ' ');
        return spaced.isEmpty() ? spaced : Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }
}
