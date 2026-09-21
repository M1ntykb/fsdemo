package com.fsdemo.form;

final class CleanupCodes {

    static final String SELF = "CLEANUP_SELF";
    static final String COOP = "CLEANUP_COOP";
    static final String TICKET = "CLEANUP_TICKET";

    private CleanupCodes() {
    }

    static boolean isBuiltin(String code) {
        return SELF.equals(code) || COOP.equals(code) || TICKET.equals(code);
    }

    static boolean isTicket(String code) {
        return TICKET.equals(code);
    }

    static boolean isMonthly(String code) {
        return SELF.equals(code) || COOP.equals(code);
    }
}
