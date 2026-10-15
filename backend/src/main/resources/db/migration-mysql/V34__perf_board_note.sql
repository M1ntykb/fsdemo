-- 全院总表备注。替代清理、国外保底、专项奖三列的展示。

ALTER TABLE fs_perf_org ADD COLUMN board_note VARCHAR(500) NOT NULL DEFAULT '';
