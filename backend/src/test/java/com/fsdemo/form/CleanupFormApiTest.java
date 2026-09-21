package com.fsdemo.form;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CleanupFormApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void seederWritesThreeBuiltinTemplates() throws Exception {
        String token = login("kuaiji");
        mvc.perform(get("/api/forms/templates/by-code/CLEANUP_SELF").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.bizCode").value("CLEANUP_SELF"));
        mvc.perform(get("/api/forms/templates/by-code/CLEANUP_COOP").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bizCode").value("CLEANUP_COOP"));
        mvc.perform(get("/api/forms/templates/by-code/CLEANUP_TICKET").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bizCode").value("CLEANUP_TICKET"));
    }

    @Test
    void ticketAllowsYearOnlyAndMonthlyRejectsMonthZero() throws Exception {
        String token = login("kuaiji");
        long ticketId = templateId(token, "CLEANUP_TICKET");
        long selfId = templateId(token, "CLEANUP_SELF");
        mvc.perform(get("/api/forms/sheets")
                        .param("templateId", String.valueOf(ticketId))
                        .param("year", "2026")
                        .param("month", "0")
                        .param("orgId", "21")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));
        mvc.perform(get("/api/forms/sheets")
                        .param("templateId", String.valueOf(selfId))
                        .param("year", "2026")
                        .param("month", "0")
                        .param("orgId", "21")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(400));
    }

    @Test
    void cashierCannotPullOtherOrgCleanup() throws Exception {
        String token = login("chuna");
        mvc.perform(post("/api/forms/sheets/pull-projects")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bizCode\":\"CLEANUP_SELF\",\"year\":2026,\"month\":8,\"orgId\":22}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(403));
    }

    private long templateId(String token, String code) throws Exception {
        MvcResult result = mvc.perform(get("/api/forms/templates/by-code/" + code)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.path("data").path("id").asLong();
    }

    private String login(String username) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn();
        JsonNode root = objectMapper.readTree(result.getResponse().getContentAsString());
        return root.path("data").path("token").asText();
    }
}
