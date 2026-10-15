-- 方案乙：写死的审批节点、任务、轨迹，以及锁定快照。不建流程设计器。

CREATE TABLE fs_flow_def (
    flow_code VARCHAR(32) NOT NULL,
    version INT NOT NULL,
    node_code VARCHAR(16) NOT NULL,
    node_order INT NOT NULL,
    assignee_role VARCHAR(32) NOT NULL,
    PRIMARY KEY (flow_code, version, node_code)
);

CREATE TABLE fs_flow_task (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    flow_code VARCHAR(32) NOT NULL,
    def_version INT NOT NULL,
    biz_year INT NOT NULL,
    biz_month INT NOT NULL,
    org_id BIGINT NOT NULL,
    node_code VARCHAR(16) NOT NULL,
    status VARCHAR(16) NOT NULL,
    opened_at TIMESTAMP NULL,
    closed_at TIMESTAMP NULL
);

CREATE INDEX idx_flow_task_biz ON fs_flow_task (flow_code, biz_year, biz_month, org_id, status);

CREATE TABLE fs_flow_trail (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    flow_code VARCHAR(32) NOT NULL,
    def_version INT NOT NULL,
    biz_year INT NOT NULL,
    biz_month INT NOT NULL,
    org_id BIGINT NOT NULL,
    node_code VARCHAR(16) NOT NULL,
    action VARCHAR(16) NOT NULL,
    username VARCHAR(50),
    role_code VARCHAR(32),
    comment_text VARCHAR(200),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_flow_trail_biz ON fs_flow_trail (flow_code, biz_year, biz_month, org_id, created_at);

CREATE TABLE fs_lock_snapshot (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    source_no VARCHAR(64) NOT NULL,
    kind VARCHAR(16) NOT NULL,
    biz_year INT NOT NULL,
    biz_month INT NOT NULL,
    org_id BIGINT NOT NULL,
    payload_json LONGTEXT NOT NULL,
    locked_by VARCHAR(50),
    locked_at TIMESTAMP NULL,
    UNIQUE (source_no)
);

INSERT INTO fs_flow_def (flow_code, version, node_code, node_order, assignee_role) VALUES
('MONTH_CLOSE', 1, 'SUBMIT', 1, 'CASHIER'),
('MONTH_CLOSE', 1, 'REVIEW', 2, 'ACCOUNTANT'),
('MONTH_CLOSE', 1, 'LOCK', 3, 'DIRECTOR'),
('YEAR_LOCK', 1, 'SUBMIT', 1, 'CASHIER'),
('YEAR_LOCK', 1, 'REVIEW', 2, 'ACCOUNTANT'),
('YEAR_LOCK', 1, 'LOCK', 3, 'DIRECTOR');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, perms, icon) VALUES
(188, 'period:agree', 1, 5, '', NULL, 'F', 'workbench:period:agree', '#');

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, 188 FROM sys_role r WHERE r.role_key IN ('ACCOUNTANT', 'SUPER_ADMIN');
