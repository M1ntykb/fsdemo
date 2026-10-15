package com.fsdemo.approval;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fsdemo.auth.LoginUser;
import com.fsdemo.common.satoken.LoginHelper;
import com.fsdemo.perf.FsPerfYearMapper;
import com.fsdemo.perf.FsPerfYear;
import com.fsdemo.perf.PerfPeopleService;
import com.fsdemo.perf.PerfService;
import com.fsdemo.system.SysRole;
import com.fsdemo.system.SysRoleMapper;
import com.fsdemo.system.SysUser;
import com.fsdemo.system.SysUserMapper;
import com.fsdemo.system.SysUserRole;
import com.fsdemo.system.SysUserRoleMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.reset;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// SpyBean 会创建独立上下文：独立 mem 库避免与其他测试上下文并发执行 Flyway。
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:fsdemo-year-freeze;MODE=MySQL;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@ActiveProfiles("test")
class YearApprovalFreezeTest {
    private static final AtomicLong IDS = new AtomicLong(82000);
    private static final AtomicInteger YEARS = new AtomicInteger(2075);
    private static final List<String> RESULT_TABLES = List.of(
            "fs_perf_year", "fs_perf_org", "fs_perf_line", "fs_perf_adjust",
            "fs_perf_operator", "fs_perf_award", "fs_perf_duty_month");

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DataSource dataSource;
    @Autowired private PerfService perf;
    @Autowired private SysUserMapper users;
    @Autowired private SysRoleMapper roles;
    @Autowired private SysUserRoleMapper userRoles;
    @MockitoSpyBean private PerfPeopleService people;
    @MockitoSpyBean private FsPerfYearMapper years;

    private final List<Long> fixtureUsers = new ArrayList<>();
    private final int year = YEARS.incrementAndGet();
    private long orgId;
    private String accountant;
    private PerfPeopleService peopleSpy;
    private FsPerfYearMapper yearsSpy;

    @BeforeEach
    void seedFictionalResults() throws Exception {
        peopleSpy = AopTestUtils.getUltimateTargetObject(people);
        yearsSpy = AopTestUtils.getUltimateTargetObject(years);
        orgId = IDS.incrementAndGet();
        jdbc.update("""
                INSERT INTO sys_dept(dept_id, parent_id, ancestors, dept_name, status, del_flag, region, fillable)
                VALUES (?, 0, '0', '示例冻结单位', '0', 0, 'DOMESTIC', 1)
                """, orgId);
        accountant = session("ACCOUNTANT");
        jdbc.update("INSERT INTO fs_perf_year(period_year, status) VALUES (?, 'OPEN')", year);
        // 故意保留不同于当前公式重算值的虚构已存结果，GET 不得悄悄替换。
        jdbc.update("""
                INSERT INTO fs_perf_org(period_year, org_id, adjust_inc, adjust_dec, adjust_net,
                    cash_income, net_cash, headcount, scale_factor, initial_profit,
                    adjusted_distributable, per_capita_wage, wage_pool, payable_wage, award_eligible)
                VALUES (?, ?, 10, 0, 10, 10, 10, 1, 1, 20, 20, 10, 10, 20, 1)
                """, year, orgId);
        jdbc.update("""
                INSERT INTO fs_perf_line(period_year, org_id, line_key, row_kind, section_code,
                    project_id, biz_year, project_name, region_code, age_years, base_amt,
                    cash_income, gross_margin, budget_margin, assess_profit, output_deduct, sort_no)
                VALUES (?, ?, 'p:freeze-project', 'DATA', 'SELF', 'freeze-project', ?,
                    '示例工程一', 'DOMESTIC', 1, 20, 10, 0.5, 0.5, 20, 10, 100)
                """, year, orgId, year);
        jdbc.update("""
                INSERT INTO fs_perf_adjust(period_year, org_id, direction, category_code,
                    amount, count_in_total, preset, sort_no)
                VALUES (?, ?, 'INC', 'FREE', 20, 1, 0, 1)
                """, year, orgId);
        jdbc.update("""
                INSERT INTO fs_perf_operator(period_year, org_id, person_name, role_code, share_ratio, quota, sort_no)
                VALUES (?, ?, '示例经营者甲', 'CHIEF', 1, 20, 1)
                """, year, orgId);
        jdbc.update("""
                INSERT INTO fs_perf_award(period_year, org_id, award_code, declared_amt, approved_amt, status)
                VALUES (?, ?, 'CASHFLOW', 10, 10, 'APPROVED')
                """, year, orgId);
        jdbc.update("""
                INSERT INTO fs_perf_duty_month(period_year, period_month, org_id, person_name,
                    role_code, region_code, attend_days, calendar_days, note)
                VALUES (?, 1, ?, '示例人员甲', 'CHIEF', 'DOMESTIC', 10, 31, '虚构原记录')
                """, year, orgId);
    }

