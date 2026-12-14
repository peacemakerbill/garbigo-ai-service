package com.garbigo.ai.settings;

import com.garbigo.ai.config.AiProperties;
import com.garbigo.ai.util.Json;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Reads and saves the assistant's settings. Values set in the environment are the starting point, and an
 * administrator's saved choices sit on top of them, so a setting can change without a redeploy. The environment keeps
 * the last word on the hard switches: AI_ENABLED=false always switches the assistant off.
 */
@Service
public class SettingsService {

    private static final Logger log = LoggerFactory.getLogger(SettingsService.class);
    private static final String ADMIN_ID = "admin";
    private static final long ADMIN_TTL_MS = 10_000;
    private static final long USER_TTL_MS = 30_000;

    private record Cached(Map<String, Object> stored, long at) {
    }

    private final SettingsRepository repository;
    private final AiProperties props;
    private final Map<String, SettingField> adminIndex = SettingsSchema.index(SettingsSchema.ADMIN);
    private final Map<String, SettingField> userIndex = SettingsSchema.index(SettingsSchema.USER);
    private volatile Cached admin;
    private final ConcurrentHashMap<String, Cached> users = new ConcurrentHashMap<>();

    public SettingsService(SettingsRepository repository, AiProperties props) {
        this.repository = repository;
        this.props = props;
    }

    // administrator settings

    /** Every administrator setting with its current value, including the ones nobody has changed. */
    public Map<String, Object> adminValues() {
        Map<String, Object> stored = adminStored();
        Map<String, Object> out = new LinkedHashMap<>();
        for (SettingField f : SettingsSchema.ADMIN) {
            out.put(f.key(), stored.containsKey(f.key()) ? stored.get(f.key()) : baseline(f));
        }
        return out;
    }

    /** The keys an administrator has changed from the default. The app marks these. */
    public List<String> adminChanged() {
        return new ArrayList<>(adminStored().keySet());
    }

    public Map<String, Object> saveAdmin(Map<String, Object> changes, String adminId) {
        Map<String, Object> clean = SettingsSchema.sanitize(SettingsSchema.ADMIN, changes);
        Map<String, Object> merged = new LinkedHashMap<>(adminStored());
        for (Map.Entry<String, Object> e : clean.entrySet()) {
            if (e.getValue() == null) {
                merged.remove(e.getKey());
            } else {
                merged.put(e.getKey(), e.getValue());
            }
        }
        persist(ADMIN_ID, merged, adminId);
        admin = new Cached(merged, System.currentTimeMillis());
        return adminValues();
    }

    public Map<String, Object> resetAdmin(String adminId) {
        persist(ADMIN_ID, Map.of(), adminId);
        admin = new Cached(Map.of(), System.currentTimeMillis());
        return adminValues();
    }

    public boolean bool(String key) {
        return adminValue(key) instanceof Boolean b && b;
    }

    public int integer(String key) {
        return adminValue(key) instanceof Number n ? n.intValue() : 0;
    }

    public String text(String key) {
        return adminValue(key) instanceof String s ? s : "";
    }

    @SuppressWarnings("unchecked")
    public List<String> list(String key) {
        return adminValue(key) instanceof List<?> l ? (List<String>) l : List.of();
    }

    private Object adminValue(String key) {
        Map<String, Object> stored = adminStored();
        if (stored.containsKey(key)) {
            return stored.get(key);
        }
        SettingField f = adminIndex.get(key);
        if (f == null) {
            throw new IllegalArgumentException("Unknown setting " + key);
        }
        return baseline(f);
    }

