package com.fsdemo.audit;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fsdemo.auth.LoginUser;
import com.fsdemo.common.ForbiddenException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class OperLogService {

    private static final int LIMIT = 50;

    private final FsOperLogMapper logMapper;

    public OperLogService(FsOperLogMapper logMapper) {
        this.logMapper = logMapper;
    }

    public void record(
            LoginUser user,
            String action,
            String target,
            Integer year,
            Integer month,
            Long targetOrgId,
            String summary
    ) {
        recordRaw(
                user == null ? null : user.getUsername(),
                user == null ? null : user.getRoleCode(),
                user == null ? null : user.getOrgId(),
                action,
                target,
                year,
                month,
                targetOrgId,
                summary
        );
    }

    public void recordRaw(
            String username,
            String roleCode,
            Long orgId,
            String action,
            String target,
            Integer year,
            Integer month,
            Long targetOrgId,
            String summary
    ) {
        FsOperLog row = new FsOperLog();
        row.setUsername(clip(username, 50));
        row.setRoleCode(clip(roleCode, 30));
        row.setOrgId(orgId);
        row.setAction(action);
        row.setTarget(clip(target, 80));
        row.setPeriodYear(year);
        row.setPeriodMonth(month);
        row.setTargetOrgId(targetOrgId);
        row.setSummary(clip(summary, 200));
        row.setCreatedAt(LocalDateTime.now());
        logMapper.insert(row);
    }

    public List<Map<String, Object>> list(LoginUser user, String username) {
        String filter = username == null ? null : username.trim();
        if (!user.isFullAccess()) {
            if (filter != null && !filter.isEmpty() && !filter.equals(user.getUsername())) {
                throw new ForbiddenException("不能查看他人的操作日志");
            }
            filter = user.getUsername();
        }
        LambdaQueryWrapper<FsOperLog> query = new LambdaQueryWrapper<FsOperLog>()
                .orderByDesc(FsOperLog::getCreatedAt)
                .orderByDesc(FsOperLog::getId)
                .last("LIMIT " + LIMIT);
        if (filter != null && !filter.isEmpty()) {
            query.eq(FsOperLog::getUsername, filter);
        }
        List<Map<String, Object>> out = new ArrayList<>();
        for (FsOperLog row : logMapper.selectList(query)) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", row.getId());
            item.put("username", row.getUsername());
            item.put("roleCode", row.getRoleCode());
            item.put("orgId", row.getOrgId());
            item.put("action", row.getAction());
            item.put("target", row.getTarget());
            item.put("year", row.getPeriodYear());
            item.put("month", row.getPeriodMonth());
            item.put("targetOrgId", row.getTargetOrgId());
            item.put("summary", row.getSummary());
            item.put("createdAt", row.getCreatedAt());
            out.add(item);
        }
        return out;
    }

    private static String clip(String value, int max) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() <= max) {
            return trimmed;
        }
        return trimmed.substring(0, max);
    }
}
