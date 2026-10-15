package com.fsdemo.auth;

public enum RoleCode {
    CASHIER,
    COMPREHENSIVE,
    OPS_SPECIALIST,
    DEPT_MANAGER,
    ACCOUNTANT,
    DIRECTOR_ASSISTANT,
    DEPUTY_DIRECTOR,
    DIRECTOR,
    SUPER_ADMIN;

    public boolean isOrgScoped() {
        return this == CASHIER || this == COMPREHENSIVE || this == DEPT_MANAGER;
    }

    public boolean isFullAccess() {
        return !isOrgScoped();
    }

    public boolean canManageSystem() {
        return this == DIRECTOR
                || this == DEPUTY_DIRECTOR
                || this == DIRECTOR_ASSISTANT
                || this == SUPER_ADMIN;
    }
}
