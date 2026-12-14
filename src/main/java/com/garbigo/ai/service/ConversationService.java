package com.garbigo.ai.service;

import com.garbigo.ai.settings.SettingsService;
import com.garbigo.ai.llm.LlmClient.LlmMessage;
import com.garbigo.ai.model.Conversation;
import com.garbigo.ai.model.StoredMessage;
import com.garbigo.ai.repository.ConversationRepository;
import com.garbigo.ai.repository.MessageRepository;
import com.garbigo.ai.util.Json;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Stores chats. Every query is scoped to the owner, so one person can never read another person's chat. */
@Service
public class ConversationService {

    private final ConversationRepository conversations;
    private final MessageRepository messages;
    private final MongoTemplate mongo;
    private final SettingsService settings;

    public ConversationService(ConversationRepository conversations, MessageRepository messages, MongoTemplate mongo,
                               SettingsService settings) {
        this.conversations = conversations;
        this.messages = messages;
        this.mongo = mongo;
        this.settings = settings;
    }

    /** The number of the newest message in a chat, 0 for an empty one. Documents note it to appear in place. */
    public long lastSeq(Conversation conversation) {
        List<StoredMessage> last = messages.findByConversationIdAndUserIdOrderBySeqDesc(
                conversation.id(), conversation.userId(), PageRequest.of(0, 1));
        return last.isEmpty() ? 0 : last.get(0).seq();
    }

    public Conversation create(String userId, String role, String firstMessage) {
        Instant now = Instant.now();
        String title = firstMessage.strip().replaceAll("\\s+", " ");
        if (title.length() > 60) {
            title = title.substring(0, 57) + "...";
        }
        return conversations.save(new Conversation(null, userId, title, role, now, now));
    }

    public Optional<Conversation> find(String id, String userId) {
        return conversations.findByIdAndUserId(id, userId);
    }

    public List<Conversation> recent(String userId, int limit) {
        return conversations.findByUserIdOrderByUpdatedAtDesc(userId, PageRequest.of(0, Math.min(limit, 100)));
    }

    public void delete(String id, String userId) {
        conversations.findByIdAndUserId(id, userId).ifPresent(c -> {
            messages.deleteByConversationId(c.id());
            conversations.delete(c);
        });
    }

    public void deleteAll(String userId) {
        for (Conversation c : conversations.findByUserIdOrderByUpdatedAtDesc(userId, PageRequest.of(0, 1000))) {
            messages.deleteByConversationId(c.id());
            conversations.delete(c);
        }
    }

    /** Adds a turn at the end of the chat. */
    public void append(Conversation conversation, String role, List<Map<String, Object>> content) {
        long seq = nextSeq(conversation.id(), conversation.userId());
        Instant now = Instant.now();
        messages.save(new StoredMessage(null, conversation.id(), conversation.userId(), seq, role,
                Json.write(content), now));
        mongo.updateFirst(Query.query(Criteria.where("_id").is(conversation.id()).and("userId").is(conversation.userId())),
                new Update().set("updatedAt", now), Conversation.class);
    }

    /** The turns the model sees: the most recent ones, starting at a clean boundary. */
    public List<LlmMessage> history(Conversation conversation) {
        List<StoredMessage> latest = new ArrayList<>(messages.findByConversationIdAndUserIdOrderBySeqDesc(
                conversation.id(), conversation.userId(), PageRequest.of(0, settings.integer("model.historyMessages"))));
        Collections.reverse(latest);
        // Start on a plain user message so a tool_result is never separated from the tool_use it answers.
        int start = 0;
        while (start < latest.size() && !isPlainUser(latest.get(start))) {
            start++;
        }
        List<LlmMessage> out = new ArrayList<>();
        for (int i = start; i < latest.size(); i++) {
            StoredMessage m = latest.get(i);
            out.add(new LlmMessage(m.role(), Json.blocks(m.contentJson())));
        }
        return out;
    }

    /** Every turn the person can read: plain text of what they and the assistant said. */
    public List<Map<String, Object>> transcript(Conversation conversation) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (StoredMessage m : messages.findByConversationIdAndUserIdOrderBySeqAsc(conversation.id(), conversation.userId())) {
            StringBuilder text = new StringBuilder();
            for (Map<String, Object> block : Json.blocks(m.contentJson())) {
                if ("text".equals(block.get("type")) && block.get("text") != null) {
                    if (text.length() > 0) {
                        text.append('\n');
                    }
                    text.append(block.get("text"));
                }
            }
            if (text.length() > 0) {
                out.add(Map.of("role", m.role(), "text", text.toString(), "at", m.createdAt().toString(), "seq", m.seq()));
            }
        }
        return out;
    }

    private boolean isPlainUser(StoredMessage m) {
        if (!"user".equals(m.role())) {
            return false;
        }
        for (Map<String, Object> block : Json.blocks(m.contentJson())) {
            if ("tool_result".equals(block.get("type"))) {
                return false;
            }
        }
        return true;
    }

    private long nextSeq(String conversationId, String userId) {
        List<StoredMessage> last = messages.findByConversationIdAndUserIdOrderBySeqDesc(
                conversationId, userId, PageRequest.of(0, 1));
        return last.isEmpty() ? 1 : last.get(0).seq() + 1;
    }
}
