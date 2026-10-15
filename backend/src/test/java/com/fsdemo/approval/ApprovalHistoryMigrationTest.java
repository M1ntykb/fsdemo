package com.fsdemo.approval;

import com.fsdemo.approval.migration.V28__approval_history;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationVersion;
import org.flywaydb.core.api.migration.Context;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** JDBC-only fixtures: no application profile, business services, Redis, or external database. */
class ApprovalHistoryMigrationTest {
    private Connection connection;

    @BeforeEach
    void createLegacySchema() throws Exception {
        connection = DriverManager.getConnection("jdbc:h2:mem:approval_history_" + UUID.randomUUID() + ";MODE=MySQL");
        executeSchemaPrefix("db/migration/V9__sys_menu.sql", "INSERT INTO sys_menu");
        execute("CREATE TABLE sys_role (role_id BIGINT PRIMARY KEY, role_key VARCHAR(32) NOT NULL, data_scope CHAR(1) NOT NULL)");
        execute("INSERT INTO sys_role VALUES (1,'EXAMPLE_HOME','3'),(2,'EXAMPLE_MONTH_EDIT','3'),"
                + "(3,'EXAMPLE_YEAR_EDIT','3'),(4,'EXAMPLE_REVIEW','3'),(5,'EXAMPLE_RETURN','3'),"
                + "(6,'EXAMPLE_COMPLETE','3'),(7,'EXAMPLE_NO_ACCESS','3'),(8,'SUPER_ADMIN','1'),"
                + "(9,'EXAMPLE_SCOPED','3'),(10,'EXAMPLE_YEAR_COMPLETE','3')");
        ScriptUtils.executeSqlScript(connection, new ClassPathResource("db/migration/V19__flow_snapshot.sql"));
        ScriptUtils.executeSqlScript(connection, new ClassPathResource("db/migration/V20__flow_serial.sql"));
        execute("INSERT INTO fs_flow_def VALUES ('MONTH_CLOSE',3,'SUBMIT',1,'EXAMPLE_SUBMIT'),"
                + "('MONTH_CLOSE',3,'OPS',2,'EXAMPLE_REVIEW'),('MONTH_CLOSE',3,'REVIEW',3,'EXAMPLE_REVIEW'),"
                + "('MONTH_CLOSE',3,'LOCK',4,'EXAMPLE_COMPLETE')");
        execute("INSERT INTO sys_menu (menu_id,menu_name,menu_type,perms) VALUES "
                + "(42,'example:home','C','workbench:home:list'),"
                + "(180,'example:yearEdit','F','perf:line:edit'),"
                + "(182,'example:yearComplete','F','perf:year:lock'),"
                + "(185,'example:submit','F','workbench:period:submit'),"
                + "(186,'example:return','F','workbench:period:return'),"
                + "(187,'example:complete','F','workbench:period:lock')");
        execute("INSERT INTO sys_role_menu VALUES (1,42),(2,185),(3,180),(4,188),(5,186),"
                + "(6,187),(9,42),(9,180),(9,186),(10,182)");
        // These business states must not be inspected or rewritten by the history migration.
        execute("CREATE TABLE fs_period_status (id BIGINT PRIMARY KEY, status VARCHAR(16) NOT NULL)");
        execute("INSERT INTO fs_period_status VALUES (1,'DRAFT')");
        execute("CREATE TABLE fs_perf_year (id BIGINT PRIMARY KEY, status VARCHAR(16) NOT NULL)");
        execute("INSERT INTO fs_perf_year VALUES (1,'EDITING')");
    }

