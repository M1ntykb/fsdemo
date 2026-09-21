package com.fsdemo.trail;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fsdemo.auth.LoginUser;
import com.fsdemo.common.ForbiddenException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Service
public class TrailService {

    public static final Set<String> CLIENT_ACTIONS = Set.of(
            "OPEN", "ADD_ROW", "DELETE_ROW", "CLEAR_ROW",
            "ADD_COL", "DELETE_COL", "PRINT", "EXPORT"
    );

    private static final int MAX_DETAIL = 500;
    private static final int MAX_TARGET = 200;
    private static final int QUERY_LIMIT = 200;

    private final FsTrailMapper trailMapper;

    public TrailService(FsTrailMapper trailMapper) {
        this.trailMapper = trailMapper;
    }

    public void record(
            LoginUser user,
            String action,
            Integer year,
            Integer month,
            Long orgId,
            String target,
            String detail,
            String result
    ) {
        FsTrail row = new FsTrail();
        row.setUsername(user.getUsername());
        row.setDisplayName(user.getDisplayName());
        row.setRoleCode(user.getRoleCode());
        row.setOrgId(orgId);
        row.setPeriodYear(year);
        row.setPeriodMonth(month);
        row.setTarget(clip(target, MAX_TARGET));
        row.setAction(action);
        row.setDetail(clip(detail, MAX_DETAIL));
        row.setResult(result == null || result.isBlank() ? "SUCCESS" : result);
        row.setCreatedAt(LocalDateTime.now());
        trailMapper.insert(row);
    }

    public void recordClient(LoginUser user, TrailWriteRequest req) {
        if (req.getAction() == null || !CLIENT_ACTIONS.contains(req.getAction())) {
            throw new IllegalArgumentException("不支持的流痕动作");
        }
        if (!user.isFullAccess() && req.getOrgId() != null && !user.getOrgId().equals(req.getOrgId())) {
            throw new ForbiddenException("出纳仅可记录本公司操作");
        }
        Long orgId = user.isFullAccess() ? req.getOrgId() : user.getOrgId();
        record(user, req.getAction(), req.getYear(), req.getMonth(), orgId, req.getTarget(), req.getDetail(), "SUCCESS");
    }

    public List<FsTrail> query(
            LoginUser user,
            String roleCode,
            String username,
            String action,
            Integer year,
            Integer month,
            Long orgId,
            LocalDateTime from,
            LocalDateTime to
    ) {
        LambdaQueryWrapper<FsTrail> q = new LambdaQueryWrapper<FsTrail>().orderByDesc(FsTrail::getId).last("LIMIT " + QUERY_LIMIT);
        if (!user.isFullAccess()) {
            q.eq(FsTrail::getUsername, user.getUsername());
        } else {
            if (roleCode != null && !roleCode.isBlank()) {
                q.eq(FsTrail::getRoleCode, roleCode.trim());
            }
            if (username != null && !username.isBlank()) {
                q.eq(FsTrail::getUsername, username.trim());
            }
        }
        if (action != null && !action.isBlank()) {
            q.eq(FsTrail::getAction, action.trim());
        }
        if (year != null) {
            q.eq(FsTrail::getPeriodYear, year);
        }
        if (month != null) {
            q.eq(FsTrail::getPeriodMonth, month);
        }
        if (orgId != null && user.isFullAccess()) {
            q.eq(FsTrail::getOrgId, orgId);
        }
        if (from != null) {
            q.ge(FsTrail::getCreatedAt, from);
        }
        if (to != null) {
            q.le(FsTrail::getCreatedAt, to);
        }
        return trailMapper.selectList(q);
    }

    public String exportCsv(
            LoginUser user,
            String roleCode,
            String username,
            String action,
            Integer year,
            Integer month,
            Long orgId,
            LocalDateTime from,
            LocalDateTime to
    ) {
        if (!user.isFullAccess()) {
            throw new ForbiddenException("仅机关财务可导出流痕清单");
        }
        List<FsTrail> rows = query(user, roleCode, username, action, year, month, orgId, from, to);
        StringBuilder sb = new StringBuilder();
        sb.append("时间,操作人,账号,角色,账期,对象,动作,说明,结果\n");
        for (FsTrail row : rows) {
            sb.append(csv(row.getCreatedAt())).append(',')
                    .append(csv(row.getDisplayName())).append(',')
                    .append(csv(row.getUsername())).append(',')
                    .append(csv(row.getRoleCode())).append(',')
                    .append(csv(period(row))).append(',')
                    .append(csv(row.getTarget())).append(',')
                    .append(csv(row.getAction())).append(',')
                    .append(csv(row.getDetail())).append(',')
                    .append(csv(row.getResult())).append('\n');
        }
        return sb.toString();
    }

    private static String period(FsTrail row) {
        if (row.getPeriodYear() == null || row.getPeriodMonth() == null) {
            return "";
        }
        return row.getPeriodYear() + "-" + String.format("%02d", row.getPeriodMonth());
    }

    private static String csv(Object value) {
        String text = value == null ? "" : String.valueOf(value).replace("\"", "\"\"");
        return "\"" + text + "\"";
    }

    private static String clip(String value, int max) {
        if (value == null) {
            return null;
        }
        String cleaned = value.replaceAll("[\\p{Cntrl}&&[^\r\n\t]]", "").trim();
        if (cleaned.length() <= max) {
            return cleaned;
        }
        return cleaned.substring(0, max);
    }
}
