package com.fsdemo.period;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@ActiveProfiles("test")
class PeriodCloseApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void submitReturnAndLockFreezeTheMonth() throws Exception {
        String cashier = login("chuna");
        String accountant = login("kuaiji");
        String director = login("zhuren");
        String body = "{\"year\":2030,\"month\":3,\"orgId\":21,\"kind\":\"DETAIL\",\"rows\":[]}";
        mvc.perform(post("/api/sheets")
                        .header("Authorization", "Bearer " + cashier)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.periodStatus.status").value("DRAFT"));

        mvc.perform(post("/api/sheets/period/submit")
                        .header("Authorization", "Bearer " + cashier)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"year\":2030,\"month\":3,\"orgId\":21}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUBMITTED"));

        mvc.perform(post("/api/sheets")
                        .header("Authorization", "Bearer " + cashier)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("这一版正在初审，撤回或退回后才能修改"));

        String ops = login("xiangyun");
        String manager = login("jingli");
        mvc.perform(post("/api/sheets/period/return")
                        .header("Authorization", "Bearer " + ops)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expectedApproval("{\"year\":2030,\"month\":3,\"orgId\":21,\"comment\":\"请改后再交\"}", ops, "MONTH")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.returned").value(true))
                .andExpect(jsonPath("$.data.returnComment").value("请改后再交"));

        mvc.perform(post("/api/sheets")
                        .header("Authorization", "Bearer " + cashier)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());

        mvc.perform(post("/api/sheets/period/submit")
                        .header("Authorization", "Bearer " + cashier)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"year\":2030,\"month\":3,\"orgId\":21}"))
                .andExpect(status().isOk());

