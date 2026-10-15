package com.fsdemo.perf;

import com.fsdemo.auth.LoginUser;
import com.fsdemo.common.ForbiddenException;

final class PerfAccess {

    private PerfAccess() {
    }

    static void assertCanRead(LoginUser user, Long orgId) {
        if (user.isFullAccess()) {
            return;
        }
        if (orgId == null || !orgId.equals(user.getOrgId())) {
            throw new ForbiddenException("仅可查看本单位绩效考核");
        }
    }

    static void assertCanWrite(LoginUser user, Long orgId) {
        if (user.isFullAccess()) {
            return;
        }
        if (orgId == null || !orgId.equals(user.getOrgId())) {
            throw new ForbiddenException("仅可编辑本单位绩效考核");
        }
    }
}
