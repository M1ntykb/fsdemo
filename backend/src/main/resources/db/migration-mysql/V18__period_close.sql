-- 月度账期状态、操作日志、登录失败计数。不建审批任务表。

CREATE TABLE fs_period_status (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    period_year INT NOT NULL,
    period_month INT NOT NULL,
    org_id BIGINT NOT NULL,
    status VARCHAR(16) NOT NULL,
    returned TINYINT NOT NULL DEFAULT 0,
    updated_by VARCHAR(50),
    updated_at TIMESTAMP,
    UNIQUE (period_year, period_month, org_id)
);

CREATE TABLE fs_oper_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(50),
    role_code VARCHAR(30),
    org_id BIGINT,
    action VARCHAR(32) NOT NULL,
    target VARCHAR(80),
    period_year INT,
    period_month INT,
    target_org_id BIGINT,
    summary VARCHAR(200),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_oper_log_user ON fs_oper_log (username, created_at);
CREATE INDEX idx_oper_log_created ON fs_oper_log (created_at);

CREATE TABLE fs_login_guard (
    username VARCHAR(50) PRIMARY KEY,
    fail_count INT NOT NULL DEFAULT 0,
    locked_until TIMESTAMP NULL
);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, perms, icon) VALUES
(42, '财务工作台', 0, 0, 'home', 'home/index', 'C', 'workbench:home:list', 'dashboard'),
(185, 'period:submit', 1, 2, '', NULL, 'F', 'workbench:period:submit', '#'),
(186, 'period:return', 1, 3, '', NULL, 'F', 'workbench:period:return', '#'),
(187, 'period:lock', 1, 4, '', NULL, 'F', 'workbench:period:lock', '#');

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, 42 FROM sys_role r;

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, 185 FROM sys_role r;

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, 186 FROM sys_role r WHERE r.role_key <> 'CASHIER';

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, 187 FROM sys_role r
WHERE r.role_key IN ('DIRECTOR', 'DIRECTOR_ASSISTANT', 'DEPUTY_DIRECTOR', 'SUPER_ADMIN');