    @AfterEach
    void removeFixtureUsers() {
        reset(peopleSpy, yearsSpy);
        for (long id : fixtureUsers) {
            userRoles.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, id));
            users.deleteById(id);
        }
        jdbc.update("DELETE FROM sys_dept WHERE dept_id=?", orgId);
    }

    @ParameterizedTest
    @ValueSource(strings = {"RUNNING", "LOCKED"})
    void frozenGetQueriesNeverChangeStoredValuesOrRowCounts(String frozenState) throws Exception {
        freeze(frozenState);
        Map<String, List<Map<String, Object>>> before = resultState();
        for (String uri : List.of("/api/perf/rollup", "/api/perf/awards", "/api/perf/adjust", "/api/perf/duty")) {
            mvc.perform(get(uri).header("Authorization", accountant)
                            .param("year", String.valueOf(year)).param("month", "1")
                            .param("orgId", String.valueOf(orgId)))
                    .andExpect(status().isOk());
            assertEquals(before, resultState(), uri + " 不得修改冻结结果或创建考核记录");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"RUNNING", "LOCKED"})
    void dutySaveIsRejectedAfterSubmissionOrFinalLock(String frozenState) throws Exception {
        freeze(frozenState);
        Map<String, List<Map<String, Object>>> before = resultState();
        postData("/api/perf/duty", accountant, dutyBody(), 400);
        assertThrows(IllegalArgumentException.class, () -> perf.saveDuty(actor(accountant), dutyForm()));
        assertEquals(before, resultState());
    }

    @Test
    void dutySaveSharesTheTransactionThatHoldsTheYearLock() throws Exception {
        AtomicReference<Object> lockConnection = new AtomicReference<>();
        AtomicBoolean wrote = new AtomicBoolean();
        doAnswer(invocation -> {
            assertTrue(TransactionSynchronizationManager.isActualTransactionActive(), "年度行锁必须在事务内取得");
            Object connection = TransactionSynchronizationManager.getResource(dataSource);
            assertNotNull(connection);
            lockConnection.set(connection);
            return jdbc.queryForObject("SELECT * FROM fs_perf_year WHERE period_year=? FOR UPDATE", (rs, n) -> {
                FsPerfYear row = new FsPerfYear();
                row.setId(rs.getLong("id")); row.setPeriodYear(rs.getInt("period_year")); row.setStatus(rs.getString("status"));
                return row;
            }, year);
        }).when(yearsSpy).lockYear(year);
        doAnswer(invocation -> {
            assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
            assertNotNull(lockConnection.get(), "保存前必须取得年度行锁");
            assertSame(lockConnection.get(), TransactionSynchronizationManager.getResource(dataSource),
                    "冻结检查、年度行锁与职务写入必须属于同一个事务连接");
            Object result = invocation.callRealMethod();
            wrote.set(true);
            return result;
        }).when(peopleSpy).saveDuty(any(LoginUser.class), any(PerfPeopleService.DutySave.class));

        JsonNode saved = postData("/api/perf/duty", accountant, dutyBody(), 200);
        assertTrue(wrote.get());
        assertEquals(1, saved.path("rows").size());
        assertEquals(0, new BigDecimal("20").compareTo(saved.path("rows").get(0).path("attendDays").decimalValue()));
    }

    @Test
    void dutyWriteFailureRollsBackDeleteAndReplacement() throws Exception {
        Map<String, List<Map<String, Object>>> before = resultState();
        doAnswer(invocation -> {
            invocation.callRealMethod();
            throw new IllegalArgumentException("虚构下游失败");
        }).when(peopleSpy).saveDuty(any(LoginUser.class), any(PerfPeopleService.DutySave.class));
        postData("/api/perf/duty", accountant, dutyBody(), 400);
        assertEquals(before, resultState());
    }

    @Test
    void bypassingTheYearServiceCannotStartAnIndependentDutyWrite() {
        Map<String, List<Map<String, Object>>> before = resultState();
        assertThrows(IllegalTransactionStateException.class,
                () -> people.saveDuty(actor(accountant), dutyForm()));
        assertEquals(before, resultState());
    }

    @Test
    void openYearSaveAndPullCalculateBeforeAnyReadRequest() throws Exception {
        postData("/api/perf/assess/lines", accountant, Map.of("year", year, "orgId", orgId,
                "lines", List.of(Map.of("projectId", "freeze-project", "bizYear", year,
                        "sectionCode", "SELF", "projectName", "示例工程一", "regionCode", "DOMESTIC",
                        "cashIncome", 10, "grossMargin", 0.5, "budgetMargin", 0.5))), 200);
        assertStoredInitialProfit("5");
        jdbc.update("UPDATE fs_perf_line SET assess_profit=20 WHERE period_year=? AND row_kind='DATA'", year);
        jdbc.update("UPDATE fs_perf_org SET initial_profit=20 WHERE period_year=? AND org_id=?", year, orgId);
        postData("/api/perf/assess/pull", accountant, Map.of("year", year, "orgId", orgId), 200);
        assertStoredInitialProfit("5");
    }

    @Test
    void legacyYearActionsRejectMissingAndPreviousRoundExpectedValues() throws Exception {
        JsonNode first = submit();
        for (String action : List.of("agree", "return", "lock", "withdraw")) {
            postData("/api/perf/year/" + action, accountant,
                    Map.of("year", year, "comment", "虚构办理意见"), 409);
        }
        JsonNode withdrawn = postData("/api/perf/year/withdraw", accountant, expectedBody(first), 200);
        assertEquals(year, withdrawn.path("year").asInt());
        assertEquals("OPEN", withdrawn.path("status").asText());
        assertTrue(withdrawn.has("node"));
        assertTrue(withdrawn.has("returnComment"));
        JsonNode second = submit();
        for (String action : List.of("agree", "return", "lock", "withdraw")) {
            postData("/api/perf/year/" + action, accountant, expectedBody(first), 409);
        }
        JsonNode current = data(mvc.perform(get("/api/approvals/context").header("Authorization", accountant)
                        .param("flow", "YEAR").param("year", String.valueOf(year)).param("month", "0").param("orgId", "0"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals(second.path("instanceId"), current.path("instanceId"));
        assertEquals(second.path("taskId"), current.path("taskId"));
        assertEquals(second.path("version"), current.path("version"));
    }

    @Test
    void legacyLockWithoutAnActiveTaskKeepsTheOriginalBadRequestMessage() throws Exception {
        mvc.perform(post("/api/perf/year/lock").header("Authorization", accountant)
                        .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(Map.of("year", year))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("未到财务主任节点，不能锁定"));
    }

    private void freeze(String state) throws Exception {
        JsonNode current = submit();
        assertEquals("RUNNING", current.path("status").asText());
        assertEquals("OPEN", current.path("businessStatus").asText());
        if ("LOCKED".equals(state)) {
            current = act(accountant, current, "AGREE");
            current = act(session("DEPUTY_DIRECTOR"), current, "AGREE");
            current = act(session("DIRECTOR"), current, "COMPLETE");
            assertEquals("LOCKED", current.path("businessStatus").asText());
        }
    }

    private JsonNode submit() throws Exception {
        return postData("/api/approvals/submit", accountant,
                Map.of("flow", "YEAR", "year", year, "month", 0, "orgId", 0), 200);
    }

    private JsonNode act(String session, JsonNode current, String action) throws Exception {
        return postData("/api/approvals/" + current.path("instanceId").asLong() + "/actions", session,
                Map.of("action", action, "taskId", current.path("taskId").asLong(),
                        "version", current.path("version").asInt()), 200);
    }

    private Map<String, Object> expectedBody(JsonNode current) {
        return Map.of("year", year, "instanceId", current.path("instanceId").asLong(),
                "taskId", current.path("taskId").asLong(), "version", current.path("version").asInt(),
                "comment", "虚构办理意见");
    }

    private Map<String, Object> dutyBody() {
        return Map.of("year", year, "month", 1, "orgId", orgId, "rows", List.of(Map.of(
                "personName", "示例人员乙", "roleCode", "CHIEF", "regionCode", "DOMESTIC",
                "attendDays", 20, "calendarDays", 31, "note", "虚构替换记录")));
    }

    private PerfPeopleService.DutySave dutyForm() {
        return json.convertValue(dutyBody(), PerfPeopleService.DutySave.class);
    }

    private Map<String, List<Map<String, Object>>> resultState() {
        Map<String, List<Map<String, Object>>> state = new LinkedHashMap<>();
        for (String table : RESULT_TABLES) {
            state.put(table, jdbc.queryForList("SELECT * FROM " + table + " WHERE period_year=? ORDER BY id", year));
        }
        return state;
    }

    private void assertStoredInitialProfit(String expected) {
        BigDecimal stored = jdbc.queryForObject(
                "SELECT initial_profit FROM fs_perf_org WHERE period_year=? AND org_id=?",
                BigDecimal.class, year, orgId);
        assertNotNull(stored);
        assertEquals(0, new BigDecimal(expected).compareTo(stored));
    }

    private JsonNode postData(String uri, String session, Map<String, Object> body, int expected) throws Exception {
        return data(mvc.perform(post(uri).header("Authorization", session).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(body)))
                .andExpect(status().is(expected)).andReturn().getResponse().getContentAsString());
    }

    private JsonNode data(String body) throws Exception {
        return json.readTree(body).path("data");
    }

    private LoginUser actor(String session) {
        return LoginHelper.getLoginUser(session.substring(7));
    }

    private String session(String role) throws Exception {
        long id = IDS.incrementAndGet();
        SysRole storedRole = roles.selectOne(new LambdaQueryWrapper<SysRole>().eq(SysRole::getRoleKey, role));
        assertNotNull(storedRole);
        SysUser person = new SysUser();
        person.setUserId(id);
        person.setUserName("year_freeze_test_" + id);
        person.setNickName("冻结测试人员" + id);
        person.setDeptId(orgId);
        person.setStatus("0");
        person.setDelFlag(0);
        String fixtureSecret = UUID.randomUUID().toString();
        person.setPassword(new BCryptPasswordEncoder().encode(fixtureSecret));
        users.insert(person);
        fixtureUsers.add(id);
        SysUserRole link = new SysUserRole();
        link.setUserId(id);
        link.setRoleId(storedRole.getRoleId());
        userRoles.insert(link);
        JsonNode signedIn = postData("/api/auth/login", "", Map.of(
                "username", person.getUserName(), "password", fixtureSecret), 200);
        String token = signedIn.path("token").asText();
        LoginHelper.getLoginUser(token).setPermissions(List.of("*"));
        return "Bearer " + token;
    }
}
