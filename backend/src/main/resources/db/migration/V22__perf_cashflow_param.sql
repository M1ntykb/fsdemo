-- 年度参数、现金流系数和考核人数两段。H2 / MySQL 同号。

CREATE TABLE fs_perf_year_param (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    period_year INT NOT NULL,
    cashflow_slope DECIMAL(8, 4) NOT NULL,
    cashflow_cap DECIMAL(8, 4) NOT NULL,
    cashflow_over_deduct DECIMAL(8, 4) NOT NULL,
    institute_ratio DECIMAL(8, 4) NOT NULL,
    note VARCHAR(200),
    UNIQUE (period_year)
);

ALTER TABLE fs_perf_org ADD COLUMN cashflow_deduct_rate DECIMAL(18, 8);
ALTER TABLE fs_perf_org ADD COLUMN cashflow_factor DECIMAL(18, 8);
ALTER TABLE fs_perf_org ADD COLUMN adjusted_distributable DECIMAL(18, 4);
ALTER TABLE fs_perf_org ADD COLUMN manager_deduct DECIMAL(18, 4);
ALTER TABLE fs_perf_org ADD COLUMN institute_ratio_applied DECIMAL(8, 4);
ALTER TABLE fs_perf_org ADD COLUMN headcount_operator DECIMAL(12, 4);
ALTER TABLE fs_perf_org ADD COLUMN headcount_employee DECIMAL(12, 4);
ALTER TABLE fs_perf_org ADD COLUMN headcount_source VARCHAR(16);
