package com.fsdemo.auth;

public enum RoleCode {
    CASHIER,
    ACCOUNTANT,
    DIRECTOR_ASSISTANT,
    DEPUTY_DIRECTOR,
    DIRECTOR;

    public boolean isFullAccess() {
        return this != CASHIER;
    }
}
