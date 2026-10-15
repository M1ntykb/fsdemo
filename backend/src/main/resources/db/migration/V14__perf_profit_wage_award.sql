-- 考核利润、绩效分成、专项奖。现金流四档系数只记录覆盖率，不乘进可分配利润。

ALTER TABLE fs_perf_line ADD COLUMN cash_income DECIMAL(18, 4);
ALTER TABLE fs_perf_line ADD COLUMN income_inc DECIMAL(18, 4);
ALTER TABLE fs_perf_line ADD COLUMN income_dec DECIMAL(18, 4);
ALTER TABLE fs_perf_line ADD COLUMN assess_income DECIMAL(18, 4);
ALTER TABLE fs_perf_line ADD COLUMN cost_transferred DECIMAL(18, 4);
ALTER TABLE fs_perf_line ADD COLUMN assess_cost DECIMAL(18, 4);
ALTER TABLE fs_perf_line ADD COLUMN gross_margin DECIMAL(8, 4);
ALTER TABLE fs_perf_line ADD COLUMN budget_margin DECIMAL(8, 4);
ALTER TABLE fs_perf_line ADD COLUMN assess_profit DECIMAL(18, 4);
ALTER TABLE fs_perf_line ADD COLUMN construction TINYINT NOT NULL DEFAULT 0;
ALTER TABLE fs_perf_line ADD COLUMN cost_excess DECIMAL(18, 4);

ALTER TABLE fs_perf_org ADD COLUMN cash_income DECIMAL(18, 4);
ALTER TABLE fs_perf_org ADD COLUMN net_cash DECIMAL(18, 4);
ALTER TABLE fs_perf_org ADD COLUMN ar_opening DECIMAL(18, 4);
ALTER TABLE fs_perf_org ADD COLUMN ar_ending DECIMAL(18, 4);
ALTER TABLE fs_perf_org ADD COLUMN ar_increase DECIMAL(18, 4);
ALTER TABLE fs_perf_org ADD COLUMN headcount DECIMAL(12, 4);
ALTER TABLE fs_perf_org ADD COLUMN scale_factor DECIMAL(8, 4);
ALTER TABLE fs_perf_org ADD COLUMN initial_profit DECIMAL(18, 4);
ALTER TABLE fs_perf_org ADD COLUMN profit_rate DECIMAL(8, 4);
ALTER TABLE fs_perf_org ADD COLUMN rate_deduct DECIMAL(18, 4);
ALTER TABLE fs_perf_org ADD COLUMN ar_deduct DECIMAL(18, 4);
ALTER TABLE fs_perf_org ADD COLUMN cost_excess_deduct DECIMAL(18, 4);
ALTER TABLE fs_perf_org ADD COLUMN coverage_rate DECIMAL(8, 4);
ALTER TABLE fs_perf_org ADD COLUMN distributable DECIMAL(18, 4);
ALTER TABLE fs_perf_org ADD COLUMN per_capita_profit DECIMAL(18, 4);
ALTER TABLE fs_perf_org ADD COLUMN per_capita_wage DECIMAL(18, 4);
ALTER TABLE fs_perf_org ADD COLUMN wage_pool DECIMAL(18, 4);
ALTER TABLE fs_perf_org ADD COLUMN institute_hold DECIMAL(18, 4);
ALTER TABLE fs_perf_org ADD COLUMN award_approved DECIMAL(18, 4);
ALTER TABLE fs_perf_org ADD COLUMN payable_wage DECIMAL(18, 4);
ALTER TABLE fs_perf_org ADD COLUMN award_eligible TINYINT NOT NULL DEFAULT 1;

CREATE TABLE fs_perf_award (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    period_year INT NOT NULL,
    org_id BIGINT NOT NULL,
    award_code VARCHAR(32) NOT NULL,
    declared_amt DECIMAL(18, 4),
    approved_amt DECIMAL(18, 4),
    status VARCHAR(16) NOT NULL,
    remark VARCHAR(500)
);

CREATE INDEX idx_perf_award_org ON fs_perf_award (period_year, org_id);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, perms, icon) VALUES
(92, '专项奖', 41, 3, 'award', 'perf/award', 'C', 'perf:award:list', 'list'),
(183, 'perf:award:edit', 92, 1, '', NULL, 'F', 'perf:award:edit', '#'),
(184, 'perf:award:approve', 92, 2, '', NULL, 'F', 'perf:award:approve', '#');

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, 92 FROM sys_role r;

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, 183 FROM sys_role r;

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, 184 FROM sys_role r WHERE r.role_key <> 'CASHIER';
