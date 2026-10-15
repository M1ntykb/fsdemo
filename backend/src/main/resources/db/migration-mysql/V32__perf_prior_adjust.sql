-- 调增调减拆成往年继承和今年调整。往年已分配利润加在考核利润之后。

ALTER TABLE fs_perf_line ADD COLUMN prior_income_inc DECIMAL(18, 4);
ALTER TABLE fs_perf_line ADD COLUMN prior_income_dec DECIMAL(18, 4);
ALTER TABLE fs_perf_line ADD COLUMN prior_cost_inc DECIMAL(18, 4);
ALTER TABLE fs_perf_line ADD COLUMN prior_cost_dec DECIMAL(18, 4);
ALTER TABLE fs_perf_line ADD COLUMN prior_profit_inc DECIMAL(18, 4);
ALTER TABLE fs_perf_line ADD COLUMN prior_profit_dec DECIMAL(18, 4);
ALTER TABLE fs_perf_line ADD COLUMN prior_alloc_profit DECIMAL(18, 4);
ALTER TABLE fs_perf_line ADD COLUMN adjust_split TINYINT NOT NULL DEFAULT 0;
