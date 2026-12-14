package com.garbigo.ai.tools;

import com.garbigo.ai.security.AuthenticatedUser;

import java.util.Map;
import java.util.Set;

/** Runs tools that live inside this service, such as making a document or sending an email. */
public interface InternalToolHandler {

    /** The names of the tools this handler runs. */
    Set<String> names();

    /**
     * Called before a tool that waits for the person's yes is shown to them, so a mistake the server can already see
     * (a bad address, a switched off feature) goes back to the assistant now, not after the person pressed Confirm.
     * Returns a sentence describing the problem, or null when all is well.
     */
    default String precheck(String tool, Map<String, Object> args, AuthenticatedUser user) {
        return null;
    }

    ToolOutcome run(String tool, Map<String, Object> args, AuthenticatedUser user, ToolContext context);
}
