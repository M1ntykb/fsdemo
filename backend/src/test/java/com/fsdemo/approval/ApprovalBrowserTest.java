package com.fsdemo.approval;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fsdemo.system.SysUser;
import com.fsdemo.system.SysUserMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.nio.file.Path;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/** 显式启用的隔离全栈验收：随机端口、内存数据库和虚构账号，不读取本机业务数据库。 */
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@EnabledIfSystemProperty(named="approval.browserTest",matches="true")
class ApprovalBrowserTest {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired SysUserMapper users;
    @Autowired ObjectMapper json;

    @Test
    void browserCoversSubmissionDrawersCenterAndBothBusinessPages() throws Exception {
        String database=jdbc.execute((java.sql.Connection c)->c.getMetaData().getURL());
        assertTrue(database.startsWith("jdbc:h2:mem:"),"浏览器验收只允许内存测试库");
        jdbc.update("UPDATE sys_dept SET dept_name=CONCAT('示例单位',dept_id)");
        List<Map<String,String>> actors=List.of(actor(79001,"COMPREHENSIVE",21),actor(79002,"OPS_SPECIALIST",2),actor(79003,"DEPT_MANAGER",21),actor(79004,"ACCOUNTANT",2),actor(79005,"DIRECTOR",2));
        Path workspace=Path.of("..").toAbsolutePath().normalize();
        var builder=new ProcessBuilder("node",workspace.resolve("tools/approval-browser-smoke.mjs").toString());
        builder.directory(workspace.toFile());
        builder.environment().put("APPROVAL_PLAYWRIGHT",System.getProperty("approval.playwright",""));
        builder.environment().put("APPROVAL_CHROMIUM",System.getProperty("approval.chromium",""));
        builder.redirectErrorStream(true);
        Process process=builder.start();
        Map<String,Object> config=new LinkedHashMap<>();config.put("backendUrl","http://127.0.0.1:"+port);config.put("actors",actors);
        try(var input=process.outputWriter(StandardCharsets.UTF_8)) { input.write(json.writeValueAsString(config)); }
        boolean finished=process.waitFor(180,TimeUnit.SECONDS);
        if(!finished) process.destroyForcibly();
        String output=new String(process.getInputStream().readAllBytes(),StandardCharsets.UTF_8);
        assertTrue(finished,"浏览器验收超时");assertEquals(0,process.exitValue(),output);
        assertTrue(output.contains("approval-browser: passed"),output);
    }
    private Map<String,String> actor(long id,String role,long org) {
        String secret=UUID.randomUUID().toString();String username="approval_browser_"+id;
        SysUser user=new SysUser();user.setUserId(id);user.setUserName(username);user.setNickName("示例审批人员"+id);user.setDeptId(org);user.setStatus("0");user.setDelFlag(0);user.setPassword(new BCryptPasswordEncoder().encode(secret));users.insert(user);
        jdbc.update("INSERT INTO sys_user_role(user_id,role_id) SELECT ?,role_id FROM sys_role WHERE role_key=?",id,role);
        return Map.of("role",role,"username",username,"password",secret);
    }
}
