-- 年度绩效考核。月度未结算明细仍用 fs_sheet，这里不改开新月。

CREATE TABLE fs_perf_year (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    period_year INT NOT NULL,
    status VARCHAR(16) NOT NULL,
    locked_by VARCHAR(50),
    locked_at TIMESTAMP NULL,
    UNIQUE (period_year)
);

CREATE TABLE fs_perf_org (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    period_year INT NOT NULL,
    org_id BIGINT NOT NULL,
    adjust_inc DECIMAL(18, 4),
    adjust_dec DECIMAL(18, 4),
    adjust_net DECIMAL(18, 4),
    UNIQUE (period_year, org_id)
);

CREATE TABLE fs_perf_line (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    period_year INT NOT NULL,
    org_id BIGINT NOT NULL,
    line_key VARCHAR(80) NOT NULL,
    row_kind VARCHAR(16) NOT NULL,
    section_code VARCHAR(16),
    project_id VARCHAR(64),
    biz_year INT,
    project_name VARCHAR(200),
    party_a VARCHAR(200),
    region_code VARCHAR(16),
    age_years INT,
    base_amt DECIMAL(18, 4),
    output_rate DECIMAL(8, 4),
    output_deduct DECIMAL(18, 4),
    output_addback DECIMAL(18, 4),
    collection_amt DECIMAL(18, 4),
    realize_rate DECIMAL(8, 4),
    collection_deduct DECIMAL(18, 4),
    profit_rate DECIMAL(8, 4),
    profit_deduct DECIMAL(18, 4),
    manual_override TINYINT NOT NULL DEFAULT 0,
    quality_only TINYINT NOT NULL DEFAULT 0,
    output_amt DECIMAL(18, 4),
    settled_amt DECIMAL(18, 4),
    vat_amt DECIMAL(18, 4),
    ar_amt DECIMAL(18, 4),
    unsettled_amt DECIMAL(18, 4),
    cost_untransferred DECIMAL(18, 4),
    cost_inc DECIMAL(18, 4),
    cost_dec DECIMAL(18, 4),
    remark VARCHAR(500),
    sort_no INT NOT NULL DEFAULT 0,
    UNIQUE (period_year, org_id, line_key)
);

CREATE INDEX idx_perf_line_org ON fs_perf_line (period_year, org_id);

CREATE TABLE fs_perf_adjust (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    period_year INT NOT NULL,
    org_id BIGINT NOT NULL,
    direction VARCHAR(8) NOT NULL,
    category_code VARCHAR(32) NOT NULL,
    project_id VARCHAR(64),
    biz_year INT,
    amount DECIMAL(18, 4),
    remark VARCHAR(500),
    count_in_total TINYINT NOT NULL DEFAULT 1,
    preset TINYINT NOT NULL DEFAULT 0,
    sort_no INT NOT NULL DEFAULT 0
);

CREATE INDEX idx_perf_adjust_org ON fs_perf_adjust (period_year, org_id);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, perms, icon) VALUES
(40, '月度明细', 0, 1, 'month', NULL, 'M', NULL, 'documentation'),
(41, '年度考核', 0, 2, 'perf', NULL, 'M', NULL, 'form'),
(90, '经营单位考核', 41, 1, 'assess', 'perf/index', 'C', 'perf:line:list', 'table'),
(91, '全院总表', 41, 2, 'rollup', 'perf/rollup', 'C', 'perf:line:list', 'chart'),
(180, 'perf:edit', 90, 1, '', NULL, 'F', 'perf:line:edit', '#'),
(181, 'perf:calc', 90, 2, '', NULL, 'F', 'perf:line:calc', '#'),
(182, 'perf:lock', 90, 3, '', NULL, 'F', 'perf:year:lock', '#');

UPDATE sys_menu SET parent_id = 40, menu_name = '未结算收入明细', order_num = 1 WHERE menu_id = 1;
UPDATE sys_menu SET parent_id = 40, order_num = 2 WHERE menu_id = 2;
UPDATE sys_menu SET parent_id = 40, order_num = 3 WHERE menu_id = 3;
UPDATE sys_menu SET parent_id = 40, order_num = 4 WHERE menu_id = 4;
UPDATE sys_menu SET parent_id = 40, order_num = 5 WHERE menu_id = 5;

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, 40 FROM sys_role r;

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, 41 FROM sys_role r;

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, 90 FROM sys_role r;

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, 180 FROM sys_role r;

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, 181 FROM sys_role r;

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, m.menu_id FROM sys_role r CROSS JOIN sys_menu m
WHERE m.menu_id IN (91, 182) AND r.role_key <> 'CASHIER';