    /** The default of a setting: the schema's own, or the environment's for the ones that start from it. */
    private Object baseline(SettingField f) {
        if (!f.fromEnvironment()) {
            return f.key().equals("access.moneyTools") ? props.security().moneyToolsEnabled() : f.def();
        }
        return switch (f.key()) {
            case "model.maxTokens" -> props.llm().maxTokens();
            case "model.maxToolRounds" -> props.limits().maxToolRounds();
            case "model.historyMessages" -> props.limits().historyMessages();
            case "model.maxMessageChars" -> props.limits().maxMessageChars();
            case "limits.messagesPerMinute" -> props.limits().messagesPerMinute();
            case "limits.messagesPerDay" -> props.limits().messagesPerDay();
            case "limits.actionsPerHour" -> props.limits().actionsPerHour();
            default -> f.min();
        };
    }

    private Map<String, Object> adminStored() {
        Cached c = admin;
        long now = System.currentTimeMillis();
        if (c == null || now - c.at() > ADMIN_TTL_MS) {
            c = new Cached(load(ADMIN_ID, c == null ? Map.of() : c.stored()), now);
            admin = c;
        }
        return c.stored();
    }

    // personal settings

    public Map<String, Object> userValues(String userId) {
        Map<String, Object> stored = userStored(userId);
        Map<String, Object> out = new LinkedHashMap<>();
        for (SettingField f : SettingsSchema.USER) {
            Object v = stored.get(f.key());
            if (v == null) {
                v = f.key().equals("doc.theme") ? text("documents.defaultTheme") : f.def();
            }
            out.put(f.key(), v);
        }
        return out;
    }

    public Map<String, Object> saveUser(String userId, Map<String, Object> changes) {
        Map<String, Object> clean = SettingsSchema.sanitize(SettingsSchema.USER, changes);
        Map<String, Object> merged = new LinkedHashMap<>(userStored(userId));
        for (Map.Entry<String, Object> e : clean.entrySet()) {
            if (e.getValue() == null) {
                merged.remove(e.getKey());
            } else {
                merged.put(e.getKey(), e.getValue());
            }
        }
        persist("user:" + userId, merged, userId);
        users.put(userId, new Cached(merged, System.currentTimeMillis()));
        return userValues(userId);
    }

    public Map<String, Object> resetUser(String userId) {
        persist("user:" + userId, Map.of(), userId);
        users.put(userId, new Cached(Map.of(), System.currentTimeMillis()));
        return userValues(userId);
    }

    public Optional<SettingField> userField(String key) {
        return Optional.ofNullable(userIndex.get(key));
    }

    private Map<String, Object> userStored(String userId) {
        Cached c = users.get(userId);
        long now = System.currentTimeMillis();
        if (c == null || now - c.at() > USER_TTL_MS) {
            c = new Cached(load("user:" + userId, c == null ? Map.of() : c.stored()), now);
            users.put(userId, c);
            if (users.size() > 20_000) {
                users.clear();
            }
        }
        return c.stored();
    }

    // storage

    private Map<String, Object> load(String id, Map<String, Object> fallback) {
        try {
            Optional<SettingsDoc> doc = repository.findById(id);
            if (doc.isEmpty() || doc.get().json() == null) {
                return Map.of();
            }
            Map<String, Object> raw = Json.map(doc.get().json());
            Map<String, Object> out = new HashMap<>();
            Map<String, SettingField> index = id.equals(ADMIN_ID) ? adminIndex : userIndex;
            // A saved key that no longer exists is dropped quietly, so removing a setting never breaks anyone.
            for (Map.Entry<String, Object> e : raw.entrySet()) {
                if (index.containsKey(e.getKey()) && e.getValue() != null) {
                    out.put(e.getKey(), e.getValue());
                }
            }
            return out;
        } catch (RuntimeException e) {
            log.warn("Could not read settings {}: {}", id, e.getClass().getSimpleName());
            return fallback;
        }
    }

    private void persist(String id, Map<String, Object> values, String by) {
        repository.save(new SettingsDoc(id, Json.write(values), Instant.now(), by));
    }

    /** Lower case, for comparing domains and roles the same way everywhere. */
    public static String norm(String s) {
        return s == null ? "" : s.strip().toLowerCase(Locale.ROOT);
    }
}
