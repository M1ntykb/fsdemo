package com.fsdemo.approval;

import com.fsdemo.auth.LoginUser;
import com.fsdemo.common.ForbiddenException;
import java.util.List;

final class ApprovalPermissions {
    private ApprovalPermissions() {}
    static boolean has(LoginUser user, String... permissions) {
        List<String> actual = user.getPermissions();
        if (actual == null) return false;
        if (actual.contains("*")) return true;
        for (String permission : permissions) if (actual.contains(permission)) return true;
        return false;
    }
    static boolean canRead(LoginUser user) { return has(user, "approval:query", "workbench:home:list"); }
    static boolean allows(LoginUser user, ApprovalRef ref, ApprovalAction action) {
        String legacy = switch (action) {
            case SUBMIT, WITHDRAW -> "YEAR".equals(ref.flow()) ? "perf:line:edit" : "workbench:period:submit";
            case AGREE -> "workbench:period:agree";
            case RETURN, RETURN_TO, TRANSFER -> "workbench:period:return";
            case COMPLETE -> "YEAR".equals(ref.flow()) ? "perf:year:lock" : "workbench:period:lock";
            case UNDO -> "workbench:period:agree";
        };
        String permission = switch (action) {
            case SUBMIT -> "approval:submit";
            case AGREE -> "approval:agree";
            case RETURN -> "approval:return";
            case RETURN_TO -> "approval:returnTo";
            case TRANSFER -> "approval:transfer";
            case WITHDRAW -> "approval:withdraw";
            case UNDO -> "approval:undo";
            case COMPLETE -> "approval:complete";
        };
        // 派生的通用按钮码不能扩大MONTH/YEAR原业务权限；两者同时满足才可办理。
        boolean businessGrant = has(user, legacy) || (action == ApprovalAction.UNDO && has(user, "workbench:period:return"));
        boolean actionGrant = has(user, permission, legacy) || (action == ApprovalAction.UNDO && has(user, "workbench:period:return"));
        return businessGrant && actionGrant;
    }
    static void assertAction(LoginUser user, ApprovalRef ref, ApprovalAction action) {
        if (!allows(user, ref, action)) throw new ForbiddenException("没有此审批操作的权限");
    }
}