    @AfterEach
    void closeInMemoryDatabase() throws Exception {
        if (connection != null) {
            connection.close();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"migration", "migration-mysql"})
    void bothV27DialectsKeepLegacyColumnsAndEnforceTheActiveSlot(String dialect) throws Exception {
        upgradeSchema(dialect);
        assertEquals(Set.of("ID", "FLOW_CODE", "DEF_VERSION", "BIZ_YEAR", "BIZ_MONTH", "ORG_ID", "ROUND_NO",
                "STATUS", "ACTIVE_SLOT", "INITIATED_BY", "INITIATOR_NAME", "STARTED_AT", "FINISHED_AT", "REVISION"),
                strings("SELECT COLUMN_NAME FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_NAME='FS_FLOW_INSTANCE'"));
        assertEquals(1000L, number("SELECT CHARACTER_MAXIMUM_LENGTH FROM INFORMATION_SCHEMA.COLUMNS "
                + "WHERE TABLE_NAME='FS_FLOW_TRAIL' AND COLUMN_NAME='COMMENT_TEXT'"));
        assertEquals(1L, number("SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS "
                + "WHERE TABLE_NAME='FS_FLOW_TASK' AND COLUMN_NAME='ASSIGNEE_USERNAME'"));
        assertEquals(1L, number("SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS "
                + "WHERE TABLE_NAME='FS_FLOW_TRAIL' AND COLUMN_NAME='ROLE_CODE'"));
        instance(1, "ARCHIVED", null);
        instance(2, "RETURNED", null);
        instance(3, "RUNNING", 1);
        assertThrows(SQLException.class, () -> instance(4, "RUNNING", 1));
        assertThrows(SQLException.class, () -> instance(3, "ARCHIVED", null));
        assertThrows(SQLException.class, () -> instance(4, "RUNNING", null));
        assertThrows(SQLException.class, () -> instance(4, "ARCHIVED", 1));
        assertThrows(SQLException.class, () -> instance(4, "RUNNING", 2));
        assertEquals(0L, number("SELECT MAX(revision) FROM fs_flow_instance"));
        assertEquals("approvals", value("SELECT path FROM sys_menu WHERE menu_id=300"));
        assertEquals("approval/index", value("SELECT component FROM sys_menu WHERE menu_id=300"));
        assertEquals("审批中心", value("SELECT menu_name FROM sys_menu WHERE menu_id=300"));
        assertEquals("C", value("SELECT menu_type FROM sys_menu WHERE menu_id=300"));
        assertEquals(0L, number("SELECT parent_id FROM sys_menu WHERE menu_id=300"));
        assertEquals(9L, number("SELECT COUNT(*) FROM sys_menu WHERE parent_id=300 AND menu_type='F'"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"migration", "migration-mysql"})
    void permissionsComeOnlyFromExistingFineGrainedGrantsAndDoNotChangeDataScope(String dialect) throws Exception {
        long oldGrants = number("SELECT COUNT(*) FROM sys_role_menu");
        upgradeSchema(dialect);
        assertEquals(Set.of("approval:list", "approval:query"), approvalPermissions(1));
        assertEquals(Set.of("approval:submit", "approval:withdraw"), approvalPermissions(2));
        assertEquals(Set.of("approval:submit", "approval:withdraw"), approvalPermissions(3));
        assertEquals(Set.of("approval:agree", "approval:undo"), approvalPermissions(4));
        assertEquals(Set.of("approval:return", "approval:returnTo", "approval:transfer", "approval:undo"), approvalPermissions(5));
        assertEquals(Set.of("approval:complete"), approvalPermissions(6));
        assertEquals(Set.of(), approvalPermissions(7));
        assertEquals(Set.of("approval:list", "approval:query", "approval:submit", "approval:agree", "approval:return",
                "approval:returnTo", "approval:transfer", "approval:withdraw", "approval:undo", "approval:complete"),
                approvalPermissions(8));
        assertEquals(Set.of("approval:list", "approval:query", "approval:submit", "approval:return", "approval:returnTo",
                "approval:transfer", "approval:withdraw", "approval:undo"), approvalPermissions(9));
        assertEquals(Set.of("approval:complete"), approvalPermissions(10));
        assertEquals(oldGrants, number("SELECT COUNT(*) FROM sys_role_menu WHERE menu_id NOT BETWEEN 300 AND 309"));
        assertEquals("3", value("SELECT data_scope FROM sys_role WHERE role_id=9"));
        assertEquals("1", value("SELECT data_scope FROM sys_role WHERE role_id=8"));
    }

    @Test
    void submitIdsSeparateTwoRoundsAndClosedTasksUseReliableOpeningTimes() throws Exception {
        upgradeSchema();
        trail(10, 1, "SUBMIT", "SUBMIT", "example-first", "2040-01-02T08:00:00");
        trail(11, 1, "REVIEW", "AGREE", "example-review", "2040-01-02T08:10:00");
        trail(20, 2, "SUBMIT", "SUBMIT", "example-second", "2040-01-02T09:00:00");
        task(100, 1, "REVIEW", "DONE", "2040-01-02T08:00:01", "2040-01-02T08:10:00");
        task(101, 1, "LOCK", "DONE", "2040-01-02T08:10:01", "2040-01-02T08:59:59");
        task(102, 2, "REVIEW", "OPEN", "2040-01-02T09:00:01", null);
        migrateHistory();
        long first = roundId(1);
        long second = roundId(2);
        assertNotEquals(first, second);
        assertEquals("ARCHIVED", roundValue(1, "status"));
        assertEquals("RUNNING", roundValue(2, "status"));
        assertEquals("example-first", roundValue(1, "initiated_by"));
        assertEquals("example-second", roundValue(2, "initiated_by"));
        assertEquals(first, number("SELECT instance_id FROM fs_flow_trail WHERE id=11"));
        assertEquals(second, number("SELECT instance_id FROM fs_flow_trail WHERE id=20"));
        assertEquals(first, number("SELECT instance_id FROM fs_flow_task WHERE id=100"));
        assertEquals(first, number("SELECT instance_id FROM fs_flow_task WHERE id=101"));
        assertEquals(second, number("SELECT instance_id FROM fs_flow_task WHERE id=102"));
        assertEquals(1L, number("SELECT COUNT(*) FROM fs_flow_instance WHERE active_slot=1"));
        assertEquals(2L, number("SELECT COUNT(*) FROM fs_flow_instance"));
        assertBusinessStatesUntouched();
    }

    @Test
    void theActualOpenTaskWinsOverItsTimestampAndKeepsItsOldDefinition() throws Exception {
        upgradeSchema();
        trail(10, 2, "SUBMIT", "SUBMIT", "example-first", "2040-01-02T08:00:00");
        trail(20, 2, "SUBMIT", "SUBMIT", "example-second", "2040-01-02T09:00:00");
        // Missing / stale opened_at must not make a real in-flight task disappear.
        task(100, 1, "REVIEW", "OPEN", null, null);
        migrateHistory();
        assertEquals(3L, number("SELECT MAX(version) FROM fs_flow_def WHERE flow_code='MONTH_CLOSE'"));
        assertEquals(1L, number("SELECT def_version FROM fs_flow_instance WHERE round_no=2"));
        assertEquals(1L, number("SELECT def_version FROM fs_flow_task WHERE id=100"));
        assertEquals(roundId(2), number("SELECT instance_id FROM fs_flow_task WHERE id=100"));
        assertEquals("OPEN", value("SELECT status FROM fs_flow_task WHERE id=100"));
        assertEquals("REVIEW", value("SELECT node_code FROM fs_flow_task WHERE id=100"));
        assertEquals("example-handler", value("SELECT assignee_username FROM fs_flow_task WHERE id=100"));
    }

    @Test
    void trailsWithoutASubmitGetAnHonestHistoricalInstanceButNoFabricatedEventOrName() throws Exception {
        upgradeSchema();
        trail(10, 1, "REVIEW", "AGREE", "example-review", "2040-01-02T08:00:00");
        trail(11, 1, "LOCK", "LOCK", "example-complete", "2040-01-02T08:10:00");
        task(100, 1, "LOCK", "DONE", "2040-01-02T08:01:00", "2040-01-02T08:10:00");
        migrateHistory();
        assertEquals("APPROVED", roundValue(1, "status"));
        assertNull(roundValue(1, "initiated_by"));
        assertNull(roundValue(1, "initiator_name"));
        assertEquals(2L, number("SELECT COUNT(*) FROM fs_flow_trail"));
        assertEquals(0L, number("SELECT COUNT(*) FROM fs_flow_trail WHERE action='SUBMIT'"));
        assertEquals(0L, number("SELECT COUNT(*) FROM fs_flow_trail WHERE display_name IS NOT NULL OR target_display_name IS NOT NULL"));
        assertEquals(roundId(1), number("SELECT instance_id FROM fs_flow_task WHERE id=100"));
        assertEquals(time("2040-01-02T08:00:00"), roundValue(1, "started_at"));
    }

    @Test
    void tasksWithoutAnyTrailGetOneArchivedOrInFlightInstanceWithoutInventingHistory() throws Exception {
        upgradeSchema();
        task(100, 2, "REVIEW", "DONE", "2040-01-02T08:00:00", "2040-01-02T08:01:00");
        migrateHistory();
        assertEquals("ARCHIVED", roundValue(1, "status"));
        assertEquals(2L, number("SELECT def_version FROM fs_flow_instance"));
        assertNull(roundValue(1, "initiated_by"));
        assertEquals(0L, number("SELECT COUNT(*) FROM fs_flow_trail"));
        assertEquals(1L, number("SELECT COUNT(*) FROM fs_flow_task"));
        assertEquals(roundId(1), number("SELECT instance_id FROM fs_flow_task WHERE id=100"));
    }

    @Test
    void anOpenTaskWithoutASubmitOrTimestampStillGetsAnInFlightInstance() throws Exception {
        upgradeSchema();
        task(100, 1, "REVIEW", "OPEN", null, null);
        migrateHistory();
        assertEquals("RUNNING", roundValue(1, "status"));
        assertNull(roundValue(1, "started_at"));
        assertNull(roundValue(1, "initiated_by"));
        assertNull(roundValue(1, "finished_at"));
        assertEquals(roundId(1), number("SELECT instance_id FROM fs_flow_task WHERE id=100"));
        migrateHistory();
        assertEquals(1L, number("SELECT COUNT(*) FROM fs_flow_instance"));
        assertEquals(0L, number("SELECT COUNT(*) FROM fs_flow_trail"));
    }

    @ParameterizedTest
    @CsvSource({"RETURN,REVIEW,RETURNED", "WITHDRAW,SUBMIT,WITHDRAWN", "LOCK,LOCK,APPROVED", "AGREE,REVIEW,ARCHIVED", "RETURN,LOCK,ARCHIVED"})
    void onlyReliableTerminalEvidenceDeterminesAClosedRound(String action, String node, String status) throws Exception {
        upgradeSchema();
        trail(10, 1, "SUBMIT", "SUBMIT", "example-submitter", "2040-01-02T08:00:00");
        trail(11, 1, node, action, "example-review", "2040-01-02T08:01:00");
        task(100, 1, "REVIEW", "DONE", "2040-01-02T08:00:01", "2040-01-02T08:01:00");
        migrateHistory();
        assertEquals(status, roundValue(1, "status"));
        assertNull(roundValue(1, "active_slot"));
        assertNotNull(roundValue(1, "finished_at"));
    }

    @Test
    void timestampTiesMissingTimesAndUnknownReturnDefinitionsStayUnassociated() throws Exception {
        upgradeSchema();
        trail(10, 7, "SUBMIT", "SUBMIT", "example-submitter", "2040-01-02T08:00:00");
        trail(11, 7, "UNKNOWN", "RETURN", "example-review", "2040-01-02T08:00:00");
        trail(20, 7, "SUBMIT", "SUBMIT", "example-submitter", "2040-01-02T08:00:00");
        trail(21, 7, "UNKNOWN", "TRANSFER", "example-review", "2040-01-02T08:00:00");
        task(100, 7, "UNKNOWN", "DONE", "2040-01-02T08:00:00", "2040-01-02T08:00:00");
        task(101, 7, "UNKNOWN", "DONE", null, null);
        migrateHistory();
        assertEquals("ARCHIVED", roundValue(1, "status"));
        assertNull(value("SELECT instance_id FROM fs_flow_task WHERE id=100"));
        assertNull(value("SELECT instance_id FROM fs_flow_task WHERE id=101"));
        assertEquals(0L, number("SELECT COUNT(*) FROM fs_flow_trail WHERE task_id IS NOT NULL OR target_node IS NOT NULL "
                + "OR target_username IS NOT NULL OR display_name IS NOT NULL OR target_display_name IS NOT NULL OR related_trail_id IS NOT NULL"));
        long first = roundId(1);
        long second = roundId(2);
        migrateHistory();
        assertEquals(2L, number("SELECT COUNT(*) FROM fs_flow_instance"));
        assertEquals(first, roundId(1));
        assertEquals(second, roundId(2));
    }

    @Test
    void nullOnlyClosedTasksDoNotKeepCreatingEmptyHistoricalInstancesOnRetry() throws Exception {
        upgradeSchema();
        task(100, 2, "REVIEW", "DONE", null, null);
        migrateHistory();
        assertEquals("ARCHIVED", roundValue(1, "status"));
        assertNull(value("SELECT instance_id FROM fs_flow_task WHERE id=100"));
        assertNull(roundValue(1, "started_at"));
        assertNull(roundValue(1, "finished_at"));
        migrateHistory();
        assertEquals(1L, number("SELECT COUNT(*) FROM fs_flow_instance"));
    }

    @Test
    void aKnownLegacyPrefixIsNotAssignedToALaterSubmit() throws Exception {
        upgradeSchema();
        trail(5, 1, "REVIEW", "AGREE", "example-review", "2040-01-02T07:00:00");
        trail(10, 2, "SUBMIT", "SUBMIT", "example-submitter", "2040-01-02T08:00:00");
        task(100, 1, "REVIEW", "DONE", "2040-01-02T06:59:00", "2040-01-02T07:00:00");
        task(101, 2, "REVIEW", "OPEN", "2040-01-02T08:00:01", null);
        migrateHistory();
        assertNull(roundValue(1, "initiated_by"));
        assertEquals("ARCHIVED", roundValue(1, "status"));
        assertEquals("RUNNING", roundValue(2, "status"));
        assertEquals(roundId(1), number("SELECT instance_id FROM fs_flow_trail WHERE id=5"));
        assertEquals(roundId(1), number("SELECT instance_id FROM fs_flow_task WHERE id=100"));
    }

    @Test
    void retriesReuseExistingInstancesAndNeverOverwriteAlreadyLinkedRecords() throws Exception {
        upgradeSchema();
        trail(10, 1, "SUBMIT", "SUBMIT", "example-submitter", "2040-01-02T08:00:00");
        trail(11, 1, "REVIEW", "AGREE", "example-review", "2040-01-02T08:01:00");
        trail(20, 2, "SUBMIT", "SUBMIT", "example-submitter", "2040-01-02T09:00:00");
        task(100, 1, "REVIEW", "DONE", "2040-01-02T08:00:01", "2040-01-02T08:01:00");
        task(101, 2, "REVIEW", "OPEN", "2040-01-02T09:00:01", null);
        migrateHistory();
        long first = roundId(1);
        long second = roundId(2);
        execute("UPDATE fs_flow_trail SET display_name='历史示例办理人', target_node='LOCK', task_id=100 WHERE id=10");
        // Also exercise an interrupted/manual retry where one old association is still NULL.
        execute("UPDATE fs_flow_trail SET instance_id=NULL WHERE id=11");
        execute("UPDATE fs_flow_task SET instance_id=NULL WHERE id=101");
        migrateHistory();
        migrateHistory();
        assertEquals(2L, number("SELECT COUNT(*) FROM fs_flow_instance"));
        assertEquals(first, number("SELECT instance_id FROM fs_flow_trail WHERE id=11"));
        assertEquals(second, number("SELECT instance_id FROM fs_flow_task WHERE id=101"));
        assertEquals("历史示例办理人", value("SELECT display_name FROM fs_flow_trail WHERE id=10"));
        assertEquals("LOCK", value("SELECT target_node FROM fs_flow_trail WHERE id=10"));
        assertEquals(100L, number("SELECT task_id FROM fs_flow_trail WHERE id=10"));
        assertEquals(3L, number("SELECT COUNT(*) FROM fs_flow_trail"));
        assertEquals(2L, number("SELECT COUNT(*) FROM fs_flow_task"));
    }

    @Test
    void multipleOpenTasksFailBeforeAnyBusinessIsMigratedAndAreNotSilentlyClosed() throws Exception {
        upgradeSchema();
        trail(10, 1, "SUBMIT", "SUBMIT", "example-submitter", "2040-01-02T08:00:00");
        task(100, 1, "REVIEW", "OPEN", "2040-01-02T08:00:01", null);
        task(101, 1, "LOCK", "OPEN", "2040-01-02T08:01:00", null);
        execute("INSERT INTO fs_flow_trail (flow_code,def_version,biz_year,biz_month,org_id,node_code,action,created_at) "
                + "VALUES ('YEAR_LOCK',2,2040,0,0,'SUBMIT','SUBMIT',TIMESTAMP '2040-01-01 08:00:00')");
        IllegalStateException error = assertThrows(IllegalStateException.class, this::migrateHistory);
        assertTrue(error.getMessage().contains("多个 OPEN"));
        assertFalse(error.getMessage().contains("example-submitter"));
        assertEquals(0L, number("SELECT COUNT(*) FROM fs_flow_instance"));
        assertEquals(2L, number("SELECT COUNT(*) FROM fs_flow_task WHERE status='OPEN' AND instance_id IS NULL"));
        assertEquals(0L, number("SELECT COUNT(*) FROM fs_flow_trail WHERE instance_id IS NOT NULL"));
        assertBusinessStatesUntouched();
    }

    @Test
    void anUnsubmittedBusinessWithoutTasksOrTrailsGetsNoInstanceOrTask() throws Exception {
        upgradeSchema();
        migrateHistory();
        assertEquals(0L, number("SELECT COUNT(*) FROM fs_flow_instance"));
        assertEquals(0L, number("SELECT COUNT(*) FROM fs_flow_task"));
        assertEquals(0L, number("SELECT COUNT(*) FROM fs_flow_trail"));
        assertBusinessStatesUntouched();
    }

    @Test
    void submitIdsRemainAuthoritativeWhenRecordedTimesMoveBackwards() throws Exception {
        upgradeSchema();
        trail(10, 1, "SUBMIT", "SUBMIT", "example-first", "2040-01-02T09:00:00");
        trail(11, 1, "REVIEW", "AGREE", "example-review", "2040-01-02T09:01:00");
        trail(20, 2, "SUBMIT", "SUBMIT", "example-second", "2040-01-02T08:00:00");
        task(100, 1, "REVIEW", "DONE", "2040-01-02T08:30:00", "2040-01-02T09:01:00");
        task(101, 2, "REVIEW", "OPEN", "2040-01-02T07:59:00", null);
        migrateHistory();
        assertEquals(roundId(1), number("SELECT instance_id FROM fs_flow_trail WHERE id=11"));
        assertEquals(roundId(2), number("SELECT instance_id FROM fs_flow_trail WHERE id=20"));
        assertNull(value("SELECT instance_id FROM fs_flow_task WHERE id=100"));
        assertEquals(roundId(2), number("SELECT instance_id FROM fs_flow_task WHERE id=101"));
    }

    @ParameterizedTest
    @CsvSource({
            "2040-01-02T09:30:00,,",
            "2040-01-02T08:40:00,2040-01-02T08:30:00,",
            "2040-01-02T08:30:00,,2040-01-02T08:59:00"
    })
    void crossingOrBackwardsTrailTimesLeaveClosedTasksUnlinkedButPreserveTheActualOpenTask(
            String firstDecisionAt, String extraFirstDecisionAt, String secondRoundDecisionAt) throws Exception {
        upgradeSchema();
        trail(10, 1, "SUBMIT", "SUBMIT", "example-first", "2040-01-02T08:00:00");
        trail(11, 1, "REVIEW", "AGREE", "example-review", firstDecisionAt);
        if (extraFirstDecisionAt != null) {
            trail(12, 1, "LOCK", "AGREE", "example-review", extraFirstDecisionAt);
        }
        trail(20, 1, "SUBMIT", "SUBMIT", "example-second", "2040-01-02T09:00:00");
        if (secondRoundDecisionAt != null) {
            trail(21, 1, "REVIEW", "AGREE", "example-review", secondRoundDecisionAt);
        }
        task(100, 1, "REVIEW", "DONE", "2040-01-02T09:01:00", "2040-01-02T09:30:00");
        task(101, 1, "REVIEW", "OPEN", null, null);
        migrateHistory();
        assertEquals(roundId(1), number("SELECT instance_id FROM fs_flow_trail WHERE id=11"));
        assertEquals(roundId(2), number("SELECT instance_id FROM fs_flow_trail WHERE id=20"));
        assertNull(value("SELECT instance_id FROM fs_flow_task WHERE id=100"));
        assertEquals(roundId(2), number("SELECT instance_id FROM fs_flow_task WHERE id=101"));
        assertEquals("RUNNING", roundValue(2, "status"));
        assertEquals(1L, number("SELECT def_version FROM fs_flow_instance WHERE round_no=2"));
        assertEquals(1L, number("SELECT def_version FROM fs_flow_task WHERE id=101"));
        assertEquals(0L, number("SELECT COUNT(*) FROM fs_flow_trail WHERE target_node IS NOT NULL "
                + "OR target_username IS NOT NULL OR display_name IS NOT NULL OR target_display_name IS NOT NULL"));
        migrateHistory();
        assertNull(value("SELECT instance_id FROM fs_flow_task WHERE id=100"));
        assertEquals(2L, number("SELECT COUNT(*) FROM fs_flow_instance"));
        assertEquals(2L, number("SELECT COUNT(*) FROM fs_flow_task"));
        assertBusinessStatesUntouched();
    }

    @Test
    void anActualOpenTaskOverridesEvenAnApparentlyFinalLockTrail() throws Exception {
        upgradeSchema();
        trail(10, 1, "SUBMIT", "SUBMIT", "example-submitter", "2040-01-02T08:00:00");
        trail(11, 1, "LOCK", "LOCK", "example-complete", "2040-01-02T08:10:00");
        task(100, 1, "REVIEW", "OPEN", "2040-01-02T08:11:00", null);
        migrateHistory();
        assertEquals("RUNNING", roundValue(1, "status"));
        assertNull(roundValue(1, "finished_at"));
        assertEquals(1L, number("SELECT active_slot FROM fs_flow_instance"));
        assertEquals("LOCK", value("SELECT action FROM fs_flow_trail WHERE id=11"));
        assertEquals("OPEN", value("SELECT status FROM fs_flow_task WHERE id=100"));
    }

    @Test
    void yearAndUnitMonthBusinessKeysAreKeptExactlyAndNeverMerged() throws Exception {
        upgradeSchema();
        trail(10, 1, "SUBMIT", "SUBMIT", "example-submitter", "2040-01-02T08:00:00");
        execute("INSERT INTO fs_flow_trail (flow_code,def_version,biz_year,biz_month,org_id,node_code,action,created_at) "
                + "VALUES ('YEAR_LOCK',2,2040,0,0,'LOCK','LOCK',TIMESTAMP '2040-01-01 08:00:00'),"
                + "('MONTH_CLOSE',2,2040,1,9002,'LOCK','LOCK',TIMESTAMP '2040-01-01 08:00:00')");
        migrateHistory();
        assertEquals(3L, number("SELECT COUNT(*) FROM fs_flow_instance"));
        assertEquals(1L, number("SELECT COUNT(*) FROM fs_flow_instance WHERE flow_code='YEAR_LOCK' "
                + "AND biz_year=2040 AND biz_month=0 AND org_id=0 AND status='APPROVED'"));
        assertEquals(1L, number("SELECT COUNT(*) FROM fs_flow_instance WHERE flow_code='MONTH_CLOSE' AND org_id=9001"));
        assertEquals(1L, number("SELECT COUNT(*) FROM fs_flow_instance WHERE flow_code='MONTH_CLOSE' AND org_id=9002"));
        assertBusinessStatesUntouched();
    }

    @Test
    void boot35AutoDiscoversTheJavaMigrationBeanWithoutACustomizer() throws Exception {
        upgradeSchema();
        trail(10, 1, "SUBMIT", "SUBMIT", "example-submitter", "2040-01-02T08:00:00");
        task(100, 1, "REVIEW", "OPEN", "2040-01-02T08:00:01", null);
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(FlywayAutoConfiguration.class))
                .withBean(DataSource.class, () -> new SingleConnectionDataSource(connection, true))
                .withUserConfiguration(V28__approval_history.class)
                .withPropertyValues("spring.flyway.locations=classpath:approval-history-test-no-sql",
                        "spring.flyway.fail-on-missing-locations=false", "spring.flyway.baseline-on-migrate=true",
                        "spring.flyway.baseline-version=27")
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    Flyway flyway = context.getBean(Flyway.class);
                    assertInstanceOf(V28__approval_history.class, flyway.getConfiguration().getJavaMigrations()[0]);
                    assertEquals(MigrationVersion.fromVersion("28"), flyway.info().current().getVersion());
                    assertEquals("RUNNING", roundValue(1, "status"));
                });
    }

    private void upgradeSchema() throws Exception {
        upgradeSchema("migration");
    }

    private void upgradeSchema(String dialect) throws Exception {
        ScriptUtils.executeSqlScript(connection, new ClassPathResource("db/" + dialect + "/V27__approval_module.sql"));
    }

    private void executeSchemaPrefix(String resource, String before) throws Exception {
        String script = new ClassPathResource(resource).getContentAsString(StandardCharsets.UTF_8);
        int end = script.indexOf(before);
        assertTrue(end > 0);
        ScriptUtils.executeSqlScript(connection, new ByteArrayResource(script.substring(0, end).getBytes(StandardCharsets.UTF_8)));
    }

    private void migrateHistory() throws Exception {
        Context context = mock(Context.class);
        when(context.getConnection()).thenReturn(connection);
        new V28__approval_history().migrate(context);
    }

    private void trail(long id, int version, String node, String action, String username, String at) throws Exception {
        execute("INSERT INTO fs_flow_trail (id,flow_code,def_version,biz_year,biz_month,org_id,node_code,action,username,created_at) "
                + "VALUES (?,'MONTH_CLOSE',?,2040,1,9001,?,?,?,?)", id, version, node, action, username, time(at));
    }

    private void task(long id, int version, String node, String status, String opened, String closed) throws Exception {
        execute("INSERT INTO fs_flow_task (id,flow_code,def_version,biz_year,biz_month,org_id,node_code,status,opened_at,closed_at,assignee_username) "
                + "VALUES (?,'MONTH_CLOSE',?,2040,1,9001,?,?,?,?,'example-handler')", id, version, node, status, time(opened), time(closed));
    }

    private void instance(int round, String status, Integer slot) throws Exception {
        execute("INSERT INTO fs_flow_instance (flow_code,def_version,biz_year,biz_month,org_id,round_no,status,active_slot) "
                + "VALUES ('MONTH_CLOSE',1,2040,1,9001,?,?,?)", round, status, slot);
    }

    private long roundId(int round) throws Exception {
        return number("SELECT id FROM fs_flow_instance WHERE flow_code='MONTH_CLOSE' AND round_no=?", round);
    }

    private Object roundValue(int round, String column) throws Exception {
        return value("SELECT " + column + " FROM fs_flow_instance WHERE flow_code='MONTH_CLOSE' AND round_no=?", round);
    }

    private Set<String> approvalPermissions(long roleId) throws Exception {
        return strings("SELECT m.perms FROM sys_role_menu rm JOIN sys_menu m ON m.menu_id=rm.menu_id "
                + "WHERE rm.role_id=? AND m.menu_id BETWEEN 300 AND 309", roleId);
    }

    private void assertBusinessStatesUntouched() throws Exception {
        assertEquals("DRAFT", value("SELECT status FROM fs_period_status WHERE id=1"));
        assertEquals("EDITING", value("SELECT status FROM fs_perf_year WHERE id=1"));
    }

    private void execute(String sql, Object... args) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, args);
            statement.executeUpdate();
        }
    }

    private Object value(String sql, Object... args) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, args);
            try (ResultSet result = statement.executeQuery()) {
                assertTrue(result.next());
                return result.getObject(1);
            }
        }
    }

    private long number(String sql, Object... args) throws SQLException {
        return ((Number) value(sql, args)).longValue();
    }

    private Set<String> strings(String sql, Object... args) throws SQLException {
        Set<String> values = new LinkedHashSet<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, args);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    values.add(result.getString(1));
                }
            }
        }
        return values;
    }

    private static void bind(PreparedStatement statement, Object... args) throws SQLException {
        for (int i = 0; i < args.length; i++) {
            statement.setObject(i + 1, args[i]);
        }
    }

    private static Timestamp time(String value) {
        return value == null ? null : Timestamp.valueOf(LocalDateTime.parse(value));
    }
}
