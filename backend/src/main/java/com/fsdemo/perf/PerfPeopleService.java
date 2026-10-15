package com.fsdemo.perf;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fsdemo.auth.LoginUser;
import com.fsdemo.common.ForbiddenException;
import com.fsdemo.system.SysDept;
import lombok.Data;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class PerfPeopleService {

    private final FsPerfOperatorMapper operatorMapper;
    private final FsPerfDutyMonthMapper dutyMapper;

    public PerfPeopleService(FsPerfOperatorMapper operatorMapper, FsPerfDutyMonthMapper dutyMapper) {
        this.operatorMapper = operatorMapper;
        this.dutyMapper = dutyMapper;
    }

    public List<FsPerfOperator> listOperators(int year, long orgId) {
        return operatorMapper.selectList(new LambdaQueryWrapper<FsPerfOperator>()
                .eq(FsPerfOperator::getPeriodYear, year)
                .eq(FsPerfOperator::getOrgId, orgId)
                .orderByAsc(FsPerfOperator::getSortNo)
                .orderByAsc(FsPerfOperator::getId));
    }

    public Map<String, Object> snapshot(SysDept dept, FsPerfOrg org) {
        List<FsPerfOperator> people = org == null ? List.of() : listOperators(org.getPeriodYear(), org.getOrgId());
        FsPerfOrg safe = org == null ? new FsPerfOrg() : org;
        Map<String, Object> view = PerfFloor.view(dept.getRegion(), safe, people);
        List<Map<String, Object>> rows = new ArrayList<>();
        for (FsPerfOperator person : people) {
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", person.getId());
            row.put("personName", person.getPersonName());
            row.put("roleCode", person.getRoleCode());
            row.put("shareRatio", person.getShareRatio());
            row.put("quota", person.getQuota());
            row.put("remark", person.getRemark());
            rows.add(row);
        }
        view.put("operators", rows);
        List<Map<String, String>> roles = new ArrayList<>();
        for (PerfOperatorRole role : PerfOperatorRole.values()) {
            Map<String, String> item = new LinkedHashMap<>();
            item.put("code", role.name());
            item.put("label", role.label());
            item.put("defaultShare", role.defaultShare().toPlainString());
            roles.add(item);
        }
        view.put("roles", roles);
        return view;
    }

    @Transactional
    public void replaceOperators(int year, long orgId, List<OperatorForm> forms) {
        operatorMapper.delete(new LambdaQueryWrapper<FsPerfOperator>()
                .eq(FsPerfOperator::getPeriodYear, year)
                .eq(FsPerfOperator::getOrgId, orgId));
        int sort = 1;
        boolean chief = false;
        for (OperatorForm form : forms == null ? List.<OperatorForm>of() : forms) {
            if (form == null || form.getPersonName() == null || form.getPersonName().isBlank()) {
                continue;
            }
            PerfOperatorRole role = PerfOperatorRole.parse(form.getRoleCode());
            if (role == PerfOperatorRole.CHIEF) {
                if (chief) {
                    throw new IllegalArgumentException("正职只能有一位");
                }
                chief = true;
            }
            String name = form.getPersonName().trim();
            if (name.length() > 50) {
                throw new IllegalArgumentException("姓名不能超过 50 字");
            }
            FsPerfOperator row = new FsPerfOperator();
            row.setPeriodYear(year);
            row.setOrgId(orgId);
            row.setPersonName(name);
            row.setRoleCode(role.name());
            row.setShareRatio(shareOf(role, form.getShareRatio()));
            row.setSortNo(sort++);
            row.setRemark(noteOf(form.getRemark()));
            operatorMapper.insert(row);
        }
    }

    public void applyQuotas(FsPerfOrg org, boolean cleanupBelowTen) {
        List<FsPerfOperator> people = listOperators(org.getPeriodYear(), org.getOrgId());
        if (people.isEmpty()) {
            return;
        }
        BigDecimal chiefBase = nz(org.getPerCapitaWage()).multiply(new BigDecimal("3"));
        FsPerfOperator chief = null;
        for (FsPerfOperator person : people) {
            PerfOperatorRole role = PerfOperatorRole.parse(person.getRoleCode());
            BigDecimal share = role == PerfOperatorRole.CHIEF ? BigDecimal.ONE : nz(person.getShareRatio());
            person.setShareRatio(share.setScale(4, RoundingMode.HALF_UP));
            person.setQuota(money(chiefBase.multiply(share)));
            operatorMapper.updateById(person);
            if (role == PerfOperatorRole.CHIEF && chief == null) {
                chief = person;
            }
        }
        if (!cleanupBelowTen) {
            org.setManagerDeduct(money(BigDecimal.ZERO));
        } else if (chief != null) {
            org.setManagerDeduct(money(nz(chief.getQuota()).multiply(new BigDecimal("0.05"))));
        }
    }

    public Map<String, Object> duty(LoginUser user, int year, int month, long orgId) {
        requireFull(user);
        requireMonth(month);
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("year", year);
        view.put("month", month);
        view.put("orgId", orgId);
        view.put("calculated", false);
        view.put("rows", listDuty(year, month, orgId));
        return view;
    }

    /** 必须加入 PerfService 的年度行锁事务，不能独立保存。 */
    @Transactional(propagation = Propagation.MANDATORY)
    public Map<String, Object> saveDuty(LoginUser user, DutySave form) {
        requireFull(user);
        if (form == null) {
            throw new IllegalArgumentException("请填写出勤");
        }
        requireMonth(form.getMonth());
        dutyMapper.delete(new LambdaQueryWrapper<FsPerfDutyMonth>()
                .eq(FsPerfDutyMonth::getPeriodYear, form.getYear())
                .eq(FsPerfDutyMonth::getPeriodMonth, form.getMonth())
                .eq(FsPerfDutyMonth::getOrgId, form.getOrgId()));
        for (DutyForm row : form.getRows() == null ? List.<DutyForm>of() : form.getRows()) {
            if (row == null || row.getPersonName() == null || row.getPersonName().isBlank()) {
                continue;
            }
            PerfOperatorRole.parse(row.getRoleCode());
            String region = normalizeRegion(row.getRegionCode());
            String name = row.getPersonName().trim();
            if (name.length() > 50) {
                throw new IllegalArgumentException("姓名不能超过 50 字");
            }
            if (row.getAttendDays() != null && row.getAttendDays().signum() < 0) {
                throw new IllegalArgumentException("出勤天数不能为负");
            }
            if (row.getCalendarDays() != null && (row.getCalendarDays() < 28 || row.getCalendarDays() > 31)) {
                throw new IllegalArgumentException("当月日历天数应在 28 到 31 之间");
            }
            FsPerfDutyMonth stored = new FsPerfDutyMonth();
            stored.setPeriodYear(form.getYear());
            stored.setPeriodMonth(form.getMonth());
            stored.setOrgId(form.getOrgId());
            stored.setPersonName(name);
            stored.setRoleCode(row.getRoleCode());
            stored.setRegionCode(region);
            stored.setAttendDays(row.getAttendDays());
            stored.setCalendarDays(row.getCalendarDays());
            stored.setNote(noteOf(row.getNote()));
            dutyMapper.insert(stored);
        }
        return duty(user, form.getYear(), form.getMonth(), form.getOrgId());
    }

    private List<FsPerfDutyMonth> listDuty(int year, int month, long orgId) {
        return dutyMapper.selectList(new LambdaQueryWrapper<FsPerfDutyMonth>()
                .eq(FsPerfDutyMonth::getPeriodYear, year)
                .eq(FsPerfDutyMonth::getPeriodMonth, month)
                .eq(FsPerfDutyMonth::getOrgId, orgId)
                .orderByAsc(FsPerfDutyMonth::getId));
    }

    private static void requireFull(LoginUser user) {
        if (user == null || !user.isFullAccess()) {
            throw new ForbiddenException("仅机关财务可维护职务出勤");
        }
    }

    private static void requireMonth(int month) {
        if (month < 1 || month > 12) {
            throw new IllegalArgumentException("月份不正确");
        }
    }

    private static BigDecimal shareOf(PerfOperatorRole role, BigDecimal share) {
        if (role == PerfOperatorRole.CHIEF) {
            return BigDecimal.ONE.setScale(4, RoundingMode.HALF_UP);
        }
        BigDecimal value = share == null ? role.defaultShare() : share;
        if (value.signum() <= 0 || value.compareTo(BigDecimal.ONE) > 0) {
            throw new IllegalArgumentException("份额需大于 0 且不超过 100%");
        }
        return value.setScale(4, RoundingMode.HALF_UP);
    }

    private static String normalizeRegion(String raw) {
        if (PerfFormulas.OVERSEAS.equals(raw)) {
            return PerfFormulas.OVERSEAS;
        }
        if (PerfFormulas.DOMESTIC.equals(raw) || raw == null || raw.isBlank()) {
            return PerfFormulas.DOMESTIC;
        }
        throw new IllegalArgumentException("未知区域口径");
    }

    private static String noteOf(String note) {
        if (note == null || note.isBlank()) {
            return "";
        }
        String trimmed = note.trim();
        if (trimmed.length() > 200) {
            throw new IllegalArgumentException("备注不能超过 200 字");
        }
        return trimmed;
    }

    private static BigDecimal nz(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private static BigDecimal money(BigDecimal value) {
        return value.setScale(4, RoundingMode.HALF_UP);
    }

    @Data
    public static class OperatorForm {
        private String personName;
        private String roleCode;
        private BigDecimal shareRatio;
        private String remark;
    }

    @Data
    public static class DutyForm {
        private String personName;
        private String roleCode;
        private String regionCode;
        private BigDecimal attendDays;
        private Integer calendarDays;
        private String note;
    }

    @Data
    public static class DutySave {
        private int year;
        private int month;
        private long orgId;
        private List<DutyForm> rows;
    }
}
