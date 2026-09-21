package com.fsdemo.auth;

public enum RoleCode {
    CASHIER,
    ACCOUNTANT,
    DIRECTOR_ASSISTANT,
    DEPUTY_DIRECTOR,
    DIRECTOR,
    SUPER_ADMIN;

    public boolean isFullAccess() {
        return this != CASHIER;
    }

    public boolean canManageSystem() {
        return this == DIRECTOR
                || this == DEPUTY_DIRECTOR
                || this == DIRECTOR_ASSISTANT
                || this == SUPER_ADMIN;
    }
}
