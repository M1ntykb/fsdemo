package com.fsdemo.approval;

import com.fsdemo.auth.LoginUser;
import java.util.List;
import java.util.Map;

/** 两种现有业务的真实接缝：业务负责校验、可编辑性、通过后的基线/快照。 */
public interface ApprovalBusinessHandler {
    String flow();
    void lock(ApprovalRef ref);
    String status(ApprovalRef ref);
    boolean canSubmit(LoginUser user, ApprovalRef ref);
    String prepareSubmit(LoginUser user, ApprovalRef ref, String comment);
    void apply(LoginUser user, ApprovalRef ref, ApprovalAction action, String targetNode, String comment);
    default List<Map<String, Object>> changes(ApprovalRef ref) { return List.of(); }
}
