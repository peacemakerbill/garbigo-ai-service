package com.garbigo.ai.tools;

import com.garbigo.ai.config.AiProperties;
import com.garbigo.ai.constant.Roles;
import com.garbigo.ai.enums.Risk;
import com.garbigo.ai.mail.MailService;
import com.garbigo.ai.settings.SettingsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The tools that exist, filtered by configuration and by the administrator's live settings. A tool a role may not use
 * is never shown to the model for that role, and is refused again at the moment it is asked for, so hiding is never
 * the only defence.
 */
@Component
public class ToolRegistry {

    private static final Logger log = LoggerFactory.getLogger(ToolRegistry.class);
    private static final Set<String> DOCUMENT_TOOLS = Set.of(AssistantTools.CREATE_DOCUMENT, AssistantTools.RESTYLE_DOCUMENT);

    private final Map<String, ToolSpec> byName = new LinkedHashMap<>();
    private final AiProperties props;
    private final SettingsService settings;
    private final MailService mail;

    public ToolRegistry(AiProperties props, SettingsService settings, MailService mail) {
        this.props = props;
        this.settings = settings;
        this.mail = mail;
        Set<String> off = props.security().disabledToolSet();
        for (ToolSpec spec : ToolCatalog.all()) {
            if (off.contains(spec.name())) {
                continue;
            }
            if (!props.security().moneyToolsEnabled() && spec.risk() == Risk.MONEY) {
                continue;
            }
            if (byName.put(spec.name(), spec) != null) {
                throw new IllegalStateException("Two tools are named " + spec.name());
            }
        }
        log.info("Garbigo AI loaded {} tools", byName.size());
    }

    public Optional<ToolSpec> find(String name) {
        return Optional.ofNullable(byName.get(name));
    }

    /** Every tool that exists after the environment's switches, whatever the role. For the administrator's list. */
    public List<ToolSpec> all() {
        return new ArrayList<>(byName.values());
    }

    /** True when a person with this role may use the assistant at all. */
    public boolean roleEnabled(String role) {
        return Roles.ALL.contains(role) && !props.security().disabledRoleSet().contains(role)
                && !settings.list("access.disabledRoles").contains(role);
    }

    /** True when this role may use this tool right now, counting the administrator's live settings. */
    public boolean usable(ToolSpec spec, String role) {
        if (!roleEnabled(role) || !spec.allowedFor(role)) {
            return false;
        }
        if (settings.list("access.disabledTools").contains(spec.name())) {
            return false;
        }
        if (spec.risk() == Risk.MONEY && !settings.bool("access.moneyTools")) {
            return false;
        }
        if (DOCUMENT_TOOLS.contains(spec.name())) {
            return settings.bool("documents.enabled") && settings.list("access.documentRoles").contains(role);
        }
        if (spec.name().equals(AssistantTools.SEND_EMAIL)) {
            return mail.available(role);
        }
        return true;
    }

    /** What this role may use, if the role is switched on. */
    public List<ToolSpec> forRole(String role) {
        if (!roleEnabled(role)) {
            return List.of();
        }
        List<ToolSpec> out = new ArrayList<>();
        for (ToolSpec spec : byName.values()) {
            if (usable(spec, role)) {
                out.add(spec);
            }
        }
        return out;
    }

    public List<Map<String, Object>> definitionsFor(String role) {
        return forRole(role).stream().map(ToolSpec::forModel).toList();
    }
}
