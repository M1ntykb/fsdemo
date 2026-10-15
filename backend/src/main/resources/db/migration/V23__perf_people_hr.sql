-- 经营者额度、职务出勤留档、人力人数导入批次。H2 / MySQL 同号。

CREATE TABLE fs_perf_operator (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    period_year INT NOT NULL,
    org_id BIGINT NOT NULL,
    person_name VARCHAR(50) NOT NULL,
    role_code VARCHAR(16) NOT NULL,
    share_ratio DECIMAL(8, 4) NOT NULL,
    quota DECIMAL(18, 4),
    sort_no INT NOT NULL DEFAULT 0,
    remark VARCHAR(200)
);

CREATE INDEX idx_perf_operator_org ON fs_perf_operator (period_year, org_id);

CREATE TABLE fs_perf_duty_month (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    period_year INT NOT NULL,
    period_month INT NOT NULL,
    org_id BIGINT NOT NULL,
    person_name VARCHAR(50) NOT NULL,
    role_code VARCHAR(16) NOT NULL,
    region_code VARCHAR(16) NOT NULL,
    attend_days DECIMAL(8, 2),
    calendar_days INT,
    note VARCHAR(200)
);

CREATE INDEX idx_perf_duty_org ON fs_perf_duty_month (period_year, period_month, org_id);

CREATE TABLE fs_perf_hr_batch (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    period_year INT NOT NULL,
    file_name VARCHAR(200) NOT NULL,
    file_sha256 CHAR(64) NOT NULL,
    stored_path VARCHAR(500),
    uploaded_by VARCHAR(50),
    uploaded_at TIMESTAMP NULL,
    matched_count INT NOT NULL DEFAULT 0,
    unmatched_count INT NOT NULL DEFAULT 0,
    status VARCHAR(16) NOT NULL,
    note VARCHAR(200)
);

CREATE INDEX idx_perf_hr_batch_year ON fs_perf_hr_batch (period_year, file_sha256);

CREATE TABLE fs_perf_hr_batch_item (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    batch_id BIGINT NOT NULL,
    org_id BIGINT,
    org_name VARCHAR(100),
    sheet_name VARCHAR(200),
    operator_count DECIMAL(12, 4),
    employee_count DECIMAL(12, 4),
    headcount_total DECIMAL(12, 4),
    source_kind VARCHAR(16) NOT NULL,
    match_status VARCHAR(16) NOT NULL
);

CREATE INDEX idx_perf_hr_item_batch ON fs_perf_hr_batch_item (batch_id);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, perms, icon) VALUES
(190, '人力人数', 41, 6, 'hr', 'perf/hr', 'C', 'perf:line:list', 'peoples');

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, 190 FROM sys_role r
WHERE r.role_key <> 'CASHIER'
  AND NOT EXISTS (
      SELECT 1 FROM sys_role_menu x WHERE x.role_id = r.role_id AND x.menu_id = 190
  );
