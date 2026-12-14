package com.garbigo.ai.tools.internal;

import com.garbigo.ai.exception.ApiException;
import com.garbigo.ai.security.AuthenticatedUser;
import com.garbigo.ai.settings.SettingsService;
import com.garbigo.ai.tools.AssistantTools;
import com.garbigo.ai.tools.InternalToolHandler;
import com.garbigo.ai.tools.ToolContext;
import com.garbigo.ai.tools.ToolOutcome;
import com.garbigo.ai.util.Json;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;

/** Reads and changes the signed in person's own assistant settings, and nobody else's. */
@Component
public class SettingsTools implements InternalToolHandler {

    private final SettingsService settings;

    public SettingsTools(SettingsService settings) {
        this.settings = settings;
    }

    @Override
    public Set<String> names() {
        return Set.of(AssistantTools.GET_SETTINGS, AssistantTools.UPDATE_SETTINGS);
    }

    @Override
    @SuppressWarnings("unchecked")
    public ToolOutcome run(String tool, Map<String, Object> args, AuthenticatedUser user, ToolContext context) {
        if (tool.equals(AssistantTools.GET_SETTINGS)) {
            return ToolOutcome.success(Json.write(settings.userValues(user.id())));
        }
        try {
            Map<String, Object> changes = args.get("changes") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
            if (changes.isEmpty()) {
                return ToolOutcome.failure(400, "Say which settings to change.");
            }
            settings.saveUser(user.id(), changes);
            return ToolOutcome.success("Saved. Changed: " + String.join(", ", changes.keySet())
                    + ". It applies to documents and emails from now on. Tell the person what you changed.");
        } catch (ApiException e) {
            return ToolOutcome.failure(e.status(), e.getMessage());
        }
    }
}
