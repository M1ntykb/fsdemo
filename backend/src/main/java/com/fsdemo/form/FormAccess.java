package com.fsdemo.form;

import com.fsdemo.auth.LoginUser;
import com.fsdemo.common.ForbiddenException;

final class FormAccess {

    private FormAccess() {
    }

    static void assertCanRead(LoginUser user, Long orgId) {
        if (user.isFullAccess()) {
            return;
        }
        if (orgId == null || !user.getOrgId().equals(orgId)) {
            throw new ForbiddenException("出纳仅可查看本公司动态表单");
        }
    }

    static void assertCanWrite(LoginUser user, Long orgId) {
        if (user.isFullAccess()) {
            return;
        }
        if (orgId == null || !user.getOrgId().equals(orgId)) {
            throw new ForbiddenException("出纳仅可编辑本公司动态表单");
        }
    }
}
