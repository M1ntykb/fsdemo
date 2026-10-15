package com.fsdemo.approval.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;
import org.springframework.stereotype.Component;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Shared H2/MySQL DML migration, auto-registered as a JavaMigration bean by Spring Boot 3.5.
 * Uses only Flyway's connection: no business services, current user names, or business-state rewrites.
 * Submit trail IDs are authoritative round boundaries; timestamp ties are not evidence of task ownership.
 */
@Component
public class V28__approval_history extends BaseJavaMigration {
    private static final String BUSINESS_PREDICATE = "flow_code=? AND biz_year=? AND biz_month=? AND org_id=?";

    @Override
    public void migrate(Context context) throws Exception {
        Connection connection = context.getConnection();
        try {
            // Validate globally before the first write, even if a caller supplied an auto-commit connection.
            rejectMultipleOpenTasks(connection);
            for (BusinessKey key : pendingBusinesses(connection)) {
                migrateBusiness(connection, key);
            }
        } catch (SQLException error) {
            // Driver messages (e.g. duplicate-key values) may contain business keys. Never relay row contents.
            throw new SQLException("审批历史迁移数据库操作失败；请在受控环境检查结构与约束。",
                    error.getSQLState(), error.getErrorCode());
        }
        // Flyway owns the connection and transaction; do not close, commit, or change autoCommit here.
    }

