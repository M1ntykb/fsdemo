-- 经营单位考核主表的项目编号。和行主键分开，避免改编号把考核行对乱。

ALTER TABLE fs_perf_line ADD COLUMN project_no VARCHAR(64);
