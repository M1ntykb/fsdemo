-- 考核利润也可按项目调增、调减。调减存正数，表上以负数显示。

ALTER TABLE fs_perf_line ADD COLUMN profit_inc DECIMAL(18, 4);
ALTER TABLE fs_perf_line ADD COLUMN profit_dec DECIMAL(18, 4);
