package com.garbigo.ai.tools;

import com.garbigo.ai.constant.Roles;
import com.garbigo.ai.enums.Risk;
import com.garbigo.ai.enums.Target;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** Fluent way to declare a tool in the catalog. */
public final class ToolBuilder {

    private final String name;
    private String description = "";
    private Set<String> roles = Roles.ALL;
    private Risk risk = Risk.READ;
    private Target target = Target.INTERNAL;
    private String method = "GET";
    private String path = "";
    private Map<String, Object> schema = Schema.obj().build();
    private final Set<String> query = new LinkedHashSet<>();
    private Function<Map<String, Object>, Map<String, Object>> shaper;
    private Function<Map<String, Object>, String> summarizer;

    private ToolBuilder(String name) {
        this.name = name;
    }

    public static ToolBuilder tool(String name) {
        return new ToolBuilder(name);
    }

    public ToolBuilder about(String text) {
        this.description = text;
        return this;
    }

    public ToolBuilder roles(Set<String> value) {
        this.roles = value;
        return this;
    }

    public ToolBuilder roles(String... value) {
        this.roles = Set.of(value);
        return this;
    }

    public ToolBuilder risk(Risk value) {
        this.risk = value;
        return this;
    }

    public ToolBuilder get(Target t, String p) {
        return call("GET", t, p);
    }

    public ToolBuilder post(Target t, String p) {
        return call("POST", t, p);
    }

    public ToolBuilder put(Target t, String p) {
        return call("PUT", t, p);
    }

    public ToolBuilder patch(Target t, String p) {
        return call("PATCH", t, p);
    }

    public ToolBuilder delete(Target t, String p) {
        return call("DELETE", t, p);
    }

    private ToolBuilder call(String m, Target t, String p) {
        this.method = m;
        this.target = t;
        this.path = p;
        return this;
    }

    public ToolBuilder args(Schema s) {
        this.schema = s.build();
        return this;
    }

    /** Arguments that go in the query string. On POST, PUT and PATCH everything else goes in the JSON body. */
    public ToolBuilder query(String... names) {
        query.addAll(Arrays.asList(names));
        return this;
    }

    public ToolBuilder body(Function<Map<String, Object>, Map<String, Object>> f) {
        this.shaper = f;
        return this;
    }

    public ToolBuilder summary(Function<Map<String, Object>, String> f) {
        this.summarizer = f;
        return this;
    }

    public ToolSpec build() {
        return new ToolSpec(name, description, roles, risk, target, method, path, schema,
                Set.copyOf(query), shaper, summarizer);
    }
}
