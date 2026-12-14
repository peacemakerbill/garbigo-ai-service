package com.garbigo.ai.tools.internal;

import com.garbigo.ai.document.DocInfo;
import com.garbigo.ai.document.DocumentService;
import com.garbigo.ai.exception.DocumentException;
import com.garbigo.ai.security.AuthenticatedUser;
import com.garbigo.ai.tools.AssistantTools;
import com.garbigo.ai.tools.InternalToolHandler;
import com.garbigo.ai.tools.ToolContext;
import com.garbigo.ai.tools.ToolOutcome;
import com.garbigo.ai.util.Json;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Runs create_document, restyle_document and list_documents. */
@Component
public class DocumentTools implements InternalToolHandler {

    private final DocumentService documents;

    public DocumentTools(DocumentService documents) {
        this.documents = documents;
    }

    @Override
    public Set<String> names() {
        return Set.of(AssistantTools.CREATE_DOCUMENT, AssistantTools.RESTYLE_DOCUMENT, AssistantTools.LIST_DOCUMENTS);
    }

    @Override
    @SuppressWarnings("unchecked")
    public ToolOutcome run(String tool, Map<String, Object> args, AuthenticatedUser user, ToolContext context) {
        try {
            switch (tool) {
                case AssistantTools.CREATE_DOCUMENT: {
                    DocInfo info = documents.create(user, context.conversationId(), context.messageSeq(), args,
                            context.results()::get, context.timezone());
                    return ToolOutcome.document(describe("Made", info), info);
                }
                case AssistantTools.RESTYLE_DOCUMENT: {
                    Object design = args.get("design");
                    DocInfo info = documents.restyle(String.valueOf(args.get("document_id")), user.id(),
                            args.get("theme") instanceof String t ? t : null,
                            design instanceof Map<?, ?> m ? (Map<String, Object>) m : null);
                    return ToolOutcome.document(describe("Restyled", info), info);
                }
                default: {
                    int limit = args.get("limit") instanceof Number n ? n.intValue() : 10;
                    List<Map<String, Object>> rows = new ArrayList<>();
                    for (DocInfo d : documents.list(user.id(), null, limit)) {
                        Map<String, Object> row = new LinkedHashMap<>();
                        row.put("document_id", d.id());
                        row.put("title", d.title());
                        row.put("pages", d.pages());
                        row.put("theme", d.theme());
                        row.put("created", d.createdAt());
                        rows.add(row);
                    }
                    return ToolOutcome.success(rows.isEmpty() ? "The person has no documents yet." : Json.write(rows));
                }
            }
        } catch (DocumentException e) {
            return ToolOutcome.failure(e.status(), e.getMessage());
        }
    }

    private static String describe(String verb, DocInfo d) {
        StringBuilder formats = new StringBuilder();
        for (DocInfo.Format f : d.formats()) {
            if (formats.length() > 0) {
                formats.append(", ");
            }
            formats.append(f.ext());
        }
        return verb + " the document \"" + d.title() + "\" (" + d.pages() + (d.pages() == 1 ? " page" : " pages") + ", style "
                + d.theme() + "). Its document_id is " + d.id() + ". The person now sees a card in the chat with a preview and "
                + "download buttons for: " + formats + ". Tell them in a sentence or two what it contains and that they can "
                + "download it or ask you to email it or restyle it. Do not paste its content into your reply.";
    }
}