        mvc.perform(post("/api/sheets/period/lock")
                        .header("Authorization", "Bearer " + accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expectedApproval("{\"year\":2030,\"month\":3,\"orgId\":21}", accountant, "MONTH")))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/flows/view")
                        .param("flow", "MONTH")
                        .param("year", "2030")
                        .param("month", "3")
                        .param("orgId", "21")
                        .header("Authorization", "Bearer " + ops))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.node").value("OPS"))
                .andExpect(jsonPath("$.data.canAct").value(true))
                .andExpect(jsonPath("$.data.nodes.length()").value(5));

        mvc.perform(post("/api/sheets/period/lock")
                        .header("Authorization", "Bearer " + director)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expectedApproval("{\"year\":2030,\"month\":3,\"orgId\":21}", director, "MONTH")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("未到财务主任节点，不能确认初稿"));

        mvc.perform(post("/api/sheets/period/agree")
                        .header("Authorization", "Bearer " + ops)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expectedApproval("{\"year\":2030,\"month\":3,\"orgId\":21}", ops, "MONTH")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.node").value("MANAGER"));

        mvc.perform(post("/api/sheets/period/agree")
                        .header("Authorization", "Bearer " + manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expectedApproval("{\"year\":2030,\"month\":3,\"orgId\":21}", manager, "MONTH")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.node").value("REVIEW"));

        mvc.perform(post("/api/sheets/period/agree")
                        .header("Authorization", "Bearer " + accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expectedApproval("{\"year\":2030,\"month\":3,\"orgId\":21}", accountant, "MONTH")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.node").value("LOCK"));

        mvc.perform(post("/api/sheets/period/lock")
                        .header("Authorization", "Bearer " + director)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expectedApproval("{\"year\":2030,\"month\":3,\"orgId\":21}", director, "MONTH")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("LOCKED"));

        mvc.perform(get("/api/snapshots")
                        .param("year", "2030")
                        .param("month", "3")
                        .header("Authorization", "Bearer " + director))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sourceNo").value("2030-3-SUMMARY"));

        mvc.perform(get("/api/snapshots")
                        .param("year", "2030")
                        .param("month", "3")
                        .header("Authorization", "Bearer " + cashier))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/sheets")
                        .header("Authorization", "Bearer " + accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.periodStatus.editable").value(true))
                .andExpect(jsonPath("$.data.periodStatus.hint").value("初稿已通过，可以继续修改。再提交后上级只审改动"));

        mvc.perform(post("/api/sheets/new-month")
                        .header("Authorization", "Bearer " + director)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"year\":2030,\"month\":4}"))
                .andExpect(status().isOk());

        mvc.perform(post("/api/sheets")
                        .header("Authorization", "Bearer " + cashier)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"year\":2030,\"month\":4,\"orgId\":21,\"kind\":\"DETAIL\",\"rows\":[]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.periodStatus.status").value("DRAFT"));

        mvc.perform(get("/api/audit/logs")
                        .param("username", "kuaiji")
                        .header("Authorization", "Bearer " + cashier))
                .andExpect(status().isForbidden());

        MvcResult ownLogs = mvc.perform(get("/api/audit/logs")
                        .header("Authorization", "Bearer " + cashier))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode logs = objectMapper.readTree(ownLogs.getResponse().getContentAsString()).path("data");
        boolean sawOther = false;
        boolean sawSubmit = false;
        for (JsonNode row : logs) {
            if (!"chuna".equals(row.path("username").asText())) {
                sawOther = true;
            }
            if ("SUBMIT".equals(row.path("action").asText())) {
                sawSubmit = true;
            }
        }
        assertTrue(sawSubmit);
        assertEquals(false, sawOther);
    }

    @Test
    void returnStopsAtPreviousNodeAndTransferStaysThere() throws Exception {
        String cashier = login("chuna");
        String ops = login("xiangyun");
        String manager = login("jingli");
        String manager2 = login("jingli2");
        String body = "{\"year\":2030,\"month\":5,\"orgId\":21,\"kind\":\"DETAIL\",\"rows\":[]}";
        mvc.perform(post("/api/sheets")
                        .header("Authorization", "Bearer " + cashier)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());
        mvc.perform(post("/api/sheets/period/submit")
                        .header("Authorization", "Bearer " + cashier)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"year\":2030,\"month\":5,\"orgId\":21}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/sheets/period/agree")
                        .header("Authorization", "Bearer " + ops)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expectedApproval("{\"year\":2030,\"month\":5,\"orgId\":21}", ops, "MONTH")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.node").value("MANAGER"));

        mvc.perform(post("/api/sheets/period/return")
                        .header("Authorization", "Bearer " + manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expectedApproval("{\"year\":2030,\"month\":5,\"orgId\":21,\"comment\":\"请专员再看\"}", manager, "MONTH")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.data.node").value("OPS"))
                .andExpect(jsonPath("$.data.returned").value(false));

        mvc.perform(post("/api/sheets")
                        .header("Authorization", "Bearer " + cashier)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest());

        mvc.perform(post("/api/sheets/period/agree")
                        .header("Authorization", "Bearer " + ops)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expectedApproval("{\"year\":2030,\"month\":5,\"orgId\":21}", ops, "MONTH")))
                .andExpect(jsonPath("$.data.node").value("MANAGER"));

        mvc.perform(get("/api/flows/candidates")
                        .param("flow", "MONTH")
                        .param("year", "2030")
                        .param("month", "5")
                        .param("orgId", "21")
                        .header("Authorization", "Bearer " + manager))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].username").value("jingli2"));

        mvc.perform(post("/api/flows/transfer")
                        .header("Authorization", "Bearer " + manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expectedApproval("{\"flow\":\"MONTH\",\"year\":2030,\"month\":5,\"orgId\":21,\"toUsername\":\"jingli2\",\"comment\":\"请代看\"}", manager, "MONTH")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.node").value("MANAGER"))
                .andExpect(jsonPath("$.data.canAct").value(false));

        mvc.perform(post("/api/sheets/period/agree")
                        .header("Authorization", "Bearer " + manager)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expectedApproval("{\"year\":2030,\"month\":5,\"orgId\":21}", manager, "MONTH")))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/sheets/period/agree")
                        .header("Authorization", "Bearer " + manager2)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expectedApproval("{\"year\":2030,\"month\":5,\"orgId\":21}", manager2, "MONTH")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.node").value("REVIEW"));
    }

    @Test
    void submitterWithdrawsUntilTheNextNodeActs() throws Exception {
        String cashier = login("chuna");
        String ops = login("xiangyun");
        String period = "{\"year\":2030,\"month\":8,\"orgId\":21}";
        mvc.perform(post("/api/sheets")
                        .header("Authorization", "Bearer " + cashier)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"year\":2030,\"month\":8,\"orgId\":21,\"kind\":\"DETAIL\",\"rows\":[]}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/sheets/period/submit")
                        .header("Authorization", "Bearer " + cashier)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(period))
                .andExpect(status().isOk());
        mvc.perform(post("/api/sheets/period/withdraw")
                        .header("Authorization", "Bearer " + ops)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expectedApproval(period, ops, "MONTH")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/sheets/period/withdraw")
                        .header("Authorization", "Bearer " + cashier)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expectedApproval(period, cashier, "MONTH")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.editable").value(true));
        mvc.perform(post("/api/sheets/period/submit")
                        .header("Authorization", "Bearer " + cashier)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(period))
                .andExpect(status().isOk());
        mvc.perform(post("/api/sheets/period/agree")
                        .header("Authorization", "Bearer " + ops)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expectedApproval(period, ops, "MONTH")))
                .andExpect(status().isOk());
        mvc.perform(post("/api/sheets/period/withdraw")
                        .header("Authorization", "Bearer " + ops)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expectedApproval("{\"year\":2030,\"month\":8,\"orgId\":21,\"comment\":\"修正示例审批意见\"}", ops, "MONTH")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.data.node").value("OPS"));
    }

    @Test
    void passedDraftCanChangeAndResubmitOnlyTheDiff() throws Exception {
        String cashier = login("chuna");
        String ops = login("xiangyun");
        String manager = login("jingli");
        String accountant = login("kuaiji");
        String director = login("zhuren");
        String period = "{\"year\":2030,\"month\":7,\"orgId\":21}";
        String first = """
                {"year":2030,"month":7,"orgId":21,"kind":"DETAIL","rows":[
                  {"id":"r1","kind":"DATA","partyA":"示例委托单位甲","projectName":"示例工程一","contractAmt":10}
                ]}
                """;
        String edited = """
                {"year":2030,"month":7,"orgId":21,"kind":"DETAIL","rows":[
                  {"id":"r1","kind":"DATA","partyA":"示例委托单位甲","projectName":"示例工程一","contractAmt":20}
                ]}
                """;
        mvc.perform(post("/api/sheets")
                        .header("Authorization", "Bearer " + cashier)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(first))
                .andExpect(status().isOk());
        mvc.perform(post("/api/sheets/period/submit")
                        .header("Authorization", "Bearer " + cashier)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(period))
                .andExpect(status().isOk());
        for (String token : List.of(ops, manager, accountant)) {
            mvc.perform(post("/api/sheets/period/agree")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(expectedApproval(period, token, "MONTH")))
                    .andExpect(status().isOk());
        }
        mvc.perform(post("/api/sheets/period/lock")
                        .header("Authorization", "Bearer " + director)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expectedApproval(period, director, "MONTH")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.editable").value(true));
        mvc.perform(post("/api/sheets/period/submit")
                        .header("Authorization", "Bearer " + cashier)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(period))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("相对已通过的初稿没有修改"));
        mvc.perform(post("/api/sheets")
                        .header("Authorization", "Bearer " + cashier)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(edited))
                .andExpect(status().isOk());
        mvc.perform(post("/api/sheets/period/submit")
                        .header("Authorization", "Bearer " + cashier)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(period))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.data.changes[0].field").value("contractAmt"))
                .andExpect(jsonPath("$.data.changes[0].fieldLabel").value("合同价款"));
    }

    @Test
    void loginLocksAfterRepeatedFailures() throws Exception {
        String bad = "{\"username\":\"missing-user\",\"password\":\"wrong-pass\"}";
        for (int i = 0; i < 4; i++) {
            mvc.perform(post("/api/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(bad))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(401))
                    .andExpect(jsonPath("$.message").value("用户名或密码错误"));
        }
        mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bad))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(401))
                .andExpect(jsonPath("$.message").value("登录失败次数过多，请15分钟后再试"));
    }

    @Test
    void lockYearRejectsBlankProjectName() throws Exception {
        String token = login("kuaiji");
        mvc.perform(post("/api/perf/assess/lines")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"year":2031,"orgId":21,"lines":[{
                                  "projectId":"p-blank","bizYear":2031,"sectionCode":"SELF","projectName":""
                                }]}
                                """))
                .andExpect(status().isOk());
        mvc.perform(post("/api/perf/year/lock")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expectedApproval("{\"year\":2031}", token, "YEAR")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("未到财务主任节点，不能锁定"));
        mvc.perform(post("/api/perf/year/submit")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"year\":2031}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/perf/year/agree")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expectedApproval("{\"year\":2031}", token, "YEAR")))
                .andExpect(status().isOk());
        String deputy = login("fuzhuren");
        mvc.perform(post("/api/perf/year/agree")
                        .header("Authorization", "Bearer " + deputy)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expectedApproval("{\"year\":2031}", deputy, "YEAR")))
                .andExpect(status().isOk());
        String director = login("zhuren");
        mvc.perform(post("/api/perf/year/lock")
                        .header("Authorization", "Bearer " + director)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expectedApproval("{\"year\":2031}", director, "YEAR")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("考核行缺少项目名称，不能锁定"));
    }

    private String expectedApproval(String body, String token, String flow) throws Exception {
        var payload = objectMapper.readTree(body);
        var request = get("/api/flows/view").header("Authorization", "Bearer " + token)
                .param("flow", flow).param("year", payload.path("year").asText())
                .param("month", "YEAR".equals(flow) ? "0" : payload.path("month").asText())
                .param("orgId", "YEAR".equals(flow) ? "0" : payload.path("orgId").asText());
        MvcResult result = mvc.perform(request).andReturn();
        JsonNode context = objectMapper.readTree(result.getResponse().getContentAsString()).path("data");
        if (payload instanceof ObjectNode object && context.isObject()) {
            object.set("instanceId", context.path("instanceId"));
            object.set("taskId", context.path("taskId"));
            object.set("version", context.path("version"));
        }
        return objectMapper.writeValueAsString(payload);
    }

    private String login(String username) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"123456\"}"))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).path("data").path("token").asText();
    }
}
