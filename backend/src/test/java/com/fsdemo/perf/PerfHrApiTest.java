package com.fsdemo.perf;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PerfHrApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private FsPerfYearMapper yearMapper;

    @Test
    void cashierCannotPreviewAndPdfIsRejected() throws Exception {
        String cashier = login("chuna");
        MockMultipartFile sheet = workbook("示例考核表", 3, 5);
        mvc.perform(multipart("/api/perf/hr/preview").file(sheet).param("year", "2028")
                        .header("Authorization", "Bearer " + cashier))
                .andExpect(status().isForbidden());
        String token = login("kuaiji");
        MockMultipartFile pdf = new MockMultipartFile("file", "note.pdf", "application/pdf", new byte[] {1, 2});
        mvc.perform(multipart("/api/perf/hr/preview").file(pdf).param("year", "2028")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("只接受 xls 或 xlsx"));
    }

    @Test
    void commitWritesSplitHeadcountAndRejectsDuplicateAndLockedYear() throws Exception {
        String token = login("kuaiji");
        MockMultipartFile sheet = workbook("示例考核表", 3, 5);
        String confirm = """
                {"year":2028,"rows":[{"sheetName":"示例考核表","orgId":21}]}
                """;
        mvc.perform(multipart("/api/perf/hr/commit").file(sheet).param("confirm", confirm)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.matchedCount").value(1));
        MvcResult assessed = mvc.perform(get("/api/perf/assess").param("year", "2028").param("orgId", "21")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode org = objectMapper.readTree(assessed.getResponse().getContentAsString()).path("data").path("org");
        assertEquals(0, new BigDecimal("3").compareTo(org.path("headcountOperator").decimalValue()));
        assertEquals(0, new BigDecimal("5").compareTo(org.path("headcountEmployee").decimalValue()));
        assertEquals("HR_IMPORT", org.path("headcountSource").asText());
        mvc.perform(multipart("/api/perf/hr/commit")
                        .file(new MockMultipartFile("file", "示例考核.xlsx", sheet.getContentType(), sheet.getBytes()))
                        .param("confirm", confirm)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("该文件已在该年度导入过"));

        mvc.perform(get("/api/perf/year-param").param("year", "2032")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        FsPerfYear locked = yearMapper.selectOne(new LambdaQueryWrapper<FsPerfYear>().eq(FsPerfYear::getPeriodYear, 2032));
        if (locked == null) {
            locked = new FsPerfYear();
            locked.setPeriodYear(2032);
            locked.setStatus("LOCKED");
            yearMapper.insert(locked);
        } else {
            locked.setStatus("LOCKED");
            yearMapper.updateById(locked);
        }
        mvc.perform(multipart("/api/perf/hr/commit")
                        .file(workbook("示例考核表", 1, 1))
                        .param("confirm", """
                                {"year":2032,"rows":[{"sheetName":"示例考核表","orgId":21}]}
                                """)
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("考核年度已锁定"));
    }

    @Test
    void dutyStoresAttendanceWithoutCalculating() throws Exception {
        String token = login("kuaiji");
        mvc.perform(post("/api/perf/duty")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"year":2031,"month":3,"orgId":21,"rows":[
                                  {"personName":"示例正职","roleCode":"CHIEF","regionCode":"OVERSEAS","attendDays":20,"calendarDays":31}
                                ]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.calculated").value(false))
                .andExpect(jsonPath("$.data.rows[0].personName").value("示例正职"));
        String cashier = login("chuna");
        mvc.perform(get("/api/perf/duty").param("year", "2031").param("month", "3").param("orgId", "21")
                        .header("Authorization", "Bearer " + cashier))
                .andExpect(status().isForbidden());
    }

    private static MockMultipartFile workbook(String sheetName, double operator, double employee) throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            var sheet = workbook.createSheet(sheetName);
            sheet.createRow(0).createCell(0).setCellValue("经营者");
            sheet.getRow(0).createCell(1).setCellValue(operator);
            sheet.createRow(1).createCell(0).setCellValue("员工");
            sheet.getRow(1).createCell(1).setCellValue(employee);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            return new MockMultipartFile(
                    "file",
                    "示例考核.xlsx",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    out.toByteArray()
            );
        }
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
