package com.fsdemo.perf;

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

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@ActiveProfiles("test")
class PerfApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void cashierCannotReadAnotherOrg() throws Exception {
        String token = login("chuna");
        mvc.perform(get("/api/perf/assess")
                        .param("year", "2026")
                        .param("orgId", "22")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }

    @Test
    void calculateDomesticDeductAndKeepAgeOnPull() throws Exception {
        String token = login("kuaiji");
        String body = """
                {"year":2026,"orgId":21,"lines":[{
                  "projectId":"p-demo","bizYear":2026,"sectionCode":"SELF",
                  "projectName":"示例工程一","regionCode":"DOMESTIC","ageYears":5,
                  "baseAmt":10,"collectionAmt":20,"profitRate":0.5,"manualOverride":0
                }]}
                """;
        mvc.perform(post("/api/perf/assess/lines")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        MvcResult calculated = mvc.perform(post("/api/perf/assess/calculate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"year\":2026,\"orgId\":21}"))
                .andExpect(status().isOk())
                .andReturn();
        assertLine(calculated, "p-demo", "outputDeduct", "10");
        assertLine(calculated, "p-demo", "collectionDeduct", "14");
        MvcResult pulled = mvc.perform(post("/api/perf/assess/pull")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"year\":2026,\"orgId\":21}"))
                .andExpect(status().isOk())
                .andReturn();
        assertLine(pulled, "p-demo", "ageYears", "5");
    }

