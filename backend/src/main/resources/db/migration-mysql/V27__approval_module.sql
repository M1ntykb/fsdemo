-- V27: additive approval instances. Legacy business keys, nodes and fields are retained.
CREATE TABLE fs_flow_instance (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    flow_code VARCHAR(32) NOT NULL,
    def_version INT NOT NULL,
    biz_year INT NOT NULL,
    biz_month INT NOT NULL,
    org_id BIGINT NOT NULL,
    round_no INT NOT NULL,
    status VARCHAR(16) NOT NULL,
    active_slot TINYINT NULL,
    initiated_by VARCHAR(50) NULL,
    initiator_name VARCHAR(100) NULL,
    started_at TIMESTAMP NULL,
    finished_at TIMESTAMP NULL,
    revision INT NOT NULL DEFAULT 0,
    CONSTRAINT uk_flow_instance_round UNIQUE (flow_code, biz_year, biz_month, org_id, round_no),
    CONSTRAINT uk_flow_instance_active UNIQUE (flow_code, biz_year, biz_month, org_id, active_slot),
    CONSTRAINT ck_flow_instance_active_slot CHECK (
        (status = 'RUNNING' AND active_slot IS NOT NULL AND active_slot = 1)
        OR (status <> 'RUNNING' AND active_slot IS NULL)
    )
);

CREATE INDEX idx_flow_instance_biz ON fs_flow_instance (flow_code, biz_year, biz_month, org_id, status);
CREATE INDEX idx_flow_instance_status ON fs_flow_instance (status, started_at, id);

ALTER TABLE fs_flow_task ADD COLUMN instance_id BIGINT NULL;
CREATE INDEX idx_flow_task_instance ON fs_flow_task (instance_id, status, id);

ALTER TABLE fs_flow_trail ADD COLUMN instance_id BIGINT NULL;
ALTER TABLE fs_flow_trail ADD COLUMN task_id BIGINT NULL;
ALTER TABLE fs_flow_trail ADD COLUMN target_node VARCHAR(16) NULL;
ALTER TABLE fs_flow_trail ADD COLUMN target_username VARCHAR(50) NULL;
ALTER TABLE fs_flow_trail ADD COLUMN display_name VARCHAR(100) NULL;
ALTER TABLE fs_flow_trail ADD COLUMN target_display_name VARCHAR(100) NULL;
ALTER TABLE fs_flow_trail ADD COLUMN related_trail_id BIGINT NULL;
ALTER TABLE fs_flow_trail MODIFY COLUMN comment_text VARCHAR(1000) NULL;
CREATE INDEX idx_flow_trail_instance ON fs_flow_trail (instance_id, id);
CREATE INDEX idx_flow_trail_task ON fs_flow_trail (task_id);
CREATE INDEX idx_flow_trail_related ON fs_flow_trail (related_trail_id);

-- 300..309 are unused in V1..V26 in both dialects.
INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, perms, icon) VALUES
(300, '审批中心', 0, 6, 'approvals', 'approval/index', 'C', 'approval:list', 'guide'),
(301, 'approval:query', 300, 1, '', NULL, 'F', 'approval:query', '#'),
(302, 'approval:submit', 300, 2, '', NULL, 'F', 'approval:submit', '#'),
(303, 'approval:agree', 300, 3, '', NULL, 'F', 'approval:agree', '#'),
(304, 'approval:return', 300, 4, '', NULL, 'F', 'approval:return', '#'),
(305, 'approval:returnTo', 300, 5, '', NULL, 'F', 'approval:returnTo', '#'),
(306, 'approval:transfer', 300, 6, '', NULL, 'F', 'approval:transfer', '#'),
(307, 'approval:withdraw', 300, 7, '', NULL, 'F', 'approval:withdraw', '#'),
(308, 'approval:undo', 300, 8, '', NULL, 'F', 'approval:undo', '#'),
(309, 'approval:complete', 300, 9, '', NULL, 'F', 'approval:complete', '#');

-- Derive action grants from actual legacy fine permissions, not broad role names.
-- This deliberately does not update sys_role.data_scope or any business status.
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id
FROM sys_role r CROSS JOIN sys_menu m
WHERE m.menu_id BETWEEN 300 AND 309
  AND (
      r.role_key = 'SUPER_ADMIN'
      OR EXISTS (
          SELECT 1
          FROM sys_role_menu old_grant JOIN sys_menu old_menu ON old_menu.menu_id = old_grant.menu_id
          WHERE old_grant.role_id = r.role_id
            AND (
                (m.menu_id IN (300, 301) AND old_menu.perms = 'workbench:home:list')
                OR (m.menu_id IN (302, 307) AND old_menu.perms IN ('workbench:period:submit', 'perf:line:edit'))
                OR (m.menu_id = 303 AND old_menu.perms = 'workbench:period:agree')
                OR (m.menu_id IN (304, 305, 306) AND old_menu.perms = 'workbench:period:return')
                OR (m.menu_id = 308 AND old_menu.perms IN ('workbench:period:agree', 'workbench:period:return'))
                OR (m.menu_id = 309 AND old_menu.perms IN ('workbench:period:lock', 'perf:year:lock'))
            )
      )
  )
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_menu existing_grant
      WHERE existing_grant.role_id = r.role_id AND existing_grant.menu_id = m.menu_id
  );
