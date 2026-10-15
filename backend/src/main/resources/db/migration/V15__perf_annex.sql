-- 考核附表：科研还原、自筹还原、固定资产还原、账外应付、应收、预付。另补账面利润和分配利润。

ALTER TABLE fs_perf_line ADD COLUMN book_profit DECIMAL(18, 4);
ALTER TABLE fs_perf_line ADD COLUMN alloc_profit DECIMAL(18, 4);

CREATE TABLE fs_perf_annex (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    period_year INT NOT NULL,
    org_id BIGINT NOT NULL,
    sheet_code VARCHAR(16) NOT NULL,
    project_id VARCHAR(64),
    line_name VARCHAR(200),
    counterparty VARCHAR(200),
    n1 DECIMAL(18, 4),
    n2 DECIMAL(18, 4),
    n3 DECIMAL(18, 4),
    n4 DECIMAL(18, 4),
    remark VARCHAR(500),
    sort_no INT NOT NULL DEFAULT 0
);

CREATE INDEX idx_perf_annex_org ON fs_perf_annex (period_year, org_id, sheet_code);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, menu_type, perms, icon) VALUES
(93, '考核附表', 41, 4, 'annex', 'perf/annex', 'C', 'perf:line:list', 'documentation');

INSERT INTO sys_role_menu (role_id, menu_id)
SELECT r.role_id, 93 FROM sys_role r;
