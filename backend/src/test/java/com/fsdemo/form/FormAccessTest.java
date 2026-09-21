package com.fsdemo.form;

import com.fsdemo.auth.LoginUser;
import com.fsdemo.common.ForbiddenException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FormAccessTest {

    @Test
    void cashierCannotReadOtherOrg() {
        LoginUser user = cashier(21L);
        assertThrows(ForbiddenException.class, () -> FormAccess.assertCanRead(user, 24L));
        assertDoesNotThrow(() -> FormAccess.assertCanRead(user, 21L));
        assertDoesNotThrow(() -> FormAccess.assertCanWrite(user, 21L));
        assertThrows(ForbiddenException.class, () -> FormAccess.assertCanWrite(user, 24L));
    }

    @Test
    void fullAccessCanReadAnyOrg() {
        LoginUser user = new LoginUser();
        user.setFullAccess(true);
        user.setOrgId(2L);
        assertDoesNotThrow(() -> FormAccess.assertCanRead(user, 21L));
        assertDoesNotThrow(() -> FormAccess.assertCanWrite(user, 24L));
    }

    private static LoginUser cashier(long orgId) {
        LoginUser user = new LoginUser();
        user.setFullAccess(false);
        user.setOrgId(orgId);
        return user;
    }
}
