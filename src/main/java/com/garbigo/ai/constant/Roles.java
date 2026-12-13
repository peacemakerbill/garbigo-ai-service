package com.garbigo.ai.constant;

import java.util.Set;

/** The six Garbigo roles and the groups the tool catalog uses. */
public final class Roles {

    public static final String CLIENT = "CLIENT";
    public static final String COLLECTOR = "COLLECTOR";
    public static final String ADMIN = "ADMIN";
    public static final String OPERATIONS = "OPERATIONS";
    public static final String FINANCE = "FINANCE";
    public static final String SUPPORT = "SUPPORT";

    public static final Set<String> ALL = Set.of(CLIENT, COLLECTOR, ADMIN, OPERATIONS, FINANCE, SUPPORT);
    public static final Set<String> STAFF = Set.of(ADMIN, OPERATIONS, FINANCE, SUPPORT);
    public static final Set<String> FIELD = Set.of(CLIENT, COLLECTOR);

    private Roles() {
    }
}
