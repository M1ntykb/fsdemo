-- 考核主表对齐会审稿：项目序号，年度可以是单年或跨年。

ALTER TABLE fs_perf_line ADD COLUMN serial_no INT;
ALTER TABLE fs_perf_line ADD COLUMN year_label VARCHAR(40);