    private static void rejectMultipleOpenTasks(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM fs_flow_task WHERE status='OPEN' "
                        + "GROUP BY flow_code,biz_year,biz_month,org_id HAVING COUNT(*) > 1");
             ResultSet result = statement.executeQuery()) {
            if (result.next()) {
                throw new IllegalStateException("审批历史迁移拒绝执行：同一业务存在多个 OPEN 任务，请先核查；不会自动关单。");
            }
        }
    }

    private static List<BusinessKey> pendingBusinesses(Connection connection) throws SQLException {
        List<BusinessKey> keys = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT flow_code,biz_year,biz_month,org_id FROM fs_flow_trail WHERE instance_id IS NULL "
                        + "UNION SELECT flow_code,biz_year,biz_month,org_id FROM fs_flow_task WHERE instance_id IS NULL "
                        + "ORDER BY flow_code,biz_year,biz_month,org_id");
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                keys.add(new BusinessKey(result.getString("flow_code"), result.getInt("biz_year"),
                        result.getInt("biz_month"), result.getLong("org_id")));
            }
        }
        return keys;
    }

    private static void migrateBusiness(Connection connection, BusinessKey key) throws SQLException {
        List<Trail> trails = readTrails(connection, key);
        List<Task> tasks = readTasks(connection, key);
        if (trails.isEmpty() && tasks.isEmpty()) {
            return;
        }
        List<Round> rounds = splitRounds(trails, tasks);
        Task open = tasks.stream().filter(task -> "OPEN".equals(task.status())).findFirst().orElse(null);
        boolean reliableTimes = reliableRoundTimes(rounds);
        for (int i = 0; i < rounds.size(); i++) {
            Round round = rounds.get(i);
            round.number = i + 1;
            round.open = i == rounds.size() - 1 ? open : null;
            round.defVersion = definitionVersion(round);
        }
        for (Task task : tasks) {
            Round round = "OPEN".equals(task.status()) ? rounds.getLast()
                    : reliableTimes ? roundForClosedTask(task, rounds) : null;
            if (round != null) {
                round.tasks.add(task);
            }
        }
        Map<Integer, Instance> existing = readInstances(connection, key);
        for (Round round : rounds) {
            Instance instance = existingInstance(round, existing);
            if (instance == null) {
                String status = status(connection, key, round);
                instance = new Instance(insertInstance(connection, key, round, status), round.number, round.defVersion, status);
                existing.put(round.number, instance);
            }
            if (round.open != null && (!"RUNNING".equals(instance.status()) || instance.defVersion() != round.open.defVersion())) {
                throw new IllegalStateException("审批历史迁移拒绝执行：在途实例状态或定义版本与实际 OPEN 任务不一致。");
            }
            linkUnassociatedRows(connection, instance.id(), round);
        }
    }

    private static List<Round> splitRounds(List<Trail> trails, List<Task> tasks) {
        List<Round> rounds = new ArrayList<>();
        Round current = null;
        for (Trail trail : trails) {
            if ("SUBMIT".equals(trail.action())) {
                current = new Round(trail, null);
                rounds.add(current);
            } else if (current == null) {
                // A missing submission is missing evidence, not permission to manufacture a SUBMIT event.
                current = new Round(null, null);
                rounds.add(current);
            }
            current.trails.add(trail);
        }
        if (rounds.isEmpty()) {
            rounds.add(new Round(null, tasks.getFirst()));
        } else if (rounds.getFirst().submit != null && reliableRoundTimes(rounds)) {
            Timestamp firstSubmit = rounds.getFirst().submit.createdAt();
            Task prefix = tasks.stream()
                    .filter(task -> !"OPEN".equals(task.status()) && task.openedAt() != null && task.openedAt().before(firstSubmit))
                    .findFirst().orElse(null);
            if (prefix != null) {
                rounds.addFirst(new Round(null, prefix));
            }
        }
        return rounds;
    }

    private static int definitionVersion(Round round) {
        if (round.open != null) {
            return round.open.defVersion();
        }
        if (round.submit != null) {
            return round.submit.defVersion();
        }
        if (!round.trails.isEmpty()) {
            return round.trails.getFirst().defVersion();
        }
        return round.legacySeed.defVersion();
    }

    private static boolean reliableRoundTimes(List<Round> rounds) {
        Timestamp previous = null;
        for (int i = 0; i < rounds.size(); i++) {
            Round round = rounds.get(i);
            Timestamp start = round.submit == null ? null : round.submit.createdAt();
            Timestamp next = i + 1 < rounds.size() ? rounds.get(i + 1).submit.createdAt() : null;
            if (round.submit != null && (start == null || (next != null && !next.after(start)))) {
                return false;
            }
            // IDs still define rounds. Times justify closed-task links only when every event fits
            // its submission interval and stays nondecreasing, including across round boundaries.
            for (Trail trail : round.trails) {
                Timestamp time = trail.createdAt();
                if (time == null || (previous != null && time.before(previous))
                        || (start != null && time.before(start)) || (next != null && !time.before(next))) {
                    return false;
                }
                previous = time;
            }
        }
        return true;
    }

    private static Round roundForClosedTask(Task task, List<Round> rounds) {
        if (task.openedAt() == null || (task.closedAt() != null && task.closedAt().before(task.openedAt()))) {
            return null;
        }
        for (int i = 0; i < rounds.size(); i++) {
            Round round = rounds.get(i);
            Timestamp start = round.submit == null ? null : round.submit.createdAt();
            Timestamp next = i + 1 < rounds.size() ? rounds.get(i + 1).submit.createdAt() : null;
            // Strict comparisons deliberately leave second-precision boundary ties unassociated.
            if ((start == null || task.openedAt().after(start)) && (next == null || task.openedAt().before(next))) {
                if (task.defVersion() != round.defVersion || (next != null && task.closedAt() != null && task.closedAt().after(next))) {
                    return null;
                }
                return round;
            }
        }
        return null;
    }

    private static Instance existingInstance(Round round, Map<Integer, Instance> existing) {
        Set<Long> linked = new LinkedHashSet<>();
        for (Trail trail : round.trails) {
            if (trail.instanceId() != null) {
                linked.add(trail.instanceId());
            }
        }
        for (Task task : round.tasks) {
            if (task.instanceId() != null) {
                linked.add(task.instanceId());
            }
        }
        Instance candidate = existing.get(round.number);
        if (linked.size() > 1 || (!linked.isEmpty() && (candidate == null || !linked.contains(candidate.id())))) {
            throw new IllegalStateException("审批历史迁移拒绝执行：既有实例关联与历史轮次不一致；不会重绑已有关联。");
        }
        return candidate;
    }

    private static String status(Connection connection, BusinessKey key, Round round) throws SQLException {
        if (round.open != null) {
            return "RUNNING";
        }
        if (round.trails.isEmpty()) {
            return "ARCHIVED";
        }
        Trail last = round.trails.getLast();
        return switch (last.action()) {
            case "LOCK" -> "APPROVED";
            case "RETURN", "RETURN_TO" -> returnsToSubmit(connection, key, last) ? "RETURNED" : "ARCHIVED";
            case "WITHDRAW" -> "SUBMIT".equals(last.node()) ? "WITHDRAWN" : "ARCHIVED";
            default -> "ARCHIVED";
        };
    }

    private static boolean returnsToSubmit(Connection connection, BusinessKey key, Trail trail) throws SQLException {
        if (trail.targetNode() != null) {
            return "SUBMIT".equals(trail.targetNode());
        }
        if (!"RETURN".equals(trail.action())) {
            return false;
        }
        // The legacy RETURN implementation used the preceding node in its immutable definition version.
        // Unknown/malformed definitions are archived, never inferred from role names or business state.
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT node_code,node_order FROM fs_flow_def WHERE flow_code=? AND version=? ORDER BY node_order,node_code")) {
            statement.setString(1, key.flowCode());
            statement.setInt(2, trail.defVersion());
            try (ResultSet result = statement.executeQuery()) {
                String previous = null;
                Integer previousOrder = null;
                boolean returnedToSubmit = false;
                while (result.next()) {
                    String node = result.getString("node_code");
                    int order = result.getInt("node_order");
                    if (previousOrder != null && order <= previousOrder) {
                        return false;
                    }
                    if (node.equals(trail.node())) {
                        returnedToSubmit = "SUBMIT".equals(previous);
                    }
                    previous = node;
                    previousOrder = order;
                }
                return returnedToSubmit;
            }
        }
    }

    private static long insertInstance(Connection connection, BusinessKey key, Round round, String status) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "INSERT INTO fs_flow_instance (flow_code,def_version,biz_year,biz_month,org_id,round_no,status,active_slot,"
                        + "initiated_by,initiator_name,started_at,finished_at) VALUES (?,?,?,?,?,?,?,?,?,?,?,?)",
                Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, key.flowCode());
            statement.setInt(2, round.defVersion);
            statement.setInt(3, key.year());
            statement.setInt(4, key.month());
            statement.setLong(5, key.orgId());
            statement.setInt(6, round.number);
            statement.setString(7, status);
            if ("RUNNING".equals(status)) {
                statement.setInt(8, 1);
            } else {
                statement.setNull(8, Types.TINYINT);
            }
            statement.setString(9, round.submit == null ? null : round.submit.username());
            statement.setNull(10, Types.VARCHAR);
            statement.setTimestamp(11, startedAt(round));
            statement.setTimestamp(12, "RUNNING".equals(status) ? null : finishedAt(round));
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (keys.next()) {
                    Long id = nullableLong(keys, 1);
                    if (id != null) {
                        return id;
                    }
                }
                throw new IllegalStateException("审批历史迁移失败：数据库未返回实例主键。");
            }
        }
    }

    private static Timestamp startedAt(Round round) {
        if (round.submit != null) {
            return round.submit.createdAt();
        }
        Timestamp time = round.legacySeed == null ? null : round.legacySeed.openedAt();
        for (Trail trail : round.trails) {
            time = earlier(time, trail.createdAt());
        }
        for (Task task : round.tasks) {
            time = earlier(time, task.openedAt());
        }
        return time;
    }

    private static Timestamp finishedAt(Round round) {
        Timestamp time = round.legacySeed == null ? null : round.legacySeed.closedAt();
        for (Trail trail : round.trails) {
            time = later(time, trail.createdAt());
        }
        for (Task task : round.tasks) {
            time = later(time, task.closedAt());
        }
        return time;
    }

    private static Timestamp earlier(Timestamp left, Timestamp right) {
        return left == null ? right : right == null || left.before(right) ? left : right;
    }

    private static Timestamp later(Timestamp left, Timestamp right) {
        return left == null ? right : right == null || left.after(right) ? left : right;
    }

    private static void linkUnassociatedRows(Connection connection, long instanceId, Round round) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE fs_flow_trail SET instance_id=? WHERE id=? AND instance_id IS NULL")) {
            for (Trail trail : round.trails) {
                if (trail.instanceId() == null) {
                    statement.setLong(1, instanceId);
                    statement.setLong(2, trail.id());
                    statement.executeUpdate();
                }
            }
        }
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE fs_flow_task SET instance_id=? WHERE id=? AND instance_id IS NULL")) {
            for (Task task : round.tasks) {
                if (task.instanceId() == null) {
                    statement.setLong(1, instanceId);
                    statement.setLong(2, task.id());
                    statement.executeUpdate();
                }
            }
        }
        // Old rows contain no trustworthy event-to-task / transfer-target / actor-name snapshots.
        // Leave task_id, target_*, display_* and related_trail_id untouched rather than fabricate them.
    }

    private static List<Trail> readTrails(Connection connection, BusinessKey key) throws SQLException {
        List<Trail> trails = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT id,def_version,node_code,action,username,created_at,instance_id,target_node FROM fs_flow_trail WHERE "
                        + BUSINESS_PREDICATE + " ORDER BY id")) {
            bindBusiness(statement, key);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    trails.add(new Trail(result.getLong("id"), result.getInt("def_version"), result.getString("node_code"),
                            result.getString("action"), result.getString("username"), result.getTimestamp("created_at"),
                            nullableLong(result, 7), result.getString("target_node")));
                }
            }
        }
        return trails;
    }

    private static List<Task> readTasks(Connection connection, BusinessKey key) throws SQLException {
        List<Task> tasks = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT id,def_version,status,opened_at,closed_at,instance_id FROM fs_flow_task WHERE "
                        + BUSINESS_PREDICATE + " ORDER BY id")) {
            bindBusiness(statement, key);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    tasks.add(new Task(result.getLong("id"), result.getInt("def_version"), result.getString("status"),
                            result.getTimestamp("opened_at"), result.getTimestamp("closed_at"), nullableLong(result, 6)));
                }
            }
        }
        return tasks;
    }

    private static Map<Integer, Instance> readInstances(Connection connection, BusinessKey key) throws SQLException {
        Map<Integer, Instance> instances = new LinkedHashMap<>();
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT id,round_no,def_version,status FROM fs_flow_instance WHERE " + BUSINESS_PREDICATE + " ORDER BY round_no")) {
            bindBusiness(statement, key);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    Instance instance = new Instance(result.getLong("id"), result.getInt("round_no"),
                            result.getInt("def_version"), result.getString("status"));
                    instances.put(instance.round(), instance);
                }
            }
        }
        return instances;
    }

    private static void bindBusiness(PreparedStatement statement, BusinessKey key) throws SQLException {
        statement.setString(1, key.flowCode());
        statement.setInt(2, key.year());
        statement.setInt(3, key.month());
        statement.setLong(4, key.orgId());
    }

    private static Long nullableLong(ResultSet result, int column) throws SQLException {
        long value = result.getLong(column);
        return result.wasNull() ? null : value;
    }

    private record BusinessKey(String flowCode, int year, int month, long orgId) { }
    private record Trail(long id, int defVersion, String node, String action, String username,
                         Timestamp createdAt, Long instanceId, String targetNode) { }
    private record Task(long id, int defVersion, String status, Timestamp openedAt, Timestamp closedAt, Long instanceId) { }
    private record Instance(long id, int round, int defVersion, String status) { }

    private static final class Round {
        private final Trail submit;
        private final Task legacySeed;
        private final List<Trail> trails = new ArrayList<>();
        private final List<Task> tasks = new ArrayList<>();
        private int number;
        private int defVersion;
        private Task open;

        private Round(Trail submit, Task legacySeed) {
            this.submit = submit;
            this.legacySeed = legacySeed;
        }
    }
}
