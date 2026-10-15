package com.fsdemo.approval;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fsdemo.auth.LoginUser;
import com.fsdemo.common.satoken.LoginHelper;
import com.fsdemo.system.SysRole;
import com.fsdemo.system.SysRoleMapper;
import com.fsdemo.system.SysUser;
import com.fsdemo.system.SysUserMapper;
import com.fsdemo.system.SysUserRole;
import com.fsdemo.system.SysUserRoleMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import com.fsdemo.period.SnapshotService;
import static org.mockito.Mockito.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.Future;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@ActiveProfiles("test")
class ApprovalModuleApiTest {
    private static final AtomicLong IDS = new AtomicLong(71000);
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired SysUserMapper users;
    @Autowired SysRoleMapper roles;
    @Autowired SysUserRoleMapper userRoles;
    @Autowired JdbcTemplate jdbc;
    @MockitoSpyBean SnapshotService snapshots;
    private final List<Long> fixtureIds = new ArrayList<>();

    @AfterEach
    void removeFixtureUsers() {
        reset(snapshots);
        for (long id : fixtureIds) {
            userRoles.delete(new LambdaQueryWrapper<SysUserRole>().eq(SysUserRole::getUserId, id));
            users.deleteById(id);
        }
    }

    @Test
    void scopedUsersCannotReadOtherUnitOrTheInstituteYear() throws Exception {
        String session = session("COMPREHENSIVE", 21);
        mvc.perform(get("/api/flows/view").header("Authorization", session)
                        .param("flow", "MONTH").param("year", "2038").param("month", "1").param("orgId", "22"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/flows/trail").header("Authorization", session)
                        .param("flow", "YEAR").param("year", "2038"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/approvals/context").header("Authorization", session)
                        .param("flow", "MONTH").param("year", "2038").param("month", "1").param("orgId", "22"))
                .andExpect(status().isForbidden());
    }

    @Test
    void submissionCreatesRoundsAndCannotWithdrawAfterAnyDecision() throws Exception {
        String applicant = session("COMPREHENSIVE", 21);
        String ops = session("OPS_SPECIALIST", 2);
        Map<String, Object> ref = ref("MONTH", 2038, 2, 21);
        JsonNode first = submit(applicant, ref);
        assertEquals("RUNNING", first.path("status").asText());
        assertTrue(hasAction(first, "WITHDRAW"));
        JsonNode withdrawn = action(applicant, first, "WITHDRAW", null, null, null, 200);
        assertEquals("WITHDRAWN", withdrawn.path("status").asText());
        assertEquals("DRAFT", withdrawn.path("businessStatus").asText());
        JsonNode second = submit(applicant, ref);
        assertNotEquals(first.path("instanceId").asLong(), second.path("instanceId").asLong());
        assertEquals(2, second.path("round").asInt());
        JsonNode manager = action(ops, second, "AGREE", "核对完成", null, null, 200);
        JsonNode applicantView = context(applicant, ref);
        assertFalse(hasAction(applicantView, "WITHDRAW"));
        assertEquals("MANAGER", manager.path("currentNode").asText());
        action(applicant, manager, "WITHDRAW", null, null, null, 403);
    }

    @Test
    void returnToVisitedNodeKeepsHistoryAndRechecksDownstream() throws Exception {
        String applicant = session("COMPREHENSIVE", 21);
        String ops = session("OPS_SPECIALIST", 2);
        String manager = session("DEPT_MANAGER", 21);
        String accountant = session("ACCOUNTANT", 2);
        String director = session("DIRECTOR", 2);
        Map<String, Object> ref = ref("MONTH", 2038, 3, 21);
        JsonNode current = submit(applicant, ref);
        current = action(ops, current, "AGREE", "运营意见", null, null, 200);
        current = action(manager, current, "AGREE", "经理意见", null, null, 200);
        current = action(accountant, current, "AGREE", "会计意见", null, null, 200);
        action(director, current, "RETURN_TO", "不能回当前节点", "LOCK", null, 400);
        current = action(director, current, "RETURN_TO", "请重新核对", "OPS", null, 200);
        assertEquals("OPS", current.path("currentNode").asText());
        assertEquals("SUBMITTED", current.path("businessStatus").asText());
        JsonNode detail = data(mvc.perform(get("/api/approvals/" + current.path("instanceId").asLong())
                .header("Authorization", director)).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals(5, detail.path("timeline").size());
        assertEquals("wait", detail.path("nodes").get(3).path("state").asText());
        current = action(ops, current, "AGREE", "重新核对", null, null, 200);
        current = action(manager, current, "AGREE", null, null, null, 200);
        current = action(accountant, current, "AGREE", null, null, null, 200);
        current = action(director, current, "COMPLETE", "初稿通过", null, null, 200);
        assertEquals("APPROVED", current.path("status").asText());
        assertEquals("LOCKED", current.path("businessStatus").asText());
        assertFalse(hasAction(current, "UNDO"));
    }

    @Test
    void transferIsExclusiveAndUnitScoped() throws Exception {
        String applicant = session("COMPREHENSIVE", 21);
        String ops = session("OPS_SPECIALIST", 2);
        String manager = session("DEPT_MANAGER", 21);
        String peer = session("DEPT_MANAGER", 21);
        String other = session("DEPT_MANAGER", 22);
        Map<String, Object> ref = ref("MONTH", 2038, 4, 21);
        JsonNode current = action(ops, submit(applicant, ref), "AGREE", null, null, null, 200);
        action(manager, current, "TRANSFER", "跨单位不允许", null, username(other), 400);
        current = action(manager, current, "TRANSFER", "请代看", null, username(peer), 200);
        assertFalse(hasAction(context(manager, ref), "AGREE"));
        assertTrue(hasAction(context(peer, ref), "AGREE"));
        action(manager, current, "AGREE", null, null, null, 403);
        action(peer, current, "AGREE", null, null, null, 200);
    }

    @Test
    void reviewerUndoIsSeparateAndStaleActionsConflict() throws Exception {
        String applicant = session("COMPREHENSIVE", 21);
        String ops = session("OPS_SPECIALIST", 2);
        String manager = session("DEPT_MANAGER", 21);
        Map<String, Object> ref = ref("MONTH", 2038, 5, 21);
        JsonNode first = submit(applicant, ref);
        JsonNode moved = action(ops, first, "AGREE", null, null, null, 200);
        action(ops, first, "AGREE", null, null, null, 409);
        JsonNode restored = action(ops, moved, "UNDO", "修正本次意见", null, null, 200);
        assertEquals("OPS", restored.path("currentNode").asText());
        assertFalse(hasAction(context(applicant, ref), "WITHDRAW"));
        assertFalse(hasAction(context(manager, ref), "AGREE"));
        JsonNode movedAgain = action(ops, restored, "AGREE", null, null, null, 200);
        JsonNode returned = action(manager, movedAgain, "RETURN_TO", "请填报人更正", "SUBMIT", null, 200);
        assertEquals("RETURNED", returned.path("status").asText());
        assertFalse(hasAction(returned, "UNDO"));
    }

    @Test
    void yearCanWithdrawButDuplicateSubmissionDoesNotResetTheTask() throws Exception {
        String accountant = session("ACCOUNTANT", 2);
        String deputy = session("DEPUTY_DIRECTOR", 2);
        String director = session("DIRECTOR", 2);
        Map<String, Object> ref = ref("YEAR", 2038, 0, 0);
        JsonNode first = submit(accountant, ref);
        postData("/api/approvals/submit", accountant, ref, 409);
        assertEquals(first.path("taskId").asLong(), context(accountant, ref).path("taskId").asLong());
        JsonNode withdrawn = action(accountant, first, "WITHDRAW", null, null, null, 200);
        assertEquals("OPEN", withdrawn.path("businessStatus").asText());
        JsonNode current = submit(accountant, ref);
        current = action(accountant, current, "AGREE", null, null, null, 200);
        current = action(deputy, current, "AGREE", null, null, null, 200);
        current = action(director, current, "COMPLETE", null, null, null, 200);
        assertEquals("LOCKED", current.path("businessStatus").asText());
        postData("/api/approvals/submit", accountant, ref, 400);
    }

    @Test
    void longOpinionsAreRejectedWithoutTruncationOrFlowChange() throws Exception {
        String applicant = session("COMPREHENSIVE", 21);
        String ops = session("OPS_SPECIALIST", 2);
        Map<String, Object> ref = ref("MONTH", 2038, 6, 21);
        JsonNode current = submit(applicant, ref);
        action(ops, current, "RETURN", " ", null, null, 400);
        action(ops, current, "AGREE", "测".repeat(1001), null, null, 400);
        assertEquals(current.path("version").asInt(), context(ops, ref).path("version").asInt());
        action(ops, current, "AGREE", "测".repeat(1000), null, null, 200);
    }

    @Test
    void readOnlyMenuGrantCannotSubmitOrAct() throws Exception {
        String applicant = session("COMPREHENSIVE", 21);
        LoginHelper.getLoginUser(applicant.substring(7)).setPermissions(List.of("approval:list", "approval:query"));
        Map<String,Object> ref = ref("MONTH", 2039, 2, 21);
        assertFalse(hasAction(context(applicant, ref), "SUBMIT"));
        postData("/api/approvals/submit", applicant, ref, 403);
    }

    @Test
    void oldWithdrawalCannotReplayAgainstANewerRound() throws Exception {
        String applicant=session("COMPREHENSIVE",21);
        Map<String,Object> ref=ref("MONTH",2036,6,21);
        JsonNode first=submit(applicant,ref);
        action(applicant,first,"WITHDRAW",null,null,null,200);
        JsonNode second=submit(applicant,ref);
        Map<String,Object> delayed=new LinkedHashMap<>(ref);
        delayed.put("instanceId",first.path("instanceId").asLong());delayed.put("taskId",first.path("taskId").asLong());delayed.put("version",first.path("version").asInt());
        postData("/api/sheets/period/withdraw",applicant,delayed,409);
        assertEquals(second.path("instanceId").asLong(),context(applicant,ref).path("instanceId").asLong());
        assertEquals("RUNNING",context(applicant,ref).path("status").asText());
        postData("/api/sheets/period/withdraw",applicant,ref,409);
    }

    @Test
    void existingDefinitionVersionsCompleteInOrderAndKeepTheirVersion() throws Exception {
        String accountant=session("ACCOUNTANT",2), deputy=session("DEPUTY_DIRECTOR",2), director=session("DIRECTOR",2);
        String ops=session("OPS_SPECIALIST",2), manager=session("DEPT_MANAGER",21);
        Map<String,String> handlers=Map.of("REVIEW",accountant,"DEPUTY",deputy,"LOCK",director,"OPS",ops,"MANAGER",manager);
        List<Map.Entry<String,Integer>> versions=List.of(Map.entry("MONTH",1),Map.entry("MONTH",2),Map.entry("MONTH",3),Map.entry("YEAR",1),Map.entry("YEAR",2));
        int year=2060;
        for(var definition:versions) {
            String business=definition.getKey();int version=definition.getValue();boolean monthly="MONTH".equals(business);
            Map<String,Object> businessRef=ref(business,year++,monthly?1:0,monthly?21:0);
            String applicant=session(monthly?"COMPREHENSIVE":"ACCOUNTANT",monthly?21:2);
            JsonNode initial=submit(applicant,businessRef);long instanceId=initial.path("instanceId").asLong();
            // 将夹具置为旧定义的真实在途状态；新版提交仍使用最新定义，不修改定义表。
            List<String> nodes=monthly && version==3 ? List.of("OPS","MANAGER","REVIEW","LOCK")
                    : version==2 ? List.of("REVIEW","DEPUTY","LOCK") : List.of("REVIEW","LOCK");
            jdbc.update("UPDATE fs_flow_instance SET def_version=? WHERE id=?",version,instanceId);
            jdbc.update("UPDATE fs_flow_task SET def_version=?,node_code=? WHERE instance_id=? AND status='OPEN'",version,nodes.getFirst(),instanceId);
            jdbc.update("UPDATE fs_flow_trail SET def_version=? WHERE instance_id=?",version,instanceId);
            JsonNode terminalRequest=initial;
            for(String node:nodes) {
                JsonNode current=context(handlers.get(node),businessRef);
                if ("LOCK".equals(node)) terminalRequest=current;
                assertEquals(version,current.path("defVersion").asInt());
                assertEquals(node,current.path("currentNode").asText());
                action(handlers.get(node),current,"LOCK".equals(node)?"COMPLETE":"AGREE",null,null,null,200);
            }
            JsonNode completed=context(director,businessRef);
            assertEquals("APPROVED",completed.path("status").asText());
            assertEquals("LOCKED",completed.path("businessStatus").asText());
            assertEquals(version,completed.path("defVersion").asInt());
            assertFalse(hasAction(completed,"UNDO"));
            assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM fs_flow_task WHERE instance_id=? AND status='OPEN'",Integer.class,instanceId));
            action(director,terminalRequest,"COMPLETE",null,null,null,409);
        }
    }

    @Test
    void approvalListAcceptsEveryStatusShownByTheFilter() throws Exception {
        String applicant=session("COMPREHENSIVE",21);
        for(String state:List.of("DRAFT","RUNNING","RETURNED","WITHDRAWN","APPROVED","ARCHIVED")) {
            mvc.perform(get("/api/approvals").header("Authorization",applicant).param("tab","mine")
                    .param("year","2054").param("status",state)).andExpect(status().isOk());
        }
        mvc.perform(get("/api/approvals").header("Authorization",applicant).param("status","INVALID"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void newCalendarYearReadsDoNotCreateStatusRows() throws Exception {
        String accountant = session("ACCOUNTANT", 2);
        Map<String,Object> businessRef = ref("YEAR", 2052, 0, 0);
        assertEquals("OPEN", context(accountant, businessRef).path("businessStatus").asText());
        for (String uri : List.of("/api/perf/rollup", "/api/perf/year-param")) {
            JsonNode view = data(mvc.perform(get(uri).header("Authorization", accountant).param("year", "2052"))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
            assertEquals("OPEN", view.path("status").asText());
        }
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM fs_perf_year WHERE period_year=2052", Integer.class));
    }

    @Test
    void legacyWithdrawalRequiresAUserReasonWhenUndoingADecision() throws Exception {
        for (String business : List.of("MONTH", "YEAR")) {
            boolean monthly = "MONTH".equals(business);
            String applicant = session(monthly ? "COMPREHENSIVE" : "ACCOUNTANT", monthly ? 21 : 2);
            String handler = session(monthly ? "OPS_SPECIALIST" : "ACCOUNTANT", 2);
            Map<String,Object> businessRef = ref(business, 2051, monthly ? 1 : 0, monthly ? 21 : 0);
            JsonNode current = action(handler, submit(applicant, businessRef), "AGREE", null, null, null, 200);
            Map<String,Object> expected = new LinkedHashMap<>(businessRef);
            expected.put("instanceId", current.path("instanceId").asLong());
            expected.put("taskId", current.path("taskId").asLong());
            expected.put("version", current.path("version").asInt());
            String uri = monthly ? "/api/sheets/period/withdraw" : "/api/perf/year/withdraw";
            postData(uri, handler, expected, 400);
            expected.put("comment", "   ");
            postData(uri, handler, expected, 400);
            expected.put("comment", "字".repeat(1001));
            postData(uri, handler, expected, 400);
            assertEquals(current.path("version").asInt(), context(handler, businessRef).path("version").asInt());
            expected.put("comment", "修正示例审批意见");
            postData(uri, handler, expected, 200);
            JsonNode restored = context(handler, businessRef);
            assertEquals(monthly ? "OPS" : "REVIEW", restored.path("currentNode").asText());
            assertEquals("修正示例审批意见", jdbc.queryForObject(
                    "SELECT comment_text FROM fs_flow_trail WHERE instance_id=? AND action='UNDO'", String.class,
                    current.path("instanceId").asLong()));
        }
    }

    @Test
    void oldSessionCannotReadAfterRoleOrUnitChanges() throws Exception {
        String accountant=session("ACCOUNTANT",2);
        LoginUser login=LoginHelper.getLoginUser(accountant.substring(7));
        jdbc.update("UPDATE sys_user SET dept_id=21 WHERE user_id=?",login.getUserId());
        jdbc.update("DELETE FROM sys_user_role WHERE user_id=?",login.getUserId());
        jdbc.update("INSERT INTO sys_user_role(user_id,role_id) SELECT ?,role_id FROM sys_role WHERE role_key='COMPREHENSIVE'",login.getUserId());
        mvc.perform(get("/api/approvals/context").header("Authorization",accountant).param("flow","MONTH").param("year","2039").param("month","3").param("orgId","22"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/approvals").header("Authorization",accountant).param("tab","todo"))
                .andExpect(status().isForbidden());
    }

    @Test
    void todoExcludesTasksWithoutBusinessSpecificActionsBeforeCounting() throws Exception {
        String applicant=session("COMPREHENSIVE",21),ops=session("OPS_SPECIALIST",2),manager=session("DEPT_MANAGER",21),accountant=session("ACCOUNTANT",2),deputy=session("DEPUTY_DIRECTOR",2),director=session("DIRECTOR",2);
        JsonNode month=submit(applicant,ref("MONTH",2039,4,21));
        month=action(ops,month,"AGREE",null,null,null,200);month=action(manager,month,"AGREE",null,null,null,200);action(accountant,month,"AGREE",null,null,null,200);
        JsonNode year=submit(accountant,ref("YEAR",2039,0,0));year=action(accountant,year,"AGREE",null,null,null,200);year=action(deputy,year,"AGREE",null,null,null,200);
        LoginHelper.getLoginUser(director.substring(7)).setPermissions(List.of("approval:list","approval:query","approval:complete","workbench:home:list","perf:line:list","perf:year:lock"));
        JsonNode list=data(mvc.perform(get("/api/approvals").header("Authorization",director).param("tab","todo").param("year","2039").param("pageSize","1"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals(1,list.path("total").asInt());assertEquals(year.path("instanceId").asLong(),list.path("rows").get(0).path("instanceId").asLong());
    }

    @Test
    void derivedPermissionDoesNotWidenBusinessSpecificCompletion() throws Exception {
        String accountant=session("ACCOUNTANT",2), deputy=session("DEPUTY_DIRECTOR",2), director=session("DIRECTOR",2);
        Map<String,Object> ref=ref("YEAR",2037,0,0);
        JsonNode current=submit(accountant,ref);
        current=action(accountant,current,"AGREE",null,null,null,200);
        current=action(deputy,current,"AGREE",null,null,null,200);
        LoginUser user=LoginHelper.getLoginUser(director.substring(7));
        user.setPermissions(List.of("approval:list","approval:query","approval:complete","workbench:home:list","perf:line:list","workbench:period:lock"));
        assertFalse(hasAction(context(director,ref),"COMPLETE"));
        action(director,current,"COMPLETE",null,null,null,403);
        user.setPermissions(List.of("approval:list","approval:query","approval:complete","workbench:home:list","perf:line:list","perf:year:lock"));
        assertTrue(hasAction(context(director,ref),"COMPLETE"));
        action(director,current,"COMPLETE",null,null,null,200);
    }

    @Test
    void listFiltersBeforePaginationAndMineDoneAreDeduplicated() throws Exception {
        String applicant = session("COMPREHENSIVE", 21);
        String ops = session("OPS_SPECIALIST", 2);
        JsonNode older = submit(applicant, ref("MONTH", 2040, 1, 21));
        for (int i=0; i<55; i++) {
            JsonNode newer = submit(applicant, ref("MONTH", 2041+i/12, i%12+1, 21));
            action(ops, newer, "AGREE", null, null, null, 200);
        }
        JsonNode page = data(mvc.perform(get("/api/approvals").header("Authorization", ops).param("tab", "todo")
                .param("flow", "MONTH").param("year", "2040").param("page", "1").param("pageSize", "1"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals(1, page.path("total").asInt());
        assertEquals(older.path("instanceId").asLong(), page.path("rows").get(0).path("instanceId").asLong());
        JsonNode handled = data(mvc.perform(get("/api/approvals").header("Authorization", ops).param("tab", "done")
                .param("flow", "MONTH").param("year", "2041").param("pageSize", "100"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals(12, handled.path("total").asInt());
        assertEquals(12, handled.path("rows").size());
        JsonNode mine = data(mvc.perform(get("/api/approvals").header("Authorization", applicant).param("tab", "mine")
                .param("year", "2040"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertEquals(1, mine.path("total").asInt());
    }

    @Test
    void parallelActionsHaveOnlyOneWinnerAndOneTrail() throws Exception {
        String applicant = session("COMPREHENSIVE", 21);
        String ops = session("OPS_SPECIALIST", 2);
        JsonNode current = submit(applicant, ref("MONTH", 2047, 7, 21));
        String uri = "/api/approvals/"+current.path("instanceId").asLong()+"/actions";
        String body = json.writeValueAsString(Map.of("action", "AGREE", "taskId", current.path("taskId").asLong(), "version", current.path("version").asInt()));
        CountDownLatch ready = new CountDownLatch(2), start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);
        try {
            Callable<Integer> run = () -> {
                ready.countDown(); assertTrue(start.await(10, TimeUnit.SECONDS));
                return mvc.perform(post(uri).header("Authorization", ops).contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse().getStatus();
            };
            var a=executor.submit(run); var b=executor.submit(run); assertTrue(ready.await(10,TimeUnit.SECONDS)); start.countDown();
            List<Integer> results = new ArrayList<>(List.of(a.get(20,TimeUnit.SECONDS),b.get(20,TimeUnit.SECONDS))); results.sort(Integer::compareTo);
            assertEquals(List.of(200,409),results);
            assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM fs_flow_trail WHERE instance_id=? AND action='AGREE'", Integer.class, current.path("instanceId").asLong()));
            assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM fs_flow_task WHERE instance_id=? AND status='OPEN'", Integer.class, current.path("instanceId").asLong()));
        } finally { start.countDown(); executor.shutdownNow(); }
    }

    @Test
    void agreementAndReturnCompeteForTheSameTask() throws Exception {
        String applicant=session("COMPREHENSIVE",21), ops=session("OPS_SPECIALIST",2);
        Map<String,Object> businessRef=ref("MONTH",2047,8,21);
        JsonNode current=submit(applicant,businessRef);
        String uri="/api/approvals/"+current.path("instanceId").asLong()+"/actions";
        CountDownLatch ready=new CountDownLatch(2), start=new CountDownLatch(1);
        var executor=Executors.newFixedThreadPool(2);
        try {
            List<Future<Integer>> requests=new ArrayList<>();
            for(String decision:List.of("AGREE","RETURN")) {
                String body=json.writeValueAsString(Map.of("action",decision,"comment","示例竞争办理意见",
                        "taskId",current.path("taskId").asLong(),"version",current.path("version").asInt()));
                requests.add(executor.submit(()->{
                    ready.countDown();assertTrue(start.await(10,TimeUnit.SECONDS));
                    return mvc.perform(post(uri).header("Authorization",ops).contentType(MediaType.APPLICATION_JSON).content(body))
                            .andReturn().getResponse().getStatus();
                }));
            }
            assertTrue(ready.await(10,TimeUnit.SECONDS));start.countDown();
            List<Integer> results=new ArrayList<>();
            for(var request:requests) results.add(request.get(20,TimeUnit.SECONDS));
            results.sort(Integer::compareTo);assertEquals(List.of(200,409),results);
            long id=current.path("instanceId").asLong();
            assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM fs_flow_trail WHERE instance_id=? AND action IN ('AGREE','RETURN')",Integer.class,id));
            JsonNode result=context(applicant,businessRef);
            boolean running="RUNNING".equals(result.path("status").asText());
            assertEquals(running?"SUBMITTED":"DRAFT",result.path("businessStatus").asText());
            assertEquals(running?1:0,jdbc.queryForObject("SELECT COUNT(*) FROM fs_flow_task WHERE instance_id=? AND status='OPEN'",Integer.class,id));
        } finally {start.countDown();executor.shutdownNow();}
    }

    @Test
    void snapshotFailureRollsBackStatusTaskOpinionAndBaseline() throws Exception {
        String applicant=session("COMPREHENSIVE",21), ops=session("OPS_SPECIALIST",2), manager=session("DEPT_MANAGER",21), accountant=session("ACCOUNTANT",2), director=session("DIRECTOR",2);
        Map<String,Object> ref=ref("MONTH",2048,10,21);
        JsonNode current=submit(applicant,ref);
        current=action(ops,current,"AGREE",null,null,null,200);
        current=action(manager,current,"AGREE",null,null,null,200);
        current=action(accountant,current,"AGREE",null,null,null,200);
        SnapshotService target=snapshots;
        doThrow(new IllegalArgumentException("测试快照故障")).when(target).captureMonth(any(LoginUser.class),eq(2048),eq(10));
        action(director,current,"COMPLETE",null,null,null,400);
        JsonNode unchanged=context(director,ref);
        assertEquals("RUNNING",unchanged.path("status").asText());
        assertEquals("SUBMITTED",unchanged.path("businessStatus").asText());
        assertEquals("LOCK",unchanged.path("currentNode").asText());
        assertEquals(current.path("version").asInt(),unchanged.path("version").asInt());
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM fs_flow_trail WHERE instance_id=? AND action='LOCK'",Integer.class,current.path("instanceId").asLong()));
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM fs_period_baseline WHERE period_year=2048 AND period_month=10 AND org_id=21",Integer.class));
    }

    private Map<String, Object> ref(String flow, int year, int month, long orgId) {
        return Map.of("flow", flow, "year", year, "month", month, "orgId", orgId);
    }

    private JsonNode submit(String session, Map<String, Object> ref) throws Exception {
        return postData("/api/approvals/submit", session, ref, 200);
    }

    private JsonNode context(String session, Map<String, Object> ref) throws Exception {
        var request = get("/api/approvals/context").header("Authorization", session);
        ref.forEach((key, value) -> request.param(key, value.toString()));
        return data(mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private JsonNode action(String session, JsonNode context, String action, String comment, String target, String person, int expected) throws Exception {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("action", action);
        body.put("taskId", context.path("taskId").isNull() ? null : context.path("taskId").asLong());
        body.put("version", context.path("version").isNull() ? null : context.path("version").asInt());
        body.put("comment", comment);
        body.put("targetNode", target);
        body.put("toUsername", person);
        return postData("/api/approvals/" + context.path("instanceId").asLong() + "/actions", session, body, expected);
    }

    private JsonNode postData(String uri, String session, Map<String, Object> body, int expected) throws Exception {
        var response = mvc.perform(post(uri).header("Authorization", session).contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(body)))
                .andExpect(status().is(expected)).andReturn().getResponse();
        return data(response.getContentAsString());
    }

    private JsonNode data(String text) throws Exception { return json.readTree(text).path("data"); }
    private boolean hasAction(JsonNode context, String action) {
        for (JsonNode value : context.path("availableActions")) if (action.equals(value.asText())) return true;
        return false;
    }
    private String username(String session) {
        return LoginHelper.getLoginUser(session.substring(7)).getUsername();
    }

    private String session(String role, long orgId) throws Exception {
        long id = IDS.incrementAndGet();
        SysRole storedRole = roles.selectOne(new LambdaQueryWrapper<SysRole>().eq(SysRole::getRoleKey, role));
        SysUser person = new SysUser();
        person.setUserId(id);
        person.setUserName("approval_test_" + id);
        person.setNickName("审批测试人员" + id);
        person.setDeptId(orgId);
        person.setStatus("0");
        person.setDelFlag(0);
        String fixtureSecret = UUID.randomUUID().toString();
        person.setPassword(new BCryptPasswordEncoder().encode(fixtureSecret));
        users.insert(person);
        fixtureIds.add(id);
        SysUserRole link = new SysUserRole();
        link.setUserId(id);
        link.setRoleId(storedRole.getRoleId());
        userRoles.insert(link);
        // 使用真实登录请求建立隔离的虚构测试会话，不在请求上下文之外调用 login。
        JsonNode signedIn = data(mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("username", person.getUserName(), "password", fixtureSecret))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        String value = signedIn.path("token").asText();
        LoginUser login = LoginHelper.getLoginUser(value);
        login.setPermissions(List.of("*"));
        return "Bearer " + value;
    }
}