    @Test
    void heatRowIsExcludedAndProjectYearWritesBack() throws Exception {
        String token = login("kuaiji");
        mvc.perform(post("/api/perf/assess/lines")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"year":2026,"orgId":21,"lines":[{
                                  "projectId":"p-demo","bizYear":2026,"sectionCode":"SELF",
                                  "projectName":"示例工程一","ageYears":1,"baseAmt":10
                                }]}
                                """))
                .andExpect(status().isOk());
        MvcResult adjusted = mvc.perform(post("/api/perf/adjust")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"year":2026,"orgId":21,"rows":[
                                  {"categoryCode":"HEAT","preset":1,"amount":10},
                                  {"categoryCode":"WAGE_BENEFIT","preset":0,"projectId":"p-demo","bizYear":2026,"amount":20,"direction":"INC"},
                                  {"categoryCode":"FREE","preset":0,"amount":5,"direction":"DEC","remark":"院费用"}
                                ]}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode adjust = objectMapper.readTree(adjusted.getResponse().getContentAsString()).path("data");
        assertEquals(0, new BigDecimal("20").compareTo(adjust.path("adjustInc").decimalValue()));
        assertEquals(0, new BigDecimal("5").compareTo(adjust.path("adjustDec").decimalValue()));
        assertEquals(0, new BigDecimal("15").compareTo(adjust.path("adjustNet").decimalValue()));
        MvcResult assessed = mvc.perform(get("/api/perf/assess")
                        .param("year", "2026")
                        .param("orgId", "21")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        assertLine(assessed, "p-demo", "costInc", "20");
        assertLine(assessed, "p-demo", "costDec", "0");
    }

    @Test
    void lockedYearRejectsSave() throws Exception {
        String accountant = login("kuaiji");
        String deputy = login("fuzhuren");
        String director = login("zhuren");
        mvc.perform(post("/api/perf/year/lock")
                        .header("Authorization", "Bearer " + director)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expectedApproval("{\"year\":2025}", director, "YEAR")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("未到财务主任节点，不能锁定"));
        mvc.perform(post("/api/perf/year/submit")
                        .header("Authorization", "Bearer " + accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"year\":2025}"))
                .andExpect(status().isOk());
        mvc.perform(post("/api/perf/assess/lines")
                        .header("Authorization", "Bearer " + accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"year":2025,"orgId":21,"lines":[{
                                  "projectId":"p-demo","bizYear":2025,"sectionCode":"SELF","projectName":"示例工程一"
                                }]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("考核年已提交，退回后才能修改"));
        mvc.perform(post("/api/perf/year/agree")
                        .header("Authorization", "Bearer " + accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expectedApproval("{\"year\":2025}", accountant, "YEAR")))
                .andExpect(status().isOk());
        mvc.perform(post("/api/perf/year/agree")
                        .header("Authorization", "Bearer " + deputy)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expectedApproval("{\"year\":2025}", deputy, "YEAR")))
                .andExpect(status().isOk());
        mvc.perform(post("/api/perf/year/lock")
                        .header("Authorization", "Bearer " + director)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(expectedApproval("{\"year\":2025}", director, "YEAR")))
                .andExpect(status().isOk());
        mvc.perform(post("/api/perf/assess/lines")
                        .header("Authorization", "Bearer " + accountant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"year":2025,"orgId":21,"lines":[{
                                  "projectId":"p-demo","bizYear":2025,"sectionCode":"SELF","projectName":"示例工程一"
                                }]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("考核年度已锁定"));
    }

    @Test
    void duplicateProjectYearConflicts() throws Exception {
        String token = login("kuaiji");
        mvc.perform(post("/api/perf/assess/lines")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"year":2024,"orgId":21,"lines":[
                                  {"projectId":"p-demo","bizYear":2024,"sectionCode":"SELF","projectName":"示例工程一"},
                                  {"projectId":"p-demo","bizYear":2024,"sectionCode":"SELF","projectName":"示例工程一"}
                                ]}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(409));
    }

    @Test
    void yearParamIsFullAccessAndCashflowAdjustsSavedOrg() throws Exception {
        String cashier = login("chuna");
        mvc.perform(get("/api/perf/year-param")
                        .param("year", "2027")
                        .header("Authorization", "Bearer " + cashier))
                .andExpect(status().isForbidden());
        String token = login("kuaiji");
        mvc.perform(get("/api/perf/year-param")
                        .param("year", "2027")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stored").value(false))
                .andExpect(jsonPath("$.data.cashflowSlope").value(0.1));
        mvc.perform(post("/api/perf/year-param")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"year":2027,"cashflowSlope":0.1,"cashflowCap":0.15,
                                 "cashflowOverDeduct":0.2,"instituteRatio":0.05,"note":"示例参数"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stored").value(true));
        mvc.perform(post("/api/perf/assess/lines")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"year":2027,"orgId":21,"lines":[{
                                  "projectId":"p-cash","bizYear":2027,"sectionCode":"SELF",
                                  "projectName":"示例工程一","cashIncome":100,"grossMargin":0.2
                                }]}
                                """))
                .andExpect(status().isOk());
        mvc.perform(post("/api/perf/assess/calculate")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"year\":2027,\"orgId\":21}"))
                .andExpect(status().isOk());
        MvcResult saved = mvc.perform(post("/api/perf/org")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"year":2027,"orgId":21,"org":{
                                  "netCash":0,"headcount":1,"headcountOperator":3,"headcountEmployee":5,"scaleFactor":1
                                }}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode org = objectMapper.readTree(saved.getResponse().getContentAsString()).path("data").path("org");
        assertEquals(0, new BigDecimal("0.90000000").compareTo(org.path("cashflowFactor").decimalValue()));
        assertEquals(0, new BigDecimal("18.0000").compareTo(org.path("adjustedDistributable").decimalValue()));
        assertEquals(0, new BigDecimal("2.2500").compareTo(org.path("perCapitaProfit").decimalValue()));
    }

    @Test
    void rollupUsesUnitAssessmentTotals() throws Exception {
        String token = login("kuaiji");
        mvc.perform(post("/api/perf/assess/lines")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"year":2098,"orgId":21,"lines":[{
                                  "projectId":"p-link","bizYear":2098,"sectionCode":"SELF",
                                  "projectName":"示例工程一","regionCode":"DOMESTIC",
                                  "cashIncome":10,"grossMargin":0.5,"budgetMargin":0.5,"manualOverride":0
                                }]}
                                """))
                .andExpect(status().isOk());
        MvcResult rollup = mvc.perform(get("/api/perf/rollup")
                        .param("year", "2098")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode rows = objectMapper.readTree(rollup.getResponse().getContentAsString()).path("data").path("rows");
        JsonNode org = null;
        for (JsonNode row : rows) {
            if (row.path("orgId").asInt() == 21) {
                org = row;
                break;
            }
        }
        if (org == null) {
            fail("未找到经营单位");
        }
        assertEquals(0, new BigDecimal("10").compareTo(org.path("cashIncome").decimalValue()));
        assertEquals(0, new BigDecimal("5").compareTo(org.path("initialProfit").decimalValue()));
        assertEquals(0, new BigDecimal("5").compareTo(org.path("turnedInWage").decimalValue()));
    }

    @Test
    void researchAdjustIsCollectedMinusSubsidy() throws Exception {
        String token = login("kuaiji");
        MvcResult saved = mvc.perform(post("/api/perf/annex")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"year":2022,"orgId":21,"sheet":"RESEARCH","rows":[
                                  {"c03":"示例科研一","c04":"p-demo","c06":10,"c08":2,"c10":"虚构"}
                                ]}
                                """))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode data = objectMapper.readTree(saved.getResponse().getContentAsString()).path("data");
        assertEquals(0, new BigDecimal("8").compareTo(data.path("total").decimalValue()));
        assertEquals(0, new BigDecimal("8").compareTo(data.path("rows").get(0).path("c09").decimalValue()));
    }

    private void assertLine(MvcResult result, String projectId, String field, String expected) throws Exception {
        JsonNode lines = objectMapper.readTree(result.getResponse().getContentAsString()).path("data").path("lines");
        for (JsonNode line : lines) {
            if (projectId.equals(line.path("projectId").asText())) {
                assertEquals(0, new BigDecimal(expected).compareTo(line.path(field).decimalValue()));
                return;
            }
        }
        fail("未找到项目行");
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
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.path("data").path("token").asText();
    }
}
